package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.AgendaEntry
import com.lorenziinfo.lifeleveling.data.Appointment
import com.lorenziinfo.lifeleveling.data.DAY_OFFS_PER_MONTH
import com.lorenziinfo.lifeleveling.data.FIXED_KINDS
import com.lorenziinfo.lifeleveling.data.dayOffsInMonth
import com.lorenziinfo.lifeleveling.data.isDayOff
import com.lorenziinfo.lifeleveling.data.toggleDayOff
import com.lorenziinfo.lifeleveling.data.FixedBlock
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.RAID_MISS_HP
import com.lorenziinfo.lifeleveling.data.RAID_TOLERANCE
import com.lorenziinfo.lifeleveling.data.abandonRaid
import com.lorenziinfo.lifeleveling.data.agendaFor
import com.lorenziinfo.lifeleveling.data.agendaNow
import com.lorenziinfo.lifeleveling.data.completeAppointment
import com.lorenziinfo.lifeleveling.data.deleteAppointment
import com.lorenziinfo.lifeleveling.data.deleteFixedBlock
import com.lorenziinfo.lifeleveling.data.fixedKindLabel
import com.lorenziinfo.lifeleveling.data.fmtMin
import com.lorenziinfo.lifeleveling.data.raidToday
import com.lorenziinfo.lifeleveling.data.saveAppointment
import com.lorenziinfo.lifeleveling.data.saveFixedBlock
import com.lorenziinfo.lifeleveling.data.startRaid
import java.time.LocalDate

/** Modelos de horário fixo (genéricos; o Jogador ajusta os horários dele). */
private val FIXED_MODELS = listOf(
    FixedBlock(0, "Sono", "23:00", "07:00", emptyList(), "SONO"),
    FixedBlock(0, "Trabalho", "08:00", "18:00", listOf(1, 2, 3, 4, 5), "TRABALHO"),
    FixedBlock(0, "Trajeto", "07:00", "08:00", listOf(1, 2, 3, 4, 5), "TRAJETO"),
    FixedBlock(0, "Almoço", "12:00", "13:00", emptyList(), "REFEICAO")
)

private fun dayLabel(date: LocalDate): String {
    val today = agendaNow().toLocalDate()
    val wd = Game.WEEKDAY_SHORT[date.dayOfWeek.value - 1].lowercase()
    val dm = "%02d/%02d".format(date.dayOfMonth, date.monthValue)
    return when (date) {
        today -> "Hoje · $wd $dm"
        today.plusDays(1) -> "Amanhã · $wd $dm"
        else -> "$wd $dm"
    }
}

