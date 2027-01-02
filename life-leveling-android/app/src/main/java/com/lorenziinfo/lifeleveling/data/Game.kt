package com.lorenziinfo.lifeleveling.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lorenziinfo.lifeleveling.timer.Feedback
import com.lorenziinfo.lifeleveling.timer.Reminder
import com.lorenziinfo.lifeleveling.timer.Sfx
import com.lorenziinfo.lifeleveling.timer.TimerAlarm
import com.lorenziinfo.lifeleveling.timer.TimerService
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * O "Sistema": guarda todo o estado do jogo, aplica as regras e salva no celular.
 * As telas só leem [data] e chamam as funções daqui.
 */
object Game {

    internal lateinit var appContext: Context
        private set
    private lateinit var prefs: SharedPreferences
    internal val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

    // Salvamento em segundo plano: agrupa várias mudanças seguidas numa gravação só.
    private val saveExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val mainHandler by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    private val saveRunnable = Runnable {
        val snapshot = data
        saveExecutor.execute { write(snapshot) }
    }

    private fun write(snapshot: GameData) {
        if (!initialized) return
        prefs.edit().putString(KEY, json.encodeToString(snapshot)).commit()
        com.lorenziinfo.lifeleveling.widget.LevelWidget.refresh(appContext)
    }

    /** Grava agora (ao sair do app ou ao fim de um aviso em segundo plano). */
    fun flush() {
        if (!initialized) return
        mainHandler.removeCallbacks(saveRunnable)
        val snapshot = data
        saveExecutor.submit { write(snapshot) }.get()
    }

    var data by mutableStateOf(GameData())
        private set

    /** Hora atual, atualizada a cada segundo (usada pelo timer). */
    var now by mutableLongStateOf(System.currentTimeMillis())
        private set

    /** Mensagens curtas do Sistema que aparecem no topo da tela. */
    val notices = mutableStateListOf<Pair<Long, String>>()
    private var noticeCounter = 0L

    /** Quando não é nulo, mostra a janela de LEVEL UP com o novo nível. */
    var levelUp by mutableStateOf<Int?>(null)

    /** Atributo que subiu: faixa pequena no topo (mais discreta que o LEVEL UP). */
    data class StatUp(val id: Long, val stat: Stat, val from: Int, val to: Int)
    val statUps = mutableStateListOf<StatUp>()
    private var statUpCounter = 0L

    private fun statUp(stat: Stat, from: Int, to: Int) {
        val i = statUps.indexOfFirst { it.stat == stat }
        // o mesmo atributo subindo de novo antes de a faixa sair: junta numa só (11 → 13)
        if (i >= 0) statUps[i] = statUps[i].copy(to = to) else statUps.add(StatUp(++statUpCounter, stat, from, to))
    }

    /** Estado anterior à última ação, para o botão Desfazer. */
    private var undoSnapshot: GameData? = null
    var undoLabel by mutableStateOf<String?>(null)
        private set
    var undoUntil by mutableLongStateOf(0L)
        private set

    internal var initialized = false
        private set

    // ------------------------------------------------------------------ básico

    fun init(context: Context) {
        if (initialized) return
        com.lorenziinfo.lifeleveling.crash.CrashLog.install(context)
        appContext = context.applicationContext
        prefs = appContext.getSharedPreferences("life_leveling", Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null)
        val decoded = raw?.let { runCatching { json.decodeFromString<GameData>(it) }.getOrNull() }
        if (raw != null && decoded == null) {
            // Nunca apagar o progresso: guarda o texto original antes de começar do zero.
            prefs.edit().putString("backup_ilegivel_${System.currentTimeMillis()}", raw).apply()
        }
        data = archiveOld(migrate(decoded ?: GameData(financeVersion = FINANCE_VERSION)))
        prefs.edit().putString(KEY, json.encodeToString(data)).apply()
        initialized = true
        movePetPhotos()
        Sfx.init(appContext)
        Sfx.enabled = data.settings.soundEnabled
        Sfx.volume = data.settings.sfxVolume
        tick()
        Reminder.schedule(appContext, data.settings)
        com.lorenziinfo.lifeleveling.timer.Daily.schedule(appContext)
        com.lorenziinfo.lifeleveling.backup.Backup.init(appContext)
    }

    /** Só carrega os dados (usado pelos avisos em segundo plano). */
    fun ensureLoaded(context: Context) {
        if (!initialized) init(context)
    }

    /** Chamado a cada segundo: confere virada de dia e fim de fase do timer. */
    fun tick() {
        if (!initialized) return
        now = System.currentTimeMillis()
        checkNewDay()
        checkTimer()
        tickRaid()
    }

    /** Avisado a cada mudança dos dados (usado pelo save ligado ao Drive). */
    @Volatile
    var changeListener: (() -> Unit)? = null

    internal fun update(block: (GameData) -> GameData) {
        val before = data
        data = syncGoals(checkAchievements(block(data)))
        if (!initialized) return
        mainHandler.removeCallbacks(saveRunnable)
        mainHandler.postDelayed(saveRunnable, 400)
        if (data !== before) changeListener?.invoke()
    }

    /**
     * Executa uma ação do jogador guardando o estado anterior,
     * para que ela possa ser desfeita por alguns segundos.
     */
    internal fun act(label: String, block: (GameData) -> GameData) {
        val before = data
        update(block)
        if (data !== before) {
            undoSnapshot = before
            undoLabel = label
            undoUntil = System.currentTimeMillis() + 7000
        }
    }

    fun undo() {
        val snap = undoSnapshot ?: return
        if (System.currentTimeMillis() > undoUntil) return
        // O timer não volta atrás: mantém o estado atual dele.
        update { snap.copy(timer = it.timer) }
        undoSnapshot = null
        undoLabel = null
        undoUntil = 0
        levelUp = null
        notices.clear()
        Sfx.play(Sfx.Sound.UNCHECK)
        notify("Ação desfeita.")
    }

    /** Mostra uma mensagem a partir de outra thread (ex.: backup). */
    fun notifyAsync(text: String) {
        android.os.Handler(android.os.Looper.getMainLooper()).post { notify(text) }
    }

    fun notify(text: String) {
        notices.add(noticeCounter++ to text)
    }

    fun today(): String = LocalDate.now().toString()

