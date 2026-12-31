package com.lorenziinfo.lifeleveling.ui

import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Difficulty
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Quest
import com.lorenziinfo.lifeleveling.data.Stat
import com.lorenziinfo.lifeleveling.data.Templates

@Composable
fun QuestsScreen(onOpenTimer: () -> Unit) {
    val d = Game.data
    var creating by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Quest?>(null) }
    var uncheck by remember { mutableStateOf<Quest?>(null) }
    var options by remember { mutableStateOf<Quest?>(null) }
    var editing by remember { mutableStateOf<Quest?>(null) }
    var showDone by remember { mutableStateOf(false) }
    var newHabit by remember { mutableStateOf(false) }
    var goodEdit by remember { mutableStateOf<com.lorenziinfo.lifeleveling.data.GoodHabit?>(null) }
    var editHabits by remember { mutableStateOf(false) }

    val daily = Game.dailyToday(d)
    // diárias de outros dias da semana (ex.: lixo só terça e sexta)
    val otherDays = d.quests.filter { it.daily && !Game.activeOn(it) }
    val penalties = d.quests.filter { it.penalty && !Game.isDone(it) }
    val pending = d.quests.filter { !it.daily && !it.penalty && !Game.isDone(it) && !Game.isScheduled(it) }.sortedBy { it.dueDate ?: "9999" }
        .sortedBy { it.countDate == Game.today() && it.doneCount > 0 }
    val scheduled = d.quests.filter { Game.isScheduled(it) }.sortedBy { it.dueDate }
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
        QuickSetupButton(QuickSection.QUESTS)
        Spacer(Modifier.height(10.dp))
        if (penalties.isNotEmpty()) {
            SystemPanel(title = "PENALIDADE", accent = Sys.Red) {
                Text("Você falhou a Missão Diária. Cumpra a penalidade.", color = Sys.Red, fontSize = 13.sp)
                SectionHint("Enquanto ela não for cumprida, todo XP que você ganha cai pela metade.")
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
            // feitas vão para baixo: o que falta fica em cima
            daily.sortedBy { Game.isDone(it) }.forEach { q ->
                QuestRow(q, short = true, onUncheck = { uncheck = q }) { options = q }
            }
            if (otherDays.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("Em outros dias da semana:", color = Sys.Muted, fontSize = 12.sp)
                otherDays.forEach { q ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { options = q }.padding(vertical = 3.dp)) {
                        Text(q.title, color = Sys.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(Game.weekdaysLabel(q.weekdays), color = Sys.Blue, fontSize = 12.sp)
                    }
                }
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
                QuestRow(q, short = false, onUncheck = { uncheck = q }) { options = q }
            }
            if (scheduled.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Agendadas", color = Sys.Muted, fontSize = 12.sp)
                scheduled.forEach { q ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { options = q }.padding(vertical = 3.dp)) {
                        Text(q.title, color = Sys.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text((if (q.recur.isNotEmpty()) Game.recurLabel(q.recur) + " · " else "") + fmtDayBr(q.dueDate!!), color = Sys.Gold, fontSize = 12.sp)
                    }
                }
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
                        onCheck = {}, onDelete = { options = q }, actionIcon = "⋯",
                        onUncheck = { uncheck = q }
                    )
                }
            }
        }

        GoalsPanel(here = "QUESTS")

        SystemPanel(title = "HÁBITOS", accent = Sys.Green) {
            SectionHint("Pequenos hábitos do dia a dia. Toque em +1 cada vez que fizer: ganha XP, cristais e recupera um pouco de HP. Eles nunca somem da lista.")
            d.goodHabits.forEach { h ->
                val today = Game.habitCount(h)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(h.name, color = Sys.Text)
                        Text(
                            "+${h.difficulty.xp} XP · ${h.stat.label} · hoje ${today}x" + (if (today >= h.maxPerDay) " (XP no limite)" else "") + " · total ${h.total}",
                            color = if (today > 0) Sys.Green else Sys.Muted, fontSize = 12.sp
                        )
                    }
                    SysButton("+1", color = Sys.Green, filled = today == 0) { Game.doGoodHabit(h.id) }
                    Text(
                        "⋯", color = Sys.Muted, fontSize = 18.sp,
                        modifier = Modifier.clickable { goodEdit = h }.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            if (d.goodHabits.isEmpty()) SectionHint("Nenhum hábito ainda. Ex.: beber água, arrumar a cama, alongar.")
            Spacer(Modifier.height(6.dp))
            SysButton("+ Novo hábito", Modifier.fillMaxWidth(), color = Sys.Green) {
                goodEdit = com.lorenziinfo.lifeleveling.data.GoodHabit(0, "")
            }
        }

        SystemPanel(title = "HÁBITOS RUINS", accent = Sys.Red) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("HP ${d.hp}/${Game.MAX_HP}", color = Sys.Red, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(if (editHabits) "Concluir" else "Editar", color = Sys.Muted, fontSize = 13.sp, modifier = Modifier.clickable { editHabits = !editHabits }.padding(6.dp))
            }
            ProgressBar(d.hp / Game.MAX_HP.toFloat(), color = Sys.Red)
            SectionHint("Seja honesto: marque quando cair num hábito ruim. Cumprir missões recupera HP. Se zerar, vem penalidade.")
            d.badHabits.forEach { h ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(h.name, color = Sys.Text)
                        Text("-${h.damage} HP", color = Sys.Red, fontSize = 12.sp)
                    }
                    if (editHabits) {
                        SysButton("Apagar", color = Sys.Muted) { Game.deleteBadHabit(h.id) }
                    } else {
                        SysButton("Caí", color = Sys.Red) { Game.registerBadHabit(h.id) }
                    }
                }
            }
            if (editHabits) {
                Spacer(Modifier.height(6.dp))
                SysButton("+ Novo hábito ruim", Modifier.fillMaxWidth(), color = Sys.Red) { newHabit = true }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SysButton("+ Nova quest", Modifier.weight(1f), filled = true) { creating = true }
            SysButton("⏱ Timer", Modifier.weight(1f)) { onOpenTimer() }
        }
        SectionHint("Toque em ⋯ numa quest para editar, duplicar ou apagar.")
        SectionHint("Dica: quests grandes travam. Quebre em pedaços que caibam num bloco de 25 minutos.")
        SectionHint("Mantenha a Missão Diária curta: 3 itens que você cumpre valem mais que 5 que você abandona.")
    }

    if (creating) QuestDialog(null, onDismiss = { creating = false })
    editing?.let { q -> QuestDialog(q, onDismiss = { editing = null }) }
    options?.let { q ->
        AlertDialog(
            onDismissRequest = { options = null },
            containerColor = Sys.PanelDark,
            title = { Text(q.title, color = Sys.Text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (Game.canUncheck(q)) SysButton("↺ Desmarcar (marquei por engano)", Modifier.fillMaxWidth(), color = Sys.Orange) { uncheck = q; options = null }
                    SysButton("✎ Editar", Modifier.fillMaxWidth()) { editing = q; options = null }
                    SysButton("⧉ Duplicar", Modifier.fillMaxWidth()) {
                        Game.duplicateQuest(q.id); Game.notify("Quest duplicada."); options = null
                    }
                    SysButton("✕ Apagar", Modifier.fillMaxWidth(), color = Sys.Red) { toDelete = q; options = null }
                    if (q.times <= 1 && !q.penalty) SectionHint("Precisa fazer várias vezes? Em Editar, use \"Quantas vezes\" (ex.: encher a garrafa 4x) em vez de duplicar.")
                }
            },
            confirmButton = { TextButton(onClick = { options = null }) { Text("Fechar", color = Sys.Muted) } }
        )
    }
    if (newHabit) NewHabitDialog(onDismiss = { newHabit = false })
    goodEdit?.let { h -> GoodHabitDialog(h, onDismiss = { goodEdit = null }) }

    uncheck?.let { q ->
        AlertDialog(
            onDismissRequest = { uncheck = null },
            containerColor = Sys.PanelDark,
            title = { Text("Desmarcar quest?", color = Sys.Orange) },
            text = {
                Text(
                    "\"${q.title}\" volta a ficar pendente e o XP e os cristais que ela deu hoje são devolvidos" +
                        if (q.daily && Game.data.lastDailyClear == Game.today()) ". O bônus da Missão Diária de hoje também volta." else ".",
                    color = Sys.Text
                )
            },
            confirmButton = { TextButton(onClick = { Game.uncheckQuest(q.id); uncheck = null }) { Text("Desmarcar", color = Sys.Orange) } },
            dismissButton = { TextButton(onClick = { uncheck = null }) { Text("Cancelar", color = Sys.Muted) } }
        )
    }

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

