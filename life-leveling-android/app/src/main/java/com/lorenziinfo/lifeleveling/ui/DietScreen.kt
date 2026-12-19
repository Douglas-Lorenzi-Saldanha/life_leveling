package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.MealType
import com.lorenziinfo.lifeleveling.data.WeightEntry
import java.time.LocalDate

@Composable
fun DietScreen() {
    val d = Game.data
    var weightText by remember { mutableStateOf("") }
    var goalText by remember { mutableStateOf(if (d.weightGoal > 0) d.weightGoal.toString().replace('.', ',') else "") }
    var mealType by remember { mutableStateOf(MealType.ALMOCO) }
    var mealDesc by remember { mutableStateOf("") }
    var healthy by remember { mutableStateOf(true) }

    val today = Game.today()
    val water = Game.waterToday()
    val todayMeals = d.meals.filter { it.date == today }
    val prepDone = d.mealPrepWeek == Game.weekId()

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // ----------------------------------------------------------- peso
        SystemPanel(title = "PESO") {
            val last = d.weights.lastOrNull()
            val first = d.weights.firstOrNull()
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    last?.let { Game.fmtKg(it.kg) } ?: "—",
                    color = Sys.Blue, fontSize = 32.sp, fontWeight = FontWeight.Black
                )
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
                    value = weightText,
                    onValueChange = { v -> weightText = v.filter { it.isDigit() || it == ',' || it == '.' } },
                    label = { Text("Peso de hoje (kg)") },
                    singleLine = true,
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
                    value = goalText,
                    onValueChange = { v -> goalText = v.filter { it.isDigit() || it == ',' || it == '.' } },
                    label = { Text("Meta (kg)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                SysButton("Salvar meta") {
                    Game.setWeightGoal(goalText.replace(',', '.').toDoubleOrNull() ?: 0.0)
                    Game.notify("Meta de peso salva.")
                }
            }
            SectionHint("Dica: pese-se sempre no mesmo horário (de manhã, antes de comer). A tendência importa mais que o número de um dia.")
        }

        // ----------------------------------------------------------- água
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
            SectionHint("Bater a meta do dia: +15 XP de Vitalidade.")
        }

        // ------------------------------------------------------ marmita
        SystemPanel(title = "MARMITA DA SEMANA", accent = if (prepDone) Sys.Green else Sys.Gold) {
            if (prepDone) {
                Text("Comida da semana preparada! ✓", color = Sys.Green, fontWeight = FontWeight.Bold)
            } else {
                SectionHint("Preparar a comida da semana evita delivery e besteira nos dias corridos.")
                SysButton("Preparei a comida da semana  (+50 XP)", Modifier.fillMaxWidth(), color = Sys.Gold, filled = true) {
                    Game.mealPrepDone()
                }
            }
        }

        // ---------------------------------------------------- refeições
        SystemPanel(title = "REFEIÇÕES DE HOJE") {
            FlowChips {
                MealType.entries.forEach { m -> Chip(m.label, mealType == m) { mealType = m } }
            }
            OutlinedTextField(
                value = mealDesc,
                onValueChange = { mealDesc = it },
                label = { Text("O que comeu? (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            FlowChips {
                Chip("Comida de verdade", healthy, color = Sys.Green) { healthy = true }
                Chip("Besteira", !healthy, color = Sys.Orange) { healthy = false }
            }
            SysButton(
                "Registrar refeição  (+${if (healthy) 10 else 2} XP)",
                Modifier.fillMaxWidth(),
                filled = true
            ) {
                Game.addMeal(mealType, mealDesc, healthy)
                mealDesc = ""
            }
            SectionHint("Registrar besteira também vale XP: ser honesto no registro é o que faz o controle funcionar.")
            if (todayMeals.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                todayMeals.forEach { m ->
                    TaskRow(
                        title = m.type.label + if (m.description.isNotBlank()) ": ${m.description}" else "",
                        subtitle = if (m.healthy) "comida de verdade" else "besteira",
                        subtitleColor = if (m.healthy) Sys.Green else Sys.Orange,
                        done = true,
                        onCheck = {},
                        onDelete = { Game.deleteMeal(m.id) }
                    )
                }
            }
        }

        // ------------------------------------------------------ semana
        val weekStart = LocalDate.now().minusDays(6).toString()
        val weekMeals = d.meals.filter { it.date >= weekStart }
        if (weekMeals.isNotEmpty()) {
            SystemPanel(title = "ÚLTIMOS 7 DIAS", accent = Sys.Muted) {
                val good = weekMeals.count { it.healthy }
                Text("$good de ${weekMeals.size} refeições foram comida de verdade", color = Sys.Text)
                ProgressBar(good.toFloat() / weekMeals.size, color = Sys.Green)
            }
        }
        SectionHint("Os dados de saúde ficam só neste celular.")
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
        fun x(i: Int) = if (values.size == 1) w / 2 else w * i / (values.size - 1)
        // linhas de grade
        for (k in 0..3) {
            val gy = h * k / 3
            drawLine(grid.copy(alpha = 0.4f), Offset(0f, gy), Offset(w, gy), 1f)
        }
        if (goal > 0) {
            drawLine(
                gold, Offset(0f, y(goal)), Offset(w, y(goal)), 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
            )
        }
        val path = Path()
        values.forEachIndexed { i, v -> if (i == 0) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v)) }
        drawPath(path, accent, style = Stroke(3.dp.toPx()))
        values.forEachIndexed { i, v -> drawCircle(accent, 4.dp.toPx(), Offset(x(i), y(v))) }
    }
    Row {
        Text(entries.first().date.substring(5).replace('-', '/').let { "${it.substring(3)}/${it.substring(0, 2)}" }, color = Sys.Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
        if (goal > 0) Text("- - meta", color = Sys.Gold, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text(entries.last().date.substring(5).replace('-', '/').let { "${it.substring(3)}/${it.substring(0, 2)}" }, color = Sys.Muted, fontSize = 11.sp)
    }
}
