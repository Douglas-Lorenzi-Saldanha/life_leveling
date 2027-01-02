package com.lorenziinfo.lifeleveling.data

// Agenda do dia: horários fixos (sono, trabalho, trajeto...), compromissos, quests com horário e
// horários sugeridos para as quests sem horário. E o Modo Raid: seguir a agenda à risca.
// Mesmas regras da versão web (agenda.ts).

import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs

/** Minutos antes ou depois do horário em que o item ainda conta como "no horário". */
const val RAID_TOLERANCE = 30

/** HP perdido por item do raid que passou do horário sem ser feito. */
const val RAID_MISS_HP = 10

/** Relógio do raid e da agenda (os testes trocam por um horário fixo). */
object AgendaClock {
    var now: () -> LocalDateTime = { LocalDateTime.now() }
}

fun agendaNow(): LocalDateTime = AgendaClock.now()

/**
 * Um item da agenda de um dia. [start] e [end] em minutos desde 00:00; start = -1 quando a quest não coube no dia.
 * kind: FIXO, COMPROMISSO ou QUEST. [suggested]: horário escolhido pela agenda, não marcado pelo Jogador.
 */
data class AgendaEntry(
    val key: String,
    val start: Int,
    val end: Int,
    val title: String,
    val kind: String,
    val refId: Long,
    val suggested: Boolean = false,
    val done: Boolean = false,
    val fixedKind: String = ""
)

val FIXED_KINDS = listOf("SONO", "TRABALHO", "TRAJETO", "REFEICAO", "OUTRO")

fun fixedKindLabel(k: String): String = when (k) {
    "SONO" -> "Sono"; "TRABALHO" -> "Trabalho"; "TRAJETO" -> "Trajeto"; "REFEICAO" -> "Refeição"; else -> "Outro"
}

/** Tempo que a agenda reserva para uma quest, pela dificuldade. */
fun questMinutes(df: Difficulty): Int = when (df) {
    Difficulty.E -> 15; Difficulty.D -> 20; Difficulty.C -> 30; Difficulty.B -> 45; Difficulty.A -> 60; Difficulty.S -> 90
}

/** "HH:MM" em minutos desde 00:00, ou null se inválido. */
fun toMin(t: String): Int? {
    val p = t.trim().split(":")
    if (p.size != 2) return null
    val h = p[0].toIntOrNull() ?: return null
    val m = p[1].toIntOrNull() ?: return null
    return if (h in 0..23 && m in 0..59) h * 60 + m else null
}

fun fmtMin(m: Int): String = "%02d:%02d".format((m / 60) % 24, m % 60)

/** Horário limpo ("7:5" vira "07:05"); inválido vira "". */
fun cleanTime(t: String): String = toMin(t)?.let { fmtMin(it) } ?: ""

/** Pedaços [início, fim) que o bloco ocupa no dia. Um bloco que passa da meia-noite (como o sono) vira dois. */
fun blockSegments(b: FixedBlock, date: LocalDate): List<Pair<Int, Int>> {
    val s = toMin(b.start) ?: return emptyList()
    val e = toMin(b.end) ?: return emptyList()
    val wd = date.dayOfWeek.value
    val prev = if (wd == 1) 7 else wd - 1
    val on = b.weekdays.isEmpty() || wd in b.weekdays
    val prevOn = b.weekdays.isEmpty() || prev in b.weekdays
    if (e > s) return if (on) listOf(s to e) else emptyList()
    val out = mutableListOf<Pair<Int, Int>>()
    if (prevOn && e > 0) out += 0 to e
    if (on) out += s to 1440
    return out
}

/** Primeiro horário livre a partir de [from] com [len] minutos que termina até [to] (sempre em múltiplos de 5 min). */
fun freeSlot(busy: List<Pair<Int, Int>>, from: Int, to: Int, len: Int): Int? {
    val sorted = busy.sortedBy { it.first }
    var s = from
    var moved = true
    while (moved) {
        moved = false
        for ((a, b) in sorted) if (s < b && s + len > a) { s = ((b + 4) / 5) * 5; moved = true }
    }
    return if (s + len <= to) s else null
}

/** A quest foi concluída neste dia? */
fun Game.questDoneOn(q: Quest, iso: String): Boolean = when {
    q.daily -> q.lastDone == iso
    q.recur.isNotEmpty() -> q.lastDone == iso
    else -> q.lastDone != null
}

