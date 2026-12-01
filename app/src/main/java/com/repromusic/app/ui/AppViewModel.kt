package com.repromusic.app.ui

import android.app.Application
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.repromusic.app.data.Prefs
import com.repromusic.app.library.MusicLibrary
import com.repromusic.app.library.ROOT_KEY
import com.repromusic.app.library.Snapshot
import com.repromusic.app.library.Track
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val snapshot: StateFlow<Snapshot?> = MusicLibrary.snapshot

    var loading by mutableStateOf(false)
        private set

    /** Carpeta que se esta viendo (se recuerda entre aperturas). */
    var currentKey by mutableStateOf(Prefs.of(app).getString("carpeta_actual", ROOT_KEY) ?: ROOT_KEY)
        private set

    private var pendingRefresh: Job? = null
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            // Se copio o borro musica: se relee la biblioteca (agrupando avisos seguidos).
            pendingRefresh?.cancel()
            pendingRefresh = viewModelScope.launch {
                delay(2000)
                refresh()
            }
        }
    }

    init {
        app.contentResolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)
    }

    fun refresh() {
        viewModelScope.launch {
            loading = true
            val s = MusicLibrary.refresh(getApplication())
            loading = false
            if (s.folder(currentKey) == null) open(ROOT_KEY)
        }
    }

    fun open(key: String) {
        currentKey = key
        Prefs.of(getApplication()).edit().putString("carpeta_actual", key).apply()
    }

    /** Canción a la que debe bajar la lista al llegar a su carpeta (al abrir desde la carátula del widget). */
    var focusTrackId by mutableStateOf<Long?>(null)
        private set

    /** Abre la carpeta de [track] y deja marcada la canción para que la lista baje hasta ella. */
    fun focus(track: Track) {
        open(track.folderKey)
        focusTrackId = track.id
    }

    fun clearFocus() {
        focusTrackId = null
    }

    fun up() {
        val parent = snapshot.value?.folder(currentKey)?.parentKey ?: ROOT_KEY
        open(parent)
    }

    override fun onCleared() {
        getApplication<Application>().contentResolver.unregisterContentObserver(observer)
        super.onCleared()
    }
}
