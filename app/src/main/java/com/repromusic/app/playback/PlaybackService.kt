package com.repromusic.app.playback

import android.app.PendingIntent
import android.content.Intent
import android.media.AudioManager
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import com.repromusic.app.MainActivity
import com.repromusic.app.R
import com.repromusic.app.data.FavoritesStore
import com.repromusic.app.data.PlayOptions
import com.repromusic.app.data.PlaybackStore
import com.repromusic.app.eq.EqualizerController
import com.repromusic.app.library.MusicLibrary
import com.repromusic.app.ui.ThemeStore
import com.repromusic.app.widget.WidgetRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * El reproductor. Un unico servicio con ExoPlayer y una sesion multimedia de biblioteca:
 * de ella beben la app, el widget, la notificacion, los auriculares, el Bluetooth del coche y Android Auto.
 */
@UnstableApi
class PlaybackService : MediaLibraryService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var session: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private var errorStreak = 0

    override fun onCreate() {
        super.onCreate()
        val app = applicationContext
        FavoritesStore.init(app)
        PlayOptions.init(app)
        EqualizerController.init(app)
        ThemeStore.init(app)

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true) // pausa al desconectar los auriculares
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        // Sesion de audio propia, para colgarle el ecualizador.
        val sessionId = getSystemService(AudioManager::class.java).generateAudioSessionId()
        player.audioSessionId = sessionId
        EqualizerController.attach(sessionId)

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaLibrarySession.Builder(this, StopRewindPlayer(player), LibraryCallback())
            .setSessionActivity(openApp)
            .build()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().also { it.setSmallIcon(R.drawable.ic_notification) },
        )

        player.addListener(object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) {
                if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_PLAYBACK_STATE_CHANGED, Player.EVENT_PLAY_WHEN_READY_CHANGED,
                        Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_METADATA_CHANGED,
                    )
                ) {
                    WidgetRenderer.onPlayerChanged(app, p)
                }
                if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_TIMELINE_CHANGED, Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                        Player.EVENT_REPEAT_MODE_CHANGED,
                    )
                ) {
                    saveState()
                }
                if (events.contains(Player.EVENT_IS_PLAYING_CHANGED) && p.isPlaying) errorStreak = 0
            }

            override fun onPlayerError(error: PlaybackException) {
                // Archivo que no se puede reproducir (formato no soportado, borrado...): saltar al siguiente.
                errorStreak++
                if (errorStreak <= player.mediaItemCount && player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.prepare()
                    player.play()
                }
            }
        })

        // Retoma la ultima cola (sin ponerla a sonar) para que el widget y la app muestren donde se quedo.
        scope.launch {
            val saved = savedQueue() ?: return@launch
            if (player.mediaItemCount == 0) {
                player.setMediaItems(saved.mediaItems, saved.startIndex, saved.startPositionMs)
                PlaybackStore.load(app)?.let {
                    player.shuffleModeEnabled = it.shuffle
                    player.repeatMode = it.repeat
                }
            }
        }
        // El sistema puede matar la app sin avisar: se guarda la posicion cada 15 s mientras suena.
        scope.launch {
            while (isActive) {
                delay(15_000)
                if (player.isPlaying) saveState()
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onDestroy() {
        saveState()
        WidgetRenderer.onServiceStopped(applicationContext)
        EqualizerController.detach()
        session?.release()
        session = null
        player.release()
        scope.cancel()
        super.onDestroy()
    }

    private fun saveState() {
        val n = player.mediaItemCount
        if (n == 0) return
        val ids = ArrayList<Long>(n)
        for (i in 0 until n) Items.parseSong(player.getMediaItemAt(i).mediaId)?.let { ids += it }
        if (ids.isEmpty()) return
        PlaybackStore.save(
            applicationContext, ids, Items.parseSong(player.currentMediaItem?.mediaId),
            player.currentPosition, player.shuffleModeEnabled, player.repeatMode,
        )
    }

    private suspend fun savedQueue(): MediaSession.MediaItemsWithStartPosition? {
        val saved = PlaybackStore.load(applicationContext) ?: return null
        val snap = MusicLibrary.get(applicationContext)
        val tracks = saved.ids.mapNotNull { snap.tracks[it] }
        if (tracks.isEmpty()) return null
        val idx = tracks.indexOfFirst { it.id == saved.currentId }.coerceAtLeast(0)
        return MediaSession.MediaItemsWithStartPosition(
            tracks.map { Items.song(applicationContext, it) }, idx, saved.positionMs,
        )
    }

    /** Stop de verdad: para y vuelve al principio de la cancion (play la reanuda desde el comienzo). */
    private class StopRewindPlayer(player: Player) : ForwardingPlayer(player) {
        override fun stop() {
            super.stop()
            super.seekToDefaultPosition()
        }
    }

    private companion object {
        const val TAG = "ReproMusic"
    }

    private inner class LibraryCallback : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            Log.i(TAG, "onGetLibraryRoot de ${browser.packageName} (reciente=${params?.isRecent}, offline=${params?.isOffline})")
            return scope.future { LibraryResult.ofItem(Items.root(), params) }
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
            val snap = MusicLibrary.get(applicationContext)
            val all = Items.children(
                applicationContext, snap, parentId, FavoritesStore.keys.value, PlayOptions.includeSub.value,
            )
            Log.i(TAG, "onGetChildren(${parentId.take(60)}) de ${browser.packageName}: ${all?.size ?: "error"} elementos, pagina $page/$pageSize")
            if (all == null) {
                LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
            } else {
                val from = (page.toLong() * pageSize).coerceAtMost(all.size.toLong()).toInt()
                val to = (from.toLong() + pageSize).coerceAtMost(all.size.toLong()).toInt()
                LibraryResult.ofItemList(ImmutableList.copyOf(all.subList(from, to)), params)
            }
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = scope.future {
            val snap = MusicLibrary.get(applicationContext)
            val item = Items.item(applicationContext, snap, mediaId)
            if (item == null) LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE) else LibraryResult.ofItem(item, null)
        }

        /**
         * Aqui esta la regla de la app: al elegir una cancion se reproduce SOLO el contenido de su carpeta
         * (favoritas primero); al elegir una carpeta, el de esa carpeta.
         */
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            val snap = MusicLibrary.get(applicationContext)
            val favs = FavoritesStore.keys.value
            val first = mediaItems.firstOrNull()
            val songId = Items.parseSong(first?.mediaId)
            val folderKey = Items.parsePlayFolder(first?.mediaId)
            when {
                // Una cancion suelta: suena SOLO esa cancion (una vez, sin aleatorio ni repeticion).
                mediaItems.size == 1 && songId != null -> {
                    val t = snap.tracks[songId]
                    player.shuffleModeEnabled = false
                    player.repeatMode = Player.REPEAT_MODE_OFF
                    MediaSession.MediaItemsWithStartPosition(
                        if (t == null) emptyList() else listOf(Items.song(applicationContext, t)),
                        if (t == null) C.INDEX_UNSET else 0,
                        if (startPositionMs == C.TIME_UNSET) 0L else startPositionMs,
                    )
                }
                // Una carpeta: suenan todas sus canciones, con aleatorio e infinito segun lo elegido.
                mediaItems.size == 1 && folderKey != null -> {
                    val queue = snap.playOrder(folderKey, PlayOptions.includeSub.value, favs)
                    val shuffle = PlayOptions.shuffle.value
                    player.shuffleModeEnabled = shuffle
                    player.repeatMode = if (PlayOptions.infinite.value) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
                    MediaSession.MediaItemsWithStartPosition(
                        queue.map { Items.song(applicationContext, it) },
                        // Con aleatorio, sin indice: empieza por la primera del orden aleatorio.
                        if (queue.isEmpty() || shuffle) C.INDEX_UNSET else 0,
                        if (queue.isEmpty() || shuffle) C.TIME_UNSET else 0L,
                    )
                }
                else -> {
                    // Lista ya armada: solo hay que rellenar la direccion de cada archivo.
                    val resolved = mediaItems.mapNotNull { mi ->
                        Items.parseSong(mi.mediaId)?.let { id -> snap.tracks[id]?.let { Items.song(applicationContext, it) } }
                    }
                    MediaSession.MediaItemsWithStartPosition(resolved, startIndex, startPositionMs)
                }
            }
        }

        /** Un boton de auriculares / coche con la app cerrada: retoma la ultima cola. */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            savedQueue() ?: throw UnsupportedOperationException("No hay nada que retomar")
        }
    }
}