/** Quests que valem no dia: diárias do dia, únicas sem data (ou atrasadas) e as marcadas para ele. */
fun Game.agendaQuests(d: GameData, date: LocalDate): List<Quest> {
    val iso = date.toString()
    val t = agendaNow().toLocalDate().toString()
    return d.quests.filter { q ->
        when {
            q.daily -> activeOn(q, date)
            iso == t -> if (q.recur.isNotEmpty()) (q.dueDate ?: t) <= t || q.lastDone == t
                else q.lastDone == t || (q.lastDone == null && (q.dueDate == null || q.dueDate <= t))
            iso > t -> q.dueDate == iso && (q.recur.isNotEmpty() || q.lastDone == null)
            else -> false
        }
    }
}

/** Agenda de um dia, em ordem de horário. As quests sem horário ganham um horário livre sugerido. */
fun Game.agendaFor(d: GameData = data, date: LocalDate = agendaNow().toLocalDate(), now: LocalDateTime = agendaNow()): List<AgendaEntry> {
    val iso = date.toString()
    val out = mutableListOf<AgendaEntry>()
    val busy = mutableListOf<Pair<Int, Int>>()
    d.fixedBlocks.forEach { b ->
        blockSegments(b, date).forEach { (s, e) ->
            out += AgendaEntry("F${b.id}-$s", s, e, b.name, "FIXO", b.id, fixedKind = b.kind)
            busy += s to e
        }
    }
    d.appointments.filter { it.date == iso }.forEach { a ->
        val s = toMin(a.time) ?: return@forEach
        val e = minOf(1440, s + a.minutes.coerceAtLeast(5))
        out += AgendaEntry("C${a.id}", s, e, a.title, "COMPROMISSO", a.id, done = a.done)
        busy += s to e
    }
    val raidTimes = d.raid?.takeIf { it.date == iso }?.items?.associate { it.key to toMin(it.time) } ?: emptyMap()
    val loose = mutableListOf<Quest>()
    agendaQuests(d, date).forEach { q ->
        val key = "Q${q.id}"
        val done = questDoneOn(q, iso)
        val at = raidTimes[key] ?: toMin(q.time)
        if (at != null) {
            val e = minOf(1440, at + questMinutes(q.difficulty))
            out += AgendaEntry(key, at, e, q.title, "QUEST", q.id, done = done)
            busy += at to e
        } else if (!done) loose += q
    }
    val sleep = d.fixedBlocks.filter { it.kind == "SONO" }.flatMap { blockSegments(it, date) }
    val wake = sleep.filter { it.first == 0 || it.second <= 720 }.maxOfOrNull { it.second } ?: (7 * 60)
    val bed = sleep.filter { it.first >= 720 }.minOfOrNull { it.first } ?: (23 * 60)
    var from = wake
    if (iso == now.toLocalDate().toString()) from = maxOf(from, ((now.hour * 60 + now.minute + 4) / 5) * 5)
    loose.sortedWith(compareBy<Quest>({ !it.penalty }, { !it.daily })).forEach { q ->
        val len = questMinutes(q.difficulty)
        val s = freeSlot(busy, from, bed, len)
        if (s == null) out += AgendaEntry("Q${q.id}", -1, -1, q.title, "QUEST", q.id, suggested = true)
        else {
            out += AgendaEntry("Q${q.id}", s, s + len, q.title, "QUEST", q.id, suggested = true)
            busy += s to (s + len + 5)
        }
    }
    return out.sortedWith(compareBy<AgendaEntry>({ if (it.start < 0) 99999 else it.start }, { it.kind != "FIXO" }))
}

// ------------------------------------------------------------------ horários fixos e compromissos

fun Game.saveFixedBlock(b: FixedBlock) = update { d ->
    val s = cleanTime(b.start)
    val e = cleanTime(b.end)
    if (b.name.isBlank() || s.isEmpty() || e.isEmpty() || s == e) return@update d
    val days = b.weekdays.filter { it in 1..7 }.distinct().sorted().takeIf { it.size < 7 } ?: emptyList()
    val c = b.copy(name = b.name.trim(), start = s, end = e, weekdays = days, kind = b.kind.takeIf { it in FIXED_KINDS } ?: "OUTRO")
    if (d.fixedBlocks.any { it.id == b.id }) d.copy(fixedBlocks = d.fixedBlocks.map { if (it.id == b.id) c else it })
    else d.copy(fixedBlocks = d.fixedBlocks + c.copy(id = nextId()))
}

