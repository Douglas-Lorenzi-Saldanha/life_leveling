package com.lorenziinfo.lifeleveling.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import com.lorenziinfo.lifeleveling.data.ActivityLevel
import com.lorenziinfo.lifeleveling.data.DietGoal
import com.lorenziinfo.lifeleveling.data.DietProfile
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.MealType
import com.lorenziinfo.lifeleveling.data.Sex
import com.lorenziinfo.lifeleveling.data.WeightEntry
import com.lorenziinfo.lifeleveling.health.HealthSync
import kotlinx.coroutines.launch
import java.time.LocalDate

private fun numFilter(v: String) = v.filter { it.isDigit() || it == ',' || it == '.' }

@Composable
fun DietScreen() {
    val d = Game.data
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var profileOpen by remember { mutableStateOf(false) }
    var weightText by remember { mutableStateOf("") }
    var goalText by remember { mutableStateOf(if (d.weightGoal > 0) d.weightGoal.toString().replace('.', ',') else "") }
    var mealType by remember { mutableStateOf(MealType.ALMOCO) }
    var mealDesc by remember { mutableStateOf("") }
    var mealKcal by remember { mutableStateOf("") }
    var mealProtein by remember { mutableStateOf("") }
    var product by remember { mutableStateOf<com.lorenziinfo.lifeleveling.food.FoodLookup.Product?>(null) }
    var searching by remember { mutableStateOf(false) }
    var healthy by remember { mutableStateOf(true) }
    var saveAsFood by remember { mutableStateOf(false) }
    var fastHours by remember { mutableStateOf(14) }
    var hcGranted by remember { mutableStateOf(false) }

    val today = Game.today()
    val water = Game.waterToday()
    val todayMeals = d.meals.filter { it.date == today }
    val prepDone = d.mealPrepWeek == Game.weekId()

    // ---- relógio: permissão e sincronização
    val hcStatus = remember { HealthSync.status(context) }
    val sync: () -> Unit = {
        scope.launch {
            val t = HealthSync.readToday(context)
            if (t != null) Game.applyHealth(t.steps, t.activeKcal, t.weightKg)
            else Game.notify("Não consegui ler o Health Connect.")
        }
    }
    val askHealth = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        hcGranted = granted.containsAll(HealthSync.PERMISSIONS)
        if (hcGranted) sync() else Game.notify("Permissão não concedida no Health Connect.")
    }
    LaunchedEffect(Unit) {
        if (hcStatus == HealthSync.Status.DISPONIVEL) {
            hcGranted = HealthSync.hasPermissions(context)
            if (hcGranted) {
                HealthSync.readToday(context)?.let { Game.applyHealth(it.steps, it.activeKcal, it.weightKg) }
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // ----------------------------------------------------- meta de calorias
        val target = Game.calorieTarget()
        val eaten = Game.kcalToday()
        SystemPanel(title = "META DE CALORIAS") {
            if (target == null) {
                Text("Configure seu perfil para o Sistema calcular sua meta.", color = Sys.Text)
                SectionHint("Precisa de: sexo, data de nascimento, altura, nível de atividade, objetivo e pelo menos uma pesagem.")
                SysButton("Configurar perfil", Modifier.fillMaxWidth(), filled = true) { profileOpen = true }
            } else {
                val ratio = eaten.toFloat() / target
                val ringColor = when {
                    ratio > 1.05f -> Sys.Red
                    ratio > 0.9f -> Sys.Orange
                    else -> Sys.Green
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(120.dp)) {
                        val dim = Sys.BlueDim
                        Canvas(Modifier.fillMaxSize()) {
                            val stroke = 10.dp.toPx()
                            val s = Size(size.width - stroke, size.height - stroke)
                            val o = Offset(stroke / 2, stroke / 2)
                            drawArc(dim.copy(alpha = 0.4f), 0f, 360f, false, o, s, style = Stroke(stroke))
                            drawArc(ringColor, -90f, 360f * ratio.coerceIn(0f, 1f), false, o, s, style = Stroke(stroke, cap = StrokeCap.Round))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$eaten", color = Sys.Text, fontSize = 24.sp, fontWeight = FontWeight.Black)
                            Text("de $target", color = Sys.Muted, fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        val rest = target - eaten
                        Text(
                            if (rest >= 0) "Restam $rest kcal" else "Passou ${-rest} kcal",
                            color = if (rest >= 0) Sys.Green else Sys.Red, fontWeight = FontWeight.Bold, fontSize = 16.sp
                        )
                        Text("Objetivo: ${d.dietProfile.goal.label}", color = Sys.Muted, fontSize = 12.sp)
                        if (d.dietProfile.addExerciseKcal && Game.exerciseKcalToday() > 0) {
                            Text("+${Game.exerciseKcalToday()} kcal do exercício", color = Sys.Blue, fontSize = 12.sp)
                        }
                        if (ratio > 1.05f) Text("⚠ Cuidado com o exagero hoje.", color = Sys.Red, fontSize = 12.sp)
                        else if (ratio > 0.9f) Text("Quase na meta: escolha algo leve se for comer de novo.", color = Sys.Orange, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                // Explicação de onde vem o número (para aprender)
                Text(
                    "TMB ${Game.bmr()} kcal × atividade ${d.dietProfile.activity.factor} = gasto ${Game.tdee()} kcal" +
                        (if (d.dietProfile.goal.delta != 0) " ${if (d.dietProfile.goal.delta > 0) "+" else "−"} ${kotlin.math.abs(d.dietProfile.goal.delta)}" else ""),
                    color = Sys.Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace
                )
                SectionHint("TMB (taxa metabólica basal) é o que seu corpo gasta parado. A meta nunca fica abaixo dela, por segurança.")
                Game.proteinTarget()?.let { pt ->
                    val pToday = Game.proteinToday()
                    Spacer(Modifier.height(6.dp))
                    Row {
                        Text("Proteína", color = Sys.Text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("$pToday / $pt g", color = if (pToday >= pt) Sys.Green else Sys.Blue, fontWeight = FontWeight.Bold)
                    }
                    ProgressBar(pToday.toFloat() / pt, color = Sys.Blue)
                    SectionHint("Proteína segura a fome e preserva o músculo enquanto você emagrece. Fontes: ovo, frango, carne, peixe, leite, iogurte, feijão.")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (d.calorieDayClosed == today) {
                        Text("Dia fechado ✓", color = Sys.Green, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(top = 10.dp))
                    } else {
                        SysButton("Fechar o dia (+30 XP)", Modifier.weight(1f), color = Sys.Green, filled = true) { Game.closeCalorieDay() }
                    }
                    SysButton("Perfil", color = Sys.Muted) { profileOpen = true }
                }
                SectionHint("O XP só vem se você comeu entre 70% e a meta. Comer pouco demais não conta.")
            }
        }

        // ------------------------------------------------------- refeições
        SystemPanel(title = "REFEIÇÕES DE HOJE") {
            FlowChips { MealType.entries.forEach { m -> Chip(m.label, mealType == m) { mealType = m } } }
            if (d.savedFoods.isNotEmpty()) {
                Text("Alimentos frequentes (toque para preencher)", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    d.savedFoods.forEach { f ->
                        Chip("${f.name} · ${f.kcal}", false, color = Sys.Gold) {
                            mealDesc = f.name
                            mealKcal = f.kcal.toString()
                            mealProtein = if (f.protein > 0) f.protein.toString() else ""
                        }
                    }
                }
            }
            SysButton(
                if (searching) "Buscando o produto..." else "📷 Ler código de barras",
                Modifier.fillMaxWidth(), color = Sys.Gold, enabled = !searching
            ) {
                com.lorenziinfo.lifeleveling.food.FoodLookup.scan(context, onCode = { code ->
                    searching = true
                    scope.launch {
                        val p = com.lorenziinfo.lifeleveling.food.FoodLookup.lookup(code)
                        searching = false
                        if (p != null) product = p
                        else Game.notify("Produto não encontrado na base (ou sem internet). Preencha à mão.")
                    }
                }, onError = { Game.notify(it) })
            }
            OutlinedTextField(
                value = mealDesc, onValueChange = { mealDesc = it },
                label = { Text("O que comeu?") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = mealKcal, onValueChange = { v -> mealKcal = v.filter { it.isDigit() } },
                label = { Text("Calorias (kcal)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = mealProtein, onValueChange = { v -> mealProtein = v.filter { it.isDigit() }.take(3) },
                label = { Text("Proteína (g, opcional)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            SectionHint("Não sabe as calorias? Use o código de barras, veja na embalagem ou pesquise \"calorias de ...\".")
            FlowChips {
                Chip("Comida de verdade", healthy, color = Sys.Green) { healthy = true }
                Chip("Besteira", !healthy, color = Sys.Orange) { healthy = false }
                Chip("Salvar como frequente", saveAsFood, color = Sys.Gold) { saveAsFood = !saveAsFood }
            }
            val kcal = mealKcal.toIntOrNull() ?: 0
            SysButton("Registrar refeição  (+${if (healthy) 10 else 2} XP)", Modifier.fillMaxWidth(), filled = true) {
                val prot = mealProtein.toIntOrNull() ?: 0
                Game.addMeal(mealType, mealDesc, healthy, kcal, prot)
                if (saveAsFood && mealDesc.isNotBlank() && kcal > 0) Game.saveFood(mealDesc, kcal, prot)
                mealDesc = ""
                mealKcal = ""
                mealProtein = ""
                saveAsFood = false
                if (target != null && Game.kcalToday() > target) {
                    Game.notify("⚠ Você passou da meta de calorias de hoje.")
                }
            }
            if (todayMeals.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                todayMeals.forEach { m ->
                    TaskRow(
                        title = m.type.label + if (m.description.isNotBlank()) ": ${m.description}" else "",
                        subtitle = listOf(
                            if (m.kcal > 0) "${m.kcal} kcal" else "",
                            if (m.protein > 0) "${m.protein} g proteína" else "",
                            if (m.healthy) "comida de verdade" else "besteira"
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        subtitleColor = if (m.healthy) Sys.Green else Sys.Orange,
                        done = true,
                        onCheck = {},
                        onDelete = { Game.deleteMeal(m.id) }
                    )
                }
            }
            if (d.savedFoods.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("Gerenciar frequentes", color = Sys.Muted, fontSize = 12.sp)
                d.savedFoods.forEach { f ->
                    TaskRow(title = f.name, subtitle = "${f.kcal} kcal", done = true, onCheck = {}, onDelete = { Game.deleteFood(f.id) })
                }
            }
        }

        // ------------------------------------------------------------ jejum
        val fast = d.activeFast
        SystemPanel(title = "JEJUM", accent = Sys.Purple) {
            if (fast == null) {
                Text("Protocolo", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    listOf(12, 14, 16, 18).forEach { h ->
                        Chip("$h:${24 - h}", fastHours == h, color = Sys.Purple) { fastHours = h }
                    }
                }
                SectionHint("$fastHours horas sem comer e ${24 - fastHours} horas de janela de alimentação. Água, café e chá sem açúcar estão liberados.")
                SysButton("Começar jejum de ${fastHours}h", Modifier.fillMaxWidth(), color = Sys.Purple, filled = true) { Game.startFast(fastHours) }
            } else {
                val elapsedMs = (Game.now - fast.start).coerceAtLeast(0)
                val targetMs = fast.targetHours * 3_600_000L
                val reached = elapsedMs >= targetMs
                Text(
                    "%02d:%02d".format(elapsedMs / 3_600_000, (elapsedMs / 60_000) % 60),
                    color = if (reached) Sys.Green else Sys.Text, fontSize = 34.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace
                )
                Text("de ${fast.targetHours}h", color = Sys.Muted, fontSize = 12.sp)
                ProgressBar(elapsedMs.toFloat() / targetMs, color = if (reached) Sys.Green else Sys.Purple)
                Spacer(Modifier.height(6.dp))
                if (reached) Text("Meta alcançada! Encerre para receber o XP.", color = Sys.Green, fontWeight = FontWeight.Bold)
                else {
                    val left = targetMs - elapsedMs
                    Text("Faltam %dh%02d".format(left / 3_600_000, (left / 60_000) % 60), color = Sys.Muted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SysButton(if (reached) "Encerrar (+30 XP)" else "Quebrar jejum", Modifier.weight(1f), color = if (reached) Sys.Green else Sys.Orange, filled = true) { Game.endFast() }
                    SysButton("Cancelar", Modifier.weight(1f), color = Sys.Muted) { Game.cancelFast() }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Segurança: se sentir tontura, fraqueza, dor de cabeça forte ou mal-estar, quebre o jejum e coma. " +
                    "Jejum não é indicado para quem tem diabetes, problemas de pressão, histórico de compulsão ou transtorno alimentar " +
                    "sem acompanhamento médico. Na dúvida, fale com um médico ou nutricionista.",
                color = Sys.Muted, fontSize = 11.sp
            )
            val doneFasts = d.fasts.filter { it.end != null }.take(5)
            if (doneFasts.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                doneFasts.forEach { f ->
                    val h = ((f.end ?: f.start) - f.start) / 3_600_000.0
                    Text(
                        "${if (h >= f.targetHours) "✓" else "·"} %.1fh de ${f.targetHours}h".format(h),
                        color = if (h >= f.targetHours) Sys.Green else Sys.Muted, fontSize = 12.sp
                    )
                }
            }
        }

        // ---------------------------------------------------------- relógio
        SystemPanel(title = "RELÓGIO (SAMSUNG HEALTH)", accent = Sys.Blue) {
            when {
                hcStatus == HealthSync.Status.INDISPONIVEL -> {
                    Text("O Health Connect não está disponível neste celular.", color = Sys.Muted)
                }
                hcStatus == HealthSync.Status.PRECISA_INSTALAR -> {
                    Text("Para ler os dados do relógio, instale o app Health Connect (do Google).", color = Sys.Text)
                    Spacer(Modifier.height(6.dp))
                    SysButton("Instalar Health Connect", Modifier.fillMaxWidth(), filled = true) { HealthSync.openInstall(context) }
                }
                !hcGranted -> {
                    Text("Conecte para trazer passos, calorias gastas e peso do relógio.", color = Sys.Text)
                    SectionHint("Antes, no Samsung Health: Configurações → Health Connect → permita compartilhar Passos, Calorias ativas e Peso.")
                    SysButton("Conectar ao Health Connect", Modifier.fillMaxWidth(), filled = true) { askHealth.launch(HealthSync.REQUEST) }
                }
                else -> {
                    val fresh = d.hcDate == today
                    Row {
                        Column(Modifier.weight(1f)) {
                            Text("${if (fresh) d.hcSteps else 0}", color = Sys.Blue, fontSize = 26.sp, fontWeight = FontWeight.Black)
                            Text("passos (meta ${d.dietProfile.stepGoal})", color = Sys.Muted, fontSize = 12.sp)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("${if (fresh) d.hcActiveKcal else 0}", color = Sys.Orange, fontSize = 26.sp, fontWeight = FontWeight.Black)
                            Text("kcal ativas", color = Sys.Muted, fontSize = 12.sp)
                        }
                    }
                    ProgressBar(((if (fresh) d.hcSteps else 0L).toFloat() / d.dietProfile.stepGoal), color = Sys.Blue)
                    Spacer(Modifier.height(8.dp))
                    SysButton("Sincronizar agora", Modifier.fillMaxWidth()) { sync() }
                    SectionHint("Bater a meta de passos: +20 XP. O peso registrado no relógio hoje entra sozinho.")
                }
            }
        }

        // ------------------------------------------------------------- peso
        SystemPanel(title = "PESO") {
            val last = d.weights.lastOrNull()
            val first = d.weights.firstOrNull()
            Row(verticalAlignment = Alignment.Bottom) {
                Text(last?.let { Game.fmtKg(it.kg) } ?: "—", color = Sys.Blue, fontSize = 32.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.width(10.dp))
                if (last != null && first != null && d.weights.size > 1) {
                    val diff = last.kg - first.kg
                    Text(
                        (if (diff <= 0) "▼ " else "▲ ") + Game.fmtKg(kotlin.math.abs(diff)) + " desde o início",
                        color = if (diff <= 0) Sys.Green else Sys.Orange, fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
            }
            if (d.weightGoal > 0 && last != null) {
                val rest = last.kg - d.weightGoal
                Text(
                    if (rest <= 0) "Meta alcançada! (${Game.fmtKg(d.weightGoal)})"
                    else "Faltam ${Game.fmtKg(rest)} para a meta de ${Game.fmtKg(d.weightGoal)}",
                    color = if (rest <= 0) Sys.Green else Sys.Gold, fontSize = 13.sp
                )
            }
            if (d.weights.size >= 2) {
                Spacer(Modifier.height(10.dp))
                WeightChart(d.weights.takeLast(30), d.weightGoal)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = weightText, onValueChange = { weightText = numFilter(it) },
                    label = { Text("Peso de hoje (kg)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                val kg = weightText.replace(',', '.').toDoubleOrNull()
                SysButton("Registrar", enabled = kg != null, filled = true) {
                    if (kg != null) {
                        Game.logWeight(kg)
                        weightText = ""
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = goalText, onValueChange = { goalText = numFilter(it) },
                    label = { Text("Meta (kg)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                SysButton("Salvar meta") {
                    Game.setWeightGoal(goalText.replace(',', '.').toDoubleOrNull() ?: 0.0)
                    Game.notify("Meta de peso salva.")
                }
            }
            SectionHint("Pese-se sempre no mesmo horário (de manhã, antes de comer). A tendência importa mais que o número de um dia.")
        }

        // ------------------------------------------------------------- água
        SystemPanel(title = "ÁGUA", accent = if (water >= d.waterGoal) Sys.Green else Sys.Blue) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("💧 $water / ${d.waterGoal} copos", color = Sys.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                SmallSquareButton("−", enabled = water > 0) { Game.addWater(-1) }
                Spacer(Modifier.width(8.dp))
                SmallSquareButton("+", color = Sys.Green) { Game.addWater(1) }
            }
            Spacer(Modifier.height(6.dp))
            ProgressBar(water.toFloat() / d.waterGoal, color = Sys.Blue)
            Spacer(Modifier.height(8.dp))
            Stepper("Meta diária", d.waterGoal, "copos", min = 1, max = 20) { Game.setWaterGoal(it) }
            SectionHint("Bater a meta do dia: +15 XP. Dica: um copo de água antes de cada refeição ajuda a não exagerar.")
        }

        // ---------------------------------------------------------- marmita
        SystemPanel(title = "MARMITA DA SEMANA", accent = if (prepDone) Sys.Green else Sys.Gold) {
            if (prepDone) {
                Text("Comida da semana preparada! ✓", color = Sys.Green, fontWeight = FontWeight.Bold)
            } else {
                SectionHint("Preparar a comida da semana evita delivery e besteira nos dias corridos.")
                SysButton("Preparei a comida da semana  (+50 XP)", Modifier.fillMaxWidth(), color = Sys.Gold, filled = true) { Game.mealPrepDone() }
            }
        }

        // ---------------------------------------------------------- semana
        val weekStart = LocalDate.now().minusDays(6).toString()
        val weekMeals = d.meals.filter { it.date >= weekStart }
        if (weekMeals.isNotEmpty()) {
            SystemPanel(title = "ÚLTIMOS 7 DIAS", accent = Sys.Muted) {
                val good = weekMeals.count { it.healthy }
                Text("$good de ${weekMeals.size} refeições foram comida de verdade", color = Sys.Text)
                ProgressBar(good.toFloat() / weekMeals.size, color = Sys.Green)
                val days = weekMeals.filter { it.kcal > 0 }.groupBy { it.date }
                if (days.isNotEmpty()) {
                    val avg = days.values.map { l -> l.sumOf { it.kcal } }.average().toInt()
                    Spacer(Modifier.height(6.dp))
                    Text("Média: $avg kcal por dia registrado" + (target?.let { " (meta $it)" } ?: ""), color = Sys.Text, fontSize = 13.sp)
                    val over = target?.let { t -> days.values.count { l -> l.sumOf { it.kcal } > t + 100 } } ?: 0
                    if (over >= 3) {
                        Text("⚠ $over dias acima da meta nesta semana. Vale planejar as refeições com antecedência.", color = Sys.Orange, fontSize = 12.sp)
                    }
                }
            }
        }
        SectionHint("Os dados de saúde ficam só neste celular. Este app não substitui um nutricionista.")
    }

    if (profileOpen) DietProfileDialog(d.dietProfile, onDismiss = { profileOpen = false })
    product?.let { p ->
        ProductDialog(p, onDismiss = { product = null }) { desc, kcal, prot ->
            mealDesc = desc
            mealKcal = kcal.toString()
            mealProtein = if (prot > 0) prot.toString() else ""
            product = null
        }
    }
}

@Composable
private fun DietProfileDialog(profile: DietProfile, onDismiss: () -> Unit) {
    var sex by remember { mutableStateOf(profile.sex) }
    var birth by remember { mutableStateOf(isoToDateDigits(profile.birthDate)) }
    var height by remember { mutableStateOf(if (profile.heightCm > 0) profile.heightCm.toString() else "") }
    var activity by remember { mutableStateOf(profile.activity) }
    var goal by remember { mutableStateOf(profile.goal) }
    var addExercise by remember { mutableStateOf(profile.addExerciseKcal) }
    var stepGoal by remember { mutableStateOf(profile.stepGoal) }

    val parsedBirth = dateDigitsToDate(birth)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Perfil da dieta", color = Sys.Blue) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Sexo biológico (muda a fórmula)", color = Sys.Muted, fontSize = 12.sp)
                FlowChips { Sex.entries.forEach { s -> Chip(s.label, sex == s) { sex = s } } }
                OutlinedTextField(
                    birth,
                    { v -> birth = v.filter { it.isDigit() }.take(8) },
                    label = { Text("Data de nascimento") },
                    placeholder = { Text("dd/mm/aaaa") },
                    singleLine = true,
                    visualTransformation = DateMask(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = birth.length == 8 && parsedBirth == null,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    height, { v -> height = v.filter { it.isDigit() }.take(3) },
                    label = { Text("Altura (cm)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text("Nível de atividade", color = Sys.Muted, fontSize = 12.sp)
                FlowChips { ActivityLevel.entries.forEach { a -> Chip(a.label, activity == a) { activity = a } } }
                Text("Objetivo", color = Sys.Muted, fontSize = 12.sp)
                FlowChips { DietGoal.entries.forEach { g -> Chip(g.label, goal == g, color = Sys.Gold) { goal = g } } }
                SectionHint("Emagrecer: −500 kcal/dia (cerca de 0,5 kg por semana). Ganhar massa: +300 kcal/dia, junto com treino de força.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Somar calorias do exercício", color = Sys.Text)
                        Text("Usa as kcal ativas do relógio", color = Sys.Muted, fontSize = 12.sp)
                    }
                    SysSwitch(checked = addExercise, onCheckedChange = { addExercise = it })
                }
                Stepper("Meta de passos", stepGoal, "", min = 2000, max = 20000, step = 1000) { stepGoal = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                Game.saveDietProfile(
                    DietProfile(
                        sex = sex,
                        birthDate = parsedBirth?.toString() ?: "",
                        heightCm = height.toIntOrNull() ?: 0,
                        activity = activity,
                        goal = goal,
                        addExerciseKcal = addExercise,
                        stepGoal = stepGoal
                    )
                )
                if (Game.data.weights.isEmpty()) Game.notify("Registre seu peso no painel PESO para calcular a meta.")
                onDismiss()
            }) { Text("Salvar", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

@Composable
private fun WeightChart(entries: List<WeightEntry>, goal: Double) {
    val accent = Sys.Blue
    val gold = Sys.Gold
    val grid = Sys.BlueDim
    val values = entries.map { it.kg }
    val all = if (goal > 0) values + goal else values
    val min = (all.minOrNull() ?: 0.0) - 1
    val max = (all.maxOrNull() ?: 1.0) + 1
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        val w = size.width
        val h = size.height
        fun y(v: Double) = (h - ((v - min) / (max - min) * h)).toFloat()
        fun x(i: Int) = if (values.size == 1) w / 2 else w * i / (values.size - 1)
        for (k in 0..3) {
            val gy = h * k / 3
            drawLine(grid.copy(alpha = 0.4f), Offset(0f, gy), Offset(w, gy), 1f)
        }
        if (goal > 0) {
            drawLine(gold, Offset(0f, y(goal)), Offset(w, y(goal)), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)))
        }
        val path = Path()
        values.forEachIndexed { i, v -> if (i == 0) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v)) }
        drawPath(path, accent, style = Stroke(3.dp.toPx()))
        values.forEachIndexed { i, v -> drawCircle(accent, 4.dp.toPx(), Offset(x(i), y(v))) }
    }
    Row {
        Text(shortDateBr(entries.first().date), color = Sys.Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
        if (goal > 0) Text("- - meta", color = Sys.Gold, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text(shortDateBr(entries.last().date), color = Sys.Muted, fontSize = 11.sp)
    }
}

/** Produto lido pelo código de barras: escolhe a quantidade e calcula calorias e proteína. */
@Composable
private fun ProductDialog(
    p: com.lorenziinfo.lifeleveling.food.FoodLookup.Product,
    onDismiss: () -> Unit,
    onUse: (String, Int, Int) -> Unit
) {
    var grams by remember { mutableStateOf((p.servingGrams ?: 100.0).toInt().coerceIn(5, 2000)) }
    val kcal = Math.round(p.kcalPer100 * grams / 100).toInt()
    val prot = Math.round(p.proteinPer100 * grams / 100).toInt()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(p.name, color = Sys.Gold) },
        text = {
            Column {
                Text("Por 100 g: ${p.kcalPer100.toInt()} kcal · ${"%.1f".format(p.proteinPer100)} g proteína", color = Sys.Muted, fontSize = 12.sp)
                p.servingGrams?.let { Text("Porção da embalagem: ${it.toInt()} g", color = Sys.Muted, fontSize = 12.sp) }
                Spacer(Modifier.height(10.dp))
                Stepper("Quanto comeu", grams, "g", min = 5, max = 2000, step = 5) { grams = it }
                Spacer(Modifier.height(10.dp))
                Text("$kcal kcal · $prot g proteína", color = Sys.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                SectionHint("Dados do Open Food Facts (base aberta). Confira com a embalagem se algo parecer estranho.")
            }
        },
        confirmButton = { TextButton(onClick = { onUse("${p.name} ($grams g)", kcal, prot) }) { Text("Usar", color = Sys.Gold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}
