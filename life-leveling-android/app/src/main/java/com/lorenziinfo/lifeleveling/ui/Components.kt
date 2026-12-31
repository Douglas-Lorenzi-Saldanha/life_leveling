package com.lorenziinfo.lifeleveling.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.drawOutline
import com.lorenziinfo.lifeleveling.data.setHideMoney
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.timer.Sfx

// ------------------------------------------------------------------- cores

/**
 * Cores do app. As principais vêm do tema escolhido nas Configurações;
 * vermelho, laranja e verde são fixos porque têm significado (perigo, atenção, ok).
 */
object Sys {
    private val t: AppTheme get() = AppTheme.from(Game.effectiveTheme())
    val Bg: Color get() = t.bg
    val Panel: Color get() = t.panel
    val PanelDark: Color get() = t.panelDark
    val Blue: Color get() = t.accent
    val BlueDim: Color get() = if (Game.data.settings.a11y.highContrast) t.accent.copy(alpha = 0.75f) else t.accentDim
    private val hc: Boolean get() = Game.data.settings.a11y.highContrast
    private val cb: Boolean get() = Game.data.settings.a11y.colorBlind
    val Text: Color get() = if (hc) Color.White else t.text
    val Muted: Color get() = if (hc) Color(0xFFD3DCE8) else t.muted
    val Gold: Color get() = t.highlight
    val Purple: Color get() = t.secondary
    // Daltonismo (paleta Okabe-Ito): ruim = vermelhão, atenção = amarelo, bom = azul-céu.
    val Red: Color get() = if (cb) Color(0xFFFF7A3D) else Color(0xFFFF5C7A)
    val Orange: Color get() = if (cb) Color(0xFFF0E442) else Color(0xFFFFA94D)
    val Green: Color get() = if (cb) Color(0xFF56B4E9) else Color(0xFF4ADE80)
}

@Composable
fun LifeLevelingTheme(content: @Composable () -> Unit) {
    val scheme: ColorScheme = darkColorScheme(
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
    val a = Game.data.settings.a11y
    val base = LocalDensity.current
    // Tamanho do texto do app soma com o do sistema; negrito e espaçamento valem para todos os textos.
    CompositionLocalProvider(LocalDensity provides Density(base.density, base.fontScale * a.fontScale)) {
        MaterialTheme(colorScheme = scheme) {
            val style = LocalTextStyle.current.merge(
                TextStyle(
                    fontWeight = if (a.bold) FontWeight.SemiBold else null,
                    letterSpacing = if (a.wideSpacing) 0.06.em else TextUnit.Unspecified,
                    lineHeight = if (a.wideSpacing) 1.6.em else TextUnit.Unspecified
                )
            )
            CompositionLocalProvider(LocalTextStyle provides style, content = content)
        }
    }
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
    // Janela do Sistema (estilo anime/manhwa): cantos chanfrados, borda dupla com brilho,
    // fundo azul-escuro em degradê e o título numa faixa com o ícone "!".
    val outer = androidx.compose.foundation.shape.CutCornerShape(12.dp)
    val inner = androidx.compose.foundation.shape.CutCornerShape(9.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val o = outer.createOutline(size, layoutDirection, this)
                if (!Game.data.settings.a11y.highContrast) drawOutline(o, accent.copy(alpha = 0.10f), style = androidx.compose.ui.graphics.drawscope.Stroke(9.dp.toPx()))
                if (!Game.data.settings.a11y.highContrast) drawOutline(o, accent.copy(alpha = 0.22f), style = androidx.compose.ui.graphics.drawscope.Stroke(4.dp.toPx()))
            }
            .clip(outer)
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(lerpColor(Sys.Panel, accent, 0.10f), Sys.Panel, Sys.PanelDark)
                )
            )
            .border(1.5.dp, accent.copy(alpha = 0.95f), outer)
            .padding(4.dp)
            .border(0.8.dp, accent.copy(alpha = 0.35f), inner)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        if (title != null) {
            SystemTitle(title, accent)
            Spacer(Modifier.height(10.dp))
        }
        content()
    }
}

private fun lerpColor(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

/** Brilho do texto do Sistema. */
fun glow(color: Color, radius: Float = 14f) =
    if (Game.data.settings.a11y.highContrast) androidx.compose.ui.text.TextStyle() else androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(color.copy(alpha = 0.9f), androidx.compose.ui.geometry.Offset.Zero, radius))

