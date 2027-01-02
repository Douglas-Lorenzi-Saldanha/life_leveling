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

// Parte do Game separada por módulo (extensões: chamadas como Game.funcao()).

// ------------------------------------------------------------------ dieta

fun Game.weekId(date: LocalDate = LocalDate.now()): String {
    val wf = java.time.temporal.WeekFields.ISO
    return "%d-W%02d".format(date.get(wf.weekBasedYear()), date.get(wf.weekOfWeekBasedYear()))
}

fun Game.logWeight(kg: Double) = act("peso") { d0 ->
    if (kg <= 20 || kg > 400) return@act d0
    val t = today()
    val first = d0.weights.none { it.date == t }
    val d = d0.copy(weights = (d0.weights.filterNot { it.date == t } + WeightEntry(t, kg)).sortedBy { it.date })
    // Alerta quando a faixa do IMC muda (ex.: de sobrepeso para adequado).
    val before = bmi(d0)?.let { bmiClass(it) }
    val after = bmi(d)?.let { bmiClass(it) }
    if (after != null && after != before) {
        if (after == BmiClass.ADEQUADO) notify("[SISTEMA] Seu IMC entrou na faixa de peso adequado! 🎯")
        else notify("[SISTEMA] IMC: ${after.label}. Veja o painel IMC na Dieta.")
    }
    if (first) gainXp(d, 10, Stat.VITALIDADE, "Pesagem registrada: ${fmtKg(kg)}")
    else addLog(d, "Pesagem corrigida: ${fmtKg(kg)}")
}

fun Game.setWeightGoal(kg: Double) = update { d -> d.copy(weightGoal = kg.coerceAtLeast(0.0)) }

fun Game.waterToday(): Int = if (data.waterDate == today()) data.waterMl else 0

/** Soma água em ml (pode ser negativo para corrigir). Bater a meta do dia dá XP uma vez. */
fun Game.addWaterMl(delta: Int) = update { d0 ->
    val t = today()
    val ml = ((if (d0.waterDate == t) d0.waterMl else 0) + delta).coerceIn(0, 10_000)
    var d = d0.copy(waterDate = t, waterMl = ml, waterCups = ml / d0.settings.cupMl.coerceAtLeast(1))
    if (ml >= d.waterGoalMl && d.waterRewardDate != t) {
        d = d.copy(waterRewardDate = t)
        d = gainXp(d, 15, Stat.VITALIDADE, "Meta de água do dia")
    } else if (delta > 0) {
        Sfx.play(Sfx.Sound.CHECK, 0.6f)
    }
    d
}

/** Copos inteiros (usa o tamanho de copo das configurações). */
fun Game.addWater(cups: Int) = addWaterMl(cups * data.settings.cupMl)

// ---- calorias (Mifflin-St Jeor)

fun Game.age(p: DietProfile = data.dietProfile): Int? =
    runCatching { java.time.Period.between(LocalDate.parse(p.birthDate), LocalDate.now()).years }.getOrNull()?.takeIf { it in 12..110 }

fun Game.currentWeight(): Double? = data.weights.lastOrNull()?.kg

/** Taxa metabólica basal: o que o corpo gasta em repouso. */
fun Game.bmr(): Int? {
    val p = data.dietProfile
    val w = currentWeight() ?: return null
    val a = age(p) ?: return null
    if (p.heightCm < 100) return null
    val base = 10 * w + 6.25 * p.heightCm - 5 * a
    return (base + if (p.sex == Sex.MASCULINO) 5 else -161).toInt()
}

/** Gasto diário estimado = TMB x nível de atividade. */
fun Game.tdee(): Int? = bmr()?.let { (it * data.dietProfile.activity.factor).toInt() }

/** Piso de segurança: nunca abaixo da TMB nem de 1500 (homens) / 1200 (mulheres). */
fun Game.calorieFloor(): Int {
    val minimum = if (data.dietProfile.sex == Sex.MASCULINO) 1500 else 1200
    return maxOf(minimum, bmr() ?: minimum)
}

