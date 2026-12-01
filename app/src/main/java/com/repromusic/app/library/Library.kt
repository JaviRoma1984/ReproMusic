package com.repromusic.app.library

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.MediaStore.Audio.Media
import java.text.Normalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

const val ROOT_KEY = ""

fun folderKey(volume: String, relPath: String) = "$volume:$relPath"

/** Una cancion tal como la ve MediaStore. */
data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val fileName: String,
    val volume: String,
    /** Carpeta dentro del volumen, con barra final: «Musica/Rock/». */
    val relPath: String,
) {
    val uri: Uri get() = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
    val folderKey: String get() = folderKey(volume, relPath)

    /** Clave estable para las favoritas. */
    val favKey: String get() = "$volume:$relPath$fileName"
}

/** Una carpeta (o un volumen: «Tarjeta SD», «Almacenamiento interno»). */
class Folder(
    val key: String,
    val name: String,
    val parentKey: String?,
    val isVolume: Boolean,
) {
    var subfolders: List<String> = emptyList()
    /** Canciones directas de esta carpeta, por nombre de archivo. */
    var tracks: List<Track> = emptyList()
    /** Canciones de esta carpeta y de todas sus subcarpetas. */
    var totalTracks: Int = 0
}

class Snapshot(val tracks: Map<Long, Track>, val folders: Map<String, Folder>) {
    val root: Folder get() = folders.getValue(ROOT_KEY)

    fun folder(key: String): Folder? = folders[key]

    /** Camino desde la raiz hasta la carpeta (incluida). */
    fun crumbs(key: String): List<Folder> {
        val out = ArrayList<Folder>()
        var cur = folders[key]
        while (cur != null) {
            out += cur
            cur = cur.parentKey?.let { folders[it] }
        }
        return out.asReversed()
    }

    /**
     * Canciones de una carpeta en el orden en que se reproducen: primero las favoritas
     * (alfabeticamente por titulo) y despues el resto por nombre de archivo.
     * Con [recursive] entran tambien las de las subcarpetas.
     */
    fun playOrder(key: String, recursive: Boolean, favorites: Set<String>): List<Track> {
        val f = folders[key] ?: return emptyList()
        val base = if (recursive) collect(f) else f.tracks
        if (favorites.isEmpty()) return base
        val fav = base.filter { it.favKey in favorites }
        if (fav.isEmpty()) return base
        val rest = base.filter { it.favKey !in favorites }
        return fav.sortedNatural { it.title } + rest
    }

    private fun collect(f: Folder): List<Track> {
        val out = ArrayList<Track>(f.totalTracks)
        out += f.tracks
        for (k in f.subfolders) folders[k]?.let { out += collect(it) }
        return out
    }
}

/** Orden «natural»: sin mayusculas ni acentos y con los numeros por su valor (2 antes que 10). */
object NaturalOrder : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                var si = i
                while (si < a.length && a[si] == '0') si++
                var sj = j
                while (sj < b.length && b[sj] == '0') sj++
                var ei = si
                while (ei < a.length && a[ei].isDigit()) ei++
                var ej = sj
                while (ej < b.length && b[ej].isDigit()) ej++
                val la = ei - si
                val lb = ej - sj
                if (la != lb) return la.compareTo(lb)
                for (k in 0 until la) {
                    val d = a[si + k].compareTo(b[sj + k])
                    if (d != 0) return d
                }
                i = ei
                j = ej
            } else {
                if (ca != cb) return ca.compareTo(cb)
                i++
                j++
            }
        }
        return (a.length - i).compareTo(b.length - j)
    }

    private val accents = Regex("\\p{Mn}+")

    /** Texto ya sin acentos y en minusculas, listo para comparar con [compare]. */
    fun key(s: String): String = accents.replace(Normalizer.normalize(s, Normalizer.Form.NFD), "").lowercase()
}

fun <T> Collection<T>.sortedNatural(select: (T) -> String): List<T> {
    val keyed = map { NaturalOrder.key(select(it)) to it }
    return keyed.sortedWith { x, y -> NaturalOrder.compare(x.first, y.first) }.map { it.second }
}

/**
 * La biblioteca: se lee de MediaStore (lo que Android ya tiene indexado, tarjeta SD incluida)
 * y se organiza por carpetas. No hace falta permiso de «todos los archivos».
 */
object MusicLibrary {
    private val _snapshot = MutableStateFlow<Snapshot?>(null)
    val snapshot: StateFlow<Snapshot?> = _snapshot
    private val lock = Mutex()

    suspend fun refresh(context: Context): Snapshot = withContext(Dispatchers.IO) {
        lock.withLock {
            val s = scan(context.applicationContext)
            _snapshot.value = s
            s
        }
    }

    /** La biblioteca ya leida, o la lee si aun no hay (o estaba vacia por falta de permiso). */
    suspend fun get(context: Context): Snapshot {
        val s = _snapshot.value
        return if (s != null && s.tracks.isNotEmpty()) s else refresh(context)
    }