@Composable
fun AgendaScreen() {
    val d = Game.data
    var day by remember { mutableStateOf(agendaNow().toLocalDate()) }
    var editAppt by remember { mutableStateOf<Appointment?>(null) }
    var editBlock by remember { mutableStateOf<FixedBlock?>(null) }
    var timeFor by remember { mutableStateOf<Long?>(null) }
    var askAbandon by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf("DIA") }
    @Suppress("UNUSED_VARIABLE") val tick = Game.now / 30_000 // redesenha a cada 30 s (horário atual e raid)
    val now = agendaNow()
    val isToday = day == now.toLocalDate()
    val nowMin = now.hour * 60 + now.minute
    val entries = Game.agendaFor(d, day, now)
    val raid = Game.raidToday(d)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        // ---------------------------------------------------------- dia / semana / mês
        FlowChips {
            listOf("DIA" to "Dia", "SEMANA" to "Semana", "MES" to "Mês").forEach { (k, label) -> Chip(label, view == k, color = Sys.Blue) { view = k } }
        }
        val weekStart = day.minusDays((day.dayOfWeek.value - 1).toLong())
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            SmallSquareButton("◀") {
                day = when (view) { "SEMANA" -> day.minusWeeks(1); "MES" -> day.minusMonths(1).withDayOfMonth(1); else -> day.minusDays(1) }
            }
            Text(
                when (view) {
                    "SEMANA" -> "Semana de ${"%02d/%02d".format(weekStart.dayOfMonth, weekStart.monthValue)} a ${weekStart.plusDays(6).let { "%02d/%02d".format(it.dayOfMonth, it.monthValue) }}"
                    "MES" -> day.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale("pt", "BR")).replaceFirstChar { it.uppercase() } + " de ${day.year}"
                    else -> dayLabel(day)
                },
                color = Sys.Text, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            SmallSquareButton("▶") {
                day = when (view) { "SEMANA" -> day.plusWeeks(1); "MES" -> day.plusMonths(1).withDayOfMonth(1); else -> day.plusDays(1) }
            }
        }
        if (!isToday) SysButton("Voltar para hoje", Modifier.fillMaxWidth().padding(top = 6.dp), color = Sys.Blue) { day = now.toLocalDate() }
        Spacer(Modifier.height(10.dp))

        if (view == "SEMANA") WeekView(d, weekStart, now) { day = it; view = "DIA" }
        if (view == "MES") MonthView(d, day, now) { day = it; view = "DIA" }

        if (view == "DIA") {
        val off = Game.isDayOff(day.toString(), d)
        // ---------------------------------------------------------- folga
        if (off || day >= now.toLocalDate()) SystemPanel(title = if (off) "🏖 FOLGA" else "FOLGA", accent = Sys.Green) {
            if (off) SectionHint("Dia de folga: a Missão Diária não cobra penalidade e a sequência continua. Sem Modo Raid neste dia.")
            else SectionHint("Vai precisar de um dia livre? Marque folga: a Missão Diária não cobra penalidade e a sequência continua. Até $DAY_OFFS_PER_MONTH por mês (${Game.dayOffsInMonth(day.toString().take(7), d)} usadas neste mês).")
            if (day >= now.toLocalDate()) SysButton(if (off) "Desmarcar folga" else "🏖 Marcar folga neste dia", Modifier.fillMaxWidth(), color = Sys.Green, filled = !off) { Game.toggleDayOff(day.toString()) }
        }

        // ---------------------------------------------------------- raid
        if (isToday && !off) SystemPanel(title = "MODO RAID", accent = Sys.Red) {
            when {
                raid == null -> {
                    SectionHint(
                        "Siga a agenda de hoje à risca. Cada item feito até $RAID_TOLERANCE min do horário dá +50% de XP. " +
                            "Item que passar do horário sem ser feito: -$RAID_MISS_HP HP. Fechou tudo no horário: bônus de Raid completa."
                    )
                    val targets = entries.count { it.kind != "FIXO" && !it.done && it.start >= 0 && it.start + RAID_TOLERANCE >= nowMin }
                    SysButton(
                        if (targets > 0) "⚔ Iniciar Raid ($targets alvos)" else "⚔ Iniciar Raid", Modifier.fillMaxWidth(),
                        color = Sys.Red, filled = true, enabled = targets > 0
                    ) { Game.startRaid() }
                    if (targets == 0) SectionHint("Nada para fazer hoje ainda. Adicione quests ou compromissos.")
                }
                else -> {
                    val ok = raid.items.count { it.status == "FEITO" }
                    val left = raid.items.count { it.status == "PENDENTE" }
                    Text(
                        if (raid.finished) (if (ok == raid.items.size) "⚔ RAID COMPLETA! +${raid.bonusXp} XP de bônus." else "Raid encerrado: $ok de ${raid.items.size} no horário.")
                        else "⚔ Raid em andamento: $ok de ${raid.items.size} no horário · faltam $left",
                        color = if (raid.finished && ok == raid.items.size) Sys.Gold else Sys.Red, fontWeight = FontWeight.Bold
                    )
                    ProgressBar(ok.toFloat() / raid.items.size.coerceAtLeast(1), color = Sys.Red, height = 6)
                    raid.items.forEach { item ->
                        val (icon, color) = when (item.status) {
                            "FEITO" -> "✓" to Sys.Green
                            "FORA" -> "◐" to Sys.Gold
                            "PERDIDO" -> "✕" to Sys.Red
                            else -> "○" to Sys.Text
                        }
                        Text("$icon ${item.time}  ${item.title}", color = color, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
                    }
                    if (!raid.finished) {
                        SectionHint("✓ no horário · ◐ fora do horário (sem bônus) · ✕ perdido (-$RAID_MISS_HP HP)")
                        SysButton("Desistir do raid", Modifier.fillMaxWidth(), color = Sys.Muted) { askAbandon = true }
                    } else SectionHint("Amanhã tem outro raid. Raids completos: ${d.raidWins}.")
                }
            }
        }

        // ---------------------------------------------------------- linha do tempo
        SystemPanel(title = "AGENDA", accent = Sys.Blue) {
            if (d.fixedBlocks.isEmpty()) SectionHint("Cadastre seus horários fixos (sono, trabalho, trajeto) lá embaixo. Assim a Agenda sugere as quests só nos horários livres.")
            if (entries.isEmpty()) SectionHint("Nada marcado para este dia.")
            entries.forEach { e -> AgendaRow(e, isToday, nowMin, onTime = { timeFor = e.refId }, onAppt = { editAppt = d.appointments.find { a -> a.id == e.refId } }) }
            if (entries.any { it.suggested }) SectionHint("\"sugestão\": horário livre escolhido pela Agenda. Toque em ⏰ para marcar o seu.")
            Spacer(Modifier.height(6.dp))
            SysButton("+ Compromisso", Modifier.fillMaxWidth(), color = Sys.Blue) {
                editAppt = Appointment(0, day.toString(), "", "")
            }
        }

        }

        // ---------------------------------------------------------- horários fixos
        SystemPanel(title = "HORÁRIOS FIXOS", accent = Sys.Purple) {
            SectionHint("Sua rotina que não muda: sono, trabalho, trajeto, refeições. A Agenda não sugere quests por cima deles.")
            d.fixedBlocks.forEach { b ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(b.name, color = Sys.Text)
                        Text("${b.start}–${b.end} · ${Game.weekdaysLabel(b.weekdays)} · ${fixedKindLabel(b.kind)}", color = Sys.Muted, fontSize = 12.sp)
                    }
                    Text("⋯", color = Sys.Muted, fontSize = 18.sp, modifier = Modifier.clickableSfx { editBlock = b }.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
            Text("Modelos", color = Sys.Muted, fontSize = 12.sp)
            FlowChips { FIXED_MODELS.forEach { m -> Chip("${m.name} ${m.start}–${m.end}", false, color = Sys.Purple) { editBlock = m } } }
            SysButton("+ Horário fixo", Modifier.fillMaxWidth(), color = Sys.Purple) { editBlock = FixedBlock(0, "", "", "") }
        }
        Spacer(Modifier.height(80.dp))
    }

    editAppt?.let { a -> AppointmentDialog(a) { editAppt = null } }
    editBlock?.let { b -> FixedBlockDialog(b) { editBlock = null } }
    timeFor?.let { id -> d.quests.find { it.id == id }?.let { q -> QuestTimeDialog(q, entries.find { it.key == "Q$id" }) { timeFor = null } } }
    if (askAbandon) AlertDialog(
        onDismissRequest = { askAbandon = false },
        containerColor = Sys.PanelDark,
        title = { Text("Desistir do raid?", color = Sys.Text) },
        text = { Text("O que ainda falta conta como perdido: -$RAID_MISS_HP HP por item.", color = Sys.Muted) },
        confirmButton = { TextButton(onClick = { Game.abandonRaid(); askAbandon = false }) { Text("Desistir", color = Sys.Red) } },
        dismissButton = { TextButton(onClick = { askAbandon = false }) { Text("Continuar o raid", color = Sys.Muted) } }
    )
}

