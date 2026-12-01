package com.repromusic.app.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Lo que la pantalla necesita saber del reproductor. */
data class PlayerUi(
    val connected: Boolean = false,
    val hasMedia: Boolean = false,
    val trackId: Long? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    /** true si debe verse el boton de pausa (suena o esta cargando). */
    val showPause: Boolean = false,
    val state: Int = Player.STATE_IDLE,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: Int = Player.REPEAT_MODE_OFF,
    val index: Int = 0,
    val count: Int = 0,
)

/** La app como mando del servicio: un MediaController compartido por todas las pantallas. */
object PlayerConnection {
    private var future: ListenableFuture<MediaController>? = null
    @Volatile
    private var controller: MediaController? = null
    private val _ui = MutableStateFlow(PlayerUi())
    val ui: StateFlow<PlayerUi> = _ui

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh()
    }

    fun connect(context: Context) {
        if (future != null) return
        val app = context.applicationContext
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val f = MediaController.Builder(app, token)
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(controller: MediaController) {
                    // El servicio se paro (o el sistema lo mato): se vuelve a conectar al siguiente uso.
                    this@PlayerConnection.controller = null
                    future = null
                    _ui.value = PlayerUi()
                }
            })
            .buildAsync()
        future = f
        f.addListener(
            {
                try {
                    val c = f.get()
                    controller = c
                    c.addListener(listener)
                    refresh()
                } catch (_: Exception) {
                    future = null
                }
            },
            ContextCompat.getMainExecutor(app),
        )
    }

    private fun refresh() {
        val c = controller ?: return
        val item = c.currentMediaItem
        val md = item?.mediaMetadata
        val state = c.playbackState
        _ui.value = PlayerUi(
            connected = true,
            hasMedia = item != null,
            trackId = Items.parseSong(item?.mediaId),
            title = md?.title?.toString().orEmpty(),
            artist = md?.artist?.toString().orEmpty(),
            album = md?.albumTitle?.toString().orEmpty(),
            showPause = c.playWhenReady && (state == Player.STATE_READY || state == Player.STATE_BUFFERING),
            state = state,
            durationMs = c.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L,
            shuffle = c.shuffleModeEnabled,
            repeat = c.repeatMode,
            index = c.currentMediaItemIndex,
            count = c.mediaItemCount,
        )
    }

    fun position(): Long = controller?.currentPosition ?: 0L

    // ---- Elegir que suena ---------------------------------------------------------------

    /** Una cancion suelta: suena solo esa. */
    fun playSong(trackId: Long) {
        val c = controller ?: return
        c.setMediaItem(MediaItem.Builder().setMediaId(Items.songId(trackId)).build())
        c.prepare()
        c.play()
    }

    /** Una carpeta: todas sus canciones; el servicio aplica el aleatorio y el infinito elegidos (PlayOptions). */
    fun playFolder(folderKey: String) {
        val c = controller ?: return
        c.setMediaItem(MediaItem.Builder().setMediaId(Items.playFolderId(folderKey)).build())
        c.prepare()
        c.play()
    }

    // ---- Mandos -------------------------------------------------------------------------

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.playWhenReady && (c.playbackState == Player.STATE_READY || c.playbackState == Player.STATE_BUFFERING)) {
            c.pause()
        } else {
            when (c.playbackState) {
                Player.STATE_IDLE -> c.prepare()
                Player.STATE_ENDED -> c.seekToDefaultPosition()
                else -> {}
            }
            c.play()
        }
    }

    fun stop() {
        controller?.stop()
    }

    fun next() {
        controller?.seekToNext()
    }

    fun previous() {
        controller?.seekToPrevious()
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms)
    }

    fun setShuffle(on: Boolean) {
        controller?.shuffleModeEnabled = on
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }
}
