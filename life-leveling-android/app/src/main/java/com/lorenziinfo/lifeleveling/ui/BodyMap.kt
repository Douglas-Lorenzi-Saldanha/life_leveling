package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.BodyArea
import com.lorenziinfo.lifeleveling.data.Injury
import com.lorenziinfo.lifeleveling.data.Muscle

/**
 * Lado da figura em que a lesão aparece. Na frente, o lado direito da pessoa fica à esquerda da figura;
 * nas costas, fica à direita. "Ambos" ou sem lado: os dois. Igual à versão web.
 */
fun sideMatches(injurySide: String, shapeSide: Char, back: Boolean): Boolean {
    if (shapeSide == 'C' || injurySide.isBlank() || injurySide == "Ambos") return true
    val right = injurySide == "Direito"
    return if (back) shapeSide == (if (right) 'R' else 'L') else shapeSide == (if (right) 'L' else 'R')
}

/** Polígono já lido de "M x,y L x,y ... Z". */
private class Poly(val muscle: Muscle?, val back: Boolean, val pts: List<Offset>, val side: Char = 'C') {
    val path = Path().apply {
        pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        close()
    }

    /** Ponto dentro do polígono (raio cruzando as arestas). */
    fun contains(p: Offset): Boolean {
        var inside = false
        var j = pts.size - 1
        for (i in pts.indices) {
            val a = pts[i]; val b = pts[j]
            if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) inside = !inside
            j = i
        }
        return inside
    }
}

private fun parse(d: String): List<Offset> =
    d.removePrefix("M").removeSuffix(" Z").split(" L").map { s ->
        val (x, y) = s.trim().split(",").map { it.toFloat() }
        Offset(x, y)
    }

private const val FIG_W = 100f
private const val GAP = 10f
private const val TOTAL_W = FIG_W * 2 + GAP
private const val FIG_H = 200f

/**
 * Corpo de frente e de costas, no estilo do HUD.
 * - selected: músculos marcados (modo seleção).
 * - intensity: 0 a 1 por músculo (modo mapa de treino).
 * - onToggle: se não for null, tocar num músculo marca/desmarca.
 */
@Composable
fun BodyMap(
    modifier: Modifier = Modifier,
    selected: Set<Muscle> = emptySet(),
    intensity: Map<Muscle, Float> = emptyMap(),
    /** Lesões ativas: marca a articulação (joelho, ombro...) ou o músculo, do lado certo. */
    injuries: List<Injury> = emptyList(),
    onToggle: ((Muscle) -> Unit)? = null
) {
    val polys = remember { MUSCLE_SHAPES.map { Poly(it.muscle, it.back, parse(it.d), it.side) } }
    val areas = remember { AREA_SHAPES.map { it to Poly(null, it.back, parse(it.d), it.side) } }
    val silhouette = remember { Poly(null, false, parse(BODY_SILHOUETTE)) }
    val accent = Sys.Blue
    val dim = Sys.BlueDim
    val panel = Sys.PanelDark
    val hot = Sys.Gold
    androidx.compose.foundation.layout.Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            Text("FRENTE", color = Sys.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text("COSTAS", color = Sys.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(TOTAL_W / FIG_H)
                .then(
                    if (onToggle == null) Modifier else Modifier.pointerInput(Unit) {
                        detectTapGestures { tap ->
                            val s = size.width / TOTAL_W
                            val x = tap.x / s
                            val y = tap.y / s
                            val back = x > FIG_W + GAP / 2
                            val local = Offset(if (back) x - FIG_W - GAP else x, y)
                            polys.firstOrNull { it.back == back && it.contains(local) }?.muscle?.let(onToggle)
                        }
                    }
                )
        ) {
            val s = size.width / TOTAL_W
            for (back in listOf(false, true)) {
                translate(left = if (back) (FIG_W + GAP) * s else 0f) {
                    scale(s, pivot = Offset.Zero) {
                        drawPath(silhouette.path, panel)
                        drawPath(silhouette.path, dim, style = Stroke(width = 0.8f))
                        polys.filter { it.back == back }.forEach { p ->
                            val m = p.muscle!!
                            val on = m in selected
                            val heat = intensity[m] ?: 0f
                            val fill = when {
                                on -> accent.copy(alpha = 0.75f)
                                heat > 0f -> lerp(accent, hot, heat).copy(alpha = 0.35f + 0.5f * heat)
                                else -> dim.copy(alpha = 0.22f)
                            }
                            val line = if (on || heat > 0f) (if (heat > 0.6f) hot else accent) else dim
                            if (on || heat > 0.5f) drawPath(p.path, line.copy(alpha = 0.25f), style = Stroke(width = 3f))
                            drawPath(p.path, fill)
                            drawPath(p.path, line, style = Stroke(width = 0.8f))
                            if (injuries.any { it.area == BodyArea.MUSCULO && it.muscle == m && sideMatches(it.side, p.side, back) }) {
                                drawPath(p.path, Sys.Red.copy(alpha = 0.25f))
                                drawPath(p.path, Sys.Red.copy(alpha = 0.3f), style = Stroke(width = 3f))
                                drawPath(p.path, Sys.Red, style = Stroke(width = 1.2f))
                            }
                        }
                        areas.filter { (a, p) -> p.back == back && injuries.any { it.area == a.area && sideMatches(it.side, a.side, back) } }.forEach { (_, p) ->
                            drawPath(p.path, Sys.Red.copy(alpha = 0.3f), style = Stroke(width = 3f))
                            drawPath(p.path, Sys.Red.copy(alpha = 0.45f))
                            drawPath(p.path, Sys.Red, style = Stroke(width = 1f))
                        }
                    }
                }
            }
        }
    }
}

/** Janela para escolher os grupos musculares de um exercício. */
@Composable
fun MusclePickerDialog(initial: List<Muscle>, title: String, onDismiss: () -> Unit, onDone: (List<Muscle>) -> Unit) {
    val chosen = remember { androidx.compose.runtime.mutableStateListOf<Muscle>().apply { addAll(initial) } }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(title, color = Sys.Blue) },
        text = {
            androidx.compose.foundation.layout.Column(Modifier.verticalScroll(rememberScrollState())) {
                SectionHint("Toque nos músculos do corpo (ou nos nomes abaixo).")
                BodyMap(selected = chosen.toSet(), onToggle = { m -> if (m in chosen) chosen.remove(m) else chosen.add(m) })
                FlowChips {
                    Muscle.entries.forEach { m -> Chip(m.label, m in chosen) { if (m in chosen) chosen.remove(m) else chosen.add(m) } }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onDone(Muscle.entries.filter { it in chosen }); onDismiss() }) {
                Text("Pronto", color = Sys.Blue)
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}