/** Semana de segunda a domingo: os itens de cada dia (sem os horários fixos). Tocar no dia abre a visão Dia. */
@Composable
private fun WeekView(d: com.lorenziinfo.lifeleveling.data.GameData, start: LocalDate, now: java.time.LocalDateTime, onOpen: (LocalDate) -> Unit) {
    SystemPanel(title = "SEMANA", accent = Sys.Blue) {
        (0..6).forEach { i ->
            val date = start.plusDays(i.toLong())
            val items = Game.agendaFor(d, date, now).filter { it.kind != "FIXO" }
            val off = Game.isDayOff(date.toString(), d)
            val isToday = date == now.toLocalDate()
            Column(Modifier.fillMaxWidth().clickableSfx { onOpen(date) }.padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        Game.WEEKDAY_SHORT[i] + " " + "%02d/%02d".format(date.dayOfMonth, date.monthValue),
                        color = if (isToday) Sys.Blue else Sys.Text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                    )
                    if (off) Text("🏖 folga", color = Sys.Green, fontSize = 12.sp)
                    Text("  ${items.size} ›", color = Sys.Muted, fontSize = 12.sp)
                }
                items.take(4).forEach { e ->
                    Text(
                        (if (e.start < 0) "--:--" else fmtMin(e.start)) + "  " + (if (e.done) "✓ " else "") + e.title,
                        color = if (e.kind == "COMPROMISSO") Sys.Gold else if (e.done) Sys.Muted else Sys.Text, fontSize = 13.sp
                    )
                }
                if (items.size > 4) Text("+ ${items.size - 4} item(ns)", color = Sys.Muted, fontSize = 12.sp)
                if (items.isEmpty()) Text("Nada marcado", color = Sys.Muted, fontSize = 12.sp)
            }
        }
    }
}