fun Game.exerciseKcalToday(): Int = if (data.hcDate == today()) data.hcActiveKcal else 0

/** Meta de calorias do dia (null se o perfil estiver incompleto). */
fun Game.calorieTarget(): Int? {
    val t = tdee() ?: return null
    // Gestação, amamentação ou histórico de transtorno alimentar: sem déficit (meta = manter).
    var target = t + if (deficitBlocked() && data.dietProfile.goal == DietGoal.EMAGRECER) 0 else data.dietProfile.goal.delta
    if (data.dietProfile.goal == DietGoal.EMAGRECER) target = maxOf(target, calorieFloor())
    if (data.dietProfile.addExerciseKcal) target += exerciseKcalToday()
    return target
}

fun Game.kcalToday(): Int = data.meals.filter { it.date == today() }.sumOf { it.kcal }

fun Game.saveDietProfile(p: DietProfile) = update { d ->
    // altura fora de 54 a 280 cm não é aceita (evita IMC e calorias absurdos)
    d.copy(dietProfile = p.copy(heightCm = p.heightCm.takeIf { it in 54..280 } ?: 0))
}

fun Game.saveFood(name: String, kcal: Int, protein: Int = 0) = update { d ->
    if (name.isBlank() || d.savedFoods.any { it.name.equals(name.trim(), true) }) d
    else d.copy(savedFoods = d.savedFoods + SavedFood(nextId(), name.trim(), kcal, protein))
}

fun Game.proteinToday(): Int = data.meals.filter { it.date == today() }.sumOf { it.protein }

/**
 * Meta de proteína (g/dia). Usa o peso-meta (ou, com sobrepeso, o peso de IMC 25)
 * para não superestimar: emagrecer 1,6 g/kg, manter 1,2 g/kg, ganhar massa 1,8 g/kg.
 */
