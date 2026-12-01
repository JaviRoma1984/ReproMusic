package com.repromusic.app.ui

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.repromusic.app.data.Prefs
import com.repromusic.app.widget.WidgetRenderer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Una combinacion de colores. Son las 8 de la app IntCom (hoja de estilos de IntCom, «Combinacion de color»). */
@Immutable
data class ColorCombo(
    val id: String,
    val name: String,
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val text: Color,
    val textMuted: Color,
    val border: Color,
    val primary: Color,
    /** Color del texto/iconos de acento (en «Rojo y negro» es mas claro que el primario). */
    val ink: Color,
    val onPrimary: Color,
    val accent: Color,
    val danger: Color,
)

object Combos {
    val all = listOf(
        ColorCombo(
            "claro", "Claro", false,
            bg = Color(0xFFF2F4F8), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFEEF1F6),
            text = Color(0xFF1F2430), textMuted = Color(0xFF6B7280), border = Color(0xFFE2E6EE),
            primary = Color(0xFF4F7CFF), ink = Color(0xFF4F7CFF), onPrimary = Color(0xFFFFFFFF),
            accent = Color(0xFF22C55E), danger = Color(0xFFEF4444),
        ),
        ColorCombo(
            "oscuro", "Oscuro", true,
            bg = Color(0xFF12131A), surface = Color(0xFF1B1D27), surface2 = Color(0xFF23252F),
            text = Color(0xFFEDEEF3), textMuted = Color(0xFF9297A6), border = Color(0xFF2D2F3B),
            primary = Color(0xFF6F8DFF), ink = Color(0xFF6F8DFF), onPrimary = Color(0xFFFFFFFF),
            accent = Color(0xFF34D399), danger = Color(0xFFF87171),
        ),
        ColorCombo(
            "rosa", "Rosa", false,
            bg = Color(0xFFFFF1F6), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFFFE4EE),
            text = Color(0xFF3A2233), textMuted = Color(0xFF9A6B83), border = Color(0xFFFFD3E4),
            primary = Color(0xFFFF5C8A), ink = Color(0xFFFF5C8A), onPrimary = Color(0xFFFFFFFF),
            accent = Color(0xFFFF8FAB), danger = Color(0xFFE0457A),
        ),
        ColorCombo(
            "manzana", "Blanco y manzana", false,
            bg = Color(0xFFF3FAEE), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFE9F5E0),
            text = Color(0xFF1F2E18), textMuted = Color(0xFF667D5A), border = Color(0xFFD4E8C4),
            primary = Color(0xFF58A82C), ink = Color(0xFF58A82C), onPrimary = Color(0xFFFFFFFF),
            accent = Color(0xFF8FD14F), danger = Color(0xFFE5484D),
        ),
        ColorCombo(
            "naranja", "Blanco y naranja", false,
            bg = Color(0xFFFFF6EE), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFFFEDDC),
            text = Color(0xFF2E2118), textMuted = Color(0xFF8A6D58), border = Color(0xFFFBDCC0),
            primary = Color(0xFFF06A12), ink = Color(0xFFF06A12), onPrimary = Color(0xFFFFFFFF),
            accent = Color(0xFFFFA24D), danger = Color(0xFFD92D20),
        ),
        ColorCombo(
            "morado", "Blanco y morado", false,
            bg = Color(0xFFF6F2FF), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFECE6FB),
            text = Color(0xFF231A3A), textMuted = Color(0xFF75679A), border = Color(0xFFDCD2F5),
            primary = Color(0xFF7C3AED), ink = Color(0xFF7C3AED), onPrimary = Color(0xFFFFFFFF),
            accent = Color(0xFFA78BFA), danger = Color(0xFFDC2626),
        ),
        ColorCombo(
            "rojo", "Rojo y negro", true,
            // Negro 100 % (#000000) y un rojo vivo y limpio, sin tirar a rosa (el #D95B78 de IntCom tiraba a rosa).
            // Las tarjetas son casi negras (#121212) solo para que se distingan del fondo.
            bg = Color(0xFF000000), surface = Color(0xFF000000), surface2 = Color(0xFF121212),
            text = Color(0xFFF5F5F5), textMuted = Color(0xFFB5B5B5), border = Color(0xFF2A2A2A),
            // «primary»: botones; «ink»: texto e iconos (en el widget también); «accent»: tono intermedio.
            primary = Color(0xFFC8102E), ink = Color(0xFFE8192C), onPrimary = Color(0xFFFFFFFF),
            accent = Color(0xFFA50F24), danger = Color(0xFFFF8A5C),
        ),
        ColorCombo(
            "lima", "Lima y negro", true,
            bg = Color(0xFF141414), surface = Color(0xFF1F1F1F), surface2 = Color(0xFF2A2A2A),
            text = Color(0xFFF2F2F2), textMuted = Color(0xFFA6A6A6), border = Color(0xFF383838),
            primary = Color(0xFF86BD3C), ink = Color(0xFF86BD3C), onPrimary = Color(0xFF0A0C06),
            accent = Color(0xFFB3D98A), danger = Color(0xFFF87171),
        ),
    )

    fun byId(id: String?): ColorCombo = all.firstOrNull { it.id == id } ?: all[1]
}