    private fun scan(context: Context): Snapshot {
        val projection = arrayOf(
            Media._ID, Media.TITLE, Media.ARTIST, Media.ALBUM, Media.ALBUM_ID, Media.DURATION,
            Media.DISPLAY_NAME, Media.VOLUME_NAME, Media.RELATIVE_PATH,
        )
        // Fuera tonos de llamada, notificaciones y alarmas; fuera las carpetas privadas de otras apps (Android/...).
        val selection = "${Media.IS_RINGTONE}=0 AND ${Media.IS_NOTIFICATION}=0 AND ${Media.IS_ALARM}=0 AND ${Media.SIZE}>0"
        val tracks = ArrayList<Track>()
        try {
            context.contentResolver.query(Media.EXTERNAL_CONTENT_URI, projection, selection, null, null)?.use { c ->
                val iId = c.getColumnIndexOrThrow(Media._ID)
                val iTitle = c.getColumnIndexOrThrow(Media.TITLE)
                val iArtist = c.getColumnIndexOrThrow(Media.ARTIST)
                val iAlbum = c.getColumnIndexOrThrow(Media.ALBUM)
                val iAlbumId = c.getColumnIndexOrThrow(Media.ALBUM_ID)
                val iDur = c.getColumnIndexOrThrow(Media.DURATION)
                val iName = c.getColumnIndexOrThrow(Media.DISPLAY_NAME)
                val iVol = c.getColumnIndexOrThrow(Media.VOLUME_NAME)
                val iPath = c.getColumnIndexOrThrow(Media.RELATIVE_PATH)
                while (c.moveToNext()) {
                    val rel = c.getString(iPath).orEmpty()
                    if (rel.startsWith("Android/", ignoreCase = true)) continue
                    val name = c.getString(iName).orEmpty()
                    val title = c.getString(iTitle).orEmpty().ifBlank { name.substringBeforeLast('.') }
                    tracks += Track(
                        id = c.getLong(iId),
                        title = title,
                        artist = c.getString(iArtist).orEmpty().takeUnless { it == "<unknown>" }.orEmpty(),
                        album = c.getString(iAlbum).orEmpty().takeUnless { it == "<unknown>" }.orEmpty(),
                        albumId = c.getLong(iAlbumId),
                        durationMs = c.getLong(iDur),
                        fileName = name,
                        volume = c.getString(iVol).orEmpty(),
                        relPath = rel,
                    )
                }
            }
        } catch (_: SecurityException) {
            // Sin permiso: biblioteca vacia.
        }
        return build(context, tracks)
    }

    private fun build(context: Context, tracks: List<Track>): Snapshot {
        val nodes = LinkedHashMap<String, Folder>()
        val children = HashMap<String, MutableList<String>>()
        val direct = HashMap<String, MutableList<Track>>()
        nodes[ROOT_KEY] = Folder(ROOT_KEY, "Mi música", null, false)

        fun ensure(key: String, name: String, parent: String, isVolume: Boolean) {
            if (key in nodes) return
            nodes[key] = Folder(key, name, parent, isVolume)
            children.getOrPut(parent) { ArrayList() }.add(key)
        }

        for (t in tracks) {
            val volKey = folderKey(t.volume, "")
            ensure(volKey, volumeLabel(context, t.volume), ROOT_KEY, true)
            var parent = volKey
            var acc = ""
            for (seg in t.relPath.split('/').filter { it.isNotEmpty() }) {
                acc += "$seg/"
                val k = folderKey(t.volume, acc)
                ensure(k, seg, parent, false)
                parent = k
            }
            direct.getOrPut(parent) { ArrayList() }.add(t)
        }

        for ((key, f) in nodes) {
            f.subfolders = (children[key] ?: emptyList<String>()).sortedNatural { nodes.getValue(it).name }
            f.tracks = (direct[key] ?: emptyList<Track>()).sortedNatural { it.fileName }
        }
        fun total(key: String): Int {
            val f = nodes.getValue(key)
            f.totalTracks = f.tracks.size + f.subfolders.sumOf { total(it) }
            return f.totalTracks
        }
        total(ROOT_KEY)
        return Snapshot(tracks.associateBy { it.id }, nodes)
    }

    private fun volumeLabel(context: Context, volume: String): String {
        if (volume == MediaStore.VOLUME_EXTERNAL_PRIMARY) return "Almacenamiento interno"
        if (Build.VERSION.SDK_INT >= 30) {
            val sm = context.getSystemService(StorageManager::class.java)
            val v = sm?.storageVolumes?.firstOrNull { it.mediaStoreVolumeName.equals(volume, ignoreCase = true) }
            val d = v?.getDescription(context)
            if (!d.isNullOrBlank()) return d
        }
        return "Tarjeta SD"
    }
}