fun Game.proteinTarget(d: GameData = data): Int? {
    // Doença nos rins: a proteína precisa ser definida pelo médico/nutricionista.
    if (HealthCondition.DOENCA_RENAL in d.dietProfile.conditions) return null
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

fun Game.deleteFood(id: Long) = update { d -> d.copy(savedFoods = d.savedFoods.filterNot { it.id == id }) }

/** Fecha o dia das calorias: só dá XP se comeu dentro de uma faixa saudável. */
fun Game.closeCalorieDay() = act("dia de calorias") { d0 ->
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

fun Game.startFast(hours: Int) = update { d ->
    if (d.activeFast != null) return@update d
    fastingBlockReason(d)?.let { notify(it); return@update d }
    val h = hours.coerceIn(12, 18)
    val f = Fast(nextId(), System.currentTimeMillis(), null, h)
    TimerAlarm.scheduleNotice(
        appContext, 30, f.start + h * 3_600_000L,
        "[SISTEMA] Jejum de ${h}h concluído", "Missão cumprida. Abra o app para encerrar e receber o XP."
    )
    notify("Jejum de ${h}h iniciado.")
    d.copy(activeFast = f)
}

fun Game.endFast() = act("jejum") { d0 ->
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

fun Game.cancelFast() = update { d ->
    TimerAlarm.cancelNotice(appContext, 30)
    d.copy(activeFast = null)
}

// ---- relógio (Health Connect)

fun Game.applyHealth(steps: Long, activeKcal: Int, weightKg: Double?) = update { d0 ->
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

fun Game.setWaterGoalMl(ml: Int) = update { d -> d.copy(waterGoalMl = ml.coerceIn(500, 6000)) }
fun Game.setCupMl(ml: Int) = update { d -> d.copy(settings = d.settings.copy(cupMl = ml.coerceIn(50, 1000))) }

/** Formata ml: 750 ml / 1,5 L */
fun Game.fmtMl(ml: Int): String = if (ml >= 1000) String.format(java.util.Locale("pt", "BR"), "%.1f L", ml / 1000.0).replace(",0 L", " L") else "$ml ml"

// ------------------------------------------------------------------- IMC

enum class BmiClass(val label: String, val alert: String?) {
    ABAIXO("Abaixo do peso", "Seu IMC está abaixo do adequado. Vale conversar com um médico ou nutricionista para ganhar peso com saúde."),
    ADEQUADO("Peso adequado", null),
    SOBREPESO("Sobrepeso", "Seu IMC indica sobrepeso. Pequenas mudanças constantes (comida de verdade, água, treino) fazem diferença."),
    OBESIDADE_1("Obesidade grau I", "Seu IMC indica obesidade grau I. O acompanhamento de um médico ou nutricionista ajuda muito."),
    OBESIDADE_2("Obesidade grau II", "Seu IMC indica obesidade grau II. Procure acompanhamento médico para emagrecer com segurança."),
    OBESIDADE_3("Obesidade grau III", "Seu IMC indica obesidade grau III. Procure acompanhamento médico: é a forma mais segura de mudar esse quadro.")
}

/** Índice de massa corporal (peso / altura²). Null sem altura ou peso. */
fun Game.bmi(d: GameData = data): Double? {
    val kg = d.weights.lastOrNull()?.kg ?: return null
    val h = d.dietProfile.heightCm / 100.0
    if (h < 1.0) return null
    return kg / (h * h)
}

/** Faixas da Organização Mundial da Saúde para adultos. */
fun Game.bmiClass(bmi: Double): BmiClass = when {
    bmi < 18.5 -> BmiClass.ABAIXO
    bmi < 25.0 -> BmiClass.ADEQUADO
    bmi < 30.0 -> BmiClass.SOBREPESO
    bmi < 35.0 -> BmiClass.OBESIDADE_1
    bmi < 40.0 -> BmiClass.OBESIDADE_2
    else -> BmiClass.OBESIDADE_3
}

/** Faixa de peso com IMC adequado (18,5 a 24,9) para a altura. */
fun Game.healthyWeightRange(heightCm: Int = data.dietProfile.heightCm): Pair<Double, Double>? {
    val h = heightCm / 100.0
    if (h < 1.0) return null
    return 18.5 * h * h to 24.9 * h * h
}

/** [pantryIds]: itens da despensa usados (1 unidade de cada sai do inventário). */
fun Game.addMeal(type: MealType, description: String, healthy: Boolean, kcal: Int = 0, protein: Int = 0, carbs: Int = 0, pantryIds: List<Long> = emptyList()) = act("refeição") { d0 ->
    val used = pantryIds.mapNotNull { id -> d0.items.find { it.id == id } }
    val desc = description.trim().ifBlank { used.joinToString(", ") { it.name } }
    val m = Meal(nextId(), today(), type, desc, healthy, kcal.coerceAtLeast(0), protein.coerceAtLeast(0), carbs.coerceAtLeast(0))
    var d = d0.copy(meals = listOf(m) + d0.meals)
    used.forEach { d = useItem(d, it.id) }
    if (healthy) gainXp(d, 10, Stat.VITALIDADE, "Refeição de verdade: ${type.label}")
    else gainXp(d, 2, Stat.DISCIPLINA, "Registro honesto: ${type.label}")
}

fun Game.deleteMeal(id: Long) = update { d -> d.copy(meals = d.meals.filterNot { it.id == id }) }

fun Game.mealPrepDone() = act("marmita") { d0 ->
    val w = weekId()
    if (d0.mealPrepWeek == w) return@act d0
    gainXp(d0.copy(mealPrepWeek = w), 50, Stat.DISCIPLINA, "Comida da semana preparada")
}

// ------------------------------------------------- progresso do peso


internal fun Game.weightProgress(weights: List<WeightEntry>, goal: Double, today: LocalDate): Game.WeightProgress? {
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

    return Game.WeightProgress(
        start = start, current = current, lowest = ws.minBy { it.kg },
        change = current.kg - start.kg, goalFraction = fraction,
        weeklyRate = rate, eta = eta, goalReachedOn = reached
    )
}

fun Game.deleteWeight(date: String) = act("pesagem") { d -> d.copy(weights = d.weights.filterNot { it.date == date }) }
