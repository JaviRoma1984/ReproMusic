package com.repromusic.app.eq

import android.content.Context
import android.media.audiofx.Equalizer
import com.repromusic.app.data.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.ln
import kotlin.math.roundToInt

/** Un ajuste del ecualizador para un estilo de musica: ganancia en dB en 5 frecuencias de referencia. */
class EqPreset(val id: String, val name: String, val detail: String, val gains: IntArray)

data class EqState(
    val presetId: String = "normal",
    val custom: List<Int> = listOf(0, 0, 0, 0, 0),
    /** false si este movil no deja crear el ecualizador. */
    val available: Boolean = true,
) {
    val gains: List<Int>
        get() = if (presetId == "custom") custom else (EqualizerController.preset(presetId)?.gains?.toList() ?: custom)
}

/**
 * Ecualizador de Android (android.media.audiofx.Equalizer) enganchado a la sesion de audio del
 * reproductor. Los ajustes por estilo se definen en 5 frecuencias y se adaptan a las bandas reales del movil.
 */
object EqualizerController {
    /** Frecuencias de referencia de los ajustes, en Hz. */
    val referenceHz = intArrayOf(60, 230, 910, 3600, 14000)

    val presets = listOf(
        EqPreset("normal", "Normal", "Sin cambios", intArrayOf(0, 0, 0, 0, 0)),
        EqPreset("rock", "Rock", "Graves y agudos con fuerza", intArrayOf(5, 3, -2, 3, 5)),
        EqPreset("pop", "Pop", "Voces al frente", intArrayOf(-1, 2, 4, 2, -1)),
        EqPreset("jazz", "Jazz", "Cálido y suave", intArrayOf(3, 2, -2, 2, 4)),
        EqPreset("clasica", "Clásica", "Natural y abierto", intArrayOf(2, 1, 0, 1, 3)),
        EqPreset("electronica", "Electrónica", "Bajos profundos y brillo", intArrayOf(5, 4, 0, 2, 4)),
        EqPreset("hiphop", "Hip-Hop", "Mucho bajo", intArrayOf(6, 5, 1, 2, 3)),
        EqPreset("metal", "Metal", "Medios recortados, mucho brillo", intArrayOf(5, 3, -4, 2, 5)),
        EqPreset("acustica", "Acústica", "Guitarras y voces cercanas", intArrayOf(4, 3, 1, 2, 2)),
        EqPreset("voz", "Voz / podcast", "Palabra clara", intArrayOf(-3, -1, 4, 3, -1)),
        EqPreset("graves", "Graves", "Refuerza los bajos", intArrayOf(7, 5, 1, 0, 0)),
        EqPreset("agudos", "Agudos", "Refuerza los agudos", intArrayOf(0, 0, 0, 4, 7)),
    )

    fun preset(id: String): EqPreset? = presets.firstOrNull { it.id == id }

    private val _state = MutableStateFlow(EqState())
    val state: StateFlow<EqState> = _state

    private var eq: Equalizer? = null
    @Volatile
    private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val p = Prefs.of(context)
            val custom = p.getString("eq_custom", null)?.split(',')?.mapNotNull { it.toIntOrNull() }
                ?.takeIf { it.size == 5 } ?: listOf(0, 0, 0, 0, 0)
            _state.value = EqState(presetId = p.getString("eq_ajuste", "normal") ?: "normal", custom = custom)
            loaded = true
        }
    }

    /** Engancha el ecualizador a la sesion de audio del reproductor. */
    @Synchronized
    fun attach(audioSessionId: Int) {
        release()
        try {
            eq = Equalizer(0, audioSessionId)
            _state.value = _state.value.copy(available = true)
        } catch (_: Exception) {
            eq = null
            _state.value = _state.value.copy(available = false)
        }
        applyToEffect()
    }

    @Synchronized
    fun detach() = release()

    private fun release() {
        try {
            eq?.release()
        } catch (_: Exception) {
        }
        eq = null
    }

    fun select(context: Context, id: String) {
        init(context)
        _state.value = _state.value.copy(presetId = id)
        Prefs.of(context).edit().putString("eq_ajuste", id).apply()
        applyToEffect()
    }

    /** Mueve una banda a mano: pasa a «Personalizado» partiendo del ajuste que hubiera. */
    fun setBand(context: Context, band: Int, db: Int) {
        init(context)
        val base = _state.value.gains.toMutableList()
        base[band] = db.coerceIn(-12, 12)
        _state.value = _state.value.copy(presetId = "custom", custom = base)
        Prefs.of(context).edit()
            .putString("eq_ajuste", "custom")
            .putString("eq_custom", base.joinToString(","))
            .apply()
        applyToEffect()
    }

    @Synchronized
    private fun applyToEffect() {
        val e = eq ?: return
        try {
            val st = _state.value
            val gains = st.gains
            val flat = gains.all { it == 0 }
            val range = e.bandLevelRange // milibelios
            for (band in 0 until e.numberOfBands) {
                val hz = e.getCenterFreq(band.toShort()) / 1000.0 // milihercios -> Hz
                val db = interpolate(hz, gains)
                val level = (db * 100).roundToInt().coerceIn(range[0].toInt(), range[1].toInt())
                e.setBandLevel(band.toShort(), level.toShort())
            }
            e.setEnabled(!flat)
        } catch (_: Exception) {
        }
    }

    /** Ganancia (dB) en [hz], interpolando entre las 5 frecuencias de referencia en escala logaritmica. */
    private fun interpolate(hz: Double, gains: List<Int>): Double {
        if (hz <= referenceHz.first()) return gains.first().toDouble()
        if (hz >= referenceHz.last()) return gains.last().toDouble()
        for (i in 0 until referenceHz.size - 1) {
            val lo = referenceHz[i].toDouble()
            val hi = referenceHz[i + 1].toDouble()
            if (hz in lo..hi) {
                val t = (ln(hz) - ln(lo)) / (ln(hi) - ln(lo))
                return gains[i] + (gains[i + 1] - gains[i]) * t
            }
        }
        return 0.0
    }
}
