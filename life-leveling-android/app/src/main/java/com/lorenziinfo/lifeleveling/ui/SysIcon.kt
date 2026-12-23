package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.ItemCategory
import com.lorenziinfo.lifeleveling.data.Stat
import com.lorenziinfo.lifeleveling.data.TrainPlace
import com.lorenziinfo.lifeleveling.data.WalletKind

/** Ícone do Sistema: símbolo branco preenchido com brilho, como nas janelas do anime/manhwa. */
@Composable
fun SysIcon(name: String, modifier: Modifier = Modifier, color: Color = Sys.Text, size: Dp = 24.dp, frame: Boolean = false, label: String? = null, glow: Color = Sys.Blue) {
    val path = remember(name) { PathParser().parsePathString(SYS_ICONS[name] ?: SYS_ICONS.getValue("caixa")).toPath() }
    val hc = Sys.Text == Color.White && Game.data.settings.a11y.highContrast
    val semantics = if (label != null) Modifier.semantics { contentDescription = label } else Modifier
    Canvas(modifier.then(semantics).size(size)) {
        val k = this.size.width / 960f
        withTransform({ scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero); translate(0f, 960f) }) {
            if (!hc && glow.alpha > 0f) {
                // brilho: o mesmo desenho, mais grosso e transparente por trás
                drawPath(path, glow.copy(alpha = 0.10f), style = Stroke(width = 95f, join = StrokeJoin.Round))
                drawPath(path, glow.copy(alpha = 0.22f), style = Stroke(width = 52f, join = StrokeJoin.Round))
                drawPath(path, glow.copy(alpha = 0.5f), style = Stroke(width = 24f, join = StrokeJoin.Round))
            }
            drawPath(path, color)
        }
    }
}

/** Ícone + texto na mesma linha. */
@Composable
fun IconText(icon: String, text: String, color: Color, modifier: Modifier = Modifier, size: Dp = 16.dp, glow: Color = color, fontSize: androidx.compose.ui.unit.TextUnit = 13.sp, bold: Boolean = true) {
    androidx.compose.foundation.layout.Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        SysIcon(icon, size = size, glow = glow)
        androidx.compose.foundation.layout.Spacer(Modifier.width(6.dp))
        androidx.compose.material3.Text(text, color = color, fontSize = fontSize, fontWeight = if (bold) androidx.compose.ui.text.font.FontWeight.Bold else null)
    }
}

/** Ícones das recompensas da Loja (aceita o nome do ícone ou um emoji antigo). */
val REWARD_ICONS = listOf("presente", "tv", "jogo", "filme", "doce", "lanche", "pizza", "cafe", "cerveja", "descanso", "sono", "musica", "fone", "compras", "festa", "viagem", "parque", "livro")
private val REWARD_EMOJI = mapOf(
    "📺" to "tv", "🎮" to "jogo", "🍫" to "doce", "🍦" to "doce", "🛋" to "descanso", "🍔" to "lanche", "🍕" to "pizza", "☕" to "cafe",
    "🎬" to "filme", "🎵" to "musica", "🛍" to "compras", "🎉" to "festa", "✈" to "viagem", "🍺" to "cerveja", "😴" to "sono",
    "🎧" to "fone", "🌳" to "parque", "📚" to "livro", "🎁" to "presente", "👟" to "compras"
)
fun rewardIcon(glyph: String): String = if (glyph in SYS_ICONS) glyph else REWARD_EMOJI[glyph.replace("\uFE0F", "")] ?: "presente"

val Stat.icon: String
    get() = when (this) {
        Stat.FORCA -> "forca"; Stat.AGILIDADE -> "agilidade"; Stat.VITALIDADE -> "vitalidade"
        Stat.INTELIGENCIA -> "inteligencia"; Stat.DISCIPLINA -> "disciplina"
    }

val WalletKind.icon: String
    get() = when (this) {
        WalletKind.BANCO -> "banco"; WalletKind.CAIXINHA -> "caixinha"; WalletKind.VOUCHER -> "voucher"; WalletKind.DINHEIRO -> "dinheiro"; WalletKind.CREDITO -> "credito"
    }

val TrainPlace.icon: String
    get() = when (this) {
        TrainPlace.ACADEMIA -> "academia"; TrainPlace.CASA -> "casa"; TrainPlace.LUTA -> "luta"; TrainPlace.RUA -> "rua"
        TrainPlace.QUADRA -> "quadra"; TrainPlace.PISCINA -> "piscina"; TrainPlace.ESTUDIO -> "estudio"
    }

val ItemCategory.icon: String
    get() = when (this) {
        ItemCategory.ELETRONICOS -> "raio"; ItemCategory.FERRAMENTAS -> "ferramenta"; ItemCategory.ROUPAS -> "roupa"
        ItemCategory.TREINO -> "academia"; ItemCategory.MOTO -> "moto"; ItemCategory.CASA -> "casa"
        ItemCategory.ALIMENTOS -> "comida"; ItemCategory.COLECAO -> "controle"; ItemCategory.DOCUMENTOS -> "documento"
        ItemCategory.OUTROS -> "caixa"
    }