/** Calendário do mês: ● dourado = compromisso, ● azul = quest com data (não diária), 🏖 = folga. Tocar no dia abre a visão Dia. */
@Composable
private fun MonthView(d: com.lorenziinfo.lifeleveling.data.GameData, ref: LocalDate, now: java.time.LocalDateTime, onOpen: (LocalDate) -> Unit) {
    val first = ref.withDayOfMonth(1)
    val lead = first.dayOfWeek.value - 1
    val days = first.lengthOfMonth()
    SystemPanel(title = "MÊS", accent = Sys.Blue) {
        Row { Game.WEEKDAY_SHORT.forEach { w -> Text(w, color = Sys.Muted, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center) } }
        val cells = lead + days
        (0 until (cells + 6) / 7).forEach { row ->
            Row {
                (0..6).forEach { col ->
                    val n = row * 7 + col - lead + 1
                    if (n < 1 || n > days) Spacer(Modifier.weight(1f).height(48.dp))
                    else {
                        val date = first.withDayOfMonth(n)
                        val items = Game.agendaFor(d, date, now).filter { it.kind != "FIXO" }
                        val appts = items.count { it.kind == "COMPROMISSO" }
                        val quests = items.count { e -> e.kind == "QUEST" && d.quests.find { it.id == e.refId }?.daily != true }
                        val off = Game.isDayOff(date.toString(), d)
                        val isToday = date == now.toLocalDate()
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f).height(48.dp).clickableSfx { onOpen(date) }
                                .semantics { contentDescription = "Dia $n: $appts compromisso(s), $quests quest(s)" + if (off) ", folga" else "" }
                        ) {
                            Text("$n", color = if (isToday) Sys.Blue else Sys.Text, fontWeight = if (isToday) FontWeight.Black else FontWeight.Normal, fontSize = 14.sp)
                            Row {
                                if (off) Text("🏖", fontSize = 10.sp)
                                if (appts > 0) Text("●", color = Sys.Gold, fontSize = 10.sp)
                                if (quests > 0) Text("●", color = Sys.Blue, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
        Row {
            Text("● ", color = Sys.Gold, fontSize = 12.sp); Text("compromisso  ", color = Sys.Muted, fontSize = 12.sp)
            Text("● ", color = Sys.Blue, fontSize = 12.sp); Text("quest com data  ", color = Sys.Muted, fontSize = 12.sp)
            Text("🏖 folga", color = Sys.Muted, fontSize = 12.sp)
        }
        SectionHint("As diárias ficam no Dia e na Semana. Toque num dia para abrir.")
    }
}

@Composable
private fun AgendaRow(e: AgendaEntry, isToday: Boolean, nowMin: Int, onTime: () -> Unit, onAppt: () -> Unit) {
    val past = isToday && e.end in 0 until nowMin
    val color = when {
        e.done -> Sys.Muted
        e.kind == "FIXO" -> Sys.Purple
        e.kind == "COMPROMISSO" -> Sys.Gold
        else -> Sys.Text
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            if (e.start < 0) "--:--" else fmtMin(e.start), color = if (e.kind == "FIXO") Sys.Purple else Sys.Blue,
            fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(52.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(
                (if (e.done) "✓ " else "") + e.title, color = if (past && !e.done && e.kind != "FIXO") Sys.Red else color,
                textDecoration = if (e.done) TextDecoration.LineThrough else null
            )
            val sub = when (e.kind) {
                "FIXO" -> "${fixedKindLabel(e.fixedKind)} · até ${fmtMin(e.end % 1440)}"
                "COMPROMISSO" -> "Compromisso · até ${fmtMin(e.end % 1440)}"
                else -> if (e.start < 0) "Quest · sem horário livre hoje" else "Quest" + if (e.suggested) " · sugestão" else ""
            }
            Text(sub, color = Sys.Muted, fontSize = 12.sp)
        }
        if (e.kind == "QUEST") {
            Text("⏰", fontSize = 16.sp, modifier = Modifier.clickableSfx(onTime).semantics { contentDescription = "Horário de ${e.title}" }.padding(6.dp))
            if (isToday && !e.done) SysButton("✓", color = Sys.Green) { Game.completeQuest(e.refId) }
        }
        if (e.kind == "COMPROMISSO") {
            Text("⋯", color = Sys.Muted, fontSize = 18.sp, modifier = Modifier.clickableSfx(onAppt).padding(6.dp))
            if (isToday && !e.done) SysButton("✓", color = Sys.Green) { Game.completeAppointment(e.refId) }
        }
    }
}

@Composable
private fun QuestTimeDialog(q: com.lorenziinfo.lifeleveling.data.Quest, entry: AgendaEntry?, onDismiss: () -> Unit) {
    var digits by remember { mutableStateOf(q.time.replace(":", "").ifEmpty { entry?.takeIf { it.start >= 0 }?.let { fmtMin(it.start).replace(":", "") } ?: "" }) }
    val time = digitsToTime(digits)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Horário: ${q.title}", color = Sys.Blue) },
        text = {
            Column {
                TimeField(digits, "Horário hh:mm") { digits = it }
                SectionHint("Fica marcado na quest e aparece na Agenda todo dia em que ela valer.")
            }
        },
        confirmButton = {
            TextButton(enabled = time.isNotEmpty(), onClick = { Game.editQuest(q.copy(time = time)); onDismiss() }) { Text("Salvar", color = Sys.Blue) }
        },
        dismissButton = {
            Row {
                if (q.time.isNotEmpty()) TextButton(onClick = { Game.editQuest(q.copy(time = "")); onDismiss() }) { Text("Tirar horário", color = Sys.Red) }
                TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) }
            }
        }
    )
}

@Composable
private fun AppointmentDialog(a: Appointment, onDismiss: () -> Unit) {
    val isNew = a.id == 0L
    var title by remember { mutableStateOf(a.title) }
    var date by remember { mutableStateOf(isoToDateDigits(a.date)) }
    var digits by remember { mutableStateOf(a.time.replace(":", "")) }
    var minutes by remember { mutableStateOf(a.minutes) }
    var note by remember { mutableStateOf(a.note) }
    val day = dateDigitsToDate(date)
    val time = digitsToTime(digits)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (isNew) "Novo compromisso" else "Editar compromisso", color = Sys.Gold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(title, { title = it }, label = { Text("O quê? (ex.: dentista, reunião)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = date, onValueChange = { date = it.filter(Char::isDigit).take(8) },
                    label = { Text("Dia dd/mm/aaaa") }, singleLine = true, visualTransformation = DateMask(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    isError = date.length == 8 && day == null, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                TimeField(digits, "Horário hh:mm") { digits = it }
                Spacer(Modifier.height(6.dp))
                Stepper("Duração", minutes, "min", min = 15, max = 480, step = 15) { minutes = it }
                OutlinedTextField(note, { note = it }, label = { Text("Observação (opcional)") }, modifier = Modifier.fillMaxWidth())
                SectionHint("Cumprir um compromisso dá XP de Disciplina. No Modo Raid, conta como alvo.")
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && day != null && time.isNotEmpty(), onClick = {
                Game.saveAppointment(a.copy(title = title, date = day.toString(), time = time, minutes = minutes, note = note)); onDismiss()
            }) { Text("Salvar", color = Sys.Gold) }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = { Game.deleteAppointment(a.id); onDismiss() }) { Text("Apagar", color = Sys.Red) }
                TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) }
            }
        }
    )
}