/** Título da janela: quadrado com "!" e o nome centralizado numa faixa, como no anime. */
@Composable
fun SystemTitle(title: String, accent: Color = Sys.Blue) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(accent.copy(alpha = 0.12f))
                .border(1.2.dp, accent, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("!", color = accent, fontWeight = FontWeight.Black, fontSize = 15.sp, style = glow(accent))
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .weight(1f)
                .clip(androidx.compose.foundation.shape.CutCornerShape(5.dp))
                .background(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.05f), accent.copy(alpha = 0.20f), accent.copy(alpha = 0.05f))
                    )
                )
                .border(1.dp, accent.copy(alpha = 0.75f), androidx.compose.foundation.shape.CutCornerShape(5.dp))
                .padding(vertical = 5.dp, horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                title.uppercase(),
                color = Sys.Text,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                style = glow(accent, 10f)
            )
        }
    }
}

/** Divisória com o título no meio (ex.: — ALSO TRACKS —), como nas janelas do anime. */
@Composable
fun SystemDivider(title: String, accent: Color = Sys.Blue) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.Transparent, accent))))
        Text(
            " $title ", color = accent, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, fontSize = 12.sp,
            style = glow(accent, 8f)
        )
        Box(Modifier.weight(1f).height(1.dp).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(accent, Color.Transparent))))
    }
}

/** Fundo do app: azul-escuro com grade sutil e brilho no centro, como a tela do Sistema. */
fun Modifier.systemBackground(): Modifier = this.drawBehind {
    drawRect(Sys.Bg)
    drawRect(
        androidx.compose.ui.graphics.Brush.radialGradient(
            listOf(Sys.Blue.copy(alpha = 0.10f), Color.Transparent),
            center = androidx.compose.ui.geometry.Offset(size.width / 2, size.height * 0.35f),
            radius = size.maxDimension * 0.7f
        )
    )
    val step = 28.dp.toPx()
    val line = Sys.BlueDim.copy(alpha = 0.10f)
    var x = 0f
    while (x < size.width) { drawLine(line, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), 1f); x += step }
    var y = 0f
    while (y < size.height) { drawLine(line, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1f); y += step }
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
                .fillMaxWidth(if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f))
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
            .clickable(enabled = enabled) { Sfx.play(Sfx.Sound.CLICK, 0.5f); onClick() },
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
            modifier = Modifier
                .then(if (Game.data.settings.a11y.largeTouch) Modifier.heightIn(min = 56.dp) else Modifier)
                .padding(horizontal = 14.dp, vertical = if (Game.data.settings.a11y.largeTouch) 16.dp else 10.dp)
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
            .clickable { Sfx.play(if (selected) Sfx.Sound.UNCHECK else Sfx.Sound.CHECK, 0.6f); onClick() },
        color = if (selected) color.copy(alpha = 0.25f) else Sys.PanelDark,
        border = BorderStroke(1.dp, if (selected) color else Sys.BlueDim),
        shape = RoundedCornerShape(14.dp)
    ) {
        val a = Game.data.settings.a11y
        Text(
            // com daltonismo ou alto contraste, o ✓ mostra a opção marcada sem depender da cor
            if (selected && (a.colorBlind || a.highContrast)) "✓ $text" else text,
            color = if (selected) color else Sys.Muted,
            fontSize = 13.sp,
            fontWeight = if (selected && a.highContrast) FontWeight.Bold else null,
            modifier = Modifier.padding(horizontal = if (a.largeTouch) 16.dp else 12.dp, vertical = if (a.largeTouch) 12.dp else 6.dp)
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
            .size(if (Game.data.settings.a11y.largeTouch) 48.dp else 36.dp)
            .alpha(if (enabled) 1f else 0.3f)
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, color, RoundedCornerShape(4.dp))
            .clickable(enabled = enabled) { Sfx.play(Sfx.Sound.CLICK, 0.5f); onClick() }
            // leitor de tela: nomes no lugar dos símbolos
            .semantics {
                contentDescription = when (text) {
                    "✕" -> "Apagar"; "↑" -> "Subir"; "↓" -> "Descer"; "+" -> "Aumentar"; "−", "-" -> "Diminuir"; "✎" -> "Editar"; "⋯" -> "Mais opções"
                    else -> text
                }
            }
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
    onDelete: (() -> Unit)? = null,
    actionIcon: String = "✕",
    /** Tocar na caixa de uma tarefa feita: desmarcar (marcada por engano). */
    onUncheck: (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (locked) 0.4f else 1f)
            .clip(RoundedCornerShape(4.dp))
            .clickable(enabled = !locked && (!done || onUncheck != null), onClick = { if (done) onUncheck?.invoke() else onCheck() })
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
                actionIcon,
                color = Sys.Muted,
                fontSize = 16.sp,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { Sfx.play(Sfx.Sound.UNCHECK, 0.6f); onDelete() }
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

/** Interruptor com som de marcar/desmarcar. */
@Composable
fun SysSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = {
            Sfx.play(if (it) Sfx.Sound.CHECK else Sfx.Sound.UNCHECK, 0.7f)
            onCheckedChange(it)
        },
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedThumbColor = Sys.Bg,
            checkedTrackColor = Sys.Blue,
            uncheckedThumbColor = Sys.Muted,
            uncheckedTrackColor = Sys.PanelDark,
            uncheckedBorderColor = Sys.BlueDim
        )
    )
}