fun Game.deleteFixedBlock(id: Long) = update { d -> d.copy(fixedBlocks = d.fixedBlocks.filterNot { it.id == id }) }

fun Game.saveAppointment(a: Appointment) = update { d ->
    val time = cleanTime(a.time)
    if (a.title.isBlank() || time.isEmpty() || runCatching { LocalDate.parse(a.date) }.isFailure) return@update d
    val c = a.copy(title = a.title.trim(), time = time, minutes = a.minutes.coerceIn(5, 720), note = a.note.trim())
    val old = LocalDate.parse(today()).minusDays(60).toString()
    val list = if (d.appointments.any { it.id == a.id }) d.appointments.map { if (it.id == a.id) c else it }
        else d.appointments + c.copy(id = nextId())
    d.copy(appointments = list.filter { it.date >= old }.sortedWith(compareBy<Appointment>({ it.date }, { it.time })))
}

fun Game.deleteAppointment(id: Long) = update { d -> d.copy(appointments = d.appointments.filterNot { it.id == id }) }

/** Compromisso cumprido: +XP de Disciplina (e o bônus do raid, se for no horário). Erro? Use o Desfazer. */
fun Game.completeAppointment(id: Long) = act("compromisso") { d0 ->
    val a = d0.appointments.find { it.id == id } ?: return@act d0
    if (a.done) return@act d0
    var d = d0.copy(appointments = d0.appointments.map { if (it.id == id) it.copy(done = true) else it })
    d = gainXp(d, Difficulty.E.xp, Stat.DISCIPLINA, "Compromisso: ${a.title}")
    raidHit(d, "C$id", Difficulty.E.xp / 2, Stat.DISCIPLINA)
}

// ------------------------------------------------------------------ Modo Raid

fun Game.raidToday(d: GameData = data): RaidDay? = d.raid?.takeIf { it.date == agendaNow().toLocalDate().toString() }

fun Game.raidActive(d: GameData = data): Boolean = raidToday(d)?.finished == false

/** Começa o raid de hoje com os itens da agenda que ainda dá tempo de fazer no horário. */
fun Game.startRaid() = act("raid") { d ->
    val now = agendaNow()
    val t = now.toLocalDate().toString()
    val r = d.raid
    if (r != null && r.date == t) {
        if (r.finished) notify("O raid de hoje já terminou. Amanhã tem outro.")
        return@act d
    }
    if (t in d.dayOffs) { notify("Hoje é folga: sem raid."); return@act d }
    val nowMin = now.hour * 60 + now.minute
    val items = agendaFor(d, now.toLocalDate(), now)
        .filter { it.kind != "FIXO" && !it.done && it.start >= 0 && it.start + RAID_TOLERANCE >= nowMin }
        .map { RaidItem(it.key, it.title, fmtMin(it.start), it.kind, it.refId) }
    if (items.isEmpty()) {
        notify("Nada na agenda para fazer hoje. Adicione quests ou compromissos.")
        return@act d
    }
    notify("⚔ RAID INICIADO: ${items.size} alvo(s). Faça cada um até $RAID_TOLERANCE min do horário: +50% de XP. Perder um: -$RAID_MISS_HP HP.")
    addLog(d.copy(raid = RaidDay(t, items)), "Raid iniciado (${items.size} alvos)")
}

/** Item da agenda feito: no horário (±30 min) dá o bônus; fora do horário só registra. */
internal fun Game.raidHit(d0: GameData, key: String, bonus: Int, stat: Stat?): GameData {
    val r = d0.raid ?: return d0
    val now = agendaNow()
    if (r.finished || r.date != now.toLocalDate().toString()) return d0
    val item = r.items.find { it.key == key && it.status == "PENDENTE" } ?: return d0
    val at = toMin(item.time) ?: return d0
    val onTime = abs(now.hour * 60 + now.minute - at) <= RAID_TOLERANCE
    var d = d0.copy(raid = r.copy(items = r.items.map { if (it.key == key) it.copy(status = if (onTime) "FEITO" else "FORA") else it }))
    if (onTime) {
        notify("⚔ No horário! Bônus do raid.")
        d = gainXp(d, maxOf(1, bonus), stat, "RAID: ${item.title} no horário")
    } else notify("Fora do horário do raid (${item.time}): sem bônus.")
    return raidSettle(d, now)
}

