package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.GoalLink
import com.lorenziinfo.lifeleveling.data.Stat
import com.lorenziinfo.lifeleveling.data.TimerPhase
import java.time.LocalDate
import com.lorenziinfo.lifeleveling.data.addExam
import com.lorenziinfo.lifeleveling.data.addSubject
import com.lorenziinfo.lifeleveling.data.completeExam
import com.lorenziinfo.lifeleveling.data.daysUntil
import com.lorenziinfo.lifeleveling.data.deleteExam
import com.lorenziinfo.lifeleveling.data.deleteStudy
import com.lorenziinfo.lifeleveling.data.logStudy
import com.lorenziinfo.lifeleveling.data.studyXp

private const val LORENZI_ESTUDOS = "info.lorenzi.estudos"

@Composable
fun StudyScreen(onOpenTimer: () -> Unit) {
    val d = Game.data
    val context = LocalContext.current
    var subject by remember { mutableStateOf(d.subjects.firstOrNull() ?: "Geral") }
    var minutes by remember { mutableStateOf(30) }
    var questions by remember { mutableStateOf(0) }
    var newSubject by remember { mutableStateOf(false) }
    var newExam by remember { mutableStateOf(false) }

    val weekStart = LocalDate.now().minusDays(6).toString()
    val week = d.studySessions.filter { it.date >= weekStart }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        QuickSetupButton(QuickSection.ESTUDOS)
        Spacer(Modifier.height(10.dp))
        GoalsPanel(here = "ESTUDOS", only = listOf(GoalLink.ESTUDO), preset = GoalLink.ESTUDO, title = "METAS DE ESTUDO", emptyHint = "Ex.: estudar 100 horas. Soma sozinho as sessões de estudo registradas.")
        // ------------------------------------------------------- resumo
        SystemPanel(title = "ÚLTIMOS 7 DIAS") {
            Row {
                Column(Modifier.weight(1f)) {
                    Text("${week.sumOf { it.minutes }}", color = Sys.Blue, fontSize = 30.sp, fontWeight = FontWeight.Black)
                    Text("minutos", color = Sys.Muted, fontSize = 12.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text("${week.sumOf { it.questions }}", color = Sys.Blue, fontSize = 30.sp, fontWeight = FontWeight.Black)
                    Text("questões", color = Sys.Muted, fontSize = 12.sp)
                }
            }
            val bySubject = week.groupBy { it.subject }.mapValues { e -> e.value.sumOf { it.minutes } }
            if (bySubject.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                val maxMin = bySubject.values.maxOrNull() ?: 1
                bySubject.entries.sortedByDescending { it.value }.forEach { (name, min) ->
                    Row(Modifier.padding(top = 4.dp)) {
                        Text(name, color = Sys.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("$min min", color = Sys.Muted, fontSize = 13.sp)
                    }
                    ProgressBar(min.toFloat() / maxMin, height = 4, color = Sys.Purple)
                }
            }
        }

        // ------------------------------------------------- estudar agora
        SystemPanel(title = "ESTUDAR AGORA") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SysButton("⏱ Timer de estudo", Modifier.weight(1f), filled = true) {
                    if (d.timer.phase == TimerPhase.PARADO) Game.setTimerLabel("Estudo", Stat.INTELIGENCIA)
                    onOpenTimer()
                }
                SysButton("Lorenzi Estudos", Modifier.weight(1f)) {
                    val intent = context.packageManager.getLaunchIntentForPackage(LORENZI_ESTUDOS)
                    if (intent != null) context.startActivity(intent)
                    else Game.notify("Não encontrei o Lorenzi Estudos instalado neste celular.")
                }
            }
            SectionHint("Depois de responder questões no Lorenzi Estudos, registre a sessão abaixo com o número de questões.")
        }

        // ------------------------------------------------------ registrar
        SystemPanel(title = "REGISTRAR SESSÃO") {
            Text("Matéria", color = Sys.Muted, fontSize = 12.sp)
            FlowChips {
                d.subjects.forEach { s -> Chip(s, subject == s, color = Sys.Purple) { subject = s } }
                Chip("+ matéria", false) { newSubject = true }
            }
            Stepper("Tempo", minutes, "min", min = 5, max = 240, step = 5) { minutes = it }
            Spacer(Modifier.height(6.dp))
            Stepper("Questões", questions, "", min = 0, max = 200, step = 5) { questions = it }
            Spacer(Modifier.height(10.dp))
            SysButton(
                "Registrar  (+${Game.studyXp(minutes, questions)} XP)",
                Modifier.fillMaxWidth(),
                filled = true
            ) {
                Game.logStudy(subject, minutes, questions)
                questions = 0
            }
        }

        // ------------------------------------------------- provas/entregas
        SystemPanel(title = "PROVAS E ENTREGAS", accent = Sys.Gold) {
            val pending = d.exams.filter { !it.done }
            if (pending.isEmpty()) SectionHint("Nenhuma prova ou entrega cadastrada.")
            pending.forEach { e ->
                val days = Game.daysUntil(e.date)
                val (txt, color) = when {
                    days < 0 -> "Passou há ${-days} dia(s)" to Sys.Muted
                    days == 0L -> "É HOJE" to Sys.Red
                    days <= 3 -> "Faltam $days dia(s)" to Sys.Red
                    days <= 7 -> "Faltam $days dias" to Sys.Orange
                    else -> "Faltam $days dias" to Sys.Muted
                }
                TaskRow(
                    title = e.title,
                    subtitle = "${e.subject} · ${shortDateBr(e.date)} · $txt",
                    subtitleColor = color,
                    done = false,
                    badge = "+50 XP",
                    onCheck = { Game.completeExam(e.id) },
                    onDelete = { Game.deleteExam(e.id) }
                )
            }
            Spacer(Modifier.height(6.dp))
            SysButton("+ Nova prova/entrega", Modifier.fillMaxWidth(), color = Sys.Gold) { newExam = true }
        }

        // ------------------------------------------------------- histórico
        if (d.studySessions.isNotEmpty()) {
            SystemPanel(title = "HISTÓRICO", accent = Sys.Muted) {
                d.studySessions.take(15).forEach { s ->
                    TaskRow(
                        title = "${s.subject} · ${s.minutes} min" + if (s.questions > 0) " · ${s.questions} questões" else "",
                        subtitle = shortDateBr(s.date),
                        done = true,
                        onCheck = {},
                        onDelete = { Game.deleteStudy(s.id) }
                    )
                }
            }
        }
    }

    if (newSubject) {
        TextInputDialog(
            title = "Nova matéria",
            initial = "",
            confirm = "Adicionar",
            onDismiss = { newSubject = false },
            onConfirm = { Game.addSubject(it); subject = it.trim().ifEmpty { subject }; newSubject = false }
        )
    }
    if (newExam) NewExamDialog(d.subjects, onDismiss = { newExam = false })
}

@Composable
private fun NewExamDialog(subjects: List<String>, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf(subjects.firstOrNull() ?: "Geral") }
    var inDays by remember { mutableStateOf(7) }
    val date = LocalDate.now().plusDays(inDays.toLong())
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Nova prova ou entrega", color = Sys.Gold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("O quê? (ex.: Prova de Redes)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text("Matéria", color = Sys.Muted, fontSize = 12.sp)
                FlowChips { subjects.forEach { s -> Chip(s, subject == s, color = Sys.Purple) { subject = s } } }
                Stepper("Daqui a", inDays, if (inDays == 1) "dia" else "dias", min = 0, max = 365) { inDays = it }
                Text("Data: ${shortDateBr(date.toString())}/${date.year}", color = Sys.Text, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                Game.addExam(subject, title, date.toString())
                onDismiss()
            }) { Text("Criar", color = Sys.Gold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

fun shortDateBr(iso: String): String =
    runCatching { LocalDate.parse(iso).let { "%02d/%02d".format(it.dayOfMonth, it.monthValue) } }.getOrDefault(iso)