/** Clique com o som padrão do Sistema. */
fun Modifier.clickableSfx(onClick: () -> Unit): Modifier =
    this.clickable { Sfx.play(Sfx.Sound.CLICK, 0.5f); onClick() }

/** Clique sem som (quando a própria ação já toca um som). */
fun Modifier.clickableSilent(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

/**
 * Máscara de data: o campo guarda só os números (ddmmaaaa) e mostra dd/mm/aaaa,
 * colocando as barras sozinho enquanto você digita.
 */
class DateMask : androidx.compose.ui.text.input.VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.input.TransformedText {
        val digits = text.text.take(8)
        val out = buildString {
            digits.forEachIndexed { i, c ->
                append(c)
                if ((i == 1 || i == 3) && i != digits.lastIndex) append('/')
            }
        }
        val mapping = object : androidx.compose.ui.text.input.OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                (if (offset <= 1) offset else if (offset <= 3) offset + 1 else offset + 2).coerceIn(0, out.length)

            override fun transformedToOriginal(offset: Int): Int =
                (if (offset <= 2) offset else if (offset <= 5) offset - 1 else offset - 2).coerceIn(0, digits.length)
        }
        return androidx.compose.ui.text.input.TransformedText(androidx.compose.ui.text.AnnotatedString(out), mapping)
    }
}

/** Máscara de horário: "0730" aparece como "07:30". */
class TimeMask : androidx.compose.ui.text.input.VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.input.TransformedText {
        val digits = text.text.take(4)
        val out = if (digits.length > 2) digits.take(2) + ":" + digits.drop(2) else digits
        val mapping = object : androidx.compose.ui.text.input.OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = (if (offset <= 2) offset else offset + 1).coerceIn(0, out.length)
            override fun transformedToOriginal(offset: Int): Int = (if (offset <= 2) offset else offset - 1).coerceIn(0, digits.length)
        }
        return androidx.compose.ui.text.input.TransformedText(androidx.compose.ui.text.AnnotatedString(out), mapping)
    }
}

/** "0730" -> "07:30"; incompleto ou inválido -> "". */
fun digitsToTime(digits: String): String =
    if (digits.length == 4) com.lorenziinfo.lifeleveling.data.cleanTime(digits.take(2) + ":" + digits.drop(2)) else ""

/** Campo de horário hh:mm (só números). */
@Composable
fun TimeField(digits: String, label: String, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) {
    androidx.compose.material3.OutlinedTextField(
        value = digits, onValueChange = { onChange(it.filter(Char::isDigit).take(4)) },
        label = { Text(label) }, singleLine = true,
        visualTransformation = TimeMask(),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
        isError = digits.length == 4 && digitsToTime(digits).isEmpty(),
        modifier = modifier
    )
}

/** "1991-04-25" -> "25041991" (para o campo com máscara). */
fun isoToDateDigits(iso: String): String =
    runCatching { java.time.LocalDate.parse(iso).let { "%02d%02d%04d".format(it.dayOfMonth, it.monthValue, it.year) } }.getOrDefault("")

/** Limites para não bugar idade e altura (sugestão do William): nascimento de 01/01/1930 até hoje; altura de 54 a 280 cm. */
val BIRTH_MIN: java.time.LocalDate = java.time.LocalDate.of(1930, 1, 1)
const val HEIGHT_MIN = 54
const val HEIGHT_MAX = 280