/** Linha de quest: mostra o contador quando ela repete (ex.: 2/4) e o menu ⋯. */
@Composable
private fun QuestRow(q: Quest, short: Boolean, onUncheck: (() -> Unit)? = null, onMore: () -> Unit) {
    val count = Game.questCount(q)
    var base = if (short) "${q.stat.short} · Rank ${q.difficulty.label}" else "${q.stat.label} · Rank ${q.difficulty.label}"
    if (q.daily && q.weekdays.isNotEmpty()) base += " · " + Game.weekdaysLabel(q.weekdays)
    if (q.recur.isNotEmpty()) base += " · " + Game.recurLabel(q.recur)
    if (!q.daily && q.dueDate != null) base += if (Game.isLate(q)) " · ATRASADA (${fmtDayBr(q.dueDate)})" else " · para ${fmtDayBr(q.dueDate)}"
    linkLabel(q)?.let { base += " · $it" }
    if (q.time.isNotEmpty()) base += " · ⏰ ${q.time}"
    TaskRow(
        title = if (q.times > 1) "${q.title}  ($count/${q.times})" else q.title,
        subtitle = if (q.times > 1) "$base · toque a cada vez" else base,
        done = Game.isDone(q),
        badge = "+${q.difficulty.xp} XP",
        onCheck = { Game.completeQuest(q.id) },
        onDelete = onMore,
        actionIcon = "⋯",
        onUncheck = if (Game.canUncheck(q)) onUncheck else null
    )
    if (q.times > 1 && !Game.isDone(q)) {
        ProgressBar(count.toFloat() / q.times, height = 4, color = Sys.Blue)
    }
}

