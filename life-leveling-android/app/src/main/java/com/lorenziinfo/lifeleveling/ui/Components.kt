package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ------------------------------------------------------------------- cores

object Sys {
    val Bg = Color(0xFF05070F)
    val Panel = Color(0xFF0B1324)
    val PanelDark = Color(0xFF070C18)
    val Blue = Color(0xFF3DA9FC)
    val BlueDim = Color(0xFF1C4E7A)
    val Text = Color(0xFFE6F1FF)
    val Muted = Color(0xFF7C8BA1)
    val Gold = Color(0xFFFFD166)
    val Red = Color(0xFFFF5C7A)
    val Orange = Color(0xFFFFA94D)
    val Green = Color(0xFF4ADE80)
    val Purple = Color(0xFFA78BFA)
}

private val SystemColors: ColorScheme = darkColorScheme(
    primary = Sys.Blue,
    onPrimary = Sys.Bg,
    secondary = Sys.Purple,
    background = Sys.Bg,
    onBackground = Sys.Text,
    surface = Sys.Panel,
    onSurface = Sys.Text,
    surfaceVariant = Sys.PanelDark,
    onSurfaceVariant = Sys.Muted,
    error = Sys.Red
)

@Composable
fun LifeLevelingTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SystemColors, content = content)
}

// ------------------------------------------------------------- componentes

/** Janela azul do Sistema, com título opcional no formato [ TÍTULO ]. */
@Composable
fun SystemPanel(
    modifier: Modifier = Modifier,
    title: String? = null,
    accent: Color = Sys.Blue,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(Sys.Panel)
            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
            .padding(14.dp)
    ) {
        if (title != null) {
            Text(
                "[ $title ]",
                color = accent,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 2.sp,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(10.dp))
        }
        content()
    }
}

@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier, color: Color = Sys.Blue, height: Int = 10) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Sys.PanelDark)
            .border(1.dp, Sys.BlueDim, RoundedCornerShape(3.dp))
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(height.dp)
                .background(color)
        )
    }
}

/** Botão no estilo do Sistema (contorno azul). */
@Composable
fun SysButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Sys.Blue,
    enabled: Boolean = true,
    filled: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.35f)
            .clip(RoundedCornerShape(4.dp))
            .clickable(enabled = enabled, onClick = onClick),
        color = if (filled) color.copy(alpha = 0.22f) else Color.Transparent,
        border = BorderStroke(1.dp, color),
        shape = RoundedCornerShape(4.dp)
    ) {
        Text(
            text,
            color = color,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

/** Opção selecionável (usada no lugar de menus suspensos). */
@Composable
fun Chip(text: String, selected: Boolean, color: Color = Sys.Blue, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .padding(end = 6.dp, bottom = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = if (selected) color.copy(alpha = 0.25f) else Sys.PanelDark,
        border = BorderStroke(1.dp, if (selected) color else Sys.BlueDim),
        shape = RoundedCornerShape(14.dp)
    ) {
        Text(
            text,
            color = if (selected) color else Sys.Muted,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

/** Seletor numérico com botões − e +. */
@Composable
fun Stepper(label: String, value: Int, suffix: String, min: Int, max: Int, step: Int = 1, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = Sys.Text, modifier = Modifier.weight(1f))
        SmallSquareButton("−", enabled = value > min) { onChange((value - step).coerceAtLeast(min)) }
        Text(
            "$value $suffix",
            color = Sys.Blue,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(84.dp)
        )
        SmallSquareButton("+", enabled = value < max) { onChange((value + step).coerceAtMost(max)) }
    }
}

@Composable
fun SmallSquareButton(text: String, enabled: Boolean = true, color: Color = Sys.Blue, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .alpha(if (enabled) 1f else 0.3f)
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, color, RoundedCornerShape(4.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Text(text, color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Linha de tarefa marcável. [badge] aparece à direita (ex.: "+25 XP").
 */
@Composable
fun TaskRow(
    title: String,
    subtitle: String?,
    done: Boolean,
    badge: String? = null,
    subtitleColor: Color = Sys.Muted,
    locked: Boolean = false,
    onCheck: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (locked) 0.4f else 1f)
            .clip(RoundedCornerShape(4.dp))
            .clickable(enabled = !done && !locked, onClick = onCheck)
            .padding(vertical = 8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(26.dp)
                .border(1.5.dp, if (done) Sys.Green else Sys.Blue, RoundedCornerShape(4.dp))
                .background(if (done) Sys.Green.copy(alpha = 0.2f) else Color.Transparent)
        ) {
            Text(
                when {
                    done -> "✓"
                    locked -> "🔒"
                    else -> ""
                },
                color = Sys.Green, fontWeight = FontWeight.Bold, fontSize = if (locked) 11.sp else 16.sp
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = if (done) Sys.Muted else Sys.Text,
                fontSize = 15.sp
            )
            if (subtitle != null) Text(subtitle, color = subtitleColor, fontSize = 12.sp)
        }
        if (badge != null) {
            Text(badge, color = if (done) Sys.Muted else Sys.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        if (onDelete != null) {
            Text(
                "✕",
                color = Sys.Muted,
                fontSize = 16.sp,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onDelete)
                    .padding(8.dp)
            )
        }
    }
}

@Composable
fun SectionHint(text: String) {
    Text(text, color = Sys.Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FlowChips(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.Start,
        modifier = Modifier.fillMaxWidth()
    ) { content() }
}