    internal fun stamp(): String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))

    private var lastId = 0L

    /** Identificador único: nunca repete, mesmo com duas criações no mesmo milissegundo. */
    @Synchronized
    internal fun nextId(): Long {
        val id = maxOf(System.currentTimeMillis(), lastId + 1)
        lastId = id
        return id
    }

    /** Só para os testes automáticos: define o estado do jogo. */
    internal fun setDataForTest(d: GameData) { data = d }

    // ------------------------------------------------------------- progressão

    const val MAX_LEVEL = 100

    fun xpToNext(level: Int): Int = 150 + (level - 1) * 60

    /**
     * XP para um atributo subir do valor [value] para o próximo. Escalona como o nível, mas 4x mais devagar:
     * 100 no começo, +15 a cada ponto (valor 10: 235; valor 30: 535). Mesma regra da versão web.
     */
    fun statXpToNext(value: Int): Int = 100 + (value.coerceAtLeast(1) - 1) * 15

    /**
     * Cansaço do dia: XP cheio até 400 no dia; de 400 a 700, metade; acima de 700, um quarto.
     * Evita subir vários níveis marcando tudo de uma vez. Missão diária e conquistas não cansam.
     * (Mesma conta na versão web.)
     */
    const val FATIGUE_FULL = 400
    const val FATIGUE_HALF = 700
    fun fatigueXp(raw: Int, earnedToday: Int, reason: String, mult: Double = 1.0): Int {
        if (raw <= 0 || reason.startsWith("MISSÃO DIÁRIA") || reason.startsWith("CONQUISTA")) return raw
        val t1 = FATIGUE_FULL * mult
        val t2 = FATIGUE_HALF * mult
        var e = earnedToday.toDouble()
        var left = raw.toDouble()
        var out = 0.0
        while (left > 1e-9) {
            val rate = if (e < t1) 1.0 else if (e < t2) 0.5 else 0.25
            val end = if (e < t1) t1 else if (e < t2) t2 else Double.POSITIVE_INFINITY
            val take = minOf(left, (end - e) / rate)
            out += take * rate; e += take * rate; left -= take
        }
        return maxOf(1, kotlin.math.floor(out + 1e-9).toInt())
    }

    fun canPrestige(): Boolean = data.player.level >= MAX_LEVEL

    /** Prestígio: volta ao nível 1, mantém atributos, ganha uma estrela e +10% de XP para sempre. */
    fun doPrestige() = update { d ->
        val p = d.player
        if (p.level < MAX_LEVEL) return@update d
        val stars = p.prestige + 1
        notify("PRESTÍGIO $stars ALCANÇADO! Bônus de XP agora: +${stars * 10}%")
        if (initialized) Feedback.levelUp(appContext)
        addLog(
            d.copy(player = p.copy(level = 1, xp = 0, prestige = stars)),
            "Prestígio $stars: voltou ao nível 1"
        )
    }

    fun prestigeStars(p: Player = data.player): String = when {
        p.prestige <= 0 -> ""
        p.prestige > 5 -> "★★★★★ x${p.prestige}"
        else -> "★".repeat(p.prestige)
    }

    fun rank(level: Int): String = when {
        level >= 70 -> "S"
        level >= 50 -> "A"
        level >= 35 -> "B"
        level >= 20 -> "C"
        level >= 10 -> "D"
        else -> "E"
    }

    fun title(level: Int): String = when {
        level >= 70 -> "Monarca"
        level >= 50 -> "Monarca em formação"
        level >= 35 -> "Elite"
        level >= 20 -> "Disciplinado"
        level >= 10 -> "Caçador em ascensão"
        level >= 5 -> "Persistente"
        else -> "Recém-despertado"
    }

    fun totalPower(p: Player): Int = p.stats.values.sum()

    /**
     * Dá XP ao jogador (e ao atributo, se houver). Cuida de level up,
     * pontos livres, subida de atributo e registro no log.
     */
    internal fun gainXp(d: GameData, amount: Int, stat: Stat?, reason: String): GameData =
        gainXpSplit(d, amount, if (stat == null) emptyMap() else mapOf(stat to 1), reason)

    /** Tem quest de penalidade por cumprir? */
    fun penaltyActive(d: GameData = data): Boolean = d.quests.any { it.penalty && it.lastDone == null }

    /**
     * Com penalidade pendente, todo XP cai pela metade até ela ser cumprida.
     * A própria quest de penalidade já conta como feita quando dá o XP, então vale cheio.
     */
    internal fun penaltyXp(amount: Int, d: GameData, reason: String): Int =
        if (amount <= 0 || reason.startsWith("CONQUISTA") || !penaltyActive(d)) amount else maxOf(1, amount / 2)

    /** Bônus permanente de XP do Prestígio: +10% por estrela. */
    fun prestigeMultiplier(p: Player = data.player): Double = 1.0 + 0.1 * p.prestige

    /**
     * Dá XP ao jogador e divide entre os atributos conforme [split]
     * (ex.: FOR 60, VIT 40 = 60% do XP em Força e 40% em Vitalidade).
     */
    internal fun gainXpSplit(d: GameData, base: Int, split: Map<Stat, Int>, reason: String): GameData {
        val p = d.player
        val raw = kotlin.math.round(base * prestigeMultiplier(p)).toInt()
        val amount = penaltyXp(fatigueXp(raw, d.xpByDate[today()] ?: 0, reason, prestigeMultiplier(p)), d, reason)
        var xp = p.xp + amount
        var level = p.level
        var free = p.freePoints
        var leveled = false
        while (level < MAX_LEVEL && xp >= xpToNext(level)) {
            xp -= xpToNext(level)
            level++
            leveled = true
        }
        if (level >= MAX_LEVEL) xp = xp.coerceAtMost(xpToNext(MAX_LEVEL))

        var stats = p.stats
        var statXp = p.statXp
        val weights = split.filterValues { it > 0 }
        val totalWeight = weights.values.sum()
        if (totalWeight > 0) {
            weights.forEach { (stat, w) ->
                var sx = (statXp[stat] ?: 0) + amount * w / totalWeight
                var sv = stats[stat] ?: 1
                var ups = 0
                while (sx >= statXpToNext(sv)) {
                    sx -= statXpToNext(sv)
                    sv++
                    ups++
                }
                statXp = statXp + (stat to sx)
                stats = stats + (stat to sv)
                if (ups > 0) { if (initialized) statUp(stat, sv - ups, sv) else notify("${stat.label} aumentou! +$ups") }
            }
        }
        val statLastXp = d.statLastXp + weights.keys.associateWith { today() }

        if (leveled && d.settings.careerTheme && careerTheme(p) != careerTheme(p.copy(level = level))) {
            val t = com.lorenziinfo.lifeleveling.ui.AppTheme.from(careerTheme(p.copy(level = level)))
            notify("EVOLUÇÃO! Seu Sistema agora usa o tema ${t.label}.")
        }

        val bonus = if (p.prestige > 0) " (bônus ★${p.prestige})" else ""
        notify("$reason  +$amount XP · +${crystalsFor(amount)} 💎$bonus" + if (amount < raw) " · cansaço do dia: XP reduzido" else "")
        if (leveled && level >= MAX_LEVEL) notify("NÍVEL MÁXIMO! O Prestígio foi liberado na aba Status.")
        if (leveled) {
            levelUp = level
            if (initialized) Feedback.levelUp(appContext)
        } else {
            Sfx.play(Sfx.Sound.COMPLETE)
        }

        val day = today()
        val cutoff = LocalDate.now().minusDays(90).toString()
        val xpByDate = (d.xpByDate + (day to ((d.xpByDate[day] ?: 0) + amount))).filterKeys { it >= cutoff }
        return d.copy(
            xpByDate = xpByDate,
            statLastXp = statLastXp,
            crystals = d.crystals + crystalsFor(amount),
            hp = (d.hp + maxOf(1, amount / 10)).coerceAtMost(MAX_HP),
            player = p.copy(
                level = level, xp = xp, totalXp = p.totalXp + amount,
                freePoints = free, stats = stats, statXp = statXp
            ),
            log = (listOf(LogEntry(stamp(), "$reason (+$amount XP)")) + d.log).take(100)
        )
    }

    internal fun addLog(d: GameData, text: String): GameData =
        d.copy(log = (listOf(LogEntry(stamp(), text)) + d.log).take(100))


    fun rename(name: String) = update { d ->
        d.copy(player = d.player.copy(name = name.trim().ifEmpty { "Caçador" }))
    }

    // --------------------------------------------------------- missão diária

    private fun checkNewDay() {
        if (data.lastDayChecked == today()) return
        update { d0 -> rolloverDay(d0, LocalDate.now()) }
    }

    /**
     * Virada de dia: confere se a Missão Diária dos dias anteriores foi cumprida.
     * Se não foi, usa Escudos (um por dia perdido) ou aplica a penalidade.
     */
    internal fun rolloverDay(d0: GameData, now: LocalDate): GameData {
        val t = now.toString()
        if (d0.lastDayChecked == t) return d0
        var d = d0
        run {
            // Ontem tinha Missão Diária? (diárias só de alguns dias da semana podem deixar um dia livre)
            val hasDaily = dailyToday(d, now.minusDays(1)).isNotEmpty()
            if (d.lastDayChecked.isNotEmpty() && hasDaily) {
                val yesterday = now.minusDays(1).toString()
                val clearedYesterday = d.lastDailyClear == yesterday || d.lastDailyClear == t
                val lastClear = runCatching { LocalDate.parse(d.lastDailyClear) }.getOrNull()
                val lastCheck = runCatching { LocalDate.parse(d.lastDayChecked) }.getOrNull() ?: now.minusDays(1)
                // Dias sem Missão Diária cumprida; os de folga não contam.
                val gapStart = lastClear?.plusDays(1) ?: lastCheck
                val gap = if (clearedYesterday) emptyList() else generateSequence(gapStart) { it.plusDays(1) }.takeWhile { it < now }.map { it.toString() }.toList()
                val off = d.dayOffs.toSet()
                if (!clearedYesterday && gap.isNotEmpty() && gap.all { it in off }) {
                    notify("🏖 Folga: a Missão Diária não cobrou penalidade e sua sequência continua.")
                    d = addLog(d, "Folga: Missão Diária sem penalidade")
                    d = d.copy(lastDailyClear = yesterday)
                    return@run
                }
                val missed = gap.count { it !in off }
                if (!clearedYesterday && d.player.streak > 0 && missed in 1..d.streakShields) {
                    val days = (1..missed).map { now.minusDays(it.toLong()).toString() }
                    notify("🛡 Escudo usado! Sua sequência de ${d.player.streak} dia(s) foi protegida.")
                    d = addLog(d, "Escudo de sequência usado ($missed dia(s))")
                    d = d.copy(
                        streakShields = d.streakShields - missed,
                        shieldDays = (d.shieldDays + days).distinct().takeLast(400),
                        lastDailyClear = yesterday
                    )
                } else if (!clearedYesterday) {
                    val title = Defaults.penalties[LocalDate.now().dayOfYear % Defaults.penalties.size]
                    notify("[PENALIDADE] A Missão Diária não foi concluída. Sequência zerada e quest de penalidade recebida.")
                    Sfx.play(Sfx.Sound.PENALTY, 1f)
                    d = addLog(d, "Penalidade: Missão Diária não concluída (sequência de ${d.player.streak} perdida)")
                    val alreadyPending = d.quests.any { it.penalty && it.lastDone == null }
                    d = d.copy(
                        player = d.player.copy(streak = 0),
                        quests = if (alreadyPending) d.quests else
                            d.quests + Quest(nextId(), title, Stat.DISCIPLINA, Difficulty.C, daily = false, penalty = true)
                    )
                }
            }
        }
        d = applyStatDecay(d, now)
        return d.copy(lastDayChecked = t)
    }

    // -------------------------------------------- atributos enfraquecem sem uso

    /** Dias de tolerância sem ganhar XP num atributo antes de ele começar a enfraquecer. */
    const val DECAY_GRACE_DAYS = 7L
    /** XP perdido por dia no atributo depois da tolerância (100 XP = 1 ponto). */
    const val DECAY_PER_DAY = 5

    /** Quantos dias o atributo está sem ganhar XP (null = ainda sem registro). */
    fun daysWithoutXp(stat: Stat, d: GameData = data, now: LocalDate = LocalDate.now()): Long? =
        d.statLastXp[stat]?.let { runCatching { ChronoUnit.DAYS.between(LocalDate.parse(it), now) }.getOrNull() }

    /**
     * Enfraquecimento: depois de 7 dias sem XP num atributo, ele perde 5 XP por dia.
     * Nunca cai abaixo de 1. Treinar de novo zera a contagem.
     */
    internal fun applyStatDecay(d0: GameData, now: LocalDate): GameData {
        val t = now.toString()
        val lastMap = d0.statLastXp.toMutableMap()
        val through = d0.statDecayedThrough.toMutableMap()
        // Atributo sem registro começa a contar a partir de hoje (ninguém perde nada de surpresa).
        Stat.entries.forEach { if (lastMap[it] == null) lastMap[it] = t }
        if (!d0.settings.statDecay) {
            Stat.entries.forEach { through[it] = t }
            return d0.copy(statLastXp = lastMap, statDecayedThrough = through)
        }
        var stats = d0.player.stats
        var statXp = d0.player.statXp
        var d = d0
        for (stat in Stat.entries) {
            val last = runCatching { LocalDate.parse(lastMap[stat]) }.getOrNull() ?: continue
            val graceEnd = last.plusDays(DECAY_GRACE_DAYS)
            val prev = through[stat]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val start = if (prev != null && prev.isAfter(graceEnd)) prev else graceEnd
            val days = ChronoUnit.DAYS.between(start, now)
            if (days <= 0) continue
            var sx = (statXp[stat] ?: 0) - (days * DECAY_PER_DAY).toInt()
            var sv = stats[stat] ?: 1
            var lost = 0
            while (sx < 0 && sv > 1) { sv--; sx += statXpToNext(sv); lost++ }
            if (sx < 0) sx = 0
            statXp = statXp + (stat to sx)
            stats = stats + (stat to sv)
            through[stat] = t
            val idle = ChronoUnit.DAYS.between(last, now)
            if (lost > 0) {
                notify("[SISTEMA] ${stat.label} enfraqueceu: -$lost (sem uso há $idle dias)")
                d = addLog(d, "${stat.label} enfraqueceu -$lost por falta de uso ($idle dias)")
            } else if (prev == null || !prev.isAfter(graceEnd)) {
                notify("[SISTEMA] ${stat.label} está enfraquecendo: $idle dias sem uso.")
            }
        }
        return d.copy(
            player = d.player.copy(stats = stats, statXp = statXp),
            statLastXp = lastMap,
            statDecayedThrough = through
        )
    }

    fun setStatDecay(on: Boolean) = update { d ->
        // Ao ligar de novo, não cobra os dias em que estava desligado.
        val t = today()
        d.copy(settings = d.settings.copy(statDecay = on), statDecayedThrough = Stat.entries.associateWith { t })
    }

    // ------------------------------------------------- mapa muscular

    /** Grupos musculares de um exercício pelo nome (procura nos planos). */
    fun musclesOf(exercise: String, d: GameData = data): List<Muscle> =
        d.plans.flatMap { it.exercises }.filter { it.name.equals(exercise, ignoreCase = true) }.flatMap { it.muscles }.distinct()

    /** Quantas sessões trabalharam cada músculo nos últimos [days] dias (treinos + séries registradas). */
    fun muscleActivity(days: Long = 7, d: GameData = data): Map<Muscle, Int> {
        val cut = LocalDate.now().minusDays(days - 1).toString()
        val counts = mutableMapOf<Muscle, Int>()
        d.workouts.filter { it.date >= cut }.forEach { w -> w.muscles.forEach { counts[it] = (counts[it] ?: 0) + 1 } }
        d.lifts.filter { it.date >= cut }.groupBy { it.date to it.exercise }.keys.forEach { (_, ex) ->
            musclesOf(ex, d).forEach { counts[it] = (counts[it] ?: 0) + 1 }
        }
        return counts
    }

    /** Último dia em que o músculo foi treinado. */
    fun lastTrained(m: Muscle, d: GameData = data): String? {
        val fromWorkouts = d.workouts.filter { m in it.muscles }.maxOfOrNull { it.date }
        val fromLifts = d.lifts.filter { m in musclesOf(it.exercise, d) }.maxOfOrNull { it.date }
        return listOfNotNull(fromWorkouts, fromLifts).maxOrNull()
    }

    /** Sugere a divisão de XP entre atributos pelos músculos do treino. */
    fun splitForMuscles(muscles: Collection<Muscle>): Map<Stat, Int> {
        if (muscles.isEmpty()) return emptyMap()
        val acc = mutableMapOf<Stat, Double>()
        fun add(s: Stat, w: Double) { acc[s] = (acc[s] ?: 0.0) + w }
        muscles.forEach { m ->
            when (m) {
                Muscle.QUADRICEPS, Muscle.POSTERIORES, Muscle.GLUTEOS, Muscle.PANTURRILHAS,
                Muscle.ADUTORES, Muscle.ABDUTORES, Muscle.FLEXORES_QUADRIL, Muscle.TIBIAL -> { add(Stat.FORCA, 0.6); add(Stat.AGILIDADE, 0.4) }
                Muscle.ABDOMEN, Muscle.OBLIQUOS, Muscle.LOMBAR, Muscle.SERRATIL -> { add(Stat.VITALIDADE, 0.6); add(Stat.AGILIDADE, 0.4) }
                else -> add(Stat.FORCA, 1.0)
            }
        }
        val total = acc.values.sum()
        val rounded = acc.mapValues { (kotlin.math.round(it.value / total * 10) * 10).toInt() }.filterValues { it > 0 }.toMutableMap()
        // garante soma 100 ajustando o maior
        val diff = 100 - rounded.values.sum()
        rounded.maxByOrNull { it.value }?.let { rounded[it.key] = it.value + diff }
        return rounded
    }

    // ------------------------------------------------------- loja e vida

    const val MAX_HP = 100
    const val MAX_SHIELDS = 3
    const val SHIELD_COST = 150

    /** Cristais: a moeda do jogo (1 a cada 5 XP). Não é dinheiro real. */
    fun crystalsFor(xp: Int): Int = maxOf(1, xp / 5)

    fun buyReward(id: Long) = act("compra") { d ->
        val r = d.rewards.find { it.id == id } ?: return@act d
        if (d.crystals < r.cost) {
            notify("Cristais insuficientes: faltam ${r.cost - d.crystals} 💎. Cumpra mais missões.")
            return@act d
        }
        Sfx.play(Sfx.Sound.COMPLETE)
        notify("Recompensa liberada: ${r.name}. Aproveite sem culpa!")
        addLog(d.copy(crystals = d.crystals - r.cost), "Recompensa: ${r.name} (-${r.cost} 💎)")
    }

    fun buyShield() = act("escudo") { d ->
        if (d.streakShields >= MAX_SHIELDS) { notify("Você já tem o máximo de escudos ($MAX_SHIELDS)."); return@act d }
        if (d.crystals < SHIELD_COST) { notify("Cristais insuficientes: faltam ${SHIELD_COST - d.crystals} 💎."); return@act d }
        Sfx.play(Sfx.Sound.COMPLETE)
        notify("🛡 Escudo de sequência comprado (${d.streakShields + 1}/$MAX_SHIELDS).")
        addLog(d.copy(crystals = d.crystals - SHIELD_COST, streakShields = d.streakShields + 1), "Escudo comprado (-$SHIELD_COST 💎)")
    }

    fun saveReward(r: Reward) = update { d ->
        if (r.name.isBlank() || r.cost <= 0) return@update d
        if (d.rewards.any { it.id == r.id }) d.copy(rewards = d.rewards.map { if (it.id == r.id) r else it })
        else d.copy(rewards = d.rewards + r.copy(id = nextId()))
    }

    fun deleteReward(id: Long) = update { d -> d.copy(rewards = d.rewards.filterNot { it.id == id }) }

    /** Quantas vezes o hábito foi feito hoje. */
    fun habitCount(h: GoodHabit): Int = if (h.countDate == today()) h.count else 0

    /** Fez um hábito bom: conta +1 e ganha XP (que recupera HP) até o limite do dia. O hábito nunca some. */
    fun doGoodHabit(id: Long) = act("hábito") { d0 ->
        val h = d0.goodHabits.find { it.id == id } ?: return@act d0
        val t = today()
        val c = habitCount(h) + 1
        var d = d0.copy(goodHabits = d0.goodHabits.map { if (it.id == id) it.copy(count = c, countDate = t, total = it.total + 1) else it })
        if (c > h.maxPerDay) {
            notify("Anotado: ${h.name} (${c}x hoje). O XP deste hábito já bateu o limite de ${h.maxPerDay}x hoje.")
            return@act addLog(d, "Hábito: ${h.name} (${c}x, sem XP)")
        }
        gainXp(d, h.difficulty.xp, h.stat, "Hábito: ${h.name}" + if (c > 1) " (${c}x)" else "")
    }

    fun saveGoodHabit(h: GoodHabit) = update { d ->
        if (h.name.isBlank()) return@update d
        val clean = h.copy(name = h.name.trim(), maxPerDay = h.maxPerDay.coerceIn(1, 20))
        if (d.goodHabits.any { it.id == h.id }) d.copy(goodHabits = d.goodHabits.map { if (it.id == h.id) clean.copy(count = it.count, countDate = it.countDate, total = it.total) else it })
        else d.copy(goodHabits = d.goodHabits + clean.copy(id = nextId(), count = 0, countDate = "", total = 0))
    }

    fun deleteGoodHabit(id: Long) = update { d -> d.copy(goodHabits = d.goodHabits.filterNot { it.id == id }) }

    /** Marcou um hábito ruim: perde HP. Se o HP zerar, cai uma penalidade. */
    fun registerBadHabit(id: Long) = act("hábito ruim") { d0 ->
        val h = d0.badHabits.find { it.id == id } ?: return@act d0
        loseHp(d0, h.damage, "Hábito ruim: ${h.name} (-${h.damage} HP)", "-${h.damage} HP")
    }

    /** Perde HP. Se zerar, cai a penalidade: -50 cristais e uma quest de penalidade (se não houver uma pendente). */
    internal fun loseHp(d0: GameData, damage: Int, log: String, label: String): GameData {
        var d = addLog(d0.copy(hp = d0.hp - damage), log)
        if (d.hp <= 0) {
            Sfx.play(Sfx.Sound.PENALTY, 1f)
            notify("☠ SEU HP CHEGOU A ZERO. Penalidade aplicada: -50 💎 e uma quest de penalidade. Até cumprir, todo XP cai pela metade.")
            val title = Defaults.penalties[LocalDate.now().dayOfYear % Defaults.penalties.size]
            val pending = d.quests.any { it.penalty && it.lastDone == null }
            d = d.copy(
                hp = 50,
                crystals = (d.crystals - 50).coerceAtLeast(0),
                quests = if (pending) d.quests else d.quests + Quest(nextId(), title, Stat.DISCIPLINA, Difficulty.C, daily = false, penalty = true)
            )
            d = addLog(d, "HP zerado: penalidade")
        } else {
            Sfx.play(Sfx.Sound.UNCHECK, 1f)
            notify("$label (${d.hp}/$MAX_HP). Cumpra missões para recuperar.")
        }
        return d
    }

    fun saveBadHabit(h: BadHabit) = update { d ->
        if (h.name.isBlank()) return@update d
        if (d.badHabits.any { it.id == h.id }) d.copy(badHabits = d.badHabits.map { if (it.id == h.id) h else it })
        else d.copy(badHabits = d.badHabits + h.copy(id = nextId()))
    }

    fun deleteBadHabit(id: Long) = update { d -> d.copy(badHabits = d.badHabits.filterNot { it.id == id }) }

    fun isDone(q: Quest): Boolean = when {
        q.daily -> q.lastDone == today()
        q.recur.isNotEmpty() -> false // quest que repete nunca fica "concluída": vai para a próxima data
        else -> q.lastDone != null
    }

    /** Dá para desmarcar? (feita ou com progresso hoje) */
    fun canUncheck(q: Quest): Boolean = when {
        q.recur.isNotEmpty() -> q.lastDone == today() && q.prevDueDate != null
        q.daily -> q.countDate == today() && (q.doneCount > 0 || q.lastDone == today())
        else -> q.lastDone != null || (q.countDate == today() && q.doneCount > 0)
    }

    /** Próxima data de uma quest que repete. */
    fun nextRecur(iso: String, recur: String): String {
        val d = runCatching { LocalDate.parse(iso) }.getOrDefault(LocalDate.now())
        return when (recur) {
            "SEMANAL" -> d.plusWeeks(1)
            "MENSAL" -> d.plusMonths(1)
            "ANUAL" -> d.plusYears(1)
            else -> d
        }.toString()
    }

    fun recurLabel(r: String): String = when (r) { "SEMANAL" -> "toda semana"; "MENSAL" -> "todo mês"; "ANUAL" -> "todo ano"; else -> "" }

    /** A diária vale neste dia? (diárias com dias da semana só contam nesses dias) */
    fun activeOn(q: Quest, date: LocalDate = LocalDate.now()): Boolean =
        q.daily && (q.weekdays.isEmpty() || date.dayOfWeek.value in q.weekdays)

    /** Diárias que fazem parte da Missão Diária de hoje (ou de [date]). */
    fun dailyToday(d: GameData = data, date: LocalDate = LocalDate.now()): List<Quest> = d.quests.filter { activeOn(it, date) }

    /** Quest única agendada para depois de hoje. */
    fun isScheduled(q: Quest): Boolean = !q.daily && q.dueDate != null && q.dueDate > today()

    /** Quest única com data que já passou e ainda não foi feita. */
    fun isLate(q: Quest): Boolean = !q.daily && (q.lastDone == null || q.recur.isNotEmpty()) && q.dueDate != null && q.dueDate < today()

    val WEEKDAY_SHORT = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
    fun weekdaysLabel(days: List<Int>): String = when {
        days.isEmpty() || days.size == 7 -> "todo dia"
        days.sorted() == listOf(1, 2, 3, 4, 5) -> "seg a sex"
        days.sorted() == listOf(6, 7) -> "fim de semana"
        else -> days.sorted().joinToString(", ") { WEEKDAY_SHORT[it - 1].lowercase() }
    }

    /** Quantas vezes a quest já foi feita (para quests que repetem, como "encher a garrafa 4x"). */
    fun questCount(q: Quest): Int = when {
        isDone(q) -> q.times.coerceAtLeast(1)
        q.daily && q.countDate != today() -> 0
        else -> q.doneCount
    }

    fun completeQuest(id: Long) = act("quest") { d0 -> completeQuestIn(d0, id) }

    /** Conclui a quest dentro de outra ação (ex.: registrar um treino ligado a ela). */
    internal fun completeQuestIn(d0: GameData, id: Long): GameData {
        val q = d0.quests.find { it.id == id } ?: return d0
        if (isDone(q)) return d0
        val t = today()
        val count = questCount(q) + 1
        val finished = count >= q.times
        val earnedBefore = if (q.countDate == t) q.earned else 0
        var d = d0.copy(quests = d0.quests.map {
            if (it.id == id) it.copy(doneCount = count, countDate = t, lastDone = if (finished) t else it.lastDone, timesDone = it.timesDone + if (finished) 1 else 0) else it
        })
        val before = d.player.totalXp
        d = gainXp(d, q.difficulty.xp, q.stat, if (q.times > 1) "Quest: ${q.title} ($count/${q.times})" else "Quest: ${q.title}")
        val got = d.player.totalXp - before
        d = d.copy(quests = d.quests.map { if (it.id == id) it.copy(earned = earnedBefore + got) else it })
        // Pet: cuidar aumenta o vínculo
        if (q.petId != null) d = d.copy(pets = d.pets.map { if (it.id == q.petId) it.copy(bond = it.bond + 1) else it })
        // Quest que repete (semanal, mensal, anual): vai para a próxima data
        if (finished && q.recur.isNotEmpty()) {
            var next = nextRecur(q.dueDate ?: t, q.recur)
            while (next <= t) next = nextRecur(next, q.recur)
            d = d.copy(quests = d.quests.map {
                if (it.id == id) it.copy(prevDueDate = q.dueDate ?: t, dueDate = next, doneCount = 0) else it
            })
            notify("Próxima vez: ${next.substring(8, 10)}/${next.substring(5, 7)}/${next.substring(0, 4)}")
        }
        if (!finished) return d
        // Modo Raid: feita no horário da agenda dá +50% do XP
        d = raidHit(d, "Q${q.id}", maxOf(1, q.difficulty.xp * q.times / 2), q.stat)

        val daily = dailyToday(d)
        if (q.daily && daily.isNotEmpty() && daily.all { it.lastDone == t } && d.lastDailyClear != t) {
            val streak = d.player.streak + 1
            d = d.copy(
                lastDailyClear = t,
                dailyClears = (d.dailyClears + t).distinct().takeLast(400),
                player = d.player.copy(streak = streak, bestStreak = maxOf(streak, d.player.bestStreak))
            )
            val beforeBonus = d.player.totalXp
            d = gainXp(d, 100, null, "MISSÃO DIÁRIA CONCLUÍDA")
            d = d.copy(hp = (d.hp + 20).coerceAtMost(MAX_HP), dailyBonusXp = d.player.totalXp - beforeBonus)
            notify("Sequência: $streak dia(s)")
            if (streak % 7 == 0 && d.streakShields < MAX_SHIELDS) {
                d = d.copy(streakShields = d.streakShields + 1)
                notify("🛡 $streak dias seguidos! Você ganhou um Escudo de sequência (${d.streakShields}/$MAX_SHIELDS).")
            }
        }
        return d
    }

    fun addQuest(
        title: String, stat: Stat, difficulty: Difficulty, daily: Boolean, times: Int = 1,
        weekdays: List<Int> = emptyList(), dueDate: String? = null, recur: String = "", petId: Long? = null,
        planId: Long? = null, exercise: String = "", time: String = ""
    ) = update { d ->
        if (title.isBlank()) return@update d
        val r = if (daily) "" else recur.takeIf { it in RECURS } ?: ""
        d.copy(quests = d.quests + Quest(
            nextId(), title.trim(), stat, difficulty, daily, times = times.coerceIn(1, 20),
            weekdays = if (daily) weekdays.filter { it in 1..7 }.distinct().sorted().takeIf { it.size < 7 } ?: emptyList() else emptyList(),
            dueDate = if (daily) null else dueDate ?: if (r.isNotEmpty()) today() else null,
            recur = r, petId = petId, planId = planId, exercise = exercise.trim(), time = cleanTime(time)
        ))
    }

    val RECURS = listOf("SEMANAL", "MENSAL", "ANUAL")

    /**
     * Desmarca uma quest marcada por engano: volta o progresso de hoje e devolve o XP e os cristais que ela deu.
     * Se ela completou a Missão Diária, o bônus e a sequência de hoje também voltam.
     */
    fun uncheckQuest(id: Long) = act("desmarcar") { d0 ->
        val q = d0.quests.find { it.id == id } ?: return@act d0
        if (!canUncheck(q)) return@act d0
        val t = today()
        var d = d0
        val xp = if (q.countDate == t || q.lastDone == t) q.earned else 0
        val wasDaily = q.daily && q.lastDone == t
        val back = if (q.lastDone == t) 1 else 0
        d = d.copy(quests = d.quests.map {
            when {
                it.id != id -> it
                it.recur.isNotEmpty() -> it.copy(dueDate = it.prevDueDate, prevDueDate = null, lastDone = null, doneCount = 0, earned = 0, timesDone = (it.timesDone - back).coerceAtLeast(0))
                else -> it.copy(lastDone = null, doneCount = 0, earned = 0, timesDone = (it.timesDone - back).coerceAtLeast(0))
            }
        })
        if (xp > 0) d = removeXp(d, xp, q.stat)
        if (q.petId != null) d = d.copy(pets = d.pets.map { if (it.id == q.petId) it.copy(bond = (it.bond - 1).coerceAtLeast(0)) else it })
        if (wasDaily && d.lastDailyClear == t) {
            val streak = (d.player.streak - 1).coerceAtLeast(0)
            if (d.player.streak > 0 && d.player.streak % 7 == 0) d = d.copy(streakShields = (d.streakShields - 1).coerceAtLeast(0))
            d = removeXp(d, d.dailyBonusXp, null)
            d = d.copy(
                lastDailyClear = "", dailyBonusXp = 0, dailyClears = d.dailyClears - t,
                hp = (d.hp - 20).coerceAtLeast(1), player = d.player.copy(streak = streak)
            )
        }
        notify("Quest desmarcada: ${q.title}" + if (xp > 0) " (-$xp XP)" else "")
        d
    }

    /** Tira XP (desmarcar): pode voltar de nível e de atributo. Cristais também voltam. */
    internal fun removeXp(d: GameData, amount: Int, stat: Stat?): GameData {
        if (amount <= 0) return d
        val p = d.player
        var level = p.level
        var xp = p.xp - amount
        while (xp < 0 && level > 1) { level--; xp += xpToNext(level) }
        if (xp < 0) xp = 0
        var stats = p.stats
        var statXp = p.statXp
        if (stat != null) {
            var sx = (statXp[stat] ?: 0) - amount
            var sv = stats[stat] ?: 1
            while (sx < 0 && sv > 1) { sv--; sx += statXpToNext(sv) }
            statXp = statXp + (stat to sx.coerceAtLeast(0))
            stats = stats + (stat to sv)
        }
        val day = today()
        return d.copy(
            crystals = (d.crystals - crystalsFor(amount)).coerceAtLeast(0),
            xpByDate = d.xpByDate + (day to ((d.xpByDate[day] ?: 0) - amount).coerceAtLeast(0)),
            player = p.copy(level = level, xp = xp, totalXp = (p.totalXp - amount).coerceAtLeast(0), stats = stats, statXp = statXp),
            log = (listOf(LogEntry(stamp(), "Desmarcado (-$amount XP)")) + d.log).take(100)
        )
    }

    /** Corrige uma quest (nome, atributo, dificuldade, repetições). O progresso de hoje é mantido. */
    fun editQuest(q: Quest) = update { d ->
        if (q.title.isBlank()) return@update d
        val days = if (q.daily) q.weekdays.filter { it in 1..7 }.distinct().sorted().takeIf { it.size < 7 } ?: emptyList() else emptyList()
        d.copy(quests = d.quests.map {
            if (it.id == q.id) q.copy(
                title = q.title.trim(), times = q.times.coerceIn(1, 20), weekdays = days, time = cleanTime(q.time),
                recur = if (q.daily) "" else q.recur.takeIf { r -> r in RECURS } ?: "",
                dueDate = if (q.daily) null else q.dueDate ?: if (q.recur in RECURS) today() else null
            ) else it
        })
    }

    /** Cria uma cópia da quest logo abaixo da original, ainda não feita. */
    fun duplicateQuest(id: Long) = update { d ->
        val i = d.quests.indexOfFirst { it.id == id }
        if (i < 0) return@update d
        val copy = d.quests[i].copy(id = nextId(), lastDone = null, doneCount = 0, countDate = null, penalty = false)
        d.copy(quests = d.quests.toMutableList().apply { add(i + 1, copy) })
    }

    // ---- objetivos de longo prazo

    const val GOAL_XP = 300
    const val GOAL_MILESTONE_XP = 25

    fun addGoal(title: String, stat: Stat, target: Double, unit: String, deadline: String?, link: GoalLink? = null, linkId: Long? = null) = update { d ->
        if (title.isBlank() || target <= 0) return@update d
        val u = unit.trim().ifBlank { link?.unit ?: "" }
        val id = if (link == GoalLink.CONTA || link == GoalLink.QUEST) linkId else null
        d.copy(goals = d.goals + Goal(
            nextId(), title.trim(), stat, target, u, deadline = deadline,
            link = link?.name ?: "", linkId = id, base = goalBase(d, link, id), since = today()
        ))
    }

    /** Ponto de partida de um objetivo ligado (peso de hoje, vezes que a quest já foi feita). */
    fun goalBase(d: GameData, link: GoalLink?, linkId: Long?): Double = when (link) {
        GoalLink.PESO_PERDER, GoalLink.PESO_GANHAR -> lastWeight(d) ?: 0.0
        GoalLink.QUEST -> (d.quests.find { it.id == linkId }?.timesDone ?: 0).toDouble()
        else -> 0.0
    }

    private fun lastWeight(d: GameData): Double? = d.weights.maxByOrNull { it.date }?.kg

    private fun r1(v: Double) = Math.round(v * 10) / 10.0
    private fun r2(v: Double) = Math.round(v * 100) / 100.0

    /** Valor atual de um objetivo ligado a outra tela (null = manual ou sem dados). Mesma regra da versão web. */
    fun linkedValue(d: GameData, g: Goal): Double? {
        val since = g.since.ifBlank { "0000-00-00" }
        val kg = lastWeight(d)
        return when (GoalLink.of(g.link)) {
            GoalLink.SALDO -> r2(d.wallets.filter { it.kind != WalletKind.CREDITO }.sumOf { it.balance })
            GoalLink.CONTA -> d.wallets.find { it.id == g.linkId }?.let { w -> r2(w.balance + d.wallets.filter { it.parentId == w.id }.sumOf { it.balance }) }
            GoalLink.PESO_PERDER -> if (kg == null || g.base <= 0) null else maxOf(0.0, r1(g.base - kg))
            GoalLink.PESO_GANHAR -> if (kg == null || g.base <= 0) null else maxOf(0.0, r1(kg - g.base))
            GoalLink.TREINOS -> d.workouts.count { it.date >= since }.toDouble()
            GoalLink.ESTUDO -> r1(d.studySessions.filter { it.date >= since }.sumOf { it.minutes } / 60.0)
            GoalLink.QUEST -> d.quests.find { it.id == g.linkId }?.let { maxOf(0.0, it.timesDone - g.base) }
            GoalLink.MISSAO -> d.dailyClears.count { it >= since }.toDouble()
            GoalLink.SEQUENCIA -> d.player.streak.toDouble()
            null -> null
        }
    }

    /** Peso que o objetivo de peso quer alcançar (para mostrar "82,0 → 75,0 kg"). */
    fun goalWeightTarget(g: Goal): Double? = when (GoalLink.of(g.link)) {
        GoalLink.PESO_PERDER -> r1(g.base - g.target)
        GoalLink.PESO_GANHAR -> r1(g.base + g.target)
        else -> null
    }

    fun editGoal(g: Goal) = update { d ->
        if (g.title.isBlank() || g.target <= 0) return@update d
        d.copy(goals = d.goals.map { if (it.id == g.id) g.copy(title = g.title.trim(), unit = g.unit.trim()) else it })
    }

    fun deleteGoal(id: Long) = act("objetivo") { d -> d.copy(goals = d.goals.filterNot { it.id == id }) }

    /** Coloca um valor no objetivo: cada 25% dá XP; chegar a 100% dá o prêmio grande. */
    private fun applyGoalValue(d0: GameData, id: Long, value: Double): GameData {
        val g = d0.goals.find { it.id == id } ?: return d0
        if (g.doneOn != null) return d0
        val v = value.coerceIn(0.0, g.target * 10)
        var d = d0
        var updated = g.copy(current = v)
        val reached = (((v / g.target) * 4).toInt()).coerceIn(0, 3)
        if (reached > g.milestones && v < g.target) {
            repeat(reached - g.milestones) { d = gainXp(d, GOAL_MILESTONE_XP, g.stat, "Objetivo ${g.title}: marco de ${(g.milestones + it + 1) * 25}%") }
            updated = updated.copy(milestones = reached)
        }
        if (v >= g.target) {
            updated = updated.copy(doneOn = today(), milestones = 3)
            d = gainXp(d, GOAL_XP, g.stat, "OBJETIVO CONCLUÍDO: ${g.title}")
            d = d.copy(crystals = d.crystals + 50)
            notify("🏆 Objetivo concluído: ${g.title}! +$GOAL_XP XP e +50 💎")
        }
        return d.copy(goals = d.goals.map { if (it.id == id) updated else it })
    }

    fun setGoalProgress(id: Long, value: Double) = act("progresso") { d0 -> applyGoalValue(d0, id, value) }

    /** Atualiza sozinho os objetivos ligados a outras telas (roda depois de toda mudança). */
    internal fun syncGoals(d0: GameData): GameData {
        var d = d0
        for (g0 in d0.goals) {
            val link = GoalLink.of(g0.link) ?: continue
            if (g0.doneOn != null) continue
            var g = g0
            // Objetivo de peso criado antes da primeira pesagem: começa a contar da primeira.
            if ((link == GoalLink.PESO_PERDER || link == GoalLink.PESO_GANHAR) && g.base <= 0) {
                val kg = lastWeight(d)
                if (kg != null) {
                    g = g.copy(base = kg)
                    val fixed = g
                    d = d.copy(goals = d.goals.map { if (it.id == fixed.id) fixed else it })
                }
            }
            val v = linkedValue(d, g) ?: continue
            if (kotlin.math.abs(v - g.current) < 1e-9) continue
            d = applyGoalValue(d, g.id, v)
        }
        return d
    }

    // ---------------------------------------------------------- barra de atalhos

    val NAV_SECTIONS = listOf("QUESTS", "AGENDA", "LIMPEZA", "TREINO", "FINANCAS", "DIETA", "ESTUDOS", "INVENTARIO", "PETS", "LOJA", "CONFIG")
    const val NAV_MAX = 3
    val NAV_LABEL = mapOf(
        "QUESTS" to "Quests", "AGENDA" to "Agenda", "LIMPEZA" to "Limpeza", "TREINO" to "Treino", "FINANCAS" to "Finanças", "DIETA" to "Dieta",
        "ESTUDOS" to "Estudos", "INVENTARIO" to "Inventário", "PETS" to "Pets", "LOJA" to "Loja", "CONFIG" to "Configurações"
    )

    /** Seções da barra de baixo, já sem nomes inválidos ou repetidos. */
    fun navBar(d: GameData = data): List<String> = d.settings.navBar.filter { it in NAV_SECTIONS }.distinct().take(NAV_MAX)

    /** Fixa ou tira uma seção da barra. Com a barra cheia, a nova entra no lugar da última. Mesma regra da versão web. */
    fun togglePin(section: String) = update { d ->
        if (section !in NAV_SECTIONS) return@update d
        val bar = navBar(d)
        val label = NAV_LABEL[section] ?: section
        val next = if (section in bar) {
            notify("$label saiu da barra. Continua em Mais.")
            bar - section
        } else if (bar.size >= NAV_MAX) {
            notify("$label entrou na barra no lugar de ${NAV_LABEL[bar.last()] ?: "outra seção"}.")
            bar.dropLast(1) + section
        } else {
            notify("$label fixada na barra de baixo.")
            bar + section
        }
        d.copy(settings = d.settings.copy(navBar = next))
    }

    fun deleteQuest(id: Long) = update { d -> d.copy(quests = d.quests.filterNot { it.id == id }) }

    // ---------------------------------------------------------------- limpeza

    /** Dias desde a última vez que a tarefa foi feita (null = nunca feita). */
    fun daysSince(task: CleanTask): Int? =
        task.lastDone?.let { s -> runCatching { ChronoUnit.DAYS.between(LocalDate.parse(s), LocalDate.now()).toInt() }.getOrNull() }

    /** Quantos dias faltam para vencer (negativo = vencida há X dias). null = nunca feita. */
    fun dueIn(task: CleanTask): Int? {
        if (task.weekdays.isNotEmpty()) return weekdayDueIn(task.weekdays, task.lastDone, LocalDate.now())
        return daysSince(task)?.let { task.everyDays - it }
    }

    /**
     * Tarefa com dias fixos da semana: 0 = é hoje; negativo = um dia marcado passou sem fazer;
     * positivo = faltam X dias para o próximo dia marcado.
     */
    fun weekdayDueIn(days: List<Int>, lastDone: String?, today: LocalDate): Int {
        val last = (0..6).map { today.minusDays(it.toLong()) }.first { it.dayOfWeek.value in days }
        val done = lastDone?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (done == null || done < last) return -ChronoUnit.DAYS.between(last, today).toInt()
        return (1..7).first { today.plusDays(it.toLong()).dayOfWeek.value in days }
    }

    fun isOverdue(task: CleanTask): Boolean = (dueIn(task) ?: 0) <= 0 && task.lastDone != today()

    private fun cleanXp(task: CleanTask): Int = when {
        task.everyDays <= 1 -> 20
        task.everyDays <= 7 -> 40
        else -> 60
    }

    fun previewCleanXp(task: CleanTask): Int = cleanXp(task)

    fun completeClean(id: Long) = act("limpeza") { d0 ->
        val task = d0.cleanTasks.find { it.id == id } ?: return@act d0
        if (task.lastDone == today()) return@act d0
        val d = d0.copy(cleanTasks = d0.cleanTasks.map { if (it.id == id) it.copy(lastDone = today()) else it })
        gainXp(d, cleanXp(task), Stat.DISCIPLINA, "Limpeza: ${task.title}")
    }

    fun addCleanTask(room: String, title: String, everyDays: Int, weekdays: List<Int> = emptyList()) = update { d ->
        if (title.isBlank() || room.isBlank()) return@update d
        d.copy(cleanTasks = d.cleanTasks + CleanTask(nextId(), room.trim(), title.trim(), everyDays.coerceAtLeast(1), weekdays = cleanDays(weekdays)))
    }

    private fun cleanDays(days: List<Int>) = days.filter { it in 1..7 }.distinct().sorted()

    /** Corrige uma tarefa de limpeza (nome, cômodo, frequência ou dias da semana). */
    fun editCleanTask(t: CleanTask) = update { d ->
        if (t.title.isBlank() || t.room.isBlank()) return@update d
        d.copy(cleanTasks = d.cleanTasks.map {
            if (it.id == t.id) t.copy(title = t.title.trim(), room = t.room.trim(), everyDays = t.everyDays.coerceAtLeast(1), weekdays = cleanDays(t.weekdays)) else it
        })
    }

    fun duplicateCleanTask(id: Long) = update { d ->
        val i = d.cleanTasks.indexOfFirst { it.id == id }
        if (i < 0) return@update d
        d.copy(cleanTasks = d.cleanTasks.toMutableList().apply { add(i + 1, d.cleanTasks[i].copy(id = nextId(), lastDone = null)) })
    }

    fun duplicateGoal(id: Long) = update { d ->
        val i = d.goals.indexOfFirst { it.id == id }
        if (i < 0) return@update d
        d.copy(goals = d.goals.toMutableList().apply { add(i + 1, d.goals[i].copy(id = nextId(), current = 0.0, milestones = 0, doneOn = null)) })
    }

    fun duplicatePlan(id: Long) = update { d ->
        val i = d.plans.indexOfFirst { it.id == id }
        if (i < 0) return@update d
        d.copy(plans = d.plans.toMutableList().apply { add(i + 1, d.plans[i].copy(id = nextId(), name = d.plans[i].name + " (cópia)")) })
    }

    fun duplicateReward(id: Long) = update { d ->
        val i = d.rewards.indexOfFirst { it.id == id }
        if (i < 0) return@update d
        d.copy(rewards = d.rewards.toMutableList().apply { add(i + 1, d.rewards[i].copy(id = nextId())) })
    }

    fun deleteCleanTask(id: Long) = update { d -> d.copy(cleanTasks = d.cleanTasks.filterNot { it.id == id }) }

    /** Próxima etapa liberada da Dungeon (as etapas são feitas em ordem). */
    fun nextDungeonStep(): DungeonStep? = data.dungeon.firstOrNull { !it.done }

    fun completeDungeonStep(id: Int) = act("dungeon") { d0 ->
        val next = d0.dungeon.firstOrNull { !it.done } ?: return@act d0
        if (next.id != id) return@act d0
        var d = d0.copy(dungeon = d0.dungeon.map { if (it.id == id) it.copy(done = true) else it })
        d = gainXp(d, dungeonStepXp(next), Stat.DISCIPLINA, "Dungeon: ${next.title}")
        if (d.dungeon.all { it.done }) {
            d = d.copy(dungeonClears = d.dungeonClears + 1)
            d = gainXp(d, 300, Stat.DISCIPLINA, "DUNGEON RESGATE CONCLUÍDA")
        }
        d
    }

    fun dungeonStepXp(step: DungeonStep): Int = 50 * step.blocks

    fun resetDungeon() = update { d -> d.copy(dungeon = d.dungeon.map { it.copy(done = false) }) }

    // ------------------------------------------------------------------ timer

    fun setTimerDurations(focusMin: Int, breakMin: Int) = update { d ->
        if (d.timer.phase != TimerPhase.PARADO) return@update d
        d.copy(timer = d.timer.copy(focusMin = focusMin.coerceIn(1, 120), breakMin = breakMin.coerceIn(1, 60)))
    }

    fun setTimerLabel(label: String, stat: Stat) = update { d ->
        if (d.timer.phase != TimerPhase.PARADO) return@update d
        d.copy(timer = d.timer.copy(label = label, stat = stat))
    }

    fun startFocus() = update { d ->
        val t = d.timer
        val end = System.currentTimeMillis() + t.focusMin * 60_000L
        TimerAlarm.scheduleBlock(appContext, end, t.breakMin * 60_000L, t.label)
        TimerService.start(appContext)
        d.copy(timer = t.copy(phase = TimerPhase.FOCO, endAt = end, paused = false, pausedRemainingMs = 0))
    }

    fun pauseTimer() = update { d ->
        val t = d.timer
        if (t.phase == TimerPhase.PARADO || t.paused) return@update d
        TimerAlarm.cancel(appContext)
        val remaining = (t.endAt - System.currentTimeMillis()).coerceAtLeast(0)
        d.copy(timer = t.copy(paused = true, pausedRemainingMs = remaining, endAt = 0))
    }

    fun resumeTimer() = update { d ->
        val t = d.timer
        if (!t.paused) return@update d
        val end = System.currentTimeMillis() + t.pausedRemainingMs
        if (t.phase == TimerPhase.FOCO) {
            TimerAlarm.scheduleBlock(appContext, end, t.breakMin * 60_000L, t.label)
        } else {
            TimerAlarm.scheduleBreakEnd(appContext, end)
        }
        TimerService.start(appContext)
        d.copy(timer = t.copy(paused = false, endAt = end, pausedRemainingMs = 0))
    }

    fun setStrict(on: Boolean) = update { d -> d.copy(timer = d.timer.copy(strict = on)) }

    /** Modo foco rígido: o jogador saiu do app durante o foco. */
    fun failFocus() = update { d ->
        val t = d.timer
        if (t.phase != TimerPhase.FOCO || t.paused) return@update d
        TimerAlarm.cancel(appContext)
        Sfx.play(Sfx.Sound.PENALTY, 1f)
        notify("☠ Bloco falhou: você saiu do app durante o foco. Sem XP desta vez.")
        addLog(
            d.copy(timer = t.copy(phase = TimerPhase.PARADO, endAt = 0, paused = false, pausedRemainingMs = 0)),
            "Bloco de foco falhou (saiu do app): ${t.label}"
        )
    }

    // ---- modo 15 minutos (limpeza)

    /** Tempo estimado de uma tarefa de limpeza, pela frequência. */
    fun estimateMinutes(task: CleanTask): Int = when {
        task.everyDays <= 1 -> 5
        task.everyDays <= 7 -> 10
        else -> 15
    }

    /** Escolhe as tarefas mais atrasadas que cabem em [minutes] minutos. */
    fun quickClean(minutes: Int = 15, tasks: List<CleanTask> = data.cleanTasks): List<CleanTask> {
        val candidates = tasks.filter { it.lastDone != today() }
            .sortedBy { dueIn(it) ?: Int.MIN_VALUE }
        val picked = mutableListOf<CleanTask>()
        var left = minutes
        for (t in candidates) {
            val m = estimateMinutes(t)
            if (m <= left) { picked += t; left -= m }
            if (left < 5) break
        }
        return picked
    }

    fun stopTimer() = update { d ->
        TimerAlarm.cancel(appContext)
        d.copy(timer = d.timer.copy(phase = TimerPhase.PARADO, endAt = 0, paused = false, pausedRemainingMs = 0))
    }

    /** XP de um bloco: 1 por minuto; blocos de Disciplina (limpeza) valem 50% a mais. */
    fun blockXp(t: TimerState = data.timer): Int {
        val base = t.focusMin.coerceAtLeast(5)
        return if (t.stat == Stat.DISCIPLINA) base * 3 / 2 else base
    }

    /** Tempo restante da fase atual, em ms. */
    fun remainingMs(t: TimerState = data.timer): Long = when {
        t.phase == TimerPhase.PARADO -> t.focusMin * 60_000L
        t.paused -> t.pausedRemainingMs
        else -> (t.endAt - now).coerceAtLeast(0)
    }

    private fun checkTimer() {
        val t = data.timer
        if (t.phase == TimerPhase.PARADO || t.paused || t.endAt <= 0) return
        if (System.currentTimeMillis() < t.endAt) return
        finishPhase()
    }

    private fun finishPhase() = update { d0 ->
        val t = d0.timer
        val nowMs = System.currentTimeMillis()
        when (t.phase) {
            TimerPhase.FOCO -> {
                val today = today()
                val blocks = if (t.blocksDate == today) t.blocksToday + 1 else 1
                // A pausa começa quando o foco terminou de verdade (mesmo se o app estava fechado).
                val breakEnd = t.endAt + t.breakMin * 60_000L
                val newTimer = if (breakEnd > nowMs) {
                    t.copy(phase = TimerPhase.PAUSA, endAt = breakEnd, blocksToday = blocks, blocksDate = today)
                } else {
                    t.copy(phase = TimerPhase.PARADO, endAt = 0, blocksToday = blocks, blocksDate = today)
                }
                Feedback.phaseEnd(appContext)
                notify("Bloco $blocks concluído! Pausa de ${t.breakMin} min: levante, beba água. Nada de deitar.")
                val d = d0.copy(timer = newTimer)
                gainXp(d, blockXp(t), t.stat, "Bloco de foco: ${t.label}")
            }
            TimerPhase.PAUSA -> {
                Feedback.phaseEnd(appContext)
                notify("Pausa encerrada. Próximo bloco te espera.")
                d0.copy(timer = t.copy(phase = TimerPhase.PARADO, endAt = 0))
            }
            TimerPhase.PARADO -> d0
        }
    }

    // ----------------------------------------------------------------- treino

    fun workoutXp(minutes: Int): Int = (minutes / 2).coerceIn(10, 60)

    fun splitLabel(split: Map<Stat, Int>): String {
        val total = split.values.filter { it > 0 }.sum().coerceAtLeast(1)
        return split.filterValues { it > 0 }.entries.sortedByDescending { it.value }
            .joinToString(" · ") { "${it.key.short} ${it.value * 100 / total}%" }
    }

    fun logPlan(plan: WorkoutPlan, minutes: Int, done: List<String>, notes: String) = act("treino") { d0 ->
        val w = Workout(
            id = nextId(), date = today(), minutes = minutes, notes = notes.trim(),
            planName = plan.name, place = plan.place, statSplit = plan.statSplit, exercisesDone = done,
            muscles = plan.exercises.filter { done.isEmpty() || it.name in done }.flatMap { it.muscles }.distinct()
        )
        var d = d0.copy(workouts = listOf(w) + d0.workouts)
        d = gainXpSplit(d, workoutXp(minutes), plan.statSplit, "Treino: ${plan.name} ($minutes min)")
        val doneNames = if (done.isEmpty()) plan.exercises.map { it.name } else done
        completeLinkedQuests(d, plan.id, doneNames)
    }

    /** A quest está valendo agora (não feita, é dia dela e não está só agendada para depois)? */
    private fun availableNow(q: Quest): Boolean =
        !q.penalty && !isDone(q) && (!q.daily || activeOn(q)) && !isScheduled(q)

    /**
     * Quests ligadas ao treino: registrar o treino [planId] (ou fazer um dos [exercises]) conclui sozinho.
     * Quest só com treino: conclui ao registrar esse treino. Quest com exercício: conclui quando ele é feito.
     */
    internal fun completeLinkedQuests(d0: GameData, planId: Long?, exercises: List<String>): GameData {
        val names = exercises.map { it.trim().lowercase() }.toSet()
        var d = d0
        d0.quests.filter { q ->
            availableNow(q) && (q.planId != null || q.exercise.isNotBlank()) &&
                (if (q.exercise.isNotBlank()) q.exercise.lowercase() in names && (q.planId == null || planId == null || q.planId == planId)
                else q.planId == planId)
        }.forEach { q ->
            d = completeQuestIn(d, q.id)
            notify("✔ Quest concluída pelo treino: ${q.title}")
        }
        return d
    }

    /** Cria uma quest ligada a um treino (botão "Virar quest" do treino). */
    fun addPlanQuest(plan: WorkoutPlan, weekdays: List<Int>, weekly: Boolean) {
        val stat = plan.statSplit.maxByOrNull { it.value }?.key ?: Stat.FORCA
        addQuest(
            "Treino: ${plan.name}", stat, Difficulty.C, daily = !weekly, weekdays = if (weekly) emptyList() else weekdays,
            recur = if (weekly) "SEMANAL" else "", planId = plan.id
        )
    }

    fun savePlan(plan: WorkoutPlan) = update { d ->
        if (plan.name.isBlank()) return@update d
        if (d.plans.any { it.id == plan.id }) d.copy(plans = d.plans.map { if (it.id == plan.id) plan else it })
        else d.copy(plans = d.plans + plan.copy(id = nextId()))
    }

    /** Apaga o treino; as quests ligadas a ele continuam, só perdem a ligação. */
    fun deletePlan(id: Long) = update { d ->
        d.copy(plans = d.plans.filterNot { it.id == id }, quests = d.quests.map { if (it.planId == id) it.copy(planId = null) else it })
    }

    fun logWorkout(type: WorkoutType, minutes: Int, notes: String) = act("treino") { d0 ->
        val w = Workout(nextId(), today(), type, minutes, notes.trim())
        val d = d0.copy(workouts = listOf(w) + d0.workouts)
        gainXp(d, workoutXp(minutes), type.stat, "Treino: ${type.label} ($minutes min)")
    }

    fun deleteWorkout(id: Long) = update { d -> d.copy(workouts = d.workouts.filterNot { it.id == id }) }

    /**
     * Melhor série do exercício. Com peso: a de maior 1RM estimado. Só com o peso do corpo
     * (flexão, agachamento livre...): a de mais repetições.
     */
    fun bestLift(exercise: String, d: GameData = data): LiftRecord? {
        val all = d.lifts.filter { it.exercise == exercise }
        return all.filter { it.weightKg > 0 }.maxByOrNull { it.oneRepMax } ?: all.maxByOrNull { it.reps }
    }

    /** Peso 0 = só o peso do corpo: o recorde passa a ser o número de repetições. */
    fun liftScore(l: LiftRecord): Double = if (l.weightKg > 0) l.oneRepMax else l.reps.toDouble()

    fun liftLabel(l: LiftRecord): String = if (l.weightKg > 0) "${fmtKg(l.weightKg)} x ${l.reps}" else "peso do corpo x ${l.reps}"

    fun logLift(exercise: String, weightKg: Double, reps: Int) = act("série") { d0 ->
        if (exercise.isBlank() || weightKg < 0 || reps <= 0) return@act d0
        val bodyweight = weightKg <= 0
        val previous = d0.lifts.filter { it.exercise == exercise && (it.weightKg <= 0) == bodyweight }.maxOfOrNull { liftScore(it) }
        val rec = LiftRecord(nextId(), today(), exercise.trim(), maxOf(0.0, weightKg), reps)
        var d = d0.copy(lifts = listOf(rec) + d0.lifts)
        d = gainXp(d, 10, Stat.FORCA, "Série: $exercise ${liftLabel(rec)}")
        if (previous != null && liftScore(rec) > previous) {
            d = gainXp(d, 40, Stat.FORCA, "NOVO RECORDE em $exercise")
        }
        completeLinkedQuests(d, null, listOf(exercise))
    }

    fun deleteLift(id: Long) = update { d -> d.copy(lifts = d.lifts.filterNot { it.id == id }) }

    fun fmtKg(v: Double): String =
        if (v % 1.0 == 0.0) "${v.toInt()} kg" else "%.1f kg".format(v)

    // --------------------------------------------------------------- migração

    private const val FINANCE_VERSION = 1

    /**
     * Converte dados de versões antigas para o formato atual, sem perder nada.
     * Cada mudança grande ganha um passo aqui.
     */
    internal fun migrate(d0: GameData): GameData {
        var d = d0
        if (d.fixVersion < 1) {
            // Correção 1.0.18: atributos só sobem com atividades (sem pontos livres)
            // e o XP de presente da boas-vindas é retirado.
            val gifts = d.log.filter { it.text.startsWith("Despertar concluído") || it.text.startsWith("CONQUISTA: Despertar") }
            val giftXp = gifts.sumOf { e -> Regex("\\+(\\d+) XP").find(e.text)?.groupValues?.get(1)?.toIntOrNull() ?: 0 }
            var p = d.player.copy(freePoints = 0)
            if (giftXp > 0 && p.prestige == 0) {
                val total = (p.totalXp - giftXp).coerceAtLeast(0)
                var level = 1
                var xp = total
                while (level < MAX_LEVEL && xp >= xpToNext(level)) {
                    xp -= xpToNext(level)
                    level++
                }
                var disXp = (p.statXp[Stat.DISCIPLINA] ?: 0) - 50
                var disLv = p.stats[Stat.DISCIPLINA] ?: 1
                while (disXp < 0 && disLv > 1) { disLv--; disXp += statXpToNext(disLv) }
                p = p.copy(
                    level = level, xp = xp, totalXp = total,
                    statXp = p.statXp + (Stat.DISCIPLINA to disXp.coerceAtLeast(0)),
                    stats = p.stats + (Stat.DISCIPLINA to disLv)
                )
                // tira o presente do histórico diário de XP
                var left = giftXp
                val byDate = d.xpByDate.toSortedMap().mapValues { (_, v) ->
                    val take = minOf(v, left); left -= take; v - take
                }.filterValues { it > 0 }
                d = d.copy(xpByDate = byDate, log = d.log - gifts.toSet())
            }
            d = d.copy(player = p, achievements = d.achievements - "despertar", fixVersion = 1)
        }
        if (d.fixVersion < 2) {
            // Água passa de copos para ml (copo de 250 ml).
            d = d.copy(
                waterMl = if (d.waterDate == today()) d.waterCups * 250 else 0,
                waterGoalMl = (d.waterGoal * 250).coerceIn(500, 6000),
                fixVersion = 2
            )
        }
        if (d.financeVersion < 1) {
            // Gastos/entradas antigos viram transações do extrato.
            val tx = d.expenses.map {
                Transaction(it.id, it.date, it.amount, income = false, category = it.category, description = it.description, essential = it.essential)
            } + d.incomes.map {
                Transaction(it.id, it.date, it.amount, income = true, description = it.description)
            }
            // Dívidas antigas viram pagamentos únicos com o valor que faltava.
            val ym = YearMonth.now().toString()
            val bills = d.debts.filter { !it.defeated }.map {
                Bill(it.id, it.name, it.remaining, BillKind.UNICA, dueDay = YearMonth.now().lengthOfMonth(), startMonth = ym)
            }
            d = d.copy(
                transactions = (d.transactions + tx).sortedByDescending { it.id },
                bills = d.bills + bills,
                expenses = emptyList(), incomes = emptyList(), debts = emptyList(),
                financeVersion = 1
            )
        }
        return d
    }

    // -------------------------------------------------------- aparência

    /** Tema por carreira: evolui com o nível. Depois do Prestígio, fica no tema Rank S. */
    fun careerTheme(p: Player = data.player): String = when {
        p.prestige > 0 || p.level >= 70 -> "RANK_S"
        p.level >= 50 -> "MONARCA"
        p.level >= 35 -> "PORTAL_VERMELHO"
        p.level >= 20 -> "MANHWA"
        p.level >= 10 -> "SISTEMA"
        else -> "RANK_E"
    }

    /** Faixas de nível de cada tema da carreira (para mostrar nas Configurações). */
    val careerSteps = listOf(
        1 to "RANK_E", 10 to "SISTEMA", 20 to "MANHWA", 35 to "PORTAL_VERMELHO", 50 to "MONARCA", 70 to "RANK_S"
    )

    fun effectiveTheme(): String = if (data.settings.careerTheme) careerTheme() else data.settings.theme

    fun setCareerTheme(on: Boolean) = update { d -> d.copy(settings = d.settings.copy(careerTheme = on)) }

    fun setVolume(v: Float) {
        Sfx.volume = v
        update { d -> d.copy(settings = d.settings.copy(sfxVolume = v.coerceIn(0f, 1f))) }
    }

    /** Conclui a tela de boas-vindas com os dados informados. */
    fun completeOnboarding(name: String, profile: DietProfile, weightKg: Double?, careerTheme: Boolean, theme: String) {
        update { d ->
            var nd = d.copy(
                player = d.player.copy(name = name.trim().ifEmpty { "Caçador" }),
                dietProfile = profile,
                settings = d.settings.copy(onboarded = true, careerTheme = careerTheme, theme = theme)
            )
            if (weightKg != null && weightKg in 20.0..400.0 && nd.weights.none { it.date == today() }) {
                nd = nd.copy(weights = (nd.weights + WeightEntry(today(), weightKg)).sortedBy { it.date })
            }
            // Sem XP de presente: o Jogador começa no nível 1 e só evolui com atividades reais.
            addLog(nd, "Jogador registrado: ${nd.player.name}")
        }
    }

    fun setTheme(name: String) = update { d -> d.copy(settings = d.settings.copy(theme = name)) }

    fun setSound(enabled: Boolean) {
        Sfx.enabled = enabled
        update { d -> d.copy(settings = d.settings.copy(soundEnabled = enabled)) }
    }

    /** Arquivo da foto de perfil (fica só no celular). */
    fun avatarFile(): java.io.File = java.io.File(appContext.filesDir, "avatar.jpg")

    fun avatarChanged() = update { d -> d.copy(settings = d.settings.copy(avatarVersion = System.currentTimeMillis())) }

    /** Foto original (sem filtro), para poder trocar de estilo ou voltar atrás. */
    fun avatarOriginalFile(): java.io.File = java.io.File(appContext.filesDir, "avatar_original.jpg")

    fun removeAvatar() {
        avatarFile().delete()
        avatarOriginalFile().delete()
        avatarChanged()
    }

    // ------------------------------------------------------------ conquistas

    private fun checkAchievements(d0: GameData): GameData {
        val news = Achievements.all.filter { it.id !in d0.achievements && it.done(d0) }
        if (news.isEmpty()) return d0
        var d = d0.copy(achievements = d0.achievements + news.associate { it.id to today() })
        news.forEach { a ->
            d = gainXp(d, 50, null, "CONQUISTA: ${a.name}")
            notify("Novo título liberado: \"${a.title}\" (equipe no Status)")
        }
        return d
    }

    fun equipTitle(title: String) = update { d -> d.copy(equippedTitle = title) }

    /** Título exibido: o equipado ou o do nível. */
    fun displayTitle(): String = data.equippedTitle.ifBlank { title(data.player.level) }

    // ------------------------------------------------------ relatório semanal

    data class WeekReport(
        val xp: Int,
        val dailyDone: Int,
        val spent: Double,
        val workouts: Int,
        val workoutMinutes: Int,
        val studyMinutes: Int,
        val weightDelta: Double?
    )

    fun weekReport(): WeekReport {
        val d = data
        val start = LocalDate.now().minusDays(6).toString()
        val days = (0..6).map { LocalDate.now().minusDays(it.toLong()).toString() }.toSet()
        val weights = d.weights.filter { it.date >= LocalDate.now().minusDays(7).toString() }
        return WeekReport(
            xp = d.xpByDate.filterKeys { it in days }.values.sum(),
            dailyDone = (d.dailyClears + d.lastDailyClear).distinct().count { it in days },
            spent = d.transactions.filter { it.date >= start && !it.income && it.transferTo == null }.sumOf { it.amount },
            workouts = d.workouts.count { it.date >= start },
            workoutMinutes = d.workouts.filter { it.date >= start }.sumOf { it.minutes },
            studyMinutes = d.studySessions.filter { it.date >= start }.sumOf { it.minutes },
            weightDelta = if (weights.size >= 2) weights.last().kg - weights.first().kg else null
        )
    }

    /** Pagamentos que vencem hoje ou amanhã e ainda não foram pagos. */
    fun billsDueSoon(): List<BillDue> {
        val today = LocalDate.now()
        val ym = YearMonth.now()
        return (duesForMonth(ym) + duesForMonth(ym.plusMonths(1)))
            .filter { !it.paid && !it.dueDate.isBefore(today) && !it.dueDate.isAfter(today.plusDays(1)) }
    }

    // ------------------------------------------------------------ lembrete

    fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        update { d -> d.copy(settings = d.settings.copy(reminderEnabled = enabled, reminderHour = hour, reminderMinute = minute)) }
        Reminder.schedule(appContext, data.settings)
    }

    /** Texto do lembrete diário, ou null se não há nada pendente. */
    fun reminderText(): String? {
        checkNewDay()
        val daily = dailyToday()
        val pending = daily.count { !isDone(it) }
        val penalties = data.quests.count { it.penalty && it.lastDone == null }
        if (pending == 0 && penalties == 0) return null
        val parts = mutableListOf<String>()
        if (pending > 0) parts += "Missão Diária: $pending de ${daily.size} pendente(s)"
        if (penalties > 0) parts += "$penalties penalidade(s) ativa(s)"
        return parts.joinToString(" · ") + ". Sequência atual: ${data.player.streak} dia(s)."
    }

    // ----------------------------------------------------------------- backup

    /** Backup completo: o arquivo principal junto com o arquivo histórico. */
    fun exportJson(): String = exportJson(avatarDataUrl())

    /**
     * Backup com a foto de perfil junto (campo "avatar", imagem em base64 — o mesmo formato da versão web).
     * [avatar] = null deixa a foto de fora.
     */
    fun exportJson(avatar: String?, withPetPhotos: Boolean = true): String {
        val obj = json.encodeToJsonElement(GameData.serializer(), withArchive(data, readArchive())).jsonObject
        var out: Map<String, kotlinx.serialization.json.JsonElement> = obj
        if (avatar != null) out = out + ("avatar" to kotlinx.serialization.json.JsonPrimitive(avatar))
        // fotos dos pets (no backup completo; no QR code ficam de fora para não precisar de QR codes demais)
        if (withPetPhotos) {
            val photos = data.pets.mapNotNull { p ->
                runCatching { petFileDataUrl(p.id) }.getOrNull()?.let { p.id.toString() to kotlinx.serialization.json.JsonPrimitive(it) }
            }.toMap()
            if (photos.isNotEmpty()) out = out + ("petPhotos" to kotlinx.serialization.json.JsonObject(photos))
        }
        return kotlinx.serialization.json.JsonObject(out).toString()
    }

    private fun petFileDataUrl(id: Long): String? {
        val f = petPhotoFile(id)
        return if (f.exists()) "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(f.readBytes()) else null
    }

    /** Foto de perfil como data URL (data:image/jpeg;base64,...). [maxSide] > 0 reduz a foto (para o QR code). */
    fun avatarDataUrl(maxSide: Int = 0): String? = runCatching {
        val f = avatarFile()
        if (!f.exists()) return null
        var bytes = f.readBytes()
        if (maxSide > 0) {
            val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            val k = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
            val small = if (k < 1f) android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt(), (bmp.height * k).toInt(), true) else bmp
            val out = java.io.ByteArrayOutputStream()
            small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 70, out)
            bytes = out.toByteArray()
        }
        "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(bytes)
    }.getOrNull()

    fun importJson(raw: String, silent: Boolean = false): Boolean {
        val obj = runCatching { json.parseToJsonElement(raw.trim()).jsonObject }.getOrNull() ?: return false
        val parsed = runCatching { json.decodeFromJsonElement(GameData.serializer(), kotlinx.serialization.json.JsonObject(obj - "avatar" - "petPhotos")) }.getOrNull() ?: return false
        // fotos dos pets que vieram no backup
        (obj["petPhotos"] as? kotlinx.serialization.json.JsonObject)?.forEach { (id, v) ->
            val url = (v as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@forEach
            if (url.startsWith("data:image")) runCatching {
                petPhotoFile(id.toLongOrNull() ?: return@forEach).writeBytes(java.util.Base64.getDecoder().decode(url.substringAfter(",")))
            }
        }
        // Foto de perfil que veio no backup (do celular, iPhone ou computador)
        val avatar = (obj["avatar"] as? kotlinx.serialization.json.JsonPrimitive)?.content
        if (avatar != null && avatar.startsWith("data:image")) runCatching {
            avatarFile().writeBytes(java.util.Base64.getDecoder().decode(avatar.substringAfter(",")))
            avatarOriginalFile().delete()
        }
        TimerAlarm.cancel(appContext)
        // O backup já traz o histórico completo: o arquivo antigo é substituído.
        runCatching { archiveFile().delete() }
        update { archiveOld(migrate(parsed).copy(archivedTx = 0, archivedMeals = 0, timer = parsed.timer.copy(phase = TimerPhase.PARADO, endAt = 0, paused = false))) }
        if (avatar != null) avatarChanged()
        Reminder.schedule(appContext, data.settings)
        if (!silent) notify("Backup restaurado.")
        return true
    }

    fun resetAll() {
        TimerAlarm.cancel(appContext)
        runCatching { archiveFile().delete() }
        update { GameData(lastDayChecked = today(), financeVersion = FINANCE_VERSION) }
        notify("Progresso zerado. Um novo despertar.")
    }

    // --------------------------------------------------- arquivo histórico

    const val KEEP_TX_DAYS = 365L
    const val KEEP_MEAL_DAYS = 90L

    /** Separa o que é antigo (vai para o arquivo) do que continua no arquivo principal. */
    internal fun splitForArchive(d: GameData, today: LocalDate): Pair<GameData, Archive> {
        val txCut = today.minusDays(KEEP_TX_DAYS).toString()
        val mealCut = today.minusDays(KEEP_MEAL_DAYS).toString()
        val (oldTx, keepTx) = d.transactions.partition { it.date < txCut }
        val (oldMeals, keepMeals) = d.meals.partition { it.date < mealCut }
        return d.copy(transactions = keepTx, meals = keepMeals) to Archive(oldTx, oldMeals)
    }

    /** Junta dois arquivos sem repetir registros (mais novos primeiro). */
    internal fun mergeArchive(a: Archive, b: Archive): Archive = Archive(
        transactions = (b.transactions + a.transactions).distinctBy { it.id }.sortedByDescending { it.date },
        meals = (b.meals + a.meals).distinctBy { it.id }.sortedByDescending { it.date }
    )

    /** Devolve os dados com o histórico arquivado de volta dentro (para o backup). */
    internal fun withArchive(d: GameData, a: Archive): GameData = d.copy(
        transactions = (d.transactions + a.transactions).distinctBy { it.id }.sortedByDescending { it.date },
        meals = (d.meals + a.meals).distinctBy { it.id }.sortedByDescending { it.date },
        archivedTx = 0,
        archivedMeals = 0
    )

    private fun archiveFile(): java.io.File = java.io.File(appContext.filesDir, "arquivo.json")

    /** Lê o arquivo histórico (vazio se não existir). Null se existir mas estiver ilegível. */
    private fun readArchiveOrNull(): Archive? {
        val f = archiveFile()
        if (!f.exists()) return Archive()
        return runCatching { json.decodeFromString<Archive>(f.readText()) }.getOrNull()
    }

    fun readArchive(): Archive = if (::appContext.isInitialized) readArchiveOrNull() ?: Archive() else Archive()

    /** Lançamentos arquivados (para ver no extrato). */
    fun archivedTransactions(): List<Transaction> = readArchive().transactions

    /**
     * Move os registros antigos para o arquivo histórico.
     * Grava o arquivo primeiro (em arquivo temporário + troca) e só depois tira do principal:
     * se algo falhar no meio, nada se perde (no máximo fica repetido, e a junção tira a repetição).
     */
    private fun archiveOld(d: GameData): GameData {
        if (!::appContext.isInitialized) return d
        val (kept, old) = splitForArchive(d, LocalDate.now())
        if (old.transactions.isEmpty() && old.meals.isEmpty()) return d
        val existing = readArchiveOrNull() ?: return d // arquivo ilegível: não mexe em nada
        val merged = mergeArchive(existing, old)
        val ok = runCatching {
            val f = archiveFile()
            val tmp = java.io.File(f.path + ".tmp")
            tmp.writeText(json.encodeToString(merged))
            if (!tmp.renameTo(f)) { f.delete(); check(tmp.renameTo(f)) }
        }.isSuccess
        return if (ok) kept.copy(archivedTx = merged.transactions.size, archivedMeals = merged.meals.size) else d
    }

    data class WeightProgress(
        val start: WeightEntry,
        val current: WeightEntry,
        val lowest: WeightEntry,
        /** Quanto mudou desde o início (negativo = perdeu). */
        val change: Double,
        /** Fração do caminho até a meta (0 a 1), ou null sem meta. */
        val goalFraction: Float?,
        /** kg por semana (negativo = perdendo), pelas pesagens das últimas 6 semanas. */
        val weeklyRate: Double?,
        /** Data prevista para chegar na meta no ritmo atual. */
        val eta: LocalDate?,
        /** Data da primeira pesagem que alcançou a meta. */
        val goalReachedOn: String?
    )
    private const val KEY = "game_data"
}
