package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Defaults
import com.lorenziinfo.lifeleveling.data.Exercise
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Stat
import com.lorenziinfo.lifeleveling.data.TrainPlace
import com.lorenziinfo.lifeleveling.data.Workout
import com.lorenziinfo.lifeleveling.data.WorkoutPlan
import java.time.LocalDate

@Composable
fun TrainingScreen() {
    val d = Game.data
    var placeFilter by remember { mutableStateOf<TrainPlace?>(null) }
    var logging by remember { mutableStateOf<WorkoutPlan?>(null) }
    var editing by remember { mutableStateOf<WorkoutPlan?>(null) }

    var exercise by remember { mutableStateOf(Defaults.exercises.first()) }
    var customExercise by remember { mutableStateOf("") }
    var weightText by remember { mutableStateOf("") }
    var reps by remember { mutableStateOf(8) }
    var chartFor by remember { mutableStateOf<String?>(null) }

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

        // ---------------------------------------------- meus treinos
        SystemPanel(title = "MEUS TREINOS") {
            SectionHint("Monte seus treinos da academia, de casa ou de luta e escolha quais atributos cada um treina.")
            FlowChips {
                Chip("Todos", placeFilter == null) { placeFilter = null }
                TrainPlace.entries.forEach { p ->
                    Chip("${p.glyph} ${p.label}", placeFilter == p) { placeFilter = if (placeFilter == p) null else p }
                }
            }
            val plans = d.plans.filter { placeFilter == null || it.place == placeFilter }
            if (plans.isEmpty()) SectionHint("Nenhum treino aqui ainda.")
            plans.forEach { plan ->
                PlanCard(plan, onLog = { logging = plan }, onEdit = { editing = plan })
            }
            Spacer(Modifier.height(8.dp))
            SysButton("+ Criar treino", Modifier.fillMaxWidth(), filled = true) {
                editing = WorkoutPlan(
                    id = 0, name = "", place = placeFilter ?: TrainPlace.ACADEMIA,
                    statSplit = mapOf(Stat.FORCA to 70, Stat.VITALIDADE to 30)
                )
            }
        }

        // -------------------------------------------- recordes de carga
        SystemPanel(title = "RECORDES DE CARGA", accent = Sys.Gold) {
            SectionHint("Registre sua melhor série. Bater o recorde estimado dá +40 XP de Força.")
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
                Text("Seus recordes (toque para ver a evolução)", color = Sys.Gold, fontWeight = FontWeight.Bold)
                names.forEach { name ->
                    val best = Game.bestLift(name) ?: return@forEach
                    Row(Modifier.clickableSfx { chartFor = if (chartFor == name) null else name }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, color = Sys.Text, modifier = Modifier.weight(1f))
                        Text("${Game.fmtKg(best.weightKg)} x ${best.reps}", color = Sys.Muted, fontSize = 13.sp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "1RM ≈ ${Game.fmtKg(Math.round(best.oneRepMax * 2) / 2.0)}",
                            color = Sys.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    if (chartFor == name) LiftChart(name)
                }
            }
        }

        // -------------------------------------------------- histórico
        SystemPanel(title = "HISTÓRICO", accent = Sys.Muted) {
            if (d.workouts.isEmpty() && d.lifts.isEmpty()) SectionHint("Nenhum treino registrado ainda.")
            d.workouts.take(15).forEach { w ->
                TaskRow(
                    title = "${workoutTitle(w)} · ${w.minutes} min",
                    subtitle = listOf(
                        shortDateBr(w.date),
                        if (w.statSplit.isNotEmpty()) Game.splitLabel(w.statSplit) else "",
                        w.notes
                    ).filter { it.isNotBlank() }.joinToString(" · "),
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
                    subtitle = shortDateBr(l.date),
                    done = true,
                    onCheck = {},
                    onDelete = { Game.deleteLift(l.id) }
                )
            }
        }
    }

    logging?.let { plan -> LogPlanDialog(plan, onDismiss = { logging = null }) }
    editing?.let { plan -> PlanEditorDialog(plan, onDismiss = { editing = null }) }
}

private fun workoutTitle(w: Workout): String =
    if (w.planName.isNotBlank()) w.planName else w.type.label

@Composable
private fun PlanCard(plan: WorkoutPlan, onLog: () -> Unit, onEdit: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Sys.PanelDark)
            .border(1.dp, Sys.BlueDim, RoundedCornerShape(6.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(plan.place.glyph, fontSize = 20.sp, modifier = Modifier.width(32.dp))
            Column(Modifier.weight(1f)) {
                Text(plan.name, color = Sys.Text, fontWeight = FontWeight.Bold)
                Text(
                    "${plan.place.label} · ${plan.exercises.size} exercício(s)",
                    color = Sys.Muted, fontSize = 12.sp
                )
            }
        }
        Text(Game.splitLabel(plan.statSplit), color = Sys.Purple, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SysButton("Registrar", Modifier.weight(1f), filled = true) { onLog() }
            SysButton("Editar", Modifier.weight(1f), color = Sys.Muted) { onEdit() }
        }
    }
}

