package com.repromusic.app.playback

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.repromusic.app.art.ArtProvider
import com.repromusic.app.library.Folder
import com.repromusic.app.library.ROOT_KEY
import com.repromusic.app.library.Snapshot
import com.repromusic.app.library.Track

/**
 * Elementos de Media3. Una cancion es «song:<id>» (suena sola); una carpeta navegable, «folder:<clave>»;
 * «playfolder:<clave>» pide reproducir la carpeta entera y el servicio lo convierte en su cola.
 */
object Items {
    const val ROOT_ID = "root"
    const val EXTRA_RECURSIVE = "recursivo"

    fun songId(id: Long) = "song:$id"
    fun folderId(key: String) = "folder:$key"
    fun parseSong(mediaId: String?): Long? =
        mediaId?.takeIf { it.startsWith("song:") }?.substring(5)?.toLongOrNull()

    fun parseFolder(mediaId: String?): String? =
        mediaId?.takeIf { it.startsWith("folder:") }?.substring(7)

    /** «Reproducir toda la carpeta»: elemento reproducible (no navegable) que representa a la carpeta entera. */
    fun playFolderId(key: String) = "playfolder:$key"
    fun parsePlayFolder(mediaId: String?): String? =
        mediaId?.takeIf { it.startsWith("playfolder:") }?.substring(11)

    fun playFolderItem(f: Folder): MediaItem = MediaItem.Builder()
        .setMediaId(playFolderId(f.key))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle("Reproducir toda la carpeta")
                .setSubtitle(f.name)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_PLAYLIST)
                .build(),
        )
        .build()

    fun root(): MediaItem = MediaItem.Builder()
        .setMediaId(ROOT_ID)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle("ReproMusic")
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                .build(),
        )
        .build()

    fun song(context: Context, t: Track): MediaItem = MediaItem.Builder()
        .setMediaId(songId(t.id))
        .setUri(t.uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(t.title)
                .setArtist(t.artist.ifBlank { null })
                .setAlbumTitle(t.album.ifBlank { null })
                .setDurationMs(t.durationMs)
                .setArtworkUri(ArtProvider.uriFor(context, t))
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .build(),
        )
        .build()

    fun folder(f: Folder): MediaItem {
        val n = f.totalTracks
        return MediaItem.Builder()
            .setMediaId(if (f.key == ROOT_KEY) ROOT_ID else folderId(f.key))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(f.name)
                    .setSubtitle(if (n == 1) "1 canción" else "$n canciones")
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    .build(),
            )
            .build()
    }

    /** Hijos de una carpeta para el arbol de Android Auto: subcarpetas y despues canciones (favoritas primero). */
    fun children(
        context: Context, snap: Snapshot, parentId: String, favorites: Set<String>, includeSub: Boolean,
    ): List<MediaItem>? {
        val key = when {
            parentId == ROOT_ID -> ROOT_KEY
            parentId.startsWith("folder:") -> parentId.substring(7)
            else -> return null
        }
        val f = snap.folder(key) ?: return null
        val subs = f.subfolders.mapNotNull { snap.folder(it) }.filter { it.totalTracks > 0 }.map { folder(it) }
        val songs = snap.playOrder(key, false, favorites).map { song(context, it) }
        // En el coche no hay boton de «reproducir carpeta»: va como primer elemento de la lista.
        val canPlayFolder = key != ROOT_KEY && (f.tracks.isNotEmpty() || (includeSub && f.totalTracks > 0))
        return (if (canPlayFolder) listOf(playFolderItem(f)) else emptyList()) + subs + songs
    }

    fun item(context: Context, snap: Snapshot, mediaId: String): MediaItem? {
        if (mediaId == ROOT_ID) return root()
        parseSong(mediaId)?.let { id -> return snap.tracks[id]?.let { song(context, it) } }
        parseFolder(mediaId)?.let { key -> return snap.folder(key)?.let { folder(it) } }
        parsePlayFolder(mediaId)?.let { key -> return snap.folder(key)?.let { playFolderItem(it) } }
        return null
    }
}
