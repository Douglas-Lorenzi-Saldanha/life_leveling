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

    private lateinit var appContext: Context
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

    /** Estado anterior à última ação, para o botão Desfazer. */
    private var undoSnapshot: GameData? = null
    var undoLabel by mutableStateOf<String?>(null)
        private set
    var undoUntil by mutableLongStateOf(0L)
        private set

    private var initialized = false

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
    }

    private fun update(block: (GameData) -> GameData) {
        data = checkAchievements(block(data))
        if (!initialized) return
        mainHandler.removeCallbacks(saveRunnable)
        mainHandler.postDelayed(saveRunnable, 400)
    }

    /**
     * Executa uma ação do jogador guardando o estado anterior,
     * para que ela possa ser desfeita por alguns segundos.
     */
    private fun act(label: String, block: (GameData) -> GameData) {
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

    private fun stamp(): String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))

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

    fun xpToNext(level: Int): Int = 100 + (level - 1) * 50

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

    /** Bônus permanente de XP do Prestígio: +10% por estrela. */
    fun prestigeMultiplier(p: Player = data.player): Double = 1.0 + 0.1 * p.prestige

    /**
     * Dá XP ao jogador e divide entre os atributos conforme [split]
     * (ex.: FOR 60, VIT 40 = 60% do XP em Força e 40% em Vitalidade).
     */
    internal fun gainXpSplit(d: GameData, base: Int, split: Map<Stat, Int>, reason: String): GameData {
        val p = d.player
        val amount = kotlin.math.round(base * prestigeMultiplier(p)).toInt()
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
                while (sx >= 100) {
                    sx -= 100
                    sv++
                    ups++
                }
                statXp = statXp + (stat to sx)
                stats = stats + (stat to sv)
                if (ups > 0) notify("${stat.label} aumentou! +$ups")
            }
        }

        if (leveled && d.settings.careerTheme && careerTheme(p) != careerTheme(p.copy(level = level))) {
            val t = com.lorenziinfo.lifeleveling.ui.AppTheme.from(careerTheme(p.copy(level = level)))
            notify("EVOLUÇÃO! Seu Sistema agora usa o tema ${t.label}.")
        }

        val bonus = if (p.prestige > 0) " (bônus ★${p.prestige})" else ""
        notify("$reason  +$amount XP · +${crystalsFor(amount)} 💎$bonus")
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
            crystals = d.crystals + crystalsFor(amount),
            hp = (d.hp + maxOf(1, amount / 10)).coerceAtMost(MAX_HP),
            player = p.copy(
                level = level, xp = xp, totalXp = p.totalXp + amount,
                freePoints = free, stats = stats, statXp = statXp
            ),
            log = (listOf(LogEntry(stamp(), "$reason (+$amount XP)")) + d.log).take(100)
        )
    }

    private fun addLog(d: GameData, text: String): GameData =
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
            val hasDaily = d.quests.any { it.daily }
            if (d.lastDayChecked.isNotEmpty() && hasDaily) {
                val yesterday = now.minusDays(1).toString()
                val clearedYesterday = d.lastDailyClear == yesterday || d.lastDailyClear == t
                val lastClear = runCatching { LocalDate.parse(d.lastDailyClear) }.getOrNull()
                val lastCheck = runCatching { LocalDate.parse(d.lastDayChecked) }.getOrNull() ?: now.minusDays(1)
                val missed = if (lastClear != null) ChronoUnit.DAYS.between(lastClear, now).toInt() - 1
                else ChronoUnit.DAYS.between(lastCheck, now).toInt()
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
        return d.copy(lastDayChecked = t)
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
        notify("${r.glyph} Recompensa liberada: ${r.name}. Aproveite sem culpa!")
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

    /** Marcou um hábito ruim: perde HP. Se o HP zerar, cai uma penalidade. */
    fun registerBadHabit(id: Long) = act("hábito ruim") { d0 ->
        val h = d0.badHabits.find { it.id == id } ?: return@act d0
        var d = addLog(d0.copy(hp = d0.hp - h.damage), "Hábito ruim: ${h.name} (-${h.damage} HP)")
        if (d.hp <= 0) {
            Sfx.play(Sfx.Sound.PENALTY, 1f)
            notify("☠ SEU HP CHEGOU A ZERO. Penalidade aplicada: -50 💎 e uma quest de penalidade.")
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
            notify("-${h.damage} HP (${d.hp}/$MAX_HP). Cumpra missões para recuperar.")
        }
        d
    }

    fun saveBadHabit(h: BadHabit) = update { d ->
        if (h.name.isBlank()) return@update d
        if (d.badHabits.any { it.id == h.id }) d.copy(badHabits = d.badHabits.map { if (it.id == h.id) h else it })
        else d.copy(badHabits = d.badHabits + h.copy(id = nextId()))
    }

    fun deleteBadHabit(id: Long) = update { d -> d.copy(badHabits = d.badHabits.filterNot { it.id == id }) }

    fun isDone(q: Quest): Boolean =
        if (q.daily) q.lastDone == today() else q.lastDone != null

    /** Quantas vezes a quest já foi feita (para quests que repetem, como "encher a garrafa 4x"). */
    fun questCount(q: Quest): Int = when {
        isDone(q) -> q.times.coerceAtLeast(1)
        q.daily && q.countDate != today() -> 0
        else -> q.doneCount
    }

    fun completeQuest(id: Long) = act("quest") { d0 ->
        val q = d0.quests.find { it.id == id } ?: return@act d0
        if (isDone(q)) return@act d0
        val t = today()
        val count = questCount(q) + 1
        val finished = count >= q.times
        var d = d0.copy(quests = d0.quests.map {
            if (it.id == id) it.copy(doneCount = count, countDate = t, lastDone = if (finished) t else it.lastDone) else it
        })
        d = gainXp(d, q.difficulty.xp, q.stat, if (q.times > 1) "Quest: ${q.title} ($count/${q.times})" else "Quest: ${q.title}")
        if (!finished) return@act d

        val daily = d.quests.filter { it.daily }
        if (q.daily && daily.isNotEmpty() && daily.all { it.lastDone == t } && d.lastDailyClear != t) {
            val streak = d.player.streak + 1
            d = d.copy(
                lastDailyClear = t,
                dailyClears = (d.dailyClears + t).distinct().takeLast(400),
                player = d.player.copy(streak = streak, bestStreak = maxOf(streak, d.player.bestStreak))
            )
            d = gainXp(d, 100, null, "MISSÃO DIÁRIA CONCLUÍDA")
            d = d.copy(hp = (d.hp + 20).coerceAtMost(MAX_HP))
            notify("Sequência: $streak dia(s)")
            if (streak % 7 == 0 && d.streakShields < MAX_SHIELDS) {
                d = d.copy(streakShields = d.streakShields + 1)
                notify("🛡 $streak dias seguidos! Você ganhou um Escudo de sequência (${d.streakShields}/$MAX_SHIELDS).")
            }
        }
        d
    }

    fun addQuest(title: String, stat: Stat, difficulty: Difficulty, daily: Boolean, times: Int = 1) = update { d ->
        if (title.isBlank()) return@update d
        d.copy(quests = d.quests + Quest(nextId(), title.trim(), stat, difficulty, daily, times = times.coerceIn(1, 20)))
    }

    /** Corrige uma quest (nome, atributo, dificuldade, repetições). O progresso de hoje é mantido. */
    fun editQuest(q: Quest) = update { d ->
        if (q.title.isBlank()) return@update d
        d.copy(quests = d.quests.map { if (it.id == q.id) q.copy(title = q.title.trim(), times = q.times.coerceIn(1, 20)) else it })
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

    fun addGoal(title: String, stat: Stat, target: Double, unit: String, deadline: String?) = update { d ->
        if (title.isBlank() || target <= 0) return@update d
        d.copy(goals = d.goals + Goal(nextId(), title.trim(), stat, target, unit.trim(), deadline = deadline))
    }

    fun editGoal(g: Goal) = update { d ->
        if (g.title.isBlank() || g.target <= 0) return@update d
        d.copy(goals = d.goals.map { if (it.id == g.id) g.copy(title = g.title.trim(), unit = g.unit.trim()) else it })
    }

    fun deleteGoal(id: Long) = act("objetivo") { d -> d.copy(goals = d.goals.filterNot { it.id == id }) }

    /** Avança (ou corrige) o progresso. Cada 25% dá XP; chegar a 100% dá o prêmio grande. */
    fun setGoalProgress(id: Long, value: Double) = act("progresso") { d0 ->
        val g = d0.goals.find { it.id == id } ?: return@act d0
        if (g.doneOn != null) return@act d0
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
        d.copy(goals = d.goals.map { if (it.id == id) updated else it })
    }

    fun deleteQuest(id: Long) = update { d -> d.copy(quests = d.quests.filterNot { it.id == id }) }

    // ---------------------------------------------------------------- limpeza

    /** Dias desde a última vez que a tarefa foi feita (null = nunca feita). */
    fun daysSince(task: CleanTask): Int? =
        task.lastDone?.let { s -> runCatching { ChronoUnit.DAYS.between(LocalDate.parse(s), LocalDate.now()).toInt() }.getOrNull() }

    /** Quantos dias faltam para vencer (negativo = vencida há X dias). null = nunca feita. */
    fun dueIn(task: CleanTask): Int? = daysSince(task)?.let { task.everyDays - it }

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

    fun addCleanTask(room: String, title: String, everyDays: Int) = update { d ->
        if (title.isBlank() || room.isBlank()) return@update d
        d.copy(cleanTasks = d.cleanTasks + CleanTask(nextId(), room.trim(), title.trim(), everyDays.coerceAtLeast(1)))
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
            planName = plan.name, place = plan.place, statSplit = plan.statSplit, exercisesDone = done
        )
        val d = d0.copy(workouts = listOf(w) + d0.workouts)
        gainXpSplit(d, workoutXp(minutes), plan.statSplit, "Treino: ${plan.name} ($minutes min)")
    }

    fun savePlan(plan: WorkoutPlan) = update { d ->
        if (plan.name.isBlank()) return@update d
        if (d.plans.any { it.id == plan.id }) d.copy(plans = d.plans.map { if (it.id == plan.id) plan else it })
        else d.copy(plans = d.plans + plan.copy(id = nextId()))
    }

    fun deletePlan(id: Long) = update { d -> d.copy(plans = d.plans.filterNot { it.id == id }) }

    fun logWorkout(type: WorkoutType, minutes: Int, notes: String) = act("treino") { d0 ->
        val w = Workout(nextId(), today(), type, minutes, notes.trim())
        val d = d0.copy(workouts = listOf(w) + d0.workouts)
        gainXp(d, workoutXp(minutes), type.stat, "Treino: ${type.label} ($minutes min)")
    }

    fun deleteWorkout(id: Long) = update { d -> d.copy(workouts = d.workouts.filterNot { it.id == id }) }

    fun bestLift(exercise: String): LiftRecord? =
        data.lifts.filter { it.exercise == exercise }.maxByOrNull { it.oneRepMax }

    fun logLift(exercise: String, weightKg: Double, reps: Int) = act("série") { d0 ->
        if (exercise.isBlank() || weightKg <= 0 || reps <= 0) return@act d0
        val previous = d0.lifts.filter { it.exercise == exercise }.maxOfOrNull { it.oneRepMax }
        val rec = LiftRecord(nextId(), today(), exercise.trim(), weightKg, reps)
        var d = d0.copy(lifts = listOf(rec) + d0.lifts)
        d = gainXp(d, 10, Stat.FORCA, "Série: $exercise ${fmtKg(weightKg)} x $reps")
        if (previous != null && rec.oneRepMax > previous) {
            d = gainXp(d, 40, Stat.FORCA, "NOVO RECORDE em $exercise")
        }
        d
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
                while (disXp < 0 && disLv > 1) { disXp += 100; disLv-- }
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

    // --------------------------------------------------------------- finanças

    fun money(v: Double): String = String.format(java.util.Locale("pt", "BR"), "R\$ %,.2f", v)

    /** Aceita "12,50", "12.50" e "1.234,56". */
    fun parseMoney(text: String): Double? {
        val t = text.trim().replace("R$", "").replace(" ", "")
        val normalized = if (t.contains(',')) t.replace(".", "").replace(',', '.') else t
        return normalized.toDoubleOrNull()?.takeIf { it > 0 }
    }

    /** Gold: soma de todas as contas, caixinhas e carteiras. */
    fun gold(): Double = data.wallets.sumOf { it.balance }

    fun walletTotal(w: Wallet): Double = w.balance + data.wallets.filter { it.parentId == w.id }.sumOf { it.balance }

    fun walletName(id: Long?): String = data.wallets.find { it.id == id }?.name ?: ""

    private fun applyToWallet(d: GameData, walletId: Long?, delta: Double): GameData =
        if (walletId == null) d
        else d.copy(wallets = d.wallets.map { if (it.id == walletId) it.copy(balance = it.balance + delta) else it })

    fun saveWallet(w: Wallet) = update { d ->
        if (w.name.isBlank()) return@update d
        if (d.wallets.any { it.id == w.id }) d.copy(wallets = d.wallets.map { if (it.id == w.id) w else it })
        else d.copy(wallets = d.wallets + w.copy(id = nextId()))
    }

    /** Apaga a carteira e as caixinhas dentro dela (o extrato continua). */
    fun deleteWallet(id: Long) = update { d ->
        d.copy(wallets = d.wallets.filterNot { it.id == id || it.parentId == id })
    }

    fun transfer(fromId: Long, toId: Long, amount: Double) = act("transferência") { d0 ->
        if (fromId == toId || amount <= 0) return@act d0
        val t = Transaction(nextId(), today(), amount, income = false, walletId = fromId, transferTo = toId, description = "Transferência")
        var d = applyToWallet(applyToWallet(d0, fromId, -amount), toId, amount)
        d = d.copy(transactions = listOf(t) + d.transactions)
        val to = d.wallets.find { it.id == toId }
        if (to?.kind == WalletKind.CAIXINHA) gainXp(d, 15, Stat.DISCIPLINA, "Dinheiro guardado em ${to.name}: ${money(amount)}")
        else addLog(d, "Transferência de ${money(amount)}")
    }

    private fun isSpending(t: Transaction) = !t.income && t.transferTo == null

    fun spentNonEssentialToday(): Boolean =
        data.transactions.any { it.date == today() && isSpending(it) && !it.essential }

    fun monthSpending(prefix: String): List<Transaction> =
        data.transactions.filter { it.date.startsWith(prefix) && isSpending(it) }

    fun monthIncome(prefix: String): List<Transaction> =
        data.transactions.filter { it.date.startsWith(prefix) && it.income }

    fun addExpense(amount: Double, category: ExpenseCategory, description: String, essential: Boolean, walletId: Long?) {
        val budget = data.settings.budgets[category] ?: 0
        val before = categorySpentThisMonth(category)
        addExpenseInternal(amount, category, description, essential, walletId)
        when (budgetAlert(before, before + amount, budget)) {
            "estourou" -> {
                val msg = "Orçamento de ${category.label} estourado: ${money(before + amount)} de ${money(budget.toDouble())}."
                notify("⚠ $msg")
                if (initialized) com.lorenziinfo.lifeleveling.timer.Daily.notify(appContext, 405, "[SISTEMA] Orçamento estourado", msg)
            }
            "80" -> {
                val msg = "Você já usou 80% do orçamento de ${category.label}: ${money(before + amount)} de ${money(budget.toDouble())}."
                notify("⚠ $msg")
                if (initialized) com.lorenziinfo.lifeleveling.timer.Daily.notify(appContext, 405, "[SISTEMA] Orçamento quase no limite", msg)
            }
        }
    }

    private fun addExpenseInternal(amount: Double, category: ExpenseCategory, description: String, essential: Boolean, walletId: Long?) = act("gasto") { d0 ->
        val t = Transaction(nextId(), today(), amount, income = false, walletId = walletId, category = category, description = description.trim(), essential = essential)
        var d = applyToWallet(d0, walletId, -amount).let { it.copy(transactions = listOf(t) + it.transactions) }
        val registeredToday = d0.transactions.count { it.date == today() && isSpending(it) }
        // Registrar gastos é um hábito: vale XP (até 5 registros por dia).
        d = if (registeredToday < 5) gainXp(d, 5, Stat.DISCIPLINA, "Gasto registrado: ${money(amount)}")
        else addLog(d, "Gasto registrado: ${money(amount)}")
        if (!essential && d.lastNoSpendDay == today()) {
            notify("Você já tinha fechado o dia sem supérfluo. O dia continua contado, mas fica o aviso.")
        }
        d
    }

    fun addIncome(amount: Double, description: String, walletId: Long?) = act("entrada") { d0 ->
        val t = Transaction(nextId(), today(), amount, income = true, walletId = walletId, description = description.trim())
        val d = applyToWallet(d0, walletId, amount).let { it.copy(transactions = listOf(t) + it.transactions) }
        addLog(d, "Entrada: ${money(amount)}")
    }

    /** Apaga um lançamento e desfaz o efeito dele no saldo. */
    fun deleteTransaction(id: Long) = update { d0 ->
        val t = d0.transactions.find { it.id == id } ?: return@update d0
        var d = d0
        when {
            t.transferTo != null -> {
                d = applyToWallet(d, t.walletId, t.amount)
                d = applyToWallet(d, t.transferTo, -t.amount)
            }
            t.income -> d = applyToWallet(d, t.walletId, -t.amount)
            else -> d = applyToWallet(d, t.walletId, t.amount)
        }
        if (t.billId != null) {
            d = d.copy(bills = d.bills.map { b ->
                if (b.id == t.billId) b.copy(paidMonths = b.paidMonths - (t.billMonth ?: t.date.substring(0, 7)), active = true) else b
            })
        }
        d.copy(transactions = d.transactions.filterNot { it.id == id })
    }

    // ---- pagamentos (contas fixas, parceladas e únicas)

    fun dueFor(bill: Bill, ym: YearMonth): BillDue? {
        val start = runCatching { YearMonth.parse(bill.startMonth) }.getOrNull() ?: return null
        if (ym.isBefore(start)) return null
        val index = ChronoUnit.MONTHS.between(start, ym).toInt() + 1
        val total = when (bill.kind) {
            BillKind.FIXA -> 0
            BillKind.PARCELADA -> bill.installments
            BillKind.UNICA -> 1
        }
        if (bill.kind != BillKind.FIXA && index > total) return null
        val day = bill.dueDay.coerceIn(1, ym.lengthOfMonth())
        return BillDue(bill, ym.toString(), index, total, ym.atDay(day), ym.toString() in bill.paidMonths)
    }

    fun duesForMonth(ym: YearMonth): List<BillDue> =
        data.bills.filter { it.active }.mapNotNull { dueFor(it, ym) }.sortedBy { it.dueDate }

    /** Cobranças de meses anteriores que ficaram sem pagar (até 12 meses atrás). */
    fun overdueDues(): List<BillDue> {
        val now = YearMonth.now()
        return (1..12).flatMap { k -> duesForMonth(now.minusMonths(k.toLong())) }.filter { !it.paid }
    }

    fun saveBill(bill: Bill) = update { d ->
        if (bill.name.isBlank() || bill.amount <= 0) return@update d
        if (d.bills.any { it.id == bill.id }) d.copy(bills = d.bills.map { if (it.id == bill.id) bill else it })
        else d.copy(bills = d.bills + bill.copy(id = nextId()))
    }

    fun deleteBill(id: Long) = update { d -> d.copy(bills = d.bills.filterNot { it.id == id }) }

    fun payBill(due: BillDue, amount: Double, walletId: Long?) = act("pagamento") { d0 ->
        val bill = d0.bills.find { it.id == due.bill.id } ?: return@act d0
        if (due.month in bill.paidMonths) return@act d0
        val label = when (bill.kind) {
            BillKind.PARCELADA -> "${bill.name} (${due.index}/${due.total})"
            else -> bill.name
        }
        val t = Transaction(
            nextId(), today(), amount, income = false, walletId = walletId,
            category = bill.category, description = label, essential = true, billId = bill.id, billMonth = due.month
        )
        var d = applyToWallet(d0, walletId, -amount)
        d = d.copy(
            transactions = listOf(t) + d.transactions,
            bills = d.bills.map { if (it.id == bill.id) it.copy(paidMonths = it.paidMonths + due.month) else it }
        )
        val onTime = !LocalDate.now().isAfter(due.dueDate)
        d = gainXp(d, if (onTime) 20 else 10, Stat.DISCIPLINA, if (onTime) "Pago em dia: $label" else "Pago (atrasado): $label")
        if (bill.kind == BillKind.PARCELADA && due.index == due.total) {
            d = gainXp(d, 100, Stat.DISCIPLINA, "PARCELAMENTO QUITADO: ${bill.name}")
        }
        if (bill.kind == BillKind.UNICA) {
            d = d.copy(bills = d.bills.map { if (it.id == bill.id) it.copy(active = false) else it })
        }
        d
    }

    /** Fecha o dia sem gasto supérfluo: +25 XP e conta na sequência. */
    fun closeNoSpendDay() = act("dia sem supérfluo") { d0 ->
        val t = today()
        if (d0.lastNoSpendDay == t || spentNonEssentialToday()) return@act d0
        val yesterday = LocalDate.now().minusDays(1).toString()
        val streak = if (d0.lastNoSpendDay == yesterday) d0.noSpendStreak + 1 else 1
        val d = d0.copy(lastNoSpendDay = t, noSpendStreak = streak)
        gainXp(d, 25, Stat.DISCIPLINA, "Dia sem supérfluo ($streak seguido(s))")
    }

    fun currentNoSpendStreak(): Int {
        val yesterday = LocalDate.now().minusDays(1).toString()
        return if (data.lastNoSpendDay == today() || data.lastNoSpendDay == yesterday) data.noSpendStreak else 0
    }

    // ---- lançamentos detectados nas notificações do banco

    fun addPending(p: com.lorenziinfo.lifeleveling.bank.BankNotif.Parsed, source: String) = update { d ->
        val nowMs = System.currentTimeMillis()
        // a mesma notificação pode chegar duas vezes: ignora repetida em 3 minutos
        val dup = d.pendingTx.any { it.amount == p.amount && it.merchant == p.merchant && nowMs - it.at < 180_000 }
        if (dup) return@update d
        val tx = PendingTx(nextId(), nowMs, p.amount, p.income, p.merchant, source)
        d.copy(pendingTx = (listOf(tx) + d.pendingTx).take(30))
    }

    fun dismissPending(id: Long) = update { d -> d.copy(pendingTx = d.pendingTx.filterNot { it.id == id }) }

    fun confirmPending(id: Long, category: ExpenseCategory, essential: Boolean, walletId: Long?) {
        val p = data.pendingTx.find { it.id == id } ?: return
        dismissPending(id)
        val desc = p.merchant.ifBlank { p.source }
        if (p.income) addIncome(p.amount, desc, walletId) else addExpense(p.amount, category, desc, essential, walletId)
    }

    fun setBankReading(on: Boolean) = update { d -> d.copy(settings = d.settings.copy(bankReading = on)) }

    // ---- orçamento por categoria

    fun setBudget(cat: ExpenseCategory, value: Int) = update { d ->
        val b = if (value <= 0) d.settings.budgets - cat else d.settings.budgets + (cat to value)
        d.copy(settings = d.settings.copy(budgets = b))
    }

    fun categorySpentThisMonth(cat: ExpenseCategory): Double =
        monthSpending(YearMonth.now().toString()).filter { (it.category ?: ExpenseCategory.OUTROS) == cat }.sumOf { it.amount }

    /** Aviso quando um gasto faz a categoria passar de 80% ou de 100% do orçamento. */
    fun budgetAlert(before: Double, after: Double, budget: Int): String? = when {
        budget <= 0 -> null
        before <= budget && after > budget -> "estourou"
        before < budget * 0.8 && after >= budget * 0.8 -> "80"
        else -> null
    }

    fun setNonEssentialLimit(value: Int) = update { d ->
        d.copy(settings = d.settings.copy(monthlyNonEssentialLimit = value.coerceAtLeast(0)))
    }

    // ------------------------------------------------------------------ dieta

    fun weekId(date: LocalDate = LocalDate.now()): String {
        val wf = java.time.temporal.WeekFields.ISO
        return "%d-W%02d".format(date.get(wf.weekBasedYear()), date.get(wf.weekOfWeekBasedYear()))
    }

    fun logWeight(kg: Double) = act("peso") { d0 ->
        if (kg <= 20 || kg > 400) return@act d0
        val t = today()
        val first = d0.weights.none { it.date == t }
        val d = d0.copy(weights = (d0.weights.filterNot { it.date == t } + WeightEntry(t, kg)).sortedBy { it.date })
        if (first) gainXp(d, 10, Stat.VITALIDADE, "Pesagem registrada: ${fmtKg(kg)}")
        else addLog(d, "Pesagem corrigida: ${fmtKg(kg)}")
    }

    fun setWeightGoal(kg: Double) = update { d -> d.copy(weightGoal = kg.coerceAtLeast(0.0)) }

    fun waterToday(): Int = if (data.waterDate == today()) data.waterCups else 0

    fun addWater(delta: Int) = update { d0 ->
        val t = today()
        val cups = ((if (d0.waterDate == t) d0.waterCups else 0) + delta).coerceIn(0, 30)
        var d = d0.copy(waterDate = t, waterCups = cups)
        if (cups >= d.waterGoal && d.waterRewardDate != t) {
            d = d.copy(waterRewardDate = t)
            d = gainXp(d, 15, Stat.VITALIDADE, "Meta de água do dia")
        } else if (delta > 0) {
            Sfx.play(Sfx.Sound.CHECK, 0.6f)
        }
        d
    }

    // ---- calorias (Mifflin-St Jeor)

    fun age(p: DietProfile = data.dietProfile): Int? =
        runCatching { java.time.Period.between(LocalDate.parse(p.birthDate), LocalDate.now()).years }.getOrNull()?.takeIf { it in 12..110 }

    fun currentWeight(): Double? = data.weights.lastOrNull()?.kg

    /** Taxa metabólica basal: o que o corpo gasta em repouso. */
    fun bmr(): Int? {
        val p = data.dietProfile
        val w = currentWeight() ?: return null
        val a = age(p) ?: return null
        if (p.heightCm < 100) return null
        val base = 10 * w + 6.25 * p.heightCm - 5 * a
        return (base + if (p.sex == Sex.MASCULINO) 5 else -161).toInt()
    }

    /** Gasto diário estimado = TMB x nível de atividade. */
    fun tdee(): Int? = bmr()?.let { (it * data.dietProfile.activity.factor).toInt() }

    /** Piso de segurança: nunca abaixo da TMB nem de 1500 (homens) / 1200 (mulheres). */
    fun calorieFloor(): Int {
        val minimum = if (data.dietProfile.sex == Sex.MASCULINO) 1500 else 1200
        return maxOf(minimum, bmr() ?: minimum)
    }

    fun exerciseKcalToday(): Int = if (data.hcDate == today()) data.hcActiveKcal else 0

    /** Meta de calorias do dia (null se o perfil estiver incompleto). */
    fun calorieTarget(): Int? {
        val t = tdee() ?: return null
        var target = t + data.dietProfile.goal.delta
        if (data.dietProfile.goal == DietGoal.EMAGRECER) target = maxOf(target, calorieFloor())
        if (data.dietProfile.addExerciseKcal) target += exerciseKcalToday()
        return target
    }

    fun kcalToday(): Int = data.meals.filter { it.date == today() }.sumOf { it.kcal }

    fun saveDietProfile(p: DietProfile) = update { d -> d.copy(dietProfile = p) }

    fun saveFood(name: String, kcal: Int, protein: Int = 0) = update { d ->
        if (name.isBlank() || d.savedFoods.any { it.name.equals(name.trim(), true) }) d
        else d.copy(savedFoods = d.savedFoods + SavedFood(nextId(), name.trim(), kcal, protein))
    }

    fun proteinToday(): Int = data.meals.filter { it.date == today() }.sumOf { it.protein }

    /**
     * Meta de proteína (g/dia). Usa o peso-meta (ou, com sobrepeso, o peso de IMC 25)
     * para não superestimar: emagrecer 1,6 g/kg, manter 1,2 g/kg, ganhar massa 1,8 g/kg.
     */
    fun proteinTarget(d: GameData = data): Int? {
        val current = d.weights.lastOrNull()?.kg ?: return null
        val h = d.dietProfile.heightCm / 100.0
        val base = when {
            d.weightGoal > 0 -> d.weightGoal
            h > 1.0 -> minOf(current, 25 * h * h)
            else -> current
        }
        val factor = when (d.dietProfile.goal) {
            DietGoal.EMAGRECER -> 1.6
            DietGoal.MANTER -> 1.2
            DietGoal.GANHAR -> 1.8
        }
        return Math.round(base * factor).toInt()
    }

    fun deleteFood(id: Long) = update { d -> d.copy(savedFoods = d.savedFoods.filterNot { it.id == id }) }

    /** Fecha o dia das calorias: só dá XP se comeu dentro de uma faixa saudável. */
    fun closeCalorieDay() = act("dia de calorias") { d0 ->
        val target = calorieTarget() ?: return@act d0
        if (d0.calorieDayClosed == today()) return@act d0
        val kcal = kcalToday()
        when {
            kcal == 0 -> {
                notify("Registre suas refeições com as calorias antes de fechar o dia.")
                d0
            }
            kcal < target * 0.7 -> {
                notify("Você comeu bem menos que a meta. Comer muito pouco também atrapalha: dá fome, cansaço e efeito sanfona.")
                addLog(d0.copy(calorieDayClosed = today()), "Dia fechado abaixo da meta ($kcal de $target kcal)")
            }
            kcal <= target + 100 -> gainXp(d0.copy(calorieDayClosed = today()), 30, Stat.VITALIDADE, "Dia dentro da meta ($kcal de $target kcal)")
            else -> {
                notify("Passou ${kcal - target} kcal da meta hoje. Sem drama: amanhã é outro dia.")
                addLog(d0.copy(calorieDayClosed = today()), "Dia acima da meta ($kcal de $target kcal)")
            }
        }
    }

    // ---- jejum

    fun startFast(hours: Int) = update { d ->
        if (d.activeFast != null) return@update d
        val h = hours.coerceIn(12, 18)
        val f = Fast(nextId(), System.currentTimeMillis(), null, h)
        TimerAlarm.scheduleNotice(
            appContext, 30, f.start + h * 3_600_000L,
            "[SISTEMA] Jejum de ${h}h concluído", "Missão cumprida. Abra o app para encerrar e receber o XP."
        )
        notify("Jejum de ${h}h iniciado.")
        d.copy(activeFast = f)
    }

    fun endFast() = act("jejum") { d0 ->
        val f = d0.activeFast ?: return@act d0
        TimerAlarm.cancelNotice(appContext, 30)
        val end = System.currentTimeMillis()
        val hours = (end - f.start) / 3_600_000.0
        val done = f.copy(end = end)
        val d = d0.copy(activeFast = null, fasts = (listOf(done) + d0.fasts).take(60))
        if (hours >= f.targetHours) {
            gainXpSplit(d, 30, mapOf(Stat.DISCIPLINA to 50, Stat.VITALIDADE to 50), "Jejum de ${f.targetHours}h concluído")
        } else {
            addLog(d, "Jejum encerrado com %.1fh (meta ${f.targetHours}h)".format(hours))
        }
    }

    fun cancelFast() = update { d ->
        TimerAlarm.cancelNotice(appContext, 30)
        d.copy(activeFast = null)
    }

    // ---- relógio (Health Connect)

    fun applyHealth(steps: Long, activeKcal: Int, weightKg: Double?) = update { d0 ->
        val t = today()
        var d = d0.copy(hcDate = t, hcSteps = steps, hcActiveKcal = activeKcal, hcSyncAt = System.currentTimeMillis())
        if (weightKg != null && weightKg in 20.0..400.0 && d.weights.none { it.date == t }) {
            d = d.copy(weights = (d.weights + WeightEntry(t, Math.round(weightKg * 10) / 10.0)).sortedBy { it.date })
            d = gainXp(d, 10, Stat.VITALIDADE, "Pesagem do relógio: ${fmtKg(weightKg)}")
        }
        if (steps >= d.dietProfile.stepGoal && d.stepsRewardDate != t) {
            d = d.copy(stepsRewardDate = t)
            d = gainXpSplit(d, 20, mapOf(Stat.VITALIDADE to 70, Stat.AGILIDADE to 30), "Meta de passos: $steps")
        }
        d
    }

    fun setWaterGoal(goal: Int) = update { d -> d.copy(waterGoal = goal.coerceIn(1, 20)) }

    fun addMeal(type: MealType, description: String, healthy: Boolean, kcal: Int = 0, protein: Int = 0) = act("refeição") { d0 ->
        val m = Meal(nextId(), today(), type, description.trim(), healthy, kcal.coerceAtLeast(0), protein.coerceAtLeast(0))
        val d = d0.copy(meals = listOf(m) + d0.meals)
        if (healthy) gainXp(d, 10, Stat.VITALIDADE, "Refeição de verdade: ${type.label}")
        else gainXp(d, 2, Stat.DISCIPLINA, "Registro honesto: ${type.label}")
    }

    fun deleteMeal(id: Long) = update { d -> d.copy(meals = d.meals.filterNot { it.id == id }) }

    fun mealPrepDone() = act("marmita") { d0 ->
        val w = weekId()
        if (d0.mealPrepWeek == w) return@act d0
        gainXp(d0.copy(mealPrepWeek = w), 50, Stat.DISCIPLINA, "Comida da semana preparada")
    }

    // ---------------------------------------------------------------- estudos

    fun studyXp(minutes: Int, questions: Int): Int = minutes.coerceIn(5, 120) + questions.coerceIn(0, 100) * 2

    fun addSubject(name: String) = update { d ->
        val n = name.trim()
        if (n.isEmpty() || d.subjects.any { it.equals(n, ignoreCase = true) }) d else d.copy(subjects = d.subjects + n)
    }

    fun deleteSubject(name: String) = update { d -> d.copy(subjects = d.subjects - name) }

    fun logStudy(subject: String, minutes: Int, questions: Int) = act("estudo") { d0 ->
        val s = StudySession(nextId(), today(), subject, minutes, questions)
        val d = d0.copy(studySessions = listOf(s) + d0.studySessions)
        val extra = if (questions > 0) ", $questions questões" else ""
        gainXp(d, studyXp(minutes, questions), Stat.INTELIGENCIA, "Estudo: $subject ($minutes min$extra)")
    }

    fun deleteStudy(id: Long) = update { d -> d.copy(studySessions = d.studySessions.filterNot { it.id == id }) }

    fun addExam(subject: String, title: String, date: String) = update { d ->
        if (title.isBlank()) d else d.copy(exams = (d.exams + Exam(nextId(), subject, title.trim(), date)).sortedBy { it.date })
    }

    fun completeExam(id: Long) = act("prova") { d0 ->
        val e = d0.exams.find { it.id == id } ?: return@act d0
        if (e.done) return@act d0
        val d = d0.copy(exams = d0.exams.map { if (it.id == id) it.copy(done = true) else it })
        gainXp(d, 50, Stat.INTELIGENCIA, "Prova/entrega concluída: ${e.title}")
    }

    fun deleteExam(id: Long) = update { d -> d.copy(exams = d.exams.filterNot { it.id == id }) }

    fun daysUntil(iso: String): Long =
        runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(iso)) }.getOrDefault(0)

    // ------------------------------------------------------------- inventário

    fun saveItem(item: Item) = act("item") { d0 ->
        if (item.name.isBlank()) return@act d0
        val exists = d0.items.any { it.id == item.id }
        if (exists) {
            d0.copy(items = d0.items.map { if (it.id == item.id) item else it })
        } else {
            val newItem = item.copy(id = nextId(), addedAt = today())
            val d = d0.copy(items = listOf(newItem) + d0.items)
            val addedToday = d0.items.count { it.addedAt == today() }
            if (addedToday < 10) gainXp(d, 3, Stat.DISCIPLINA, "Item catalogado: ${item.name.trim()}")
            else addLog(d, "Item catalogado: ${item.name.trim()}")
        }
    }

    fun deleteItem(id: Long) = update { d -> d.copy(items = d.items.filterNot { it.id == id }) }

    // ---- validade dos alimentos

    /** Dias até vencer (negativo = vencido há X dias). null = sem validade. */
    fun daysToExpiry(item: Item): Long? =
        item.expiry?.let { runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(it)) }.getOrNull() }

    fun isExpired(item: Item): Boolean = (daysToExpiry(item) ?: 1) < 0

    /** Itens vencidos ou que vencem nos próximos [days] dias. */
    fun expiringItems(days: Int = 3): List<Item> =
        data.items.filter { (daysToExpiry(it) ?: Long.MAX_VALUE) <= days }.sortedBy { daysToExpiry(it) }

    /** Jogar fora: tira o item do inventário e registra no histórico. */
    fun discardItem(id: Long) = act("jogar fora") { d ->
        val item = d.items.find { it.id == id } ?: return@act d
        val why = if (isExpired(item)) " (vencido)" else ""
        notify("${item.name} foi para o lixo.$why")
        addLog(d.copy(items = d.items.filterNot { it.id == id }), "Jogado fora: ${item.name}$why")
    }

    /** Consumiu uma unidade: diminui a quantidade (some do inventário ao chegar a zero). */
    fun consumeItem(id: Long) = act("consumir") { d ->
        val item = d.items.find { it.id == id } ?: return@act d
        val items = if (item.quantity > 1) d.items.map { if (it.id == id) it.copy(quantity = it.quantity - 1) else it }
        else d.items.filterNot { it.id == id }
        addLog(d.copy(items = items), "Consumido: ${item.name}")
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

    // ---- editar lançamentos

    private fun effect(d: GameData, t: Transaction, sign: Int): GameData = when {
        t.transferTo != null -> applyToWallet(applyToWallet(d, t.walletId, -t.amount * sign), t.transferTo, t.amount * sign)
        t.income -> applyToWallet(d, t.walletId, t.amount * sign)
        else -> applyToWallet(d, t.walletId, -t.amount * sign)
    }

    /** Corrige um lançamento: desfaz o efeito antigo no saldo e aplica o novo. */
    fun editTransaction(updated: Transaction) = act("edição") { d0 ->
        val old = d0.transactions.find { it.id == updated.id } ?: return@act d0
        if (updated.amount <= 0) return@act d0
        val d = effect(effect(d0, old, -1), updated, +1)
        addLog(d.copy(transactions = d.transactions.map { if (it.id == updated.id) updated else it }), "Lançamento corrigido: ${money(updated.amount)}")
    }

    fun markSplash() = update { d -> d.copy(settings = d.settings.copy(lastSplashDate = today())) }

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
        val daily = data.quests.filter { it.daily }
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
    fun exportJson(): String = json.encodeToString(withArchive(data, readArchive()))

    fun importJson(raw: String): Boolean {
        val parsed = runCatching { json.decodeFromString<GameData>(raw.trim()) }.getOrNull() ?: return false
        TimerAlarm.cancel(appContext)
        // O backup já traz o histórico completo: o arquivo antigo é substituído.
        runCatching { archiveFile().delete() }
        update { archiveOld(migrate(parsed).copy(archivedTx = 0, archivedMeals = 0, timer = parsed.timer.copy(phase = TimerPhase.PARADO, endAt = 0, paused = false))) }
        Reminder.schedule(appContext, data.settings)
        notify("Backup restaurado.")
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

    // ------------------------------------------------- progresso do peso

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

    internal fun weightProgress(weights: List<WeightEntry>, goal: Double, today: LocalDate): WeightProgress? {
        val ws = weights.sortedBy { it.date }
        if (ws.isEmpty()) return null
        val start = ws.first()
        val current = ws.last()
        val losing = goal > 0 && goal < start.kg
        val fraction = if (goal > 0 && kotlin.math.abs(start.kg - goal) > 0.01)
            ((start.kg - current.kg) / (start.kg - goal)).toFloat().coerceIn(0f, 1f) else null

        // Ritmo: reta que melhor passa pelas pesagens das últimas 6 semanas (mínimo de 7 dias entre a primeira e a última).
        val since = today.minusDays(42)
        val recent = ws.mapNotNull { w -> runCatching { LocalDate.parse(w.date) }.getOrNull()?.let { it to w.kg } }
            .filter { !it.first.isBefore(since) }
        val rate = if (recent.size >= 2 && ChronoUnit.DAYS.between(recent.first().first, recent.last().first) >= 7) {
            val x0 = recent.first().first
            val xs = recent.map { ChronoUnit.DAYS.between(x0, it.first).toDouble() }
            val ys = recent.map { it.second }
            val mx = xs.average(); val my = ys.average()
            val den = xs.sumOf { (it - mx) * (it - mx) }
            if (den > 0) xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / den * 7 else null
        } else null

        val reached = if (goal > 0) ws.firstOrNull { if (losing) it.kg <= goal else it.kg >= goal }?.date else null
        val eta = if (goal > 0 && rate != null && reached == null && kotlin.math.abs(rate) >= 0.05) {
            val remaining = goal - current.kg
            if (remaining / rate > 0) {
                val days = (remaining / (rate / 7)).toLong()
                if (days in 1..(3 * 365)) today.plusDays(days) else null
            } else null
        } else null

        return WeightProgress(
            start = start, current = current, lowest = ws.minBy { it.kg },
            change = current.kg - start.kg, goalFraction = fraction,
            weeklyRate = rate, eta = eta, goalReachedOn = reached
        )
    }

    fun deleteWeight(date: String) = act("pesagem") { d -> d.copy(weights = d.weights.filterNot { it.date == date }) }

    private const val KEY = "game_data"
}