@Composable
private fun LogPlanDialog(plan: WorkoutPlan, onDismiss: () -> Unit) {
    var minutes by remember { mutableStateOf(if (plan.place == TrainPlace.CASA) 30 else 60) }
    val done = remember { mutableStateListOf<String>() }
    var notes by remember { mutableStateOf("") }
    var restSecs by remember { mutableStateOf(90) }
    var restEnd by remember { mutableStateOf(0L) }
    var restAlerted by remember { mutableStateOf(true) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val restLeft = (restEnd - Game.now).coerceAtLeast(0)
    if (restEnd > 0 && restLeft == 0L && !restAlerted) {
        restAlerted = true
        com.lorenziinfo.lifeleveling.timer.Feedback.phaseEnd(context)
    }
    fun startRest() {
        restEnd = System.currentTimeMillis() + restSecs * 1000L
        restAlerted = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(plan.name, color = Sys.Blue) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(Game.splitLabel(plan.statSplit), color = Sys.Purple, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(8.dp))
                Stepper("Duração", minutes, "min", min = 5, max = 240, step = 5) { minutes = it }
                Spacer(Modifier.height(8.dp))
                // Descanso entre séries
                Text("Descanso entre séries", color = Sys.Muted, fontSize = 12.sp)
                FlowChips { listOf(45, 60, 90, 120, 180).forEach { s -> Chip("${s}s", restSecs == s) { restSecs = s } } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (restLeft > 0) formatMs(restLeft) else "--:--",
                        color = if (restLeft > 0) Sys.Gold else Sys.Muted,
                        fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f)
                    )
                    SysButton(if (restLeft > 0) "Reiniciar" else "⏱ Descansar", color = Sys.Gold, filled = true) { startRest() }
                }
                if (restLeft > 0) ProgressBar(restLeft / (restSecs * 1000f), color = Sys.Gold)
                SectionHint("Ao marcar um exercício, o descanso começa sozinho. Vibra quando acabar.")
                if (plan.exercises.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Marque o que fez:", color = Sys.Muted, fontSize = 12.sp)
                    plan.exercises.forEach { e ->
                        val isDone = e.name in done
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickableSilent {
                                    com.lorenziinfo.lifeleveling.timer.Sfx.play(
                                        if (isDone) com.lorenziinfo.lifeleveling.timer.Sfx.Sound.UNCHECK
                                        else com.lorenziinfo.lifeleveling.timer.Sfx.Sound.CHECK, 0.7f
                                    )
                                    if (isDone) done.remove(e.name) else { done.add(e.name); startRest() }
                                }
                                .padding(vertical = 6.dp)
                        ) {
                            Text(if (isDone) "☑" else "☐", color = if (isDone) Sys.Green else Sys.Blue, fontSize = 20.sp, modifier = Modifier.width(30.dp))
                            Column {
                                Text(e.name, color = if (isDone) Sys.Muted else Sys.Text)
                                Text(exerciseDetail(e), color = Sys.Muted, fontSize = 12.sp)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = notes, onValueChange = { notes = it },
                    label = { Text("Observações (opcional)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                Game.logPlan(plan, minutes, done.toList(), notes)
                onDismiss()
            }) { Text("Registrar (+${Game.workoutXp(minutes)} XP)", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

private fun exerciseDetail(e: Exercise): String {
    val kg = if (e.weightKg > 0) " · ${Game.fmtKg(e.weightKg)}" else ""
    return "${e.sets} x ${e.reps}$kg"
}

@Composable
private fun PlanEditorDialog(plan: WorkoutPlan, onDismiss: () -> Unit) {
    val isNew = plan.id == 0L
    var name by remember { mutableStateOf(plan.name) }
    var place by remember { mutableStateOf(plan.place) }
    val exercises = remember { mutableStateListOf<Exercise>().apply { addAll(plan.exercises) } }
    var split by remember { mutableStateOf(Stat.entries.associateWith { plan.statSplit[it] ?: 0 }) }
    var exName by remember { mutableStateOf("") }
    var exSets by remember { mutableStateOf(3) }
    var exReps by remember { mutableStateOf("10") }
    var exKg by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (isNew) "Novo treino" else "Editar treino", color = Sys.Blue) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("Nome (ex.: Treino A, Peito e tríceps)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Onde", color = Sys.Muted, fontSize = 12.sp)
                FlowChips { TrainPlace.entries.forEach { p -> Chip("${p.glyph} ${p.label}", place == p) { place = p } } }

                Spacer(Modifier.height(6.dp))
                Text("O que esse treino desenvolve", color = Sys.Muted, fontSize = 12.sp)
                SectionHint("Distribua os pesos. O XP do treino é dividido nessa proporção.")
                Stat.entries.filter { it != Stat.INTELIGENCIA && it != Stat.DISCIPLINA }.forEach { s ->
                    Stepper(s.label, split[s] ?: 0, "", min = 0, max = 100, step = 10) { v -> split = split + (s to v) }
                    Spacer(Modifier.height(4.dp))
                }
                Stepper(Stat.DISCIPLINA.label, split[Stat.DISCIPLINA] ?: 0, "", min = 0, max = 100, step = 10) { v -> split = split + (Stat.DISCIPLINA to v) }
                Text(
                    if (split.values.sum() == 0) "Escolha pelo menos um atributo." else "Resultado: ${Game.splitLabel(split)}",
                    color = if (split.values.sum() == 0) Sys.Red else Sys.Purple, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Spacer(Modifier.height(12.dp))
                Text("Exercícios", color = Sys.Muted, fontSize = 12.sp)
                exercises.forEachIndexed { i, e ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(e.name, color = Sys.Text)
                            Text(exerciseDetail(e), color = Sys.Muted, fontSize = 12.sp)
                        }
                        SmallSquareButton("↑", enabled = i > 0) {
                            val item = exercises.removeAt(i)
                            exercises.add(i - 1, item)
                        }
                        Spacer(Modifier.width(4.dp))
                        SmallSquareButton("✕", color = Sys.Red) { exercises.removeAt(i) }
                    }
                }
                OutlinedTextField(exName, { exName = it }, label = { Text("Novo exercício") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Stepper("Séries", exSets, "", min = 1, max = 10) { exSets = it }
                Row {
                    OutlinedTextField(exReps, { exReps = it }, label = { Text("Reps / tempo") }, singleLine = true, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    OutlinedTextField(
                        exKg, { v -> exKg = v.filter { it.isDigit() || it == ',' || it == '.' } },
                        label = { Text("Carga kg") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                SysButton("+ Adicionar exercício", Modifier.fillMaxWidth(), enabled = exName.isNotBlank()) {
                    exercises.add(
                        Exercise(
                            exName.trim(), exSets, exReps.trim().ifEmpty { "10" },
                            exKg.replace(',', '.').toDoubleOrNull() ?: 0.0
                        )
                    )
                    exName = ""
                    exKg = ""
                }
                if (!isNew) {
                    Spacer(Modifier.height(12.dp))
                    SysButton("Apagar treino", Modifier.fillMaxWidth(), color = Sys.Red) { confirmDelete = true }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && split.values.sum() > 0,
                onClick = {
                    Game.savePlan(
                        plan.copy(
                            name = name.trim(), place = place, exercises = exercises.toList(),
                            statSplit = split.filterValues { it > 0 }
                        )
                    )
                    onDismiss()
                }
            ) { Text("Salvar", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Sys.PanelDark,
            title = { Text("Apagar ${plan.name}?", color = Sys.Text) },
            text = { Text("O histórico de treinos feitos continua salvo.", color = Sys.Muted) },
            confirmButton = {
                TextButton(onClick = { Game.deletePlan(plan.id); confirmDelete = false; onDismiss() }) { Text("Apagar", color = Sys.Red) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar", color = Sys.Muted) } }
        )
    }
}

/** Evolução da carga máxima estimada (1RM) de um exercício, por dia. */
@Composable
private fun LiftChart(exercise: String) {
    val points = Game.data.lifts.filter { it.exercise == exercise }
        .groupBy { it.date }
        .map { (date, list) -> date to list.maxOf { it.oneRepMax } }
        .sortedBy { it.first }
    if (points.size < 2) {
        SectionHint("Registre esse exercício em pelo menos 2 dias para ver o gráfico.")
        return
    }
    val accent = Sys.Gold
    val grid = Sys.BlueDim
    val min = points.minOf { it.second } * 0.95
    val max = (points.maxOf { it.second } * 1.05).let { if (it - min < 0.5) min + 1.0 else it }
    androidx.compose.foundation.Canvas(
        Modifier
            .fillMaxWidth()
            .height(110.dp)
            .padding(vertical = 6.dp)
    ) {
        val w = size.width
        val h = size.height
        fun x(i: Int) = w * i / (points.size - 1)
        fun y(v: Double) = (h - (v - min) / (max - min) * h).toFloat()
        for (k in 0..2) drawLine(grid.copy(alpha = 0.4f), androidx.compose.ui.geometry.Offset(0f, h * k / 2), androidx.compose.ui.geometry.Offset(w, h * k / 2), 1f)
        val path = androidx.compose.ui.graphics.Path()
        points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(i), y(p.second)) else path.lineTo(x(i), y(p.second)) }
        drawPath(path, accent, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
        points.forEachIndexed { i, p -> drawCircle(accent, 4.dp.toPx(), androidx.compose.ui.geometry.Offset(x(i), y(p.second))) }
    }
    val first = points.first().second
    val last = points.last().second
    Row {
        Text(shortDateBr(points.first().first), color = Sys.Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text(
            (if (last >= first) "▲ +" else "▼ ") + Game.fmtKg(Math.round((last - first) * 2) / 2.0),
            color = if (last >= first) Sys.Green else Sys.Orange, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Text(shortDateBr(points.last().first), color = Sys.Muted, fontSize = 11.sp)
    }
}
