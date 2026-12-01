@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.repromusic.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.repromusic.app.eq.EqualizerController
import kotlin.math.roundToInt

@Composable
private fun SectionTitle(text: String, hint: String? = null, onBack: (() -> Unit)? = null) {
    val combo = LocalCombo.current
    Row(Modifier.padding(top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        // Flecha para volver a «Carpetas» (antes solo se podía salir cerrando la app).
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver a las carpetas") }
        }
        Column(Modifier.padding(start = if (onBack != null) 4.dp else 0.dp)) {
            Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (hint != null) Text(hint, color = combo.textMuted, fontSize = 13.sp)
        }
    }
}

/** Ecualizador: un toque en un estilo de musica aplica su ajuste; las bandas se pueden retocar a mano. */
@Composable
fun EqualizerScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val combo = LocalCombo.current
    val st by EqualizerController.state.collectAsState()
    val gains = st.gains
    val bandNames = listOf("60 Hz", "230 Hz", "910 Hz", "3,6 kHz", "14 kHz")
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = combo.primary.copy(alpha = 0.28f),
        selectedLabelColor = combo.ink,
    )

    Column(
        modifier.statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
    ) {
        SectionTitle("Ecualizador", "Pulsa un estilo de música para ajustar el sonido.", onBack)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EqualizerController.presets.forEach { p ->
                FilterChip(
                    selected = st.presetId == p.id,
                    onClick = { EqualizerController.select(ctx, p.id) },
                    label = { Text(p.name) },
                    colors = chipColors,
                )
            }
            FilterChip(
                selected = st.presetId == "custom",
                onClick = { EqualizerController.select(ctx, "custom") },
                label = { Text("Personalizado") },
                colors = chipColors,
            )
        }
        val current = EqualizerController.preset(st.presetId)
        Text(
            current?.let { "${it.name}: ${it.detail}" } ?: "Personalizado: tus ajustes de las bandas",
            color = combo.textMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
        )
        if (!st.available) {
            Text("Este móvil no permite usar el ecualizador.", color = combo.danger, modifier = Modifier.padding(bottom = 8.dp))
        }
        Column(
            Modifier.fillMaxWidth().background(combo.surface2.copy(alpha = 0.6f), RoundedCornerShape(16.dp)).padding(12.dp),
        ) {
            Text("Bandas", fontWeight = FontWeight.SemiBold)
            for (i in 0 until 5) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(bandNames[i], Modifier.width(62.dp), fontSize = 12.sp, color = combo.textMuted)
                    Slider(
                        value = gains[i].toFloat(),
                        onValueChange = { EqualizerController.setBand(ctx, i, it.roundToInt()) },
                        valueRange = -12f..12f,
                        steps = 23,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = combo.ink, activeTrackColor = combo.ink, inactiveTrackColor = combo.border,
                        ),
                    )
                    Text(
                        (if (gains[i] > 0) "+" else "") + "${gains[i]} dB",
                        Modifier.width(50.dp), fontSize = 12.sp, color = combo.textMuted,
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Colores: las 8 combinaciones de IntCom y las barras de transparencia de la app y del widget. */
@Composable
fun ColorsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val combo = LocalCombo.current
    val selected by ThemeStore.combo.collectAsState()
    val appT by ThemeStore.appTransparency.collectAsState()
    val widgetT by ThemeStore.widgetTransparency.collectAsState()

    Column(
        modifier.statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
    ) {
        SectionTitle("Colores", "Combinaciones de colores de IntCom, para la app y para el widget.", onBack)
        Combos.all.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { c ->
                    Swatch(c, c.id == selected.id, Modifier.weight(1f)) { ThemeStore.setCombo(ctx, c.id) }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(8.dp))
        TransparencyBar(
            title = "Transparencia de la app",
            percent = appT,
            onChange = { ThemeStore.setAppTransparency(ctx, it, persist = false) },
            onFinished = { ThemeStore.setAppTransparency(ctx, appT, persist = true) },
        )
        Spacer(Modifier.height(12.dp))
        TransparencyBar(
            title = "Transparencia del widget",
            percent = widgetT,
            onChange = { ThemeStore.setWidgetTransparency(ctx, it, persist = false) },
            onFinished = { ThemeStore.setWidgetTransparency(ctx, widgetT, persist = true) },
        )
        Text(
            "Mueve la bolita hacia la derecha para que sea más translúcido (0 % = opaco).",
            color = combo.textMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Swatch(c: ColorCombo, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ink = LocalCombo.current.ink
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(c.bg)
            .border(BorderStroke(if (selected) 3.dp else 1.dp, if (selected) ink else c.border), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(c.name, Modifier.weight(1f), color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            if (selected) Icon(Icons.Rounded.Check, "Elegida", tint = c.ink, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(10.dp))
        // Vista previa: un trozo de tarjeta con su texto, y los colores principales.
        Box(Modifier.fillMaxWidth().height(34.dp).background(c.surface, RoundedCornerShape(8.dp)).border(1.dp, c.border, RoundedCornerShape(8.dp))) {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(18.dp).background(c.primary, CircleShape))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f).height(6.dp).background(c.textMuted.copy(alpha = 0.5f), RoundedCornerShape(3.dp)))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(12.dp).background(c.accent, CircleShape))
            }
        }
    }
}

/** Barra con bolita: de 0 % (opaco) a [ThemeStore.MAX_TRANSPARENCY] % (muy translucido). */
@Composable
private fun TransparencyBar(title: String, percent: Int, onChange: (Int) -> Unit, onFinished: () -> Unit) {
    val combo = LocalCombo.current
    Column(
        Modifier.fillMaxWidth().background(combo.surface2.copy(alpha = 0.6f), RoundedCornerShape(16.dp)).padding(12.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text("$percent %", color = combo.ink, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = percent.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            onValueChangeFinished = onFinished,
            valueRange = 0f..ThemeStore.MAX_TRANSPARENCY.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = combo.ink, activeTrackColor = combo.ink, inactiveTrackColor = combo.border,
            ),
        )
    }
}
