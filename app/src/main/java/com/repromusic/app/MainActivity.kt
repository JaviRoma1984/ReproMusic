package com.repromusic.app

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.repromusic.app.data.FavoritesStore
import com.repromusic.app.data.PlayOptions
import com.repromusic.app.data.PlaybackStore
import com.repromusic.app.data.Prefs
import com.repromusic.app.eq.EqualizerController
import com.repromusic.app.library.MusicLibrary
import com.repromusic.app.playback.PlayerConnection
import com.repromusic.app.ui.AppViewModel
import com.repromusic.app.ui.ColorsScreen
import com.repromusic.app.ui.EqualizerScreen
import com.repromusic.app.ui.FoldersScreen
import com.repromusic.app.ui.LocalCombo
import com.repromusic.app.ui.MiniPlayer
import com.repromusic.app.ui.NowPlayingScreen
import com.repromusic.app.ui.ThemeStore
import com.repromusic.app.ui.toScheme
import com.repromusic.app.widget.MusicWidgetProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    /** Sube cada vez que llega la orden «abrir las carpetas» (pulsar la caratula del widget). */
    private var openSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeStore.init(this)
        FavoritesStore.init(this)
        PlayOptions.init(this)
        EqualizerController.init(this)
        PlayerConnection.connect(this)
        handleIntent(intent)

        setContent {
            val combo by ThemeStore.combo.collectAsState()
            val transparency by ThemeStore.appTransparency.collectAsState()
            DisposableEffect(combo.dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (combo.dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            MaterialTheme(colorScheme = combo.toScheme(1f - transparency / 100f)) {
                CompositionLocalProvider(LocalCombo provides combo) {
                    AppRoot(vm, openSignal, ::pinWidget, ::minimize)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        if (i?.action == ACTION_OPEN_FOLDERS) openSignal++
    }

    /** Minimizar: la app se va a segundo plano y se ve el escritorio con el widget; la música sigue sonando. */
    private fun minimize() {
        moveTaskToBack(true)
    }

    /** Pide a Android que ponga el widget en el escritorio (el sistema pregunta donde). */
    private fun pinWidget() {
        val mgr = AppWidgetManager.getInstance(this)
        if (mgr.isRequestPinAppWidgetSupported) {
            mgr.requestPinAppWidget(ComponentName(this, MusicWidgetProvider::class.java), null, null)
        } else {
            Toast.makeText(
                this, "Mantén pulsado el escritorio > Widgets > ReproMusic para añadirlo.", Toast.LENGTH_LONG,
            ).show()
        }
    }

    companion object {
        const val ACTION_OPEN_FOLDERS = "com.repromusic.app.ABRIR_CARPETAS"
    }
}

private val AUDIO_PERMISSION =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

@Composable
private fun AppRoot(vm: AppViewModel, openSignal: Int, pinWidget: () -> Unit, minimize: () -> Unit) {
    val ctx = LocalContext.current
    val combo = LocalCombo.current
    val ui by PlayerConnection.ui.collectAsState()
    val snap by vm.snapshot.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showNow by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // ---- Permisos: musica (y avisos de reproduccion) ----
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, AUDIO_PERMISSION) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = ContextCompat.checkSelfPermission(ctx, AUDIO_PERMISSION) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.refresh()
    }
    val requestPermissions = {
        val wanted = buildList {
            add(AUDIO_PERMISSION)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()
        permissionLauncher.launch(wanted)
    }
    LaunchedEffect(Unit) {
        if (granted) {
            vm.refresh()
            // Si ya dio el permiso de musica pero no el de avisos, se pide una sola vez.
            val p = Prefs.of(ctx)
            if (Build.VERSION.SDK_INT >= 33 && !p.getBoolean("avisos_pedidos", false) &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                p.edit().putBoolean("avisos_pedidos", true).apply()
                permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
        } else {
            requestPermissions()
        }
    }
    // Si le dio a «no volver a preguntar», el boton lleva a los ajustes de la app.
    val openAppSettings = {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)),
        )
    }
    var asked by rememberSaveable { mutableStateOf(false) }

    // ---- Pulsar la caratula del widget: ventana de carpetas, en la carpeta de la cancion que suena ----
    LaunchedEffect(openSignal) {
        if (openSignal > 0) {
            tab = 0
            showNow = false
            // La canción que suena: la del reproductor (si aún no se ha conectado, se espera un poco)
            // o, si no, la última guardada. La biblioteca se lee aquí si todavía no estaba cargada.
            val live = withTimeoutOrNull(2000) {
                PlayerConnection.ui.first { it.connected && it.trackId != null }
            }?.trackId
            val id = live ?: PlaybackStore.load(ctx)?.currentId
            val lib = MusicLibrary.get(ctx)
            id?.let { lib.tracks[it] }?.let { vm.focus(it) }
        }
    }

    if (showNow) {
        NowPlayingScreen(ui, snap, onMinimize = minimize) { showNow = false }
        return
    }

    // «Atrás» en Ecualizador o Colores vuelve a Carpetas (antes cerraba la app).
    BackHandler(enabled = tab != 0) { tab = 0 }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Column {
                if (ui.hasMedia) MiniPlayer(ui, snap) { showNow = true }
                NavigationBar {
                    val colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = combo.ink,
                        selectedTextColor = combo.ink,
                        indicatorColor = combo.primary.copy(alpha = 0.25f),
                        unselectedIconColor = combo.textMuted,
                        unselectedTextColor = combo.textMuted,
                    )
                    NavigationBarItem(
                        selected = tab == 0, onClick = { tab = 0 }, colors = colors,
                        icon = { Icon(Icons.Rounded.Folder, null) }, label = { Text("Carpetas") },
                    )
                    NavigationBarItem(
                        selected = tab == 1, onClick = { tab = 1 }, colors = colors,
                        icon = { Icon(Icons.Rounded.Equalizer, null) }, label = { Text("Ecualizador") },
                    )
                    NavigationBarItem(
                        selected = tab == 2, onClick = { tab = 2 }, colors = colors,
                        icon = { Icon(Icons.Rounded.Palette, null) }, label = { Text("Colores") },
                    )
                }
            }
        },
    ) { padding ->
        val body = Modifier.padding(padding)
        when (tab) {
            0 -> FoldersScreen(
                vm, ui, granted, listState,
                onRequestPermission = {
                    if (!asked) { asked = true; requestPermissions() } else openAppSettings()
                },
                onPinWidget = pinWidget,
                onMinimize = minimize,
                modifier = body,
            )
            1 -> EqualizerScreen({ tab = 0 }, body)
            else -> ColorsScreen({ tab = 0 }, body)
        }
    }
}
