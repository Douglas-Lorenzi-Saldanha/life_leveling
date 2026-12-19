package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Difficulty
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Quest
import com.lorenziinfo.lifeleveling.data.Stat

@Composable
fun QuestsScreen(onOpenTimer: () -> Unit) {
    val d = Game.data
    var creating by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Quest?>(null) }
    var showDone by remember { mutableStateOf(false) }

    val daily = d.quests.filter { it.daily }
    val penalties = d.quests.filter { it.penalty && !Game.isDone(it) }
    val pending = d.quests.filter { !it.daily && !it.penalty && !Game.isDone(it) }
    val finished = d.quests.filter { !it.daily && Game.isDone(it) }
    val dailyDone = daily.count { Game.isDone(it) }
    val clearedToday = d.lastDailyClear == Game.today()

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        if (penalties.isNotEmpty()) {
            SystemPanel(title = "PENALIDADE", accent = Sys.Red) {
                Text("Você falhou a Missão Diária. Cumpra a penalidade.", color = Sys.Red, fontSize = 13.sp)
                penalties.forEach { q ->
                    TaskRow(
                        title = q.title.removePrefix("PENALIDADE: "),
                        subtitle = "Disciplina",
                        done = false,
                        badge = "+${q.difficulty.xp} XP",
                        onCheck = { Game.completeQuest(q.id) }
                    )
                }
            }
        }

        SystemPanel(title = "MISSÃO DIÁRIA", accent = if (clearedToday) Sys.Green else Sys.Blue) {
            Text("Preparação para se tornar forte", color = Sys.Text, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("$dailyDone / ${daily.size}", color = Sys.Blue)
            ProgressBar(if (daily.isEmpty()) 0f else dailyDone.toFloat() / daily.size, color = Sys.Green)
            Spacer(Modifier.height(6.dp))
            daily.forEach { q ->
                TaskRow(
                    title = q.title,
                    subtitle = "${q.stat.short} · Rank ${q.difficulty.label}",
                    done = Game.isDone(q),
                    badge = "+${q.difficulty.xp} XP",
                    onCheck = { Game.completeQuest(q.id) },
                    onDelete = { toDelete = q }
                )
            }
            Spacer(Modifier.height(6.dp))
            if (clearedToday) {
                Text("Missão concluída! Volte amanhã.", color = Sys.Green, fontWeight = FontWeight.Bold)
            } else {
                Text("Recompensa: +100 XP e +1 na sequência", color = Sys.Gold, fontSize = 13.sp)
                Text(
                    "Aviso: não concluir a missão diária resultará em penalidade (sequência zerada).",
                    color = Sys.Red, fontSize = 12.sp
                )
            }
        }

        SystemPanel(title = "QUESTS") {
            if (pending.isEmpty()) SectionHint("Nenhuma quest ativa. Crie uma abaixo.")
            pending.forEach { q ->
                TaskRow(
                    title = q.title,
                    subtitle = "${q.stat.label} · Rank ${q.difficulty.label}",
                    done = false,
                    badge = "+${q.difficulty.xp} XP",
                    onCheck = { Game.completeQuest(q.id) },
                    onDelete = { toDelete = q }
                )
            }
            if (finished.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    if (showDone) "▾ Concluídas (${finished.size})" else "▸ Concluídas (${finished.size})",
                    color = Sys.Muted,
                    modifier = Modifier.clickable { showDone = !showDone }.padding(vertical = 4.dp)
                )
                if (showDone) finished.forEach { q ->
                    TaskRow(
                        title = q.title, subtitle = null, done = true,
                        onCheck = {}, onDelete = { toDelete = q }
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SysButton("+ Nova quest", Modifier.weight(1f), filled = true) { creating = true }
            SysButton("⏱ Timer", Modifier.weight(1f)) { onOpenTimer() }
        }
        SectionHint("Dica: quests grandes travam. Quebre em pedaços que caibam num bloco de 25 minutos.")
        SectionHint("Mantenha a Missão Diária curta: 3 itens que você cumpre valem mais que 5 que você abandona.")
    }

    if (creating) NewQuestDialog(onDismiss = { creating = false })

    toDelete?.let { q ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            containerColor = Sys.PanelDark,
            title = { Text("Apagar quest?", color = Sys.Text) },
            text = { Text(q.title, color = Sys.Muted) },
            confirmButton = { TextButton(onClick = { Game.deleteQuest(q.id); toDelete = null }) { Text("Apagar", color = Sys.Red) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar", color = Sys.Muted) } }
        )
    }
}

@Composable
private fun NewQuestDialog(onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var stat by remember { mutableStateOf(Stat.DISCIPLINA) }
    var difficulty by remember { mutableStateOf(Difficulty.D) }
    var daily by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Nova quest", color = Sys.Blue) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("O que precisa ser feito?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("Atributo", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    Stat.entries.forEach { s -> Chip(s.label, stat == s) { stat = s } }
                }
                Spacer(Modifier.height(6.dp))
                Text("Dificuldade (define o XP)", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    Difficulty.entries.forEach { df ->
                        Chip("${df.label} · ${df.xp}", difficulty == df, color = Sys.Gold) { difficulty = df }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Repetir todo dia", color = Sys.Text)
                        Text("Entra na Missão Diária", color = Sys.Muted, fontSize = 12.sp)
                    }
                    Switch(checked = daily, onCheckedChange = { daily = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = { Game.addQuest(title, stat, difficulty, daily); onDismiss() }
            ) { Text("Criar", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}
