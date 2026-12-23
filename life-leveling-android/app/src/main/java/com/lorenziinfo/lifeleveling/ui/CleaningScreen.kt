package com.lorenziinfo.lifeleveling.ui

import com.lorenziinfo.lifeleveling.data.Templates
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.CleanTask
import com.lorenziinfo.lifeleveling.data.Defaults
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Stat
import com.lorenziinfo.lifeleveling.data.TimerPhase

@Composable
fun CleaningScreen(onOpenTimer: () -> Unit) {
    val d = Game.data
    var creating by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<CleanTask?>(null) }
    var cleanOptions by remember { mutableStateOf<CleanTask?>(null) }
    var editingClean by remember { mutableStateOf<CleanTask?>(null) }
    var quick by remember { mutableStateOf(false) }

    fun openTimerFor(label: String) {
        if (d.timer.phase == TimerPhase.PARADO) Game.setTimerLabel(label, Stat.DISCIPLINA)
        onOpenTimer()
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        QuickSetupButton(QuickSection.LIMPEZA)
        Spacer(Modifier.height(10.dp))
        // ----------------------------------------------------- dungeon
        val steps = d.dungeon
        val doneSteps = steps.count { it.done }
        val next = Game.nextDungeonStep()
        SystemPanel(title = "DUNGEON: RESGATE", accent = if (next == null) Sys.Green else Sys.Purple) {
            SectionHint("Tire a casa do caos na ordem certa. Cada etapa libera a próxima.")
            Text("Progresso: $doneSteps / ${steps.size}", color = Sys.Text)
            ProgressBar(doneSteps.toFloat() / steps.size, color = Sys.Purple)
            Spacer(Modifier.height(6.dp))
            steps.forEach { s ->
                val isNext = s.id == next?.id
                TaskRow(
                    title = "${s.id}. ${s.title}",
                    subtitle = if (isNext || s.done) s.tip else "~${s.blocks} bloco(s)",
                    done = s.done,
                    locked = !s.done && !isNext,
                    badge = "+${Game.dungeonStepXp(s)} XP",
                    onCheck = { Game.completeDungeonStep(s.id) }
                )
            }
            Spacer(Modifier.height(8.dp))
            if (next != null) {
                SysButton(
                    "⏱ Iniciar bloco: ${next.title}",
                    Modifier.fillMaxWidth(),
                    color = Sys.Purple,
                    filled = true
                ) { openTimerFor("Dungeon: ${next.title}") }
            } else {
                Text(
                    "Dungeon concluída ${d.dungeonClears} vez(es)! Agora é manter.",
                    color = Sys.Green, fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                SysButton("Reabrir a dungeon", Modifier.fillMaxWidth(), color = Sys.Muted) { Game.resetDungeon() }
            }
        }

        SysButton("⚡ Modo 15 minutos", Modifier.fillMaxWidth(), color = Sys.Gold, filled = true) { quick = true }
        SectionHint("Sem vontade de escolher? O Sistema sorteia as tarefas mais atrasadas que cabem em 15 minutos.")
        SysButton("⏱ Abrir timer de limpeza", Modifier.fillMaxWidth()) { openTimerFor("Limpeza") }

        // ------------------------------------------------------ cômodos
        val rooms = (Defaults.rooms + d.cleanTasks.map { it.room }).distinct()
        rooms.forEach { room ->
            val tasks = d.cleanTasks.filter { it.room == room }
            if (tasks.isEmpty()) return@forEach
            val overdue = tasks.count { Game.isOverdue(it) }
            val (stateText, stateColor) = when {
                overdue == 0 -> "Limpo" to Sys.Green
                overdue * 2 < tasks.size -> "Atenção" to Sys.Orange
                else -> "Sujo" to Sys.Red
            }
            SystemPanel(title = room.uppercase(), accent = stateColor) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Estado: $stateText", color = stateColor, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("$overdue pendente(s)", color = Sys.Muted, fontSize = 12.sp)
                }
                // feitas hoje vão para baixo: o que falta fica em cima
                tasks.sortedBy { Game.dueIn(it) ?: Int.MIN_VALUE }.sortedBy { it.lastDone == Game.today() }.forEach { t ->
                    val (sub, color) = taskStatus(t)
                    TaskRow(
                        title = t.title,
                        subtitle = sub,
                        subtitleColor = color,
                        done = t.lastDone == Game.today(),
                        badge = "+${Game.previewCleanXp(t)} XP",
                        onCheck = { Game.completeClean(t.id) },
                        onDelete = { cleanOptions = t },
                        actionIcon = "⋯"
                    )
                }
            }
        }

        SysButton("+ Nova tarefa de limpeza", Modifier.fillMaxWidth(), filled = true) { creating = true }
        SectionHint("Rotina de manutenção: 10 a 15 min por dia + 2 ou 3 blocos no sábado já seguram a casa.")
    }

    if (creating) NewCleanTaskDialog(onDismiss = { creating = false })
    if (quick) {
        val picked = remember { Game.quickClean(15) }
        AlertDialog(
            onDismissRequest = { quick = false },
            containerColor = Sys.PanelDark,
            title = { Text("⚡ Modo 15 minutos", color = Sys.Gold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (picked.isEmpty()) {
                        Text("Tudo em dia! Nenhuma tarefa atrasada.", color = Sys.Green)
                    } else {
                        Text("Missão relâmpago (~${picked.sumOf { Game.estimateMinutes(it) }} min):", color = Sys.Text)
                        Spacer(Modifier.height(6.dp))
                        picked.map { t -> Game.data.cleanTasks.find { it.id == t.id } ?: t }.sortedBy { it.lastDone == Game.today() }.forEach { cur ->
                            TaskRow(
                                title = cur.title,
                                subtitle = "${cur.room} · ~${Game.estimateMinutes(cur)} min",
                                done = cur.lastDone == Game.today(),
                                badge = "+${Game.previewCleanXp(cur)} XP",
                                onCheck = { Game.completeClean(cur.id) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (picked.isNotEmpty()) {
                    TextButton(onClick = {
                        if (d.timer.phase == TimerPhase.PARADO) {
                            Game.setTimerDurations(15, d.timer.breakMin)
                            Game.setTimerLabel("Modo 15 minutos", Stat.DISCIPLINA)
                        }
                        quick = false
                        onOpenTimer()
                    }) { Text("⏱ Timer de 15 min", color = Sys.Gold) }
                }
            },
            dismissButton = { TextButton(onClick = { quick = false }) { Text("Fechar", color = Sys.Muted) } }
        )
    }

    cleanOptions?.let { t ->
        AlertDialog(
            onDismissRequest = { cleanOptions = null },
            containerColor = Sys.PanelDark,
            title = { Text(t.title, color = Sys.Blue) },
            text = {
                Column {
                    SysButton("Editar", Modifier.fillMaxWidth()) { editingClean = t; cleanOptions = null }
                    Spacer(Modifier.height(8.dp))
                    SysButton("⧉ Duplicar", Modifier.fillMaxWidth()) { Game.duplicateCleanTask(t.id); Game.notify("Tarefa duplicada."); cleanOptions = null }
                    Spacer(Modifier.height(8.dp))
                    SysButton("Apagar", Modifier.fillMaxWidth(), color = Sys.Red) { toDelete = t; cleanOptions = null }
                }
            },
            confirmButton = { TextButton(onClick = { cleanOptions = null }) { Text("Fechar", color = Sys.Muted) } }
        )
    }
    editingClean?.let { t -> NewCleanTaskDialog(onDismiss = { editingClean = null }, task = t) }

    toDelete?.let { t ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            containerColor = Sys.PanelDark,
            title = { Text("Apagar tarefa?", color = Sys.Text) },
            text = { Text("${t.room}: ${t.title}", color = Sys.Muted) },
            confirmButton = { TextButton(onClick = { Game.deleteCleanTask(t.id); toDelete = null }) { Text("Apagar", color = Sys.Red) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar", color = Sys.Muted) } }
        )
    }
}

private fun taskStatus(t: CleanTask): Pair<String, Color> {
    val every = if (t.weekdays.isNotEmpty()) Game.weekdaysLabel(t.weekdays) else if (t.everyDays == 1) "todo dia" else "a cada ${t.everyDays} dias"
    if (t.lastDone == Game.today()) return "Feita hoje · $every" to Sys.Green
    val due = Game.dueIn(t) ?: return "Nunca feita · $every" to Sys.Red
    return when {
        due < 0 -> "Vencida há ${-due} dia(s) · $every" to Sys.Red
        due == 0 -> "Vence hoje · $every" to Sys.Orange
        else -> "Em dia, vence em $due dia(s) · $every" to Sys.Muted
    }
}

@Composable
private fun NewCleanTaskDialog(onDismiss: () -> Unit, task: CleanTask? = null) {
    val existingRooms = (Defaults.rooms + Game.data.cleanTasks.map { it.room }).distinct()
    var room by remember { mutableStateOf(task?.room ?: existingRooms.first()) }
    var customRoom by remember { mutableStateOf("") }
    var title by remember { mutableStateOf(task?.title ?: "") }
    var every by remember { mutableStateOf(task?.everyDays ?: 7) }
    var weekdays by remember { mutableStateOf(task?.weekdays?.toSet() ?: emptySet()) }
    var templates by remember { mutableStateOf(false) }
    if (templates) {
        CleanTemplatesDialog(onDismiss = { templates = false; onDismiss() })
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (task == null) "Nova tarefa" else "Editar tarefa", color = Sys.Blue) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (task == null) {
                    SysButton("📦 Modelos prontos", Modifier.fillMaxWidth(), color = Sys.Gold) { templates = true }
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tarefa (ex.: limpar o espelho)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("Cômodo", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    existingRooms.forEach { r -> Chip(r, room == r && customRoom.isBlank()) { room = r; customRoom = "" } }
                }
                OutlinedTextField(
                    value = customRoom,
                    onValueChange = { customRoom = it },
                    label = { Text("Ou um cômodo novo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("Dias fixos da semana (opcional)", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    Game.WEEKDAY_SHORT.forEachIndexed { i, w ->
                        Chip(w, (i + 1) in weekdays) { weekdays = if ((i + 1) in weekdays) weekdays - (i + 1) else weekdays + (i + 1) }
                    }
                }
                if (weekdays.isEmpty()) {
                    Stepper("Repetir a cada", every, if (every == 1) "dia" else "dias", min = 1, max = 90) { every = it }
                } else {
                    Text("Vence em: ${Game.weekdaysLabel(weekdays.toList())} (ex.: lixo na terça e sexta).", color = Sys.Muted, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    if (task == null) Game.addCleanTask(customRoom.ifBlank { room }, title, every, weekdays.toList())
                    else Game.editCleanTask(task.copy(room = customRoom.ifBlank { room }, title = title, everyDays = every, weekdays = weekdays.toList()))
                    onDismiss()
                }
            ) { Text(if (task == null) "Criar" else "Salvar", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}


/** Biblioteca de tarefas de casa prontas, por cômodo. Toque em + para adicionar (dá para adicionar várias). */
@Composable
private fun CleanTemplatesDialog(onDismiss: () -> Unit) {
    var cat by remember { mutableStateOf(0) }
    val existing = Game.data.cleanTasks.map { it.room to it.title.lowercase() }.toSet()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Modelos de tarefa", color = Sys.Gold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FlowChips {
                    Templates.cleaning.forEachIndexed { i, c -> Chip("${c.icon} ${c.name}", cat == i, color = Sys.Gold) { cat = i } }
                }
                Spacer(Modifier.height(6.dp))
                Templates.cleaning[cat].items.forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, color = Sys.Text, fontSize = 14.sp)
                            Text(if (t.everyDays == 1) "todo dia" else "a cada ${t.everyDays} dias", color = Sys.Muted, fontSize = 11.sp)
                        }
                        if ((t.room to t.title.lowercase()) in existing) Text("✓ já tem", color = Sys.Green, fontSize = 12.sp)
                        else SysButton("+", color = Sys.Gold) {
                            Game.addCleanTask(t.room, t.title, t.everyDays)
                            Game.notify("Tarefa adicionada: ${t.title}")
                        }
                    }
                }
                SectionHint("A frequência é uma sugestão: dá para mudar depois apagando e criando de novo.")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Pronto", color = Sys.Blue) } }
    )
}