/** Data de nascimento válida (entre 01/01/1930 e hoje), ou null. */
fun birthDigitsToDate(digits: String): java.time.LocalDate? =
    dateDigitsToDate(digits)?.takeIf { !it.isBefore(BIRTH_MIN) && !it.isAfter(java.time.LocalDate.now()) }

/** Altura válida em cm (54 a 280), ou null. */
fun parseHeight(text: String): Int? = text.toIntOrNull()?.takeIf { it in HEIGHT_MIN..HEIGHT_MAX }

const val BIRTH_RANGE_MSG = "Use uma data entre 01/01/1930 e hoje"
const val HEIGHT_RANGE_MSG = "Altura entre 54 e 280 cm"

/** "25041991" -> data, ou null se incompleta/inválida. */
fun dateDigitsToDate(digits: String): java.time.LocalDate? = runCatching {
    if (digits.length != 8) null
    else java.time.LocalDate.of(digits.substring(4, 8).toInt(), digits.substring(2, 4).toInt(), digits.substring(0, 2).toInt())
}.getOrNull()


/** Botão de olho: mostra ou esconde os valores em dinheiro (privacidade ao mostrar o app). */
@Composable
fun MoneyEye(modifier: Modifier = Modifier, color: Color = Sys.Gold) {
    val hidden = Game.data.settings.hideMoney
    // Olho em linha fina, no estilo do HUD do Sistema; cortado por um traço quando oculto.
    androidx.compose.foundation.Canvas(
        modifier
            .semantics { contentDescription = if (hidden) "Mostrar valores" else "Esconder valores" }
            .clickableSfx { Game.setHideMoney(!hidden) }
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .size(width = 24.dp, height = 18.dp)
    ) {
        val w = size.width
        val h = size.height
        val stroke = 1.6.dp.toPx()
        val tint = if (hidden) color.copy(alpha = 0.55f) else color
        val eye = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, h / 2)
            quadraticTo(w / 2, -h * 0.35f, w, h / 2)
            quadraticTo(w / 2, h * 1.35f, 0f, h / 2)
            close()
        }
        // brilho suave por trás
        drawPath(eye, tint.copy(alpha = 0.18f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke * 3.5f))
        drawPath(eye, tint, style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke))
        if (hidden) {
            drawLine(tint, androidx.compose.ui.geometry.Offset(w * 0.12f, h * 0.95f), androidx.compose.ui.geometry.Offset(w * 0.88f, h * 0.05f), strokeWidth = stroke)
        } else {
            drawCircle(tint, radius = h * 0.2f, center = center, style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke))
            drawCircle(tint, radius = h * 0.08f, center = center)
        }
    }
}


/** Opção com ícone do Sistema (para escolher o ícone de uma recompensa, por exemplo). */
@Composable
fun IconChip(icon: String, selected: Boolean, color: Color = Sys.Purple, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(end = 6.dp, bottom = 6.dp)
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) color.copy(alpha = 0.25f) else Sys.PanelDark)
            .border(1.dp, if (selected) color else Sys.BlueDim, RoundedCornerShape(14.dp))
            .clickable { Sfx.play(Sfx.Sound.CHECK, 0.6f); onClick() }
    ) { SysIcon(icon, size = 24.dp, glow = if (selected) color else Sys.Blue) }
}


/** Barra do Sistema em cápsula (como a barra de HP do anime): contorno claro com brilho e a barra interna brilhando. */
@Composable
fun SystemBar(value: Float, color: Color = Sys.Blue, modifier: Modifier = Modifier) {
    val v = value.coerceIn(0f, 1f)
    val hc = Game.data.settings.a11y.highContrast
    Box(
        modifier
            .fillMaxWidth()
            .height(14.dp)
            .drawBehind {
                if (!hc) drawRoundRect(color.copy(alpha = 0.16f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f))
            }
            .border(1.5.dp, Sys.Text.copy(alpha = 0.85f), RoundedCornerShape(50))
            .padding(3.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth(v)
                .fillMaxHeight()
                .drawBehind {
                    if (!hc) drawRoundRect(color.copy(alpha = 0.3f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 6f))
                }
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(color, lerpColor(color, Color.White, 0.55f))))
        )
    }
}
