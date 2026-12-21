package com.lorenziinfo.lifeleveling.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.timer.Sfx
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.lorenziinfo.lifeleveling.data.markSplash

/**
 * Tela de abertura: o losango do Sistema se desenha, a seta de level up acende,
 * o texto aparece letra por letra e a barra "sincroniza" o status.
 * Toque para pular.
 */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val draw = remember { Animatable(0f) }    // contorno do losango
    val arrow = remember { Animatable(0f) }   // seta acendendo
    val text = remember { Animatable(0f) }    // texto e barra
    val fadeOut = remember { Animatable(1f) }

    val pulse = rememberInfiniteTransition(label = "pulse")
    val glow = pulse.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "glow"
    )

    // Abertura completa só na primeira vez do dia; nas outras, uma versão curta (~1 s).
    val reduce = Game.data.settings.a11y.reduceMotion
    val short = remember { reduce || (Game.data.settings.lastSplashDate == Game.today() && Game.data.settings.onboarded) }
    LaunchedEffect(Unit) {
        // Reduzir animações: abertura quase instantânea.
        val k = if (reduce) 0.12f else if (short) 0.38f else 1f
        Sfx.play(if (short) Sfx.Sound.NOTICE else Sfx.Sound.BOOT, if (short) 0.6f else 1f)
        launch { draw.animateTo(1f, tween((1100 * k).toInt(), easing = LinearEasing)) }
        launch {
            delay((700 * k).toLong())
            arrow.animateTo(1f, tween((600 * k).toInt()))
        }
        launch {
            delay((500 * k).toLong())
            text.animateTo(1f, tween((1700 * k).toInt(), easing = LinearEasing))
        }
        delay((2700 * k).toLong())
        fadeOut.animateTo(0f, tween(if (short) 200 else 350))
        if (!short) Game.markSplash()
        onDone()
    }

    val accent = Sys.Blue
    val gold = Sys.Gold
    val title = "[ SISTEMA ]"
    val p = Game.data.player
    val welcome = if (Game.data.settings.onboarded) "Bem-vindo de volta, ${p.name}." else "Um novo Jogador foi detectado."

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Sys.Bg)
            .alpha(fadeOut.value)
            .clickableSilent(onDone)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Canvas(Modifier.size(170.dp)) {
                val w = size.width
                val h = size.height
                val diamond = Path().apply {
                    moveTo(w / 2, h * 0.04f)
                    lineTo(w * 0.96f, h / 2)
                    lineTo(w / 2, h * 0.96f)
                    lineTo(w * 0.04f, h / 2)
                    close()
                }
                // Desenha só a parte já "traçada" do contorno.
                val measure = PathMeasure()
                measure.setPath(diamond, false)
                val partial = Path()
                measure.getSegment(0f, measure.length * draw.value, partial, true)
                drawPath(partial, accent.copy(alpha = 0.25f), style = Stroke(14.dp.toPx(), cap = StrokeCap.Round))
                drawPath(partial, accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))

                // Seta de level up
                val a = arrow.value
                if (a > 0f) {
                    val arrowPath = Path().apply {
                        moveTo(w / 2, h * 0.26f)
                        lineTo(w * 0.68f, h * 0.48f)
                        lineTo(w * 0.57f, h * 0.48f)
                        lineTo(w * 0.57f, h * 0.72f)
                        lineTo(w * 0.43f, h * 0.72f)
                        lineTo(w * 0.43f, h * 0.48f)
                        lineTo(w * 0.32f, h * 0.48f)
                        close()
                    }
                    drawPath(arrowPath, accent.copy(alpha = a * (0.55f + 0.45f * glow.value)))
                }
                // Brilho no topo
                if (draw.value >= 1f) {
                    drawCircle(gold.copy(alpha = 0.8f * glow.value), radius = 4.dp.toPx(), center = Offset(w / 2, h * 0.04f))
                }
            }
            Spacer(Modifier.height(28.dp))

            val shown = (title.length * (text.value * 2f).coerceAtMost(1f)).toInt()
            Text(
                title.take(shown),
                color = accent,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                letterSpacing = 4.sp
            )
            Spacer(Modifier.height(10.dp))
            Text(
                welcome,
                color = Sys.Text.copy(alpha = ((text.value - 0.45f) * 3f).coerceIn(0f, 1f)),
                fontSize = 16.sp,
                textAlign = TextAlign.Center
            )
            Text(
                "${Game.prestigeStars(p)} Nível ${p.level} · Rank ${Game.rank(p.level)}".trim(),
                color = gold.copy(alpha = ((text.value - 0.6f) * 3f).coerceIn(0f, 1f)),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(36.dp))
            ProgressBar(text.value, modifier = Modifier.fillMaxWidth(0.8f), height = 4)
            Spacer(Modifier.height(6.dp))
            Text(
                "Sincronizando status... ${(text.value * 100).toInt()}%",
                color = Sys.Muted,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )
        }
    }
}