/** Combinacion de colores elegida y transparencia de la app y del widget (en %: 0 = opaco). */
object ThemeStore {
    const val MAX_TRANSPARENCY = 80

    private val _combo = MutableStateFlow(Combos.byId("oscuro"))
    val combo: StateFlow<ColorCombo> = _combo
    private val _appTransparency = MutableStateFlow(0)
    val appTransparency: StateFlow<Int> = _appTransparency
    private val _widgetTransparency = MutableStateFlow(0)
    val widgetTransparency: StateFlow<Int> = _widgetTransparency

    @Volatile
    private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val p = Prefs.of(context)
            _combo.value = Combos.byId(p.getString("combinacion", "oscuro"))
            _appTransparency.value = p.getInt("transparencia_app", 0).coerceIn(0, MAX_TRANSPARENCY)
            _widgetTransparency.value = p.getInt("transparencia_widget", 0).coerceIn(0, MAX_TRANSPARENCY)
            loaded = true
        }
    }

    fun now(context: Context): ColorCombo {
        init(context)
        return _combo.value
    }

    fun setCombo(context: Context, id: String) {
        init(context)
        _combo.value = Combos.byId(id)
        Prefs.of(context).edit().putString("combinacion", id).apply()
        WidgetRenderer.render(context)
    }

    /** [persist] false mientras se arrastra la bolita (solo cambia la app en vivo). */
    fun setAppTransparency(context: Context, percent: Int, persist: Boolean) {
        init(context)
        _appTransparency.value = percent.coerceIn(0, MAX_TRANSPARENCY)
        if (persist) Prefs.of(context).edit().putInt("transparencia_app", _appTransparency.value).apply()
    }

    fun setWidgetTransparency(context: Context, percent: Int, persist: Boolean) {
        init(context)
        _widgetTransparency.value = percent.coerceIn(0, MAX_TRANSPARENCY)
        if (persist) {
            Prefs.of(context).edit().putInt("transparencia_widget", _widgetTransparency.value).apply()
            WidgetRenderer.render(context)
        }
    }
}

val LocalCombo = staticCompositionLocalOf { Combos.byId("oscuro") }

/** Colores de Material a partir de la combinacion; los fondos llevan la transparencia elegida. */
fun ColorCombo.toScheme(opacity: Float): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val bgA = bg.copy(alpha = opacity)
    val sfA = surface.copy(alpha = opacity)
    val sf2A = surface2.copy(alpha = opacity)
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = sf2A,
        onPrimaryContainer = text,
        secondary = accent,
        onSecondary = onPrimary,
        secondaryContainer = sf2A,
        onSecondaryContainer = text,
        tertiary = accent,
        background = bgA,
        onBackground = text,
        surface = sfA,
        onSurface = text,
        surfaceVariant = sf2A,
        onSurfaceVariant = textMuted,
        surfaceTint = Color.Transparent,
        inverseSurface = text,
        inverseOnSurface = bg,
        error = danger,
        outline = border,
        outlineVariant = border,
        surfaceBright = sf2A,
        surfaceDim = bgA,
        surfaceContainerLowest = bgA,
        surfaceContainerLow = sfA,
        surfaceContainer = sfA,
        surfaceContainerHigh = sf2A,
        surfaceContainerHighest = sf2A,
    )
}
