package com.repromusic.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.KeyEvent
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.media3.common.Player
import com.repromusic.app.MainActivity
import com.repromusic.app.R
import com.repromusic.app.art.ArtLoader
import com.repromusic.app.data.FavoritesStore
import com.repromusic.app.data.Prefs
import com.repromusic.app.library.MusicLibrary
import com.repromusic.app.playback.Items
import com.repromusic.app.playback.PlaybackService
import com.repromusic.app.ui.ThemeStore
import java.io.File
import java.util.concurrent.Executors

/**
 * Pinta el widget del escritorio (5x1): caratula a la izquierda; a su derecha titulo, grupo y los mandos.
 * Los botones mandan teclas multimedia al servicio de reproduccion (lo mismo que haria un auricular).
 */
object WidgetRenderer {
    private val io = Executors.newSingleThreadExecutor()

    @Volatile private var playing = false
    @Volatile private var title = ""
    @Volatile private var artist = ""
    @Volatile private var trackId = -1L
    /** Clave de favorita de la canción que suena («» si no hay). */
    @Volatile private var favKey = ""
    @Volatile private var art: Bitmap? = null
    @Volatile private var restored = false

    /** El reproductor cambio (cancion, play/pausa...): actualiza el widget. */
    fun onPlayerChanged(context: Context, player: Player) {
        val app = context.applicationContext
        restored = true
        val item = player.currentMediaItem
        val id = Items.parseSong(item?.mediaId) ?: -1L
        playing = player.playWhenReady &&
            (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING)
        title = item?.mediaMetadata?.title?.toString().orEmpty()
        artist = item?.mediaMetadata?.artist?.toString().orEmpty()
        val newFav = MusicLibrary.snapshot.value?.tracks?.get(id)?.favKey.orEmpty()
        val favChanged = newFav != favKey
        favKey = newFav
        if (id != trackId) {
            trackId = id
            art = null
            persistMeta(app)
            persistArt(app, null)
            render(app)
            if (id >= 0) {
                io.execute {
                    // Cuadrada y sin redondear: las esquinas se hacen al pintar, según el alto real del widget.
                    val bmp = ArtLoader.load(app, id, 256)
                    if (trackId == id) {
                        art = bmp
                        persistArt(app, bmp)
                        render(app)
                    }
                }
            }
        } else {
            if (favChanged) persistMeta(app)
            render(app)
        }
    }

    /** El servicio se paro: el widget vuelve a mostrar «play». */
    fun onServiceStopped(context: Context) {
        playing = false
        render(context.applicationContext)
    }