@Composable
private fun FixedBlockDialog(b: FixedBlock, onDismiss: () -> Unit) {
    val isNew = b.id == 0L
    var name by remember { mutableStateOf(b.name) }
    var start by remember { mutableStateOf(b.start.replace(":", "")) }
    var end by remember { mutableStateOf(b.end.replace(":", "")) }
    var weekdays by remember { mutableStateOf(b.weekdays.toSet()) }
    var kind by remember { mutableStateOf(b.kind) }
    val s = digitsToTime(start)
    val e = digitsToTime(end)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (isNew) "Novo horário fixo" else "Editar horário fixo", color = Sys.Purple) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("Nome (ex.: trabalho)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Text("Tipo", color = Sys.Muted, fontSize = 12.sp)
                FlowChips { FIXED_KINDS.forEach { k -> Chip(fixedKindLabel(k), kind == k, color = Sys.Purple) { kind = k } } }
                Row {
                    TimeField(start, "Início", Modifier.weight(1f)) { start = it }
                    Spacer(Modifier.width(8.dp))
                    TimeField(end, "Fim", Modifier.weight(1f)) { end = it }
                }
                if (s.isNotEmpty() && e.isNotEmpty() && e < s) SectionHint("Passa da meia-noite (ex.: dormir 23:00 e acordar 07:00).")
                Spacer(Modifier.height(6.dp))
                Text("Dias da semana (nenhum marcado = todo dia)", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    Game.WEEKDAY_SHORT.forEachIndexed { i, w ->
                        Chip(w, (i + 1) in weekdays) { weekdays = if ((i + 1) in weekdays) weekdays - (i + 1) else weekdays + (i + 1) }
                    }
                }
                if (kind == "SONO") SectionHint("O sono define a hora de acordar e de dormir: a Agenda só sugere quests entre elas.")
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && s.isNotEmpty() && e.isNotEmpty() && s != e, onClick = {
                Game.saveFixedBlock(b.copy(name = name, start = s, end = e, weekdays = weekdays.toList(), kind = kind)); onDismiss()
            }) { Text("Salvar", color = Sys.Purple) }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = { Game.deleteFixedBlock(b.id); onDismiss() }) { Text("Apagar", color = Sys.Red) }
                TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) }
            }
        }
    )
}