/** "treino Peito e tríceps", "exercício Flexão": de onde a quest se conclui sozinha. */
private fun linkLabel(q: Quest): String? {
    val plan = Game.data.plans.find { it.id == q.planId }
    return when {
        q.exercise.isNotBlank() -> "🏋 ${q.exercise}"
        plan != null -> "🏋 ${plan.name}"
        else -> null
    }
}

/** Criar (quest = null) ou editar uma quest. */
@Composable
private fun QuestDialog(quest: Quest?, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf(quest?.title ?: "") }
    var stat by remember { mutableStateOf(quest?.stat ?: Stat.DISCIPLINA) }
    var difficulty by remember { mutableStateOf(quest?.difficulty ?: Difficulty.D) }
    var daily by remember { mutableStateOf(quest?.daily ?: false) }
    var times by remember { mutableStateOf(quest?.times ?: 1) }
    var templates by remember { mutableStateOf(false) }
    var weekdays by remember { mutableStateOf(quest?.weekdays?.toSet() ?: emptySet()) }
    var recur by remember { mutableStateOf(quest?.recur ?: "") }
    var due by remember { mutableStateOf(quest?.dueDate?.let { isoToDateDigits(it) } ?: "") }
    var planId by remember { mutableStateOf(quest?.planId) }
    var exercise by remember { mutableStateOf(quest?.exercise ?: "") }
    var timeDigits by remember { mutableStateOf(quest?.time?.replace(":", "") ?: "") }
    val time = digitsToTime(timeDigits)
    val timeOk = timeDigits.isEmpty() || time.isNotEmpty()
    val dueDate = dateDigitsToDate(due)
    val dueOk = due.isEmpty() || dueDate != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (quest == null) "Nova quest" else "Editar quest", color = Sys.Blue) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (quest == null) {
                    SysButton("📦 Modelos prontos", Modifier.fillMaxWidth(), color = Sys.Gold) { templates = true }
                    Spacer(Modifier.height(10.dp))
                }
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
                Stepper("Quantas vezes", times, "x", min = 1, max = 20) { times = it }
                Text(
                    if (times > 1) "Cada vez vale +${difficulty.xp} XP (total ${difficulty.xp * times} XP). Conclui na ${times}ª."
                    else "Para tarefas que se repetem no dia, como encher a garrafa de água.",
                    color = Sys.Muted, fontSize = 12.sp
                )
                val plans = Game.data.plans
                if (plans.isNotEmpty() && quest?.penalty != true) {
                    Spacer(Modifier.height(6.dp))
                    Text("Ligar a um treino (opcional)", color = Sys.Muted, fontSize = 12.sp)
                    FlowChips {
                        Chip("Nenhum", planId == null && exercise.isBlank()) { planId = null; exercise = "" }
                        plans.forEach { p -> Chip(p.name, planId == p.id, color = Sys.Purple) { planId = p.id; exercise = "" } }
                    }
                    val plan = plans.find { it.id == planId }
                    if (plan != null && plan.exercises.isNotEmpty()) {
                        Text("Conclui quando eu fizer", color = Sys.Muted, fontSize = 12.sp)
                        FlowChips {
                            Chip("O treino inteiro", exercise.isBlank(), color = Sys.Purple) { exercise = "" }
                            plan.exercises.forEach { e -> Chip(e.name, exercise.equals(e.name, true), color = Sys.Purple) { exercise = e.name } }
                        }
                    }
                    if (plan != null) Text(
                        if (exercise.isBlank()) "Registrar \"${plan.name}\" conclui esta quest sozinha."
                        else "Marcar \"$exercise\" no treino (ou registrar uma série dele) conclui esta quest sozinha.",
                        color = Sys.Muted, fontSize = 12.sp
                    )
                }
                Spacer(Modifier.height(6.dp))
                TimeField(timeDigits, "Horário na Agenda (opcional) hh:mm") { timeDigits = it }
                Text(
                    if (timeDigits.isEmpty()) "Sem horário, a Agenda sugere um horário livre." else "Aparece na Agenda neste horário.",
                    color = Sys.Muted, fontSize = 12.sp
                )
                if (quest?.penalty != true) {
                    Spacer(Modifier.height(6.dp))
                    Text("Frequência", color = Sys.Muted, fontSize = 12.sp)
                    FlowChips {
                        listOf("" to "Uma vez", "DIARIA" to "Todo dia", "SEMANAL" to "Semanal", "MENSAL" to "Mensal", "ANUAL" to "Anual").forEach { (k, l) ->
                            val on = if (k == "DIARIA") daily else !daily && recur == k
                            Chip(l, on, color = Sys.Blue) {
                                if (k == "DIARIA") { daily = true; recur = "" } else { daily = false; recur = k }
                                if (k in Game.RECURS && due.isEmpty()) due = isoToDateDigits(java.time.LocalDate.now().toString())
                            }
                        }
                    }
                    if (daily) {
                        Spacer(Modifier.height(6.dp))
                        Text("Dias da semana (nenhum marcado = todo dia)", color = Sys.Muted, fontSize = 12.sp)
                        FlowChips {
                            Game.WEEKDAY_SHORT.forEachIndexed { i, w ->
                                Chip(w, (i + 1) in weekdays) { weekdays = if ((i + 1) in weekdays) weekdays - (i + 1) else weekdays + (i + 1) }
                            }
                        }
                        Text("Ex.: levar o lixo só na terça e na sexta. Nos outros dias ela não conta na Missão Diária.", color = Sys.Muted, fontSize = 12.sp)
                    } else {
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = due, onValueChange = { due = it.filter(Char::isDigit).take(8) },
                            label = { Text(if (recur.isEmpty()) "Para o dia (opcional) dd/mm/aaaa" else "Próxima vez em (dd/mm/aaaa)") }, singleLine = true,
                            visualTransformation = DateMask(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = !dueOk && due.length == 8,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            when (recur) {
                                "SEMANAL" -> "Aparece nesse dia e, ao concluir, volta na semana seguinte (mesmo dia da semana)."
                                "MENSAL" -> "Aparece nesse dia e, ao concluir, volta no mês seguinte (ex.: pagar o aluguel todo dia 10)."
                                "ANUAL" -> "Aparece nesse dia e, ao concluir, volta no ano seguinte (ex.: renovar documento, IPVA)."
                                else -> "Com data, a quest fica em \"Agendadas\" e só aparece a partir desse dia."
                            },
                            color = Sys.Muted, fontSize = 12.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && dueOk && timeOk && (recur.isEmpty() || daily || dueDate != null),
                onClick = {
                    val days = weekdays.toList()
                    val dueIso = if (daily) null else dueDate?.toString()
                    val r = if (daily) "" else recur
                    if (quest == null) Game.addQuest(title, stat, difficulty, daily, times, days, dueIso, r, planId = planId, exercise = exercise, time = time)
                    else Game.editQuest(quest.copy(title = title, stat = stat, difficulty = difficulty, daily = daily, times = times, weekdays = days, dueDate = dueIso, recur = r, planId = planId, exercise = exercise, time = time))
                    onDismiss()
                }
            ) { Text(if (quest == null) "Criar" else "Salvar", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )

    if (templates) QuestTemplatesDialog(onDismiss = { templates = false; onDismiss() })
}

/** Biblioteca de quests prontas: toque para adicionar (dá para adicionar várias). */
@Composable
private fun QuestTemplatesDialog(onDismiss: () -> Unit) {
    var cat by remember { mutableStateOf(0) }
    val existing = Game.data.quests.map { it.title }.toSet()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Modelos de quest", color = Sys.Gold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FlowChips {
                    Templates.quests.forEachIndexed { i, c -> Chip("${c.icon} ${c.name}", cat == i, color = Sys.Gold) { cat = i } }
                }
                Spacer(Modifier.height(6.dp))
                Templates.quests[cat].items.forEach { t ->
                    val added = t.title in existing
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(if (t.times > 1) "${t.title} (${t.times}x)" else t.title, color = Sys.Text, fontSize = 14.sp)
                            Text(
                                "${t.stat.short} · Rank ${t.difficulty.label} · sugestão: " + (if (t.daily) "diária" else "única"),
                                color = Sys.Muted, fontSize = 11.sp
                            )
                        }
                        if (added) Text("✓ já tem", color = Sys.Green, fontSize = 12.sp)
                        else {
                            // A pessoa escolhe: missão única (some depois de feita) ou diária (volta todo dia).
                            SysButton("Única", color = Sys.Gold, filled = !t.daily) {
                                Game.addQuest(t.title, t.stat, t.difficulty, false, t.times)
                                Game.notify("Quest única adicionada: ${t.title}")
                            }
                            Spacer(Modifier.width(6.dp))
                            SysButton("Diária", color = Sys.Blue, filled = t.daily) {
                                Game.addQuest(t.title, t.stat, t.difficulty, true, t.times)
                                Game.notify("Missão diária adicionada: ${t.title}")
                            }
                        }
                    }
                }
                SectionHint("Única: aparece uma vez e sai da lista quando você conclui. Diária: volta todo dia nas Missões diárias. O botão aceso é a sugestão. Depois dá para ajustar em ⋯ na quest.")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Pronto", color = Sys.Blue) } }
    )
}

