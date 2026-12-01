@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.repromusic.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.repromusic.app.art.ArtCache
import com.repromusic.app.data.FavoritesStore
import com.repromusic.app.data.PlayOptions
import com.repromusic.app.library.Folder
import com.repromusic.app.library.ROOT_KEY
import com.repromusic.app.library.Snapshot
import com.repromusic.app.library.Track
import com.repromusic.app.playback.PlayerConnection
import com.repromusic.app.playback.PlayerUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Minutos:segundos. */
fun formatTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

/** Caratula de una cancion con el tamano que de el modificador; sin caratula, una nota musical. */
@Composable
fun ArtImage(track: Track?, px: Int, modifier: Modifier, corner: Dp = 8.dp) {
    val ctx = LocalContext.current.applicationContext
    val combo = LocalCombo.current
    val key = track?.let { ArtCache.keyOf(it, px) }
    val bmp by produceState(initialValue = key?.let { ArtCache.peek(it) }, key) {
        if (track != null && key != null && value == null && !ArtCache.knownMissing(key)) {
            value = withContext(Dispatchers.IO) { ArtCache.load(ctx, key, track.id, px) }
        }
    }
    Box(
        modifier.clip(RoundedCornerShape(corner)).background(combo.surface2),
        contentAlignment = Alignment.Center,
    ) {
        val b = bmp
        if (b != null) {
            Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Rounded.MusicNote, null, tint = combo.textMuted, modifier = Modifier.fillMaxSize(0.5f))
        }
    }
}

@Composable
fun FoldersScreen(
    vm: AppViewModel,
    ui: PlayerUi,
    hasPermission: Boolean,
    listState: LazyListState,
    onRequestPermission: () -> Unit,
    onPinWidget: () -> Unit,
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val snap by vm.snapshot.collectAsState()
    val favs by FavoritesStore.keys.collectAsState()
    val shuffle by PlayOptions.shuffle.collectAsState()
    val infinite by PlayOptions.infinite.collectAsState()
    val includeSub by PlayOptions.includeSub.collectAsState()
    val combo = LocalCombo.current
    var menu by remember { mutableStateOf(false) }

    BackHandler(enabled = vm.currentKey != ROOT_KEY) { vm.up() }

    val s = snap
    val folder = s?.folder(vm.currentKey) ?: s?.root

    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    if (folder == null || folder.key == ROOT_KEY) "ReproMusic" else folder.name,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
                )
            },
            navigationIcon = {
                if (vm.currentKey != ROOT_KEY) {
                    IconButton(onClick = { vm.up() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Subir de carpeta") }
                }
            },
            actions = {
                // Minimizar: la app desaparece y quedan el escritorio y el widget; la música sigue.
                IconButton(onClick = onMinimize) { Icon(Icons.Rounded.Minimize, "Minimizar la app") }
                if (vm.loading) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = combo.ink)
                } else {
                    IconButton(onClick = { vm.refresh() }) { Icon(Icons.Rounded.Refresh, "Actualizar la biblioteca") }
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Más opciones") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(if (includeSub) "Subcarpetas incluidas al reproducir carpeta ✓" else "Incluir subcarpetas al reproducir carpeta") },
                            onClick = { PlayOptions.setIncludeSub(ctx, !includeSub); menu = false },
                        )
                        DropdownMenuItem(
                            text = { Text("Añadir widget al escritorio") },
                            onClick = { menu = false; onPinWidget() },
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )

        when {
            !hasPermission -> Message(
                "Para ver y reproducir tu música, ReproMusic necesita permiso para leer los archivos de audio.",
                "Dar permiso", onRequestPermission,
            )
            s == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = combo.ink)
            }
            s.tracks.isEmpty() -> Message(
                if (vm.loading) "Buscando música..." else "No he encontrado música en este móvil.",
                "Volver a buscar", { vm.refresh() },
            )
            else -> FolderContent(vm, s, folder ?: s.root, ui, favs, shuffle, infinite, includeSub, listState)
        }
    }
}

@Composable
private fun Message(text: String, button: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.GraphicEq, null, Modifier.size(56.dp), tint = LocalCombo.current.ink)
        Spacer(Modifier.height(16.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = LocalCombo.current.primary, contentColor = LocalCombo.current.onPrimary),
        ) { Text(button) }
    }
}

