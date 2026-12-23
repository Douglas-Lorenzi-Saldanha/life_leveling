package com.lorenziinfo.lifeleveling.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Stat
import com.lorenziinfo.lifeleveling.data.TimerPhase

/** Atividades que podem usar o timer e o atributo que cada uma treina. */
private val timerLabels = listOf(
    "Limpeza" to Stat.DISCIPLINA,
    "Estudo" to Stat.INTELIGENCIA,
    "Canal / projeto" to Stat.INTELIGENCIA,
    "Organização" to Stat.DISCIPLINA
)

@Composable
fun TimerScreen(onBack: () -> Unit) {
    val t = Game.data.timer
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        Game.startFocus()
    }

    fun start() {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else Game.startFocus()
    }

    val remaining = Game.remainingMs(t)
    val total = when (t.phase) {
        TimerPhase.PAUSA -> t.breakMin * 60_000L
        else -> t.focusMin * 60_000L
    }
    val progress = if (t.phase == TimerPhase.PARADO) 1f else (remaining.toFloat() / total).coerceIn(0f, 1f)
    val color = when (t.phase) {
        TimerPhase.FOCO -> Sys.Blue
        TimerPhase.PAUSA -> Sys.Green
        TimerPhase.PARADO -> Sys.Muted
    }
    val phaseText = when {
        t.paused -> "PAUSADO"
        t.phase == TimerPhase.FOCO -> "FOCO"
        t.phase == TimerPhase.PAUSA -> "PAUSA"
        else -> "PRONTO"
    }
    val blocksToday = if (t.blocksDate == Game.today()) t.blocksToday else 0

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                "← Voltar",
                color = Sys.Blue,
                modifier = Modifier.clickable(onClick = onBack).padding(vertical = 8.dp, horizontal = 4.dp)
            )
        }

        Text("[ TIMER DE FOCO ]", color = Sys.Blue, fontFamily = FontFamily.Monospace, letterSpacing = 2.sp)
        Text(t.label, color = Sys.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))

        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(250.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 12.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    color = Sys.BlueDim.copy(alpha = 0.4f),
                    startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize,
                    style = Stroke(stroke)
                )
                drawArc(
                    color = color,
                    startAngle = -90f, sweepAngle = 360f * progress, useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(phaseText, color = color, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
                Text(
                    formatMs(remaining),
                    color = Sys.Text,
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
                Text("Blocos hoje: $blocksToday", color = Sys.Muted, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(24.dp))

        when {
            t.phase == TimerPhase.PARADO -> {
                SystemPanel(title = "CONFIGURAR") {
                    Text("Atividade", color = Sys.Muted, fontSize = 12.sp)
                    FlowChips {
                        timerLabels.forEach { (label, stat) ->
                            Chip(label, t.label == label) { Game.setTimerLabel(label, stat) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Stepper("Foco", t.focusMin, "min", min = 5, max = 90, step = 5) {
                        Game.setTimerDurations(it, t.breakMin)
                    }
                    Spacer(Modifier.height(8.dp))
                    Stepper("Pausa", t.breakMin, "min", min = 1, max = 30) {
                        Game.setTimerDurations(t.focusMin, it)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Modo foco rígido", color = Sys.Text, fontWeight = FontWeight.Bold)
                            Text("Abrir outro app durante o foco faz o bloco falhar. Bloquear ou apagar a tela pode, à vontade.", color = Sys.Muted, fontSize = 12.sp)
                        }
                        SysSwitch(checked = t.strict, onCheckedChange = { Game.setStrict(it) })
                    }
                    Spacer(Modifier.height(6.dp))
                    SectionHint("Recompensa: +${Game.blockXp(t)} XP em ${t.stat.label} por bloco completo.")
                }
                Spacer(Modifier.height(14.dp))
                SysButton("INICIAR BLOCO", Modifier.fillMaxWidth(), filled = true) { start() }
            }
            t.paused -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SysButton("Continuar", Modifier.weight(1f), filled = true) { Game.resumeTimer() }
                    SysButton("Parar", Modifier.weight(1f), color = Sys.Red) { Game.stopTimer() }
                }
            }
            t.phase == TimerPhase.FOCO -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SysButton("Pausar", Modifier.weight(1f)) { Game.pauseTimer() }
                    SysButton("Parar", Modifier.weight(1f), color = Sys.Red) { Game.stopTimer() }
                }
                Spacer(Modifier.height(12.dp))
                SectionHint("Se parar antes do fim, o bloco não conta XP. Você aguenta só mais um pouco.")
            }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SysButton("Pular pausa", Modifier.weight(1f), filled = true) { start() }
                    SysButton("Parar", Modifier.weight(1f), color = Sys.Red) { Game.stopTimer() }
                }
                Spacer(Modifier.height(12.dp))
                SectionHint("Na pausa: levante, beba água. Nada de deitar ou rolar o feed. É aqui que a gente costuma travar.")
            }
        }

        Spacer(Modifier.height(20.dp))
        SystemPanel(title = "REGRAS DO BLOCO", accent = Sys.Muted) {
            Text("1. Sem vontade nenhuma? Combine só 1 bloco. Depois que começa, fica fácil continuar.", color = Sys.Text, fontSize = 13.sp)
            Text("2. Durante o foco, celular longe. O app avisa quando acabar, mesmo com a tela apagada.", color = Sys.Text, fontSize = 13.sp)
            Text("3. A cada 3 blocos, faça uma pausa maior de 20 minutos.", color = Sys.Text, fontSize = 13.sp)
        }
    }
}