@Composable
private fun GoodHabitDialog(habit: com.lorenziinfo.lifeleveling.data.GoodHabit, onDismiss: () -> Unit) {
    val isNew = habit.id == 0L
    var name by remember { mutableStateOf(habit.name) }
    var stat by remember { mutableStateOf(habit.stat) }
    var difficulty by remember { mutableStateOf(habit.difficulty) }
    var max by remember { mutableStateOf(habit.maxPerDay) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (isNew) "Novo hábito" else "Editar hábito", color = Sys.Green) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("Hábito (ex.: bebi um copo de água)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Atributo", color = Sys.Muted, fontSize = 12.sp)
                FlowChips { Stat.entries.forEach { s -> Chip(s.label, stat == s) { stat = s } } }
                Spacer(Modifier.height(6.dp))
                Text("Dificuldade (XP por toque)", color = Sys.Muted, fontSize = 12.sp)
                FlowChips { Difficulty.entries.forEach { df -> Chip("${df.label} · ${df.xp}", difficulty == df, color = Sys.Gold) { difficulty = df } } }
                Spacer(Modifier.height(6.dp))
                Stepper("XP até quantas vezes por dia", max, "x", min = 1, max = 20) { max = it }
                SectionHint("Depois disso o toque ainda conta, mas sem XP. Assim não vira farm.")
                if (!isNew) SectionHint("Feito ${habit.total}x no total.")
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                Game.saveGoodHabit(habit.copy(name = name.trim(), stat = stat, difficulty = difficulty, maxPerDay = max)); onDismiss()
            }) { Text("Salvar", color = Sys.Green) }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = { Game.deleteGoodHabit(habit.id); onDismiss() }) { Text("Apagar", color = Sys.Red) }
                TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) }
            }
        }
    )
}

@Composable
private fun NewHabitDialog(onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var damage by remember { mutableStateOf(10) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Novo hábito ruim", color = Sys.Red) },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Ex.: comi besteira de madrugada") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Stepper("Dano", damage, "HP", min = 5, max = 50, step = 5) { damage = it }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                Game.saveBadHabit(com.lorenziinfo.lifeleveling.data.BadHabit(0, name.trim(), damage)); onDismiss()
            }) { Text("Criar", color = Sys.Red) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}


/** "2026-12-25" -> "25/12". */
fun fmtDayBr(iso: String): String = runCatching { java.time.LocalDate.parse(iso).let { "%02d/%02d".format(it.dayOfMonth, it.monthValue) } }.getOrDefault(iso)