/** Marca como perdidos os itens que passaram do horário e encerra o raid quando não sobra nenhum. */
internal fun Game.raidSettle(d0: GameData, now: LocalDateTime = agendaNow()): GameData {
    val r = d0.raid ?: return d0
    if (r.finished) return d0
    val t = now.toLocalDate().toString()
    val nowMin = now.hour * 60 + now.minute
    val missed = r.items.filter { it.status == "PENDENTE" && (r.date < t || (toMin(it.time) ?: 0) + RAID_TOLERANCE < nowMin) }.map { it.key }.toSet()
    val raid = r.copy(items = r.items.map { if (it.key in missed) it.copy(status = "PERDIDO") else it })
    var d = d0.copy(raid = raid)
    raid.items.filter { it.key in missed }.forEach { m ->
        d = loseHp(d, RAID_MISS_HP, "Raid: perdeu ${m.title} (${m.time})", "Raid: perdeu ${m.title}, -$RAID_MISS_HP HP")
    }
    if (raid.items.any { it.status == "PENDENTE" }) return d
    val ok = raid.items.count { it.status == "FEITO" }
    return if (ok == raid.items.size) {
        val bonus = minOf(200, 20 * raid.items.size)
        val before = d.player.totalXp
        d = gainXp(d, bonus, Stat.DISCIPLINA, "RAID COMPLETA")
        notify("⚔ RAID COMPLETA! Você seguiu a agenda à risca.")
        d.copy(raid = raid.copy(finished = true, bonusXp = d.player.totalXp - before), raidWins = d.raidWins + 1)
    } else {
        notify("Raid encerrado: $ok de ${raid.items.size} no horário.")
        addLog(d.copy(raid = raid.copy(finished = true)), "Raid encerrado ($ok/${raid.items.size})")
    }
}

/** Chamado de tempos em tempos: só salva se algum item passou do horário. */
fun Game.tickRaid() {
    val r = data.raid ?: return
    if (r.finished) return
    val now = agendaNow()
    val t = now.toLocalDate().toString()
    val nowMin = now.hour * 60 + now.minute
    if (r.date < t || r.items.any { it.status == "PENDENTE" && (toMin(it.time) ?: 0) + RAID_TOLERANCE < nowMin }) update { raidSettle(it, now) }
}

/** Desistir do raid: o que faltava conta como perdido. */
fun Game.abandonRaid() = act("desistir do raid") { d0 ->
    val r = d0.raid ?: return@act d0
    if (r.finished) return@act d0
    val pending = r.items.filter { it.status == "PENDENTE" }
    var d = d0.copy(raid = r.copy(items = r.items.map { if (it.status == "PENDENTE") it.copy(status = "PERDIDO") else it }, finished = true))
    pending.forEach { m -> d = loseHp(d, RAID_MISS_HP, "Raid: perdeu ${m.title} (${m.time})", "Raid: perdeu ${m.title}, -$RAID_MISS_HP HP") }
    notify("Raid abandonado.")
    d
}

// ------------------------------------------------------------------ folga

/** Folgas permitidas por mês. */
const val DAY_OFFS_PER_MONTH = 4

fun Game.isDayOff(iso: String, d: GameData = data): Boolean = iso in d.dayOffs

fun Game.dayOffsInMonth(yearMonth: String, d: GameData = data): Int = d.dayOffs.count { it.startsWith(yearMonth) }

/**
 * Marca ou desmarca folga num dia (hoje ou futuro). No dia de folga a Missão Diária não cobra penalidade
 * e a sequência continua. Até [DAY_OFFS_PER_MONTH] por mês.
 */
fun Game.toggleDayOff(iso: String) = update { d ->
    val t = agendaNow().toLocalDate().toString()
    if (iso in d.dayOffs) {
        if (iso < t) return@update d
        notify("Folga desmarcada.")
        return@update d.copy(dayOffs = d.dayOffs - iso)
    }
    if (iso < t) { notify("Não dá para marcar folga num dia que já passou."); return@update d }
    if (dayOffsInMonth(iso.take(7), d) >= DAY_OFFS_PER_MONTH) { notify("Limite de $DAY_OFFS_PER_MONTH folgas neste mês."); return@update d }
    val r = d.raid
    if (iso == t && r != null && r.date == t && !r.finished) { notify("Tem um raid em andamento hoje. Termine ou desista antes de marcar folga."); return@update d }
    notify("🏖 Folga marcada. Nesse dia a Missão Diária não cobra penalidade e a sequência continua.")
    val old = LocalDate.parse(t).minusDays(120).toString()
    d.copy(dayOffs = (d.dayOffs + iso).filter { it >= old }.distinct().sorted())
}
