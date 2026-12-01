package com.repromusic.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Unico fichero de preferencias de la app. */
object Prefs {
    fun of(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences("repromusic", Context.MODE_PRIVATE)
}

/**
 * Canciones favoritas (el corazón). Se guardan por una clave estable (volumen + carpeta +
 * nombre de archivo), no por el id de MediaStore, que puede cambiar si se vuelve a escanear.
 */
object FavoritesStore {
    private const val KEY = "favoritas"
    private val _keys = MutableStateFlow<Set<String>>(emptySet())
    val keys: StateFlow<Set<String>> = _keys

    @Volatile
    private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            _keys.value = Prefs.of(context).getStringSet(KEY, emptySet())!!.toSet()
            loaded = true
        }
    }

    fun toggle(context: Context, favKey: String) {
        init(context)
        val next = _keys.value.toMutableSet()
        if (!next.add(favKey)) next.remove(favKey)
        _keys.value = next
        // Hay que guardar una copia: SharedPreferences no admite que se modifique el conjunto entregado.
        Prefs.of(context).edit().putStringSet(KEY, HashSet(next)).apply()
        // El corazón del widget cambia de hueco a relleno (y al revés).
        com.repromusic.app.widget.WidgetRenderer.render(context)
    }
}

/**
 * Opciones de «reproducir carpeta»: aleatorio (se pueden elegir o no), infinito (repite la carpeta
 * sin parar) y si entran tambien las subcarpetas. Una cancion suelta nunca usa aleatorio ni infinito.
 */
object PlayOptions {
    private val _shuffle = MutableStateFlow(false)
    val shuffle: StateFlow<Boolean> = _shuffle
    private val _infinite = MutableStateFlow(false)
    val infinite: StateFlow<Boolean> = _infinite
    private val _includeSub = MutableStateFlow(false)
    val includeSub: StateFlow<Boolean> = _includeSub

    @Volatile
    private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val p = Prefs.of(context)
            _shuffle.value = p.getBoolean("carpeta_aleatorio", false)
            _infinite.value = p.getBoolean("carpeta_infinito", false)
            _includeSub.value = p.getBoolean("carpeta_subcarpetas", false)
            loaded = true
        }
    }

    fun setShuffle(context: Context, on: Boolean) {
        init(context)
        _shuffle.value = on
        Prefs.of(context).edit().putBoolean("carpeta_aleatorio", on).apply()
    }

    fun setInfinite(context: Context, on: Boolean) {
        init(context)
        _infinite.value = on
        Prefs.of(context).edit().putBoolean("carpeta_infinito", on).apply()
    }

    fun setIncludeSub(context: Context, on: Boolean) {
        init(context)
        _includeSub.value = on
        Prefs.of(context).edit().putBoolean("carpeta_subcarpetas", on).apply()
    }
}

/** Ultima cola reproducida: para retomarla al abrir la app, desde el widget o con los auriculares. */
object PlaybackStore {
    class Saved(
        val ids: List<Long>,
        val currentId: Long?,
        val positionMs: Long,
        val shuffle: Boolean,
        val repeat: Int,
    )

    fun save(
        context: Context,
        ids: List<Long>,
        currentId: Long?,
        positionMs: Long,
        shuffle: Boolean,
        repeat: Int,
    ) {
        Prefs.of(context).edit()
            .putString("cola_ids", ids.joinToString(","))
            .putLong("cola_actual", currentId ?: -1L)
            .putLong("cola_posicion", positionMs.coerceAtLeast(0L))
            .putBoolean("cola_aleatorio", shuffle)
            .putInt("cola_repetir", repeat)
            .apply()
    }

    fun load(context: Context): Saved? {
        val p = Prefs.of(context)
        val raw = p.getString("cola_ids", null) ?: return null
        val ids = raw.split(',').mapNotNull { it.toLongOrNull() }
        if (ids.isEmpty()) return null
        val cur = p.getLong("cola_actual", -1L).takeIf { it >= 0 }
        return Saved(
            ids = ids,
            currentId = cur,
            positionMs = p.getLong("cola_posicion", 0L),
            shuffle = p.getBoolean("cola_aleatorio", false),
            repeat = p.getInt("cola_repetir", 0),
        )
    }
}
