package com.repromusic.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.repromusic.app.data.FavoritesStore
import com.repromusic.app.library.Snapshot
import com.repromusic.app.playback.PlayerConnection
import com.repromusic.app.playback.PlayerUi
import kotlinx.coroutines.delay

/** Posicion actual de la cancion, refrescada cada medio segundo. */
@Composable
private fun rememberPosition(ui: PlayerUi): Long {
    val pos by produceState(0L, ui.trackId, ui.showPause) {
        while (true) {
            value = PlayerConnection.position()
            delay(500)
        }
    }
    return pos
}

/** Barra pequena de abajo: caratula, titulo, grupo y los mandos principales. Pulsarla abre la pantalla completa. */
@Composable
fun MiniPlayer(ui: PlayerUi, snap: Snapshot?, onOpen: () -> Unit) {
    val combo = LocalCombo.current
    val track = ui.trackId?.let { snap?.tracks?.get(it) }
    val pos = rememberPosition(ui)
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column {
            LinearProgressIndicator(
                progress = { if (ui.durationMs > 0) (pos.toFloat() / ui.durationMs).coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = combo.ink,
                trackColor = combo.border,
            )
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtImage(track, 128, Modifier.size(42.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(ui.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    Text(ui.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = combo.textMuted, fontSize = 12.sp)
                }
                // Anterior · play/pausa (el más grande) · siguiente
                IconButton(onClick = { PlayerConnection.previous() }, Modifier.size(46.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Anterior", Modifier.size(30.dp))
                }
                IconButton(onClick = { PlayerConnection.togglePlayPause() }, Modifier.size(54.dp)) {
                    Icon(
                        if (ui.showPause) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (ui.showPause) "Pausa" else "Play", Modifier.size(40.dp), tint = combo.ink,
                    )
                }
                IconButton(onClick = { PlayerConnection.next() }, Modifier.size(46.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Siguiente", Modifier.size(30.dp))
                }
            }
        }
    }
}

/** Pantalla completa de «Reproduciendo». */
@Composable
fun NowPlayingScreen(ui: PlayerUi, snap: Snapshot?, onMinimize: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val combo = LocalCombo.current
    val favs by FavoritesStore.keys.collectAsState()
    val track = ui.trackId?.let { snap?.tracks?.get(it) }
    val pos = rememberPosition(ui)
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val max = ui.durationMs.coerceAtLeast(1L).toFloat()
    val shown = if (dragging) dragValue else pos.toFloat().coerceIn(0f, max)

    BackHandler(onBack = onClose)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Cerrar", Modifier.size(32.dp)) }
                Text(
                    "Reproduciendo", Modifier.weight(1f), textAlign = TextAlign.Center,
                    color = combo.textMuted, fontSize = 14.sp,
                )
                IconButton(onClick = onMinimize) { Icon(Icons.Rounded.Minimize, "Minimizar la app") }
            }
            Spacer(Modifier.height(8.dp))
            ArtImage(track, 720, Modifier.fillMaxWidth().aspectRatio(1f), corner = 20.dp)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(ui.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(ui.artist, color = combo.textMuted, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (ui.album.isNotBlank()) {
                        Text(ui.album, color = combo.textMuted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (track != null) {
                    val fav = track.favKey in favs
                    IconButton(onClick = { FavoritesStore.toggle(ctx, track.favKey) }) {
                        Icon(
                            if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            if (fav) "Quitar de favoritas" else "Marcar como favorita",
                            Modifier.size(30.dp),
                            tint = if (fav) combo.ink else combo.textMuted,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Slider(
                value = shown,
                onValueChange = { dragging = true; dragValue = it },
                onValueChangeFinished = { PlayerConnection.seekTo(dragValue.toLong()); dragging = false },
                valueRange = 0f..max,
                colors = SliderDefaults.colors(
                    thumbColor = combo.ink, activeTrackColor = combo.ink, inactiveTrackColor = combo.border,
                ),
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(shown.toLong()), color = combo.textMuted, fontSize = 12.sp)
                Text(formatTime(ui.durationMs), color = combo.textMuted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { PlayerConnection.setShuffle(!ui.shuffle) }) {
                    Icon(Icons.Rounded.Shuffle, "Aleatorio", tint = if (ui.shuffle) combo.ink else combo.textMuted)
                }
                IconButton(onClick = { PlayerConnection.previous() }, Modifier.size(60.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Anterior", Modifier.size(42.dp))
                }
                Box(
                    Modifier.size(80.dp).background(combo.primary, CircleShape).clickable { PlayerConnection.togglePlayPause() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (ui.showPause) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (ui.showPause) "Pausa" else "Play", Modifier.size(48.dp), tint = combo.onPrimary,
                    )
                }
                IconButton(onClick = { PlayerConnection.next() }, Modifier.size(60.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Siguiente", Modifier.size(42.dp))
                }
                IconButton(onClick = { PlayerConnection.cycleRepeat() }) {
                    Icon(
                        if (ui.repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        "Repetir",
                        tint = if (ui.repeat == Player.REPEAT_MODE_OFF) combo.textMuted else combo.ink,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (ui.count > 0) "Canción ${ui.index + 1} de ${ui.count}" else "",
                color = combo.textMuted, fontSize = 12.sp,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
