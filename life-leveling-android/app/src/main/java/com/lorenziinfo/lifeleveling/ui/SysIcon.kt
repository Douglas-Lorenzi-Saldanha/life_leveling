package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lorenziinfo.lifeleveling.data.ItemCategory
import com.lorenziinfo.lifeleveling.data.TrainPlace

/** Ícone de linha do Sistema (no lugar de emojis), opcionalmente numa moldura quadrada com brilho. */
@Composable
fun SysIcon(name: String, modifier: Modifier = Modifier, color: Color = Sys.Blue, size: Dp = 30.dp, frame: Boolean = true, label: String? = null) {
    val path = remember(name) { PathParser().parsePathString(SYS_ICONS[name] ?: SYS_ICONS.getValue("caixa")).toPath() }
    val hc = Sys.Text == Color.White
    val shape = CutCornerShape(topStart = 5.dp, bottomEnd = 5.dp)
    val semantics = if (label != null) Modifier.semantics { contentDescription = label } else Modifier
    val icon = @Composable { s: Dp ->
        Canvas(Modifier.size(s)) {
            val k = this.size.width / 24f
            scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                if (!hc) drawPath(path, color.copy(alpha = 0.25f), style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, color, style = Stroke(width = 1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
    if (!frame) {
        Box(modifier.then(semantics)) { icon(size) }
        return
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(semantics)
            .size(size)
            .clip(shape)
            .background(color.copy(alpha = 0.10f))
            .border(1.5.dp, color.copy(alpha = 0.8f), shape)
    ) { icon(size * 0.62f) }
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