@Composable
private fun FolderContent(
    vm: AppViewModel,
    snap: Snapshot,
    folder: Folder,
    ui: PlayerUi,
    favs: Set<String>,
    shuffle: Boolean,
    infinite: Boolean,
    includeSub: Boolean,
    listState: LazyListState,
) {
    val ctx = LocalContext.current
    val tracks = remember(folder, favs, snap) { snap.playOrder(folder.key, false, favs) }
    val subs = remember(folder, snap) { folder.subfolders.mapNotNull { snap.folder(it) } }
    val canPlayFolder = folder.key != ROOT_KEY && (folder.tracks.isNotEmpty() || (includeSub && folder.totalTracks > 0))

    // Al venir de la carátula del widget: baja hasta la canción que suena (tras la ruta, las opciones y las subcarpetas).
    val focus = vm.focusTrackId
    LaunchedEffect(focus, folder.key, tracks) {
        if (focus != null) {
            val i = tracks.indexOfFirst { it.id == focus }
            if (i >= 0) listState.scrollToItem((if (canPlayFolder) 2 else 1) + subs.size + i)
            vm.clearFocus()
        }
    }

    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        item(key = "ruta") { Breadcrumbs(vm, snap, folder) }
        if (canPlayFolder) {
            item(key = "opciones") { PlayBar(folder, shuffle, infinite) }
        }
        items(subs, key = { "f:" + it.key }) { f ->
            FolderRow(f, includeSub, onOpen = { vm.open(f.key) }, onPlay = { PlayerConnection.playFolder(f.key) })
        }
        items(tracks, key = { "t:" + it.id }) { t ->
            TrackRow(
                track = t,
                isCurrent = ui.trackId == t.id,
                isPlaying = ui.trackId == t.id && ui.showPause,
                isFavorite = t.favKey in favs,
                onPlay = { PlayerConnection.playSong(t.id) },
                onStar = { FavoritesStore.toggle(ctx, t.favKey) },
                modifier = Modifier.animateItem(),
            )
        }
        item(key = "fin") { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun Breadcrumbs(vm: AppViewModel, snap: Snapshot, folder: Folder) {
    val combo = LocalCombo.current
    val crumbs = remember(folder, snap) { snap.crumbs(folder.key) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        crumbs.forEachIndexed { i, c ->
            if (i > 0) Text("  ›  ", color = combo.textMuted, fontSize = 13.sp)
            val last = i == crumbs.lastIndex
            Text(
                if (c.key == ROOT_KEY) "Inicio" else c.name,
                color = if (last) combo.ink else combo.textMuted,
                fontSize = 13.sp,
                fontWeight = if (last) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                modifier = Modifier.clickable(enabled = !last) { vm.open(c.key) },
            )
        }
    }
}

/** «Reproducir carpeta» con las dos opciones: aleatorio e infinito (se pueden elegir o no). */
@Composable
private fun PlayBar(folder: Folder, shuffle: Boolean, infinite: Boolean) {
    val ctx = LocalContext.current
    val combo = LocalCombo.current
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = combo.primary.copy(alpha = 0.28f),
        selectedLabelColor = combo.ink,
        selectedLeadingIconColor = combo.ink,
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Button(
            onClick = { PlayerConnection.playFolder(folder.key) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = combo.primary, contentColor = combo.onPrimary),
        ) {
            Icon(Icons.Rounded.PlayArrow, null)
            Spacer(Modifier.width(6.dp))
            Text("Reproducir carpeta")
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = shuffle,
                onClick = { PlayOptions.setShuffle(ctx, !shuffle) },
                label = { Text("Aleatorio") },
                leadingIcon = { Icon(Icons.Rounded.Shuffle, null, Modifier.size(18.dp)) },
                colors = chipColors,
            )
            FilterChip(
                selected = infinite,
                onClick = { PlayOptions.setInfinite(ctx, !infinite) },
                label = { Text("Infinito") },
                leadingIcon = { Icon(Icons.Rounded.Repeat, null, Modifier.size(18.dp)) },
                colors = chipColors,
            )
        }
        Text(
            "Una canción suelta suena sola; la carpeta suena entera.",
            color = combo.textMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun FolderRow(f: Folder, includeSub: Boolean, onOpen: () -> Unit, onPlay: () -> Unit) {
    val combo = LocalCombo.current
    val icon = when {
        f.isVolume && f.key.startsWith("external_primary") -> Icons.Rounded.PhoneAndroid
        f.isVolume -> Icons.Rounded.SdCard
        else -> Icons.Rounded.Folder
    }
    val parts = buildList {
        if (f.tracks.isNotEmpty()) add(if (f.tracks.size == 1) "1 canción" else "${f.tracks.size} canciones")
        if (f.subfolders.isNotEmpty()) add(if (f.subfolders.size == 1) "1 carpeta" else "${f.subfolders.size} carpetas")
        if ((includeSub || f.tracks.isEmpty()) && f.subfolders.isNotEmpty()) add("${f.totalTracks} en total")
    }
    val playable = f.tracks.isNotEmpty() || (includeSub && f.totalTracks > 0)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(combo.surface2),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = combo.ink) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(parts.joinToString(" · "), color = combo.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (playable) {
            IconButton(onClick = onPlay) { Icon(Icons.Rounded.PlayArrow, "Reproducir la carpeta ${f.name}", tint = combo.ink) }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = combo.textMuted)
    }
}

@Composable
private fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onStar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val combo = LocalCombo.current
    Row(
        modifier.fillMaxWidth().clickable(onClick = onPlay).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtImage(track, 128, Modifier.size(44.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (isCurrent) combo.ink else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
            )
            val sub = listOf(track.artist, formatTime(track.durationMs)).filter { it.isNotBlank() }.joinToString(" · ")
            Text(sub, color = combo.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (isPlaying) Icon(Icons.Rounded.GraphicEq, null, tint = combo.ink, modifier = Modifier.padding(end = 4.dp))
        // Corazon hueco; al pulsarlo la cancion pasa a favorita (corazon relleno) y sube a la cabeza de la carpeta.
        IconButton(onClick = onStar) {
            Icon(
                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (isFavorite) "Quitar de favoritas" else "Marcar como favorita",
                tint = if (isFavorite) combo.ink else combo.textMuted,
            )
        }
    }
}
