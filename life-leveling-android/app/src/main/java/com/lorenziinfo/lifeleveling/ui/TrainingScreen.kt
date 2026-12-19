package com.lorenziinfo.lifeleveling.ui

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Defaults
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.WorkoutType
import java.time.LocalDate

@Composable
fun TrainingScreen() {
    val d = Game.data

    var type by remember { mutableStateOf(WorkoutType.MUSCULACAO) }
    var minutes by remember { mutableStateOf(60) }
    var notes by remember { mutableStateOf("") }

    var exercise by remember { mutableStateOf(Defaults.exercises.first()) }
    var customExercise by remember { mutableStateOf("") }
    var weightText by remember { mutableStateOf("") }
    var reps by remember { mutableStateOf(8) }

    val weekStart = LocalDate.now().minusDays(6).toString()
    val weekWorkouts = d.workouts.filter { it.date >= weekStart }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // --------------------------------------------------- resumo
        SystemPanel(title = "ÚLTIMOS 7 DIAS") {
            Row {
                Column(Modifier.weight(1f)) {
                    Text("${weekWorkouts.size}", color = Sys.Blue, fontSize = 30.sp, fontWeight = FontWeight.Black)
                    Text("treinos", color = Sys.Muted, fontSize = 12.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text("${weekWorkouts.sumOf { it.minutes }}", color = Sys.Blue, fontSize = 30.sp, fontWeight = FontWeight.Black)
                    Text("minutos", color = Sys.Muted, fontSize = 12.sp)
                }
            }
        }

        // ------------------------------------------- registrar treino
        SystemPanel(title = "REGISTRAR TREINO") {
            FlowChips {
                WorkoutType.entries.forEach { w -> Chip(w.label, type == w) { type = w } }
            }
            Spacer(Modifier.height(6.dp))
            Stepper("Duração", minutes, "min", min = 5, max = 240, step = 5) { minutes = it }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Observações (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            SysButton(
                "Registrar  (+${Game.workoutXp(minutes)} XP em ${type.stat.label})",
                Modifier.fillMaxWidth(),
                filled = true
            ) {
                Game.logWorkout(type, minutes, notes)
                notes = ""
            }
        }

        // -------------------------------------------- recordes de carga
        SystemPanel(title = "RECORDES DE CARGA", accent = Sys.Gold) {
            SectionHint("Registre sua melhor série. Bater o recorde estimado dá +50 XP de Força.")
            FlowChips {
                Defaults.exercises.forEach { e ->
                    Chip(e, exercise == e && customExercise.isBlank(), color = Sys.Gold) {
                        exercise = e
                        customExercise = ""
                    }
                }
            }
            OutlinedTextField(
                value = customExercise,
                onValueChange = { customExercise = it },
                label = { Text("Ou outro exercício") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = weightText,
                onValueChange = { v -> weightText = v.filter { it.isDigit() || it == ',' || it == '.' } },
                label = { Text("Carga (kg)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Stepper("Repetições", reps, "reps", min = 1, max = 50) { reps = it }
            Spacer(Modifier.height(10.dp))
            val weight = weightText.replace(',', '.').toDoubleOrNull()
            val chosen = customExercise.ifBlank { exercise }
            SysButton("Registrar série", Modifier.fillMaxWidth(), color = Sys.Gold, filled = true, enabled = weight != null && weight > 0) {
                if (weight != null) {
                    Game.logLift(chosen, weight, reps)
                    weightText = ""
                }
            }

            val names = d.lifts.map { it.exercise }.distinct()
            if (names.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("Seus recordes", color = Sys.Gold, fontWeight = FontWeight.Bold)
                names.forEach { name ->
                    val best = Game.bestLift(name) ?: return@forEach
                    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, color = Sys.Text, modifier = Modifier.weight(1f))
                        Text(
                            "${Game.fmtKg(best.weightKg)} x ${best.reps}",
                            color = Sys.Muted, fontSize = 13.sp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "1RM ≈ ${Game.fmtKg(Math.round(best.oneRepMax * 2) / 2.0)}",
                            color = Sys.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // -------------------------------------------------- histórico
        SystemPanel(title = "HISTÓRICO", accent = Sys.Muted) {
            if (d.workouts.isEmpty() && d.lifts.isEmpty()) SectionHint("Nenhum treino registrado ainda.")
            d.workouts.take(15).forEach { w ->
                TaskRow(
                    title = "${w.type.label} · ${w.minutes} min",
                    subtitle = listOf(formatDate(w.date), w.notes).filter { it.isNotBlank() }.joinToString(" · "),
                    done = true,
                    onCheck = {},
                    onDelete = { Game.deleteWorkout(w.id) }
                )
            }
            if (d.lifts.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("Séries", color = Sys.Muted, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
            d.lifts.take(15).forEach { l ->
                TaskRow(
                    title = "${l.exercise}: ${Game.fmtKg(l.weightKg)} x ${l.reps}",
                    subtitle = formatDate(l.date),
                    done = true,
                    onCheck = {},
                    onDelete = { Game.deleteLift(l.id) }
                )
            }
        }
    }
}

private fun formatDate(iso: String): String =
    runCatching { LocalDate.parse(iso).let { "%02d/%02d".format(it.dayOfMonth, it.monthValue) } }.getOrDefault(iso)