    fun render(context: Context) {
        val app = context.applicationContext
        restoreIfNeeded(app)
        val mgr = AppWidgetManager.getInstance(app)
        val ids = mgr.getAppWidgetIds(ComponentName(app, MusicWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val views = buildViews(app)
        for (id in ids) mgr.updateAppWidget(id, views)
    }

    private fun buildViews(ctx: Context): RemoteViews {
        val c = ThemeStore.now(ctx)
        // Las esquinas de la carátula las recorta el propio widget con el MISMO radio que su borde
        // (clipToOutline + @drawable/widget_art_clip, @dimen/widget_radius): da igual el tamaño que tenga.
        // El redondeo del dibujo es solo de reserva, más pequeño que ese radio.
        val radiusFraction = 0.08f
        val rv = RemoteViews(ctx.packageName, R.layout.widget_music)

        // Fondo con el color de la combinacion y la transparencia elegida (0 % = opaco).
        val alpha = (255 * (100 - ThemeStore.widgetTransparency.value) / 100).coerceIn(0, 255)
        rv.setInt(R.id.widget_bg, "setColorFilter", c.surface.toArgb())
        rv.setInt(R.id.widget_bg, "setImageAlpha", alpha)

        rv.setTextViewText(R.id.widget_title, title.ifBlank { "ReproMusic" })
        rv.setTextViewText(
            R.id.widget_artist,
            artist.ifBlank { if (trackId >= 0) "" else "Toca la imagen para elegir música" },
        )
        // Título y mandos, en el color de la combinación elegida para la app; el grupo, más suave.
        rv.setTextColor(R.id.widget_title, c.ink.toArgb())
        rv.setTextColor(R.id.widget_artist, c.textMuted.toArgb())

        // Sin carátula: un CD con los colores de la combinación elegida para la app.
        val raw = art
        val bmp = if (raw != null) ArtLoader.rounded(raw, radiusFraction)
        else ArtLoader.themedPlaceholder(256, c.primary.toArgb(), radiusFraction)
        rv.setImageViewBitmap(R.id.widget_art, bmp)

        rv.setImageViewResource(R.id.btn_play, if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play)
        // Corazón relleno si la canción que suena es favorita, hueco si no.
        FavoritesStore.init(ctx)
        val isFav = favKey.isNotEmpty() && favKey in FavoritesStore.keys.value
        rv.setImageViewResource(R.id.btn_fav, if (isFav) R.drawable.ic_w_heart_filled else R.drawable.ic_w_heart)
        rv.setOnClickPendingIntent(
            R.id.btn_fav,
            PendingIntent.getBroadcast(
                ctx, 77, Intent(ctx, FavoriteReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
        for (id in intArrayOf(R.id.btn_prev, R.id.btn_play, R.id.btn_next, R.id.btn_fav)) {
            rv.setInt(id, "setColorFilter", c.ink.toArgb())
        }

        rv.setOnClickPendingIntent(R.id.btn_prev, mediaKey(ctx, KeyEvent.KEYCODE_MEDIA_PREVIOUS))
        rv.setOnClickPendingIntent(R.id.btn_next, mediaKey(ctx, KeyEvent.KEYCODE_MEDIA_NEXT))
        // Pulsar «play» cuando suena = pausa, y al reves.
        rv.setOnClickPendingIntent(
            R.id.btn_play,
            mediaKey(ctx, if (playing) KeyEvent.KEYCODE_MEDIA_PAUSE else KeyEvent.KEYCODE_MEDIA_PLAY),
        )

        // La caratula (y los textos) abren la ventana de carpetas de musica.
        val open = PendingIntent.getActivity(
            ctx, 1,
            Intent(ctx, MainActivity::class.java)
                .setAction(MainActivity.ACTION_OPEN_FOLDERS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        rv.setOnClickPendingIntent(R.id.widget_art, open)
        rv.setOnClickPendingIntent(R.id.widget_title, open)
        rv.setOnClickPendingIntent(R.id.widget_artist, open)
        return rv
    }

    /** Boton multimedia dirigido al servicio (se arranca en primer plano si hace falta). */
    private fun mediaKey(ctx: Context, keyCode: Int): PendingIntent {
        val intent = Intent(Intent.ACTION_MEDIA_BUTTON)
            .setClass(ctx, PlaybackService::class.java)
            .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        return PendingIntent.getForegroundService(
            ctx, keyCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    // ---- Ultimo estado, para pintar el widget aunque el servicio no este en marcha --------

    private fun artFile(ctx: Context) = File(ctx.filesDir, "widget_art.png")

    private fun persistMeta(ctx: Context) {
        Prefs.of(ctx).edit()
            .putString("widget_titulo", title)
            .putString("widget_artista", artist)
            .putLong("widget_cancion", trackId)
            .putString("widget_favkey", favKey)
            .apply()
    }

    private fun persistArt(ctx: Context, bmp: Bitmap?) {
        val f = artFile(ctx)
        if (bmp == null) {
            f.delete()
        } else {
            try {
                f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Clave de favorita de la canción que suena. Con el servicio parado se usa la última guardada y, si no la hay
     * (p. ej. recién actualizada la app), se busca la canción en la biblioteca: el corazón del widget funciona
     * con la app cerrada. Bloquea mientras lee la biblioteca: llamar fuera del hilo principal.
     */
    fun currentFavKey(ctx: Context): String {
        val app = ctx.applicationContext
        restoreIfNeeded(app)
        if (favKey.isNotEmpty() || trackId < 0) return favKey
        val id = trackId
        val key = kotlinx.coroutines.runBlocking { MusicLibrary.get(app) }.tracks[id]?.favKey.orEmpty()
        if (key.isNotEmpty() && trackId == id) {
            favKey = key
            persistMeta(app)
        }
        return key
    }

    private fun restoreIfNeeded(ctx: Context) {
        if (restored) return
        synchronized(this) {
            if (restored) return
            val p = Prefs.of(ctx)
            title = p.getString("widget_titulo", "").orEmpty()
            artist = p.getString("widget_artista", "").orEmpty()
            trackId = p.getLong("widget_cancion", -1L)
            favKey = p.getString("widget_favkey", "").orEmpty()
            art = artFile(ctx).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
            restored = true
        }
        // Falta la clave del corazón (p. ej. recién actualizada la app): se averigua aparte y se repinta el widget.
        if (favKey.isEmpty() && trackId >= 0) {
            val app = ctx.applicationContext
            io.execute {
                if (currentFavKey(app).isNotEmpty()) render(app)
            }
        }
    }
}

/** Pulsar el corazón del widget: marca/desmarca como favorita la canción que suena (y repinta el widget). */
class FavoriteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Funciona con la app cerrada: se hace fuera del hilo principal (puede tener que leer la biblioteca).
        val pending = goAsync()
        Thread {
            try {
                val key = WidgetRenderer.currentFavKey(context)
                if (key.isNotEmpty()) FavoritesStore.toggle(context, key)
            } finally {
                pending.finish()
            }
        }.start()
    }
}

class MusicWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetRenderer.render(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle?,
    ) {
        WidgetRenderer.render(context)
    }
}
