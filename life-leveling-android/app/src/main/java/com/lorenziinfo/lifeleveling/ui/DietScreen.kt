package com.lorenziinfo.lifeleveling.ui

import com.lorenziinfo.lifeleveling.data.pantry
import com.lorenziinfo.lifeleveling.data.FAST_STOP_SIGNS
import com.lorenziinfo.lifeleveling.data.HEALTH_DISCLAIMER
import com.lorenziinfo.lifeleveling.data.carbsToday
import com.lorenziinfo.lifeleveling.data.tracksCarbs
import com.lorenziinfo.lifeleveling.data.fastingNeedsDoctor
import com.lorenziinfo.lifeleveling.data.fastingBlockReason
import com.lorenziinfo.lifeleveling.data.deficitBlocked
import com.lorenziinfo.lifeleveling.data.healthTips
import com.lorenziinfo.lifeleveling.data.DietStyle
import com.lorenziinfo.lifeleveling.data.HealthCondition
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
import com.lorenziinfo.lifeleveling.data.GoalLink
import com.lorenziinfo.lifeleveling.data.MealType
import com.lorenziinfo.lifeleveling.data.Sex
import com.lorenziinfo.lifeleveling.data.WeightEntry
import com.lorenziinfo.lifeleveling.health.HealthSync
import kotlinx.coroutines.launch
import java.time.LocalDate
import com.lorenziinfo.lifeleveling.data.addMeal
import com.lorenziinfo.lifeleveling.data.addWater
import com.lorenziinfo.lifeleveling.data.applyHealth
import com.lorenziinfo.lifeleveling.data.bmr
import com.lorenziinfo.lifeleveling.data.calorieTarget
import com.lorenziinfo.lifeleveling.data.cancelFast
import com.lorenziinfo.lifeleveling.data.closeCalorieDay
import com.lorenziinfo.lifeleveling.data.deleteFood
import com.lorenziinfo.lifeleveling.data.deleteMeal
import com.lorenziinfo.lifeleveling.data.deleteWeight
import com.lorenziinfo.lifeleveling.data.endFast
import com.lorenziinfo.lifeleveling.data.exerciseKcalToday
import com.lorenziinfo.lifeleveling.data.kcalToday
import com.lorenziinfo.lifeleveling.data.logWeight
import com.lorenziinfo.lifeleveling.data.mealPrepDone
import com.lorenziinfo.lifeleveling.data.proteinTarget
import com.lorenziinfo.lifeleveling.data.proteinToday
import com.lorenziinfo.lifeleveling.data.saveDietProfile
import com.lorenziinfo.lifeleveling.data.saveFood
import com.lorenziinfo.lifeleveling.data.setWaterGoalMl
import com.lorenziinfo.lifeleveling.data.setCupMl
import com.lorenziinfo.lifeleveling.data.addWaterMl
import com.lorenziinfo.lifeleveling.data.fmtMl
import com.lorenziinfo.lifeleveling.data.bmi
import com.lorenziinfo.lifeleveling.data.bmiClass
import com.lorenziinfo.lifeleveling.data.healthyWeightRange
import com.lorenziinfo.lifeleveling.data.BmiClass
import com.lorenziinfo.lifeleveling.data.setWeightGoal
import com.lorenziinfo.lifeleveling.data.startFast
import com.lorenziinfo.lifeleveling.data.tdee
import com.lorenziinfo.lifeleveling.data.waterToday
import com.lorenziinfo.lifeleveling.data.weekId
import com.lorenziinfo.lifeleveling.data.weightProgress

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
    var mealCarbs by remember { mutableStateOf("") }
    var fastConfirm by remember { mutableStateOf(false) }
    var product by remember { mutableStateOf<com.lorenziinfo.lifeleveling.food.FoodLookup.Product?>(null) }
    var searching by remember { mutableStateOf(false) }
    var healthy by remember { mutableStateOf(true) }
    var saveAsFood by remember { mutableStateOf(false) }
    var pantrySel by remember { mutableStateOf(listOf<Long>()) }
    var fastHours by remember { mutableStateOf(14) }
    var hcGranted by remember { mutableStateOf(false) }

    val today = Game.today()
    val water = Game.waterToday()
    var customWater by remember { mutableStateOf(false) }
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
        QuickSetupButton(QuickSection.DIETA)
        Spacer(Modifier.height(10.dp))
        GoalsPanel(here = "DIETA", only = listOf(GoalLink.PESO_PERDER, GoalLink.PESO_GANHAR), preset = GoalLink.PESO_PERDER, title = "METAS DE PESO", emptyHint = "Ex.: perder 8 kg. O progresso segue as pesagens que você registra aqui.")
        // ------------------------------------------------------------ saúde
        HealthPanel(onProfile = { profileOpen = true })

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
            if (Game.tracksCarbs()) {
                Text("Carboidratos hoje: ${Game.carbsToday()} g", color = Sys.Gold, fontWeight = FontWeight.Bold)
                SectionHint("A meta de carboidratos é individual: combine com seu médico ou nutricionista.")
            }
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
            val pantry = Game.pantry(d)
            if (pantry.isNotEmpty()) {
                Text("Da despensa (inventário) · toque para usar", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    pantry.forEach { item ->
                        val on = item.id in pantrySel
                        Chip("${item.name} (${item.quantity})" + if (item.kcal > 0) " · ${item.kcal}" else "", on, color = Sys.Green) {
                            val sign = if (on) -1 else 1
                            pantrySel = if (on) pantrySel - item.id else pantrySel + item.id
                            if (item.kcal > 0) mealKcal = ((mealKcal.toIntOrNull() ?: 0) + sign * item.kcal).coerceAtLeast(0).takeIf { it > 0 }?.toString() ?: ""
                            if (item.protein > 0) mealProtein = ((mealProtein.toIntOrNull() ?: 0) + sign * item.protein).coerceAtLeast(0).takeIf { it > 0 }?.toString() ?: ""
                        }
                    }
                }
                if (pantrySel.isNotEmpty()) SectionHint("Ao registrar, sai 1 unidade de cada item do inventário. Se acabar, vai para a lista de compras.")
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
            if (Game.tracksCarbs()) {
                OutlinedTextField(
                    value = mealCarbs, onValueChange = { v -> mealCarbs = v.filter { it.isDigit() }.take(3) },
                    label = { Text("Carboidratos (g)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            SectionHint("Não sabe as calorias? Use o código de barras, veja na embalagem ou pesquise \"calorias de ...\".")
            FlowChips {
                Chip("Comida de verdade", healthy, color = Sys.Green) { healthy = true }
                Chip("Besteira", !healthy, color = Sys.Orange) { healthy = false }
                Chip("Salvar como frequente", saveAsFood, color = Sys.Gold) { saveAsFood = !saveAsFood }
            }
            val kcal = mealKcal.toIntOrNull() ?: 0
            SysButton("Registrar refeição  (+${if (healthy) 10 else 2} XP)", Modifier.fillMaxWidth(), filled = true) {
                val prot = mealProtein.toIntOrNull() ?: 0
                Game.addMeal(mealType, mealDesc, healthy, kcal, prot, mealCarbs.toIntOrNull() ?: 0, pantrySel)
                pantrySel = emptyList()
                mealCarbs = ""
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
                            if (m.carbs > 0) "${m.carbs} g carboidrato" else "",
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
                val block = Game.fastingBlockReason()
                if (block != null) {
                    Text("⛔ $block", color = Sys.Orange, fontSize = 13.sp)
                } else {
                    SysButton("Começar jejum de ${fastHours}h", Modifier.fillMaxWidth(), color = Sys.Purple, filled = true) { fastConfirm = true }
                }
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
            Text("⚠ $FAST_STOP_SIGNS", color = Sys.Orange, fontSize = 12.sp)
            Text(
                "Jejum não é indicado sem acompanhamento para quem tem diabetes, doença nos rins, pressão descontrolada, " +
                    "histórico de transtorno alimentar, gestantes, quem amamenta e menores de 18 anos. Na dúvida, fale com um médico ou nutricionista.",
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

        if (fastConfirm) FastConfirmDialog(fastHours, onDismiss = { fastConfirm = false })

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
        BmiPanel()

        SystemPanel(title = "PESO") {
            val progress = remember(d.weights, d.weightGoal, today) {
                Game.weightProgress(d.weights, d.weightGoal, java.time.LocalDate.now())
            }
            WeightProgressView(progress, d.weightGoal)
            if (d.weights.size >= 2) {
                Spacer(Modifier.height(10.dp))
                var range by remember { mutableStateOf(90L) }
                FlowChips {
                    listOf(30L to "30 dias", 90L to "90 dias", 365L to "1 ano", 0L to "Tudo").forEach { (days, label) ->
                        Chip(label, range == days) { range = days }
                    }
                }
                val shown = remember(d.weights, range) {
                    if (range == 0L) d.weights
                    else java.time.LocalDate.now().minusDays(range).toString().let { cut -> d.weights.filter { it.date >= cut } }
                }
                if (shown.size >= 2) WeightChart(shown, d.weightGoal)
                else SectionHint("Poucas pesagens nesse período para desenhar o gráfico.")
            }
            if (d.weights.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                WeightTimeline(d.weights, progress, d.weightGoal)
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
        SystemPanel(title = "ÁGUA", accent = if (water >= d.waterGoalMl) Sys.Green else Sys.Blue) {
            val cup = d.settings.cupMl
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("💧 ${Game.fmtMl(water)} / ${Game.fmtMl(d.waterGoalMl)}", color = Sys.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("≈ ${water / cup} de ${(d.waterGoalMl + cup - 1) / cup} copos de $cup ml", color = Sys.Muted, fontSize = 12.sp)
                }
                SmallSquareButton("−", enabled = water > 0) { Game.addWaterMl(-cup) }
            }
            Spacer(Modifier.height(6.dp))
            ProgressBar(water.toFloat() / d.waterGoalMl, color = Sys.Blue)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SysButton("+1 copo", Modifier.weight(1f), color = Sys.Blue) { Game.addWaterMl(cup) }
                SysButton("+500 ml", Modifier.weight(1f), color = Sys.Blue) { Game.addWaterMl(500) }
                SysButton("+ ml", Modifier.weight(1f), color = Sys.Muted) { customWater = true }
            }
            Spacer(Modifier.height(8.dp))
            Stepper("Meta diária", d.waterGoalMl, "ml", min = 500, max = 6000, step = 250) { Game.setWaterGoalMl(it) }
            Stepper("Tamanho do copo", cup, "ml", min = 100, max = 1000, step = 50) { Game.setCupMl(it) }
            SectionHint("Bater a meta do dia: +15 XP. Referência comum: cerca de 35 ml por kg de peso por dia.")
        }
        if (customWater) {
            var text by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { customWater = false },
                containerColor = Sys.PanelDark,
                title = { Text("Quanto você bebeu?", color = Sys.Blue) },
                text = {
                    OutlinedTextField(
                        value = text, onValueChange = { text = it.filter(Char::isDigit).take(4) },
                        label = { Text("ml") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                },
                confirmButton = {
                    TextButton(enabled = (text.toIntOrNull() ?: 0) > 0, onClick = { Game.addWaterMl(text.toInt()); customWater = false }) {
                        Text("Somar", color = Sys.Blue)
                    }
                },
                dismissButton = { TextButton(onClick = { customWater = false }) { Text("Cancelar", color = Sys.Muted) } }
            )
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
    var conditions by remember { mutableStateOf(profile.conditions.toSet()) }
    var style by remember { mutableStateOf(profile.style) }
    var addExercise by remember { mutableStateOf(profile.addExerciseKcal) }
    var stepGoal by remember { mutableStateOf(profile.stepGoal) }

    val parsedBirth = birthDigitsToDate(birth)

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
                    supportingText = { if (birth.length == 8 && parsedBirth == null) Text(BIRTH_RANGE_MSG) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    height, { v -> height = v.filter { it.isDigit() }.take(3) },
                    label = { Text("Altura (cm)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = height.isNotEmpty() && parseHeight(height) == null,
                    supportingText = { if (height.isNotEmpty() && parseHeight(height) == null) Text(HEIGHT_RANGE_MSG) },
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
                Spacer(Modifier.height(10.dp))
                Text("Tipo de alimentação", color = Sys.Muted, fontSize = 12.sp)
                FlowChips { DietStyle.entries.forEach { st -> Chip(st.label, style == st, color = Sys.Green) { style = st } } }
                Spacer(Modifier.height(6.dp))
                Text("Condições de saúde (opcional)", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    HealthCondition.entries.forEach { c ->
                        Chip(c.label, c in conditions, color = Sys.Orange) { conditions = if (c in conditions) conditions - c else conditions + c }
                    }
                }
                SectionHint("Fica só neste aparelho. Serve para o app mostrar orientações e travar o que pode ser perigoso (jejum, déficit de calorias).")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                Game.saveDietProfile(
                    DietProfile(
                        sex = sex,
                        birthDate = parsedBirth?.toString() ?: "",
                        heightCm = parseHeight(height) ?: 0,
                        activity = activity,
                        goal = goal,
                        addExerciseKcal = addExercise,
                        stepGoal = stepGoal,
                        conditions = HealthCondition.entries.filter { it in conditions },
                        style = style
                    )
                )
                if (Game.data.weights.isEmpty()) Game.notify("Registre seu peso no painel PESO para calcular a meta.")
                onDismiss()
            }) { Text("Salvar", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

/** Progresso do peso: início → atual → meta, ritmo semanal e previsão. */
@Composable
private fun WeightProgressView(p: Game.WeightProgress?, goal: Double) {
    if (p == null) {
        Text("—", color = Sys.Blue, fontSize = 32.sp, fontWeight = FontWeight.Black)
        SectionHint("Registre seu peso para começar a linha do tempo.")
        return
    }
    val losingGoal = goal > 0 && goal < p.start.kg
    Row(verticalAlignment = Alignment.Bottom) {
        Text(Game.fmtKg(p.current.kg), color = Sys.Blue, fontSize = 32.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.width(10.dp))
        if (p.start.date != p.current.date) {
            val good = if (goal > 0) (if (losingGoal) p.change <= 0 else p.change >= 0) else p.change <= 0
            Text(
                (if (p.change <= 0) "▼ " else "▲ ") + Game.fmtKg(kotlin.math.abs(p.change)) + " desde ${shortDateBr(p.start.date)}",
                color = if (good) Sys.Green else Sys.Orange, fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
    }

    val fraction = p.goalFraction
    if (goal > 0 && fraction != null) {
        Spacer(Modifier.height(8.dp))
        Row {
            Text("PROGRESSO DA META", color = Sys.Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("${(fraction * 100).toInt()}%", color = Sys.Gold, fontWeight = FontWeight.Black, fontSize = 13.sp)
        }
        ProgressBar(fraction, color = if (p.goalReachedOn != null) Sys.Green else Sys.Gold)
        Row {
            Text("Início ${Game.fmtKg(p.start.kg)}", color = Sys.Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Text("Meta ${Game.fmtKg(goal)}", color = Sys.Muted, fontSize = 11.sp)
        }
        val rest = kotlin.math.abs(p.current.kg - goal)
        Text(
            when {
                p.goalReachedOn != null && rest < 0.05 -> "🎯 Meta alcançada em ${shortDateBr(p.goalReachedOn)}!"
                p.goalReachedOn != null -> "🎯 Meta alcançada em ${shortDateBr(p.goalReachedOn)}. Agora é manter."
                else -> "Faltam ${Game.fmtKg(rest)} para a meta."
            },
            color = if (p.goalReachedOn != null) Sys.Green else Sys.Text, fontSize = 13.sp
        )
    } else if (goal <= 0) {
        SectionHint("Defina um peso-meta abaixo para ver a barra de progresso e a previsão.")
    }

    p.weeklyRate?.let { rate ->
        Spacer(Modifier.height(6.dp))
        val weekly = kotlin.math.abs(rate)
        val dir = when {
            weekly < 0.05 -> "Estável"
            rate < 0 -> "▼ ${"%.1f".format(weekly)} kg por semana"
            else -> "▲ ${"%.1f".format(weekly)} kg por semana"
        }
        Text("Ritmo (últimas 6 semanas): $dir", color = Sys.Text, fontSize = 13.sp)
        // Perder mais de 1% do peso por semana costuma ser rápido demais.
        if (rate < 0 && weekly > p.current.kg * 0.01) {
            Text("⚠ Ritmo rápido demais. Perder mais de 1% do peso por semana costuma custar músculo e energia.", color = Sys.Orange, fontSize = 12.sp)
        }
    }
    p.eta?.let { eta ->
        val months = arrayOf("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")
        Text("No ritmo atual, a meta chega por volta de ${eta.dayOfMonth} de ${months[eta.monthValue - 1]}/${eta.year}.", color = Sys.Muted, fontSize = 12.sp)
    }
    if (p.weeklyRate == null && p.start.date != p.current.date) {
        SectionHint("Pese-se pelo menos 1 vez por semana para o Sistema calcular o ritmo e a previsão.")
    }
}

/** Linha do tempo das pesagens: mais recentes primeiro, com a diferença para a anterior e os marcos. */
@Composable
private fun WeightTimeline(weights: List<WeightEntry>, p: Game.WeightProgress?, goal: Double) {
    var shown by remember { mutableStateOf(6) }
    val sorted = remember(weights) { weights.sortedBy { it.date } }
    Text("LINHA DO TEMPO", color = Sys.Blue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    val rows = sorted.indices.reversed().take(shown)
    rows.forEach { i ->
        val w = sorted[i]
        val prev = sorted.getOrNull(i - 1)
        val delta = prev?.let { w.kg - it.kg }
        val marks = buildList {
            if (i == 0) add("🏁 Início")
            if (p != null && sorted.size > 2 && w.date == p.lowest.date && i != 0) add("⭐ Menor peso")
            if (p?.goalReachedOn == w.date) add("🎯 Meta")
        }.joinToString("  ")
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
            Text("●", color = if (marks.isNotEmpty()) Sys.Gold else Sys.BlueDim, fontSize = 12.sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(shortDateBr(w.date), color = Sys.Muted, fontSize = 12.sp, modifier = Modifier.width(52.dp))
                    Text(Game.fmtKg(w.kg), color = Sys.Text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (delta != null && kotlin.math.abs(delta) >= 0.05) {
                        val good = if (goal > 0 && goal > (p?.start?.kg ?: 0.0)) delta > 0 else delta < 0
                        Text(
                            (if (delta < 0) "  ▼ " else "  ▲ ") + "%.1f".format(kotlin.math.abs(delta)),
                            color = if (good) Sys.Green else Sys.Orange, fontSize = 12.sp
                        )
                    } else if (delta != null) {
                        Text("  = igual", color = Sys.Muted, fontSize = 12.sp)
                    }
                }
                if (marks.isNotEmpty()) Text(marks, color = Sys.Gold, fontSize = 11.sp)
            }
            Text(
                "✕", color = Sys.Muted, fontSize = 14.sp,
                modifier = Modifier.padding(start = 8.dp).clickableSilent { Game.deleteWeight(w.date) }
            )
        }
    }
    if (sorted.size > shown) {
        SysButton("Ver mais pesagens (${sorted.size - shown})", Modifier.fillMaxWidth(), color = Sys.Muted) { shown += 10 }
    }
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
        // Posição pela data (não pela ordem): pesagens espaçadas aparecem espaçadas.
        val days = entries.map { runCatching { java.time.LocalDate.parse(it.date).toEpochDay() }.getOrDefault(0L) }
        val d0 = days.first()
        val span = (days.last() - d0).coerceAtLeast(1L)
        fun x(i: Int) = if (values.size == 1) w / 2 else (w * (days[i] - d0) / span).toFloat()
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


/** IMC com a faixa da OMS, régua colorida e alerta quando fora do adequado. */
@Composable
private fun BmiPanel() {
    val d = Game.data
    val bmi = Game.bmi(d)
    val cls = bmi?.let { Game.bmiClass(it) }
    val color = when (cls) {
        BmiClass.ADEQUADO -> Sys.Green
        BmiClass.ABAIXO, BmiClass.SOBREPESO -> Sys.Orange
        null -> Sys.Muted
        else -> Sys.Red
    }
    SystemPanel(title = "IMC", accent = color) {
        if (bmi == null || cls == null) {
            SectionHint("Registre a altura (perfil da dieta) e um peso para o Sistema calcular seu IMC.")
            return@SystemPanel
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(String.format(java.util.Locale("pt", "BR"), "%.1f", bmi), color = color, fontSize = 30.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.width(10.dp))
            Text(cls.label.uppercase(), color = color, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
        }
        // régua: 15 a 42, com as faixas coloridas
        val lo = 15.0; val hi = 42.0
        val bands = listOf(18.5 to Sys.Orange, 25.0 to Sys.Green, 30.0 to Sys.Orange, 35.0 to Sys.Red, 40.0 to Sys.Red, hi to Sys.Red)
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(18.dp).padding(vertical = 4.dp)) {
            var start = lo
            bands.forEach { (end, c) ->
                val x0 = ((start - lo) / (hi - lo) * size.width).toFloat()
                val x1 = ((end - lo) / (hi - lo) * size.width).toFloat()
                drawRect(c.copy(alpha = 0.55f), topLeft = androidx.compose.ui.geometry.Offset(x0, 0f), size = androidx.compose.ui.geometry.Size(x1 - x0 - 2f, size.height))
                start = end
            }
            val x = ((bmi.coerceIn(lo, hi) - lo) / (hi - lo) * size.width).toFloat()
            drawRect(Sys.Text, topLeft = androidx.compose.ui.geometry.Offset(x - 2f, -4f), size = androidx.compose.ui.geometry.Size(4f, size.height + 8f))
        }
        Row {
            listOf("18,5", "25", "30", "35", "40").forEach { Text(it, color = Sys.Muted, fontSize = 10.sp, modifier = Modifier.weight(1f)) }
        }
        Game.healthyWeightRange()?.let { (a, b) ->
            Text(
                "Peso adequado para ${d.dietProfile.heightCm} cm: ${Game.fmtKg(kotlin.math.round(a * 10) / 10)} a ${Game.fmtKg(kotlin.math.round(b * 10) / 10)}",
                color = Sys.Text, fontSize = 13.sp
            )
        }
        cls.alert?.let { Text("⚠ $it", color = color, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)) }
        SectionHint("O IMC é uma referência geral: não separa músculo de gordura. Quem treina pesado pode ter IMC alto com saúde.")
    }
}


/** Saúde: aviso geral, orientações pela condição/tipo de dieta e atalho para o perfil. */
@Composable
private fun HealthPanel(onProfile: () -> Unit) {
    val d = Game.data
    val tips = Game.healthTips(d)
    SystemPanel(title = "SAÚDE", accent = Sys.Orange) {
        Text("⚕ $HEALTH_DISCLAIMER", color = Sys.Text, fontSize = 13.sp)
        if (Game.deficitBlocked(d) && d.dietProfile.goal == DietGoal.EMAGRECER) {
            Text("A meta de calorias está em \"manter\" por segurança (sem déficit) por causa do seu perfil.", color = Sys.Orange, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
        if (tips.isNotEmpty()) {
            SystemDivider("ORIENTAÇÕES", Sys.Orange)
            tips.forEach { (title, text) ->
                Text(title, color = Sys.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(text, color = Sys.Text, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
            SectionHint("Orientações gerais. Quem define a sua dieta é o seu médico ou nutricionista.")
        } else {
            SectionHint("Tem diabetes, pressão alta, é vegetariano ou outra situação? Informe no perfil para o app mostrar orientações e travas de segurança.")
        }
        SysButton("Condições e tipo de dieta", Modifier.fillMaxWidth(), color = Sys.Orange) { onProfile() }
    }
}

/** Confirmação antes do jejum, com os sinais de alerta e a exigência de liberação médica quando preciso. */
@Composable
private fun FastConfirmDialog(hours: Int, onDismiss: () -> Unit) {
    val needsDoctor = Game.fastingNeedsDoctor()
    var ok by remember { mutableStateOf(!needsDoctor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Começar jejum de ${hours}h?", color = Sys.Purple) },
        text = {
            Column {
                if (needsDoctor) {
                    Text(
                        "Seu perfil indica uma condição em que o jejum pode ser perigoso (por exemplo, hipoglicemia no diabetes). " +
                            "Só faça com liberação e orientação do seu médico.",
                        color = Sys.Orange, fontSize = 13.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                        SysSwitch(checked = ok, onCheckedChange = { ok = it })
                        Spacer(Modifier.width(8.dp))
                        Text("Meu médico liberou o jejum", color = Sys.Text)
                    }
                }
                Text(FAST_STOP_SIGNS, color = Sys.Text, fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = ok, onClick = { Game.startFast(hours); onDismiss() }) { Text("Começar", color = Sys.Purple) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}
