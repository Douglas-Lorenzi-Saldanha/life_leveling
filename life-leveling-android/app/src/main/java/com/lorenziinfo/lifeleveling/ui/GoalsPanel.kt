package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Goal
import com.lorenziinfo.lifeleveling.data.Stat
import com.lorenziinfo.lifeleveling.data.Templates
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val ptBR: java.util.Locale = java.util.Locale.forLanguageTag("pt-BR")

/** Para mostrar: 5.000 / 2,5 */
private fun fmtNum(v: Double): String =
    if (v == kotlin.math.floor(v)) String.format(ptBR, "%,.0f", v) else String.format(ptBR, "%.1f", v)

/** Para editar num campo: 5000 / 2,5 */
private fun editNum(v: Double): String =
    if (v == kotlin.math.floor(v)) v.toLong().toString() else v.toString().replace('.', ',')

private fun numFilterGoal(v: String) = v.filter { it.isDigit() || it == ',' || it == '.' }

/** Objetivos de longo prazo: barra de progresso, marcos de 25% e prêmio ao concluir. */
@Composable
fun GoalsPanel() {
    val d = Game.data
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Goal?>(null) }
    var updating by remember { mutableStateOf<Goal?>(null) }
    var showDone by remember { mutableStateOf(false) }
    val active = d.goals.filter { it.doneOn == null }
    val done = d.goals.filter { it.doneOn != null }

    SystemPanel(title = "OBJETIVOS", accent = Sys.Gold) {
        if (active.isEmpty()) SectionHint("Metas grandes, com número: ler 12 livros, guardar R$ 5.000, treinar 100 vezes. Cada 25% dá +${Game.GOAL_MILESTONE_XP} XP; concluir dá +${Game.GOAL_XP} XP e +50 💎.")
        active.forEach { g ->
            val frac = (g.current / g.target).toFloat().coerceIn(0f, 1f)
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(g.title, color = Sys.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(
                        "⋯", color = Sys.Muted, fontSize = 16.sp,
                        modifier = Modifier.clickableSfx { editing = g }.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                ProgressBar(frac, color = Sys.Gold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${fmtNum(g.current)} / ${fmtNum(g.target)} ${g.unit} · ${(frac * 100).toInt()}% · ${g.stat.short}",
                            color = Sys.Muted, fontSize = 12.sp
                        )
                        g.deadline?.let { dl ->
                            val days = runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(dl)) }.getOrNull()
                            if (days != null) Text(
                                when {
                                    days < 0 -> "Prazo passou há ${-days} dia(s)"
                                    days == 0L -> "Prazo: hoje"
                                    else -> "Faltam $days dia(s) · até ${shortDateBr(dl)}"
                                },
                                color = if (days < 0) Sys.Red else if (days <= 14) Sys.Orange else Sys.Muted, fontSize = 12.sp
                            )
                        }
                    }
                    SysButton("−", color = Sys.Muted) { Game.setGoalProgress(g.id, g.current - 1) }
                    Spacer(Modifier.width(6.dp))
                    SysButton("+1", color = Sys.Gold) { Game.setGoalProgress(g.id, g.current + 1) }
                    Spacer(Modifier.width(6.dp))
                    SysButton("Valor", color = Sys.Blue) { updating = g }
                }
            }
        }
        if (done.isNotEmpty()) {
            Text(
                if (showDone) "▾ Conquistados (${done.size})" else "▸ Conquistados (${done.size})",
                color = Sys.Muted,
                modifier = Modifier.clickableSilent { showDone = !showDone }.padding(vertical = 6.dp)
            )
            if (showDone) done.forEach { g ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                    Text("🏆 ${g.title}", color = Sys.Green, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(shortDateBr(g.doneOn ?: ""), color = Sys.Muted, fontSize = 12.sp)
                    Text(
                        "✕", color = Sys.Muted, fontSize = 14.sp,
                        modifier = Modifier.padding(start = 8.dp).clickableSilent { Game.deleteGoal(g.id) }
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        SysButton("+ Novo objetivo", Modifier.fillMaxWidth(), color = Sys.Gold) { creating = true }
    }

    if (creating) GoalDialog(null, onDismiss = { creating = false })
    editing?.let { g -> GoalDialog(g, onDismiss = { editing = null }) }
    updating?.let { g -> GoalValueDialog(g, onDismiss = { updating = null }) }
}

@Composable
private fun GoalValueDialog(g: Goal, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(editNum(g.current)) }
    val v = text.replace(',', '.').toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(g.title, color = Sys.Gold) },
        text = {
            Column {
                OutlinedTextField(
                    value = text, onValueChange = { text = numFilterGoal(it) },
                    label = { Text("Quanto já tem (${g.unit})") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                SectionHint("Meta: ${fmtNum(g.target)} ${g.unit}")
            }
        },
        confirmButton = {
            TextButton(enabled = v != null, onClick = { if (v != null) Game.setGoalProgress(g.id, v); onDismiss() }) {
                Text("Salvar", color = Sys.Blue)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

/** Criar (goal = null) ou editar um objetivo. */
@Composable
private fun GoalDialog(goal: Goal?, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf(goal?.title ?: "") }
    var stat by remember { mutableStateOf(goal?.stat ?: Stat.DISCIPLINA) }
    var target by remember { mutableStateOf(goal?.target?.let { editNum(it) } ?: "") }
    var unit by remember { mutableStateOf(goal?.unit ?: "") }
    var deadline by remember { mutableStateOf(goal?.deadline?.let { isoToDateDigits(it) } ?: "") }
    var templates by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val targetV = target.replace(',', '.').toDoubleOrNull()
    val deadlineDate = dateDigitsToDate(deadline)
    val deadlineOk = deadline.isEmpty() || deadlineDate != null
    val valid = title.isNotBlank() && targetV != null && targetV > 0 && deadlineOk

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (goal == null) "Novo objetivo" else "Editar objetivo", color = Sys.Gold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (goal == null) {
                    SysButton("📦 Modelos prontos", Modifier.fillMaxWidth(), color = Sys.Gold) { templates = true }
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedTextField(title, { title = it }, label = { Text("Objetivo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        target, { target = numFilterGoal(it) }, label = { Text("Meta") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(unit, { unit = it.take(12) }, label = { Text("Unidade") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = deadline, onValueChange = { deadline = it.filter(Char::isDigit).take(8) },
                    label = { Text("Prazo (opcional) dd/mm/aaaa") }, singleLine = true,
                    visualTransformation = DateMask(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = !deadlineOk && deadline.length == 8,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text("Atributo que ganha o XP", color = Sys.Muted, fontSize = 12.sp)
                FlowChips { Stat.entries.forEach { s -> Chip(s.label, stat == s) { stat = s } } }
                if (goal != null) {
                    Spacer(Modifier.height(8.dp))
                    SysButton("⧉ Duplicar objetivo", Modifier.fillMaxWidth()) { Game.duplicateGoal(goal.id); Game.notify("Objetivo duplicado."); onDismiss() }
                    Spacer(Modifier.height(8.dp))
                    SysButton("✕ Apagar objetivo", Modifier.fillMaxWidth(), color = Sys.Red) { confirmDelete = true }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val dl = deadlineDate?.toString()
                if (goal == null) Game.addGoal(title, stat, targetV!!, unit, dl)
                else Game.editGoal(goal.copy(title = title, stat = stat, target = targetV!!, unit = unit, deadline = dl))
                onDismiss()
            }) { Text(if (goal == null) "Criar" else "Salvar", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )

    if (templates) GoalTemplatesDialog(onDismiss = { templates = false; onDismiss() })
    if (confirmDelete && goal != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Sys.PanelDark,
            title = { Text("Apagar objetivo?", color = Sys.Text) },
            text = { Text(goal.title, color = Sys.Muted) },
            confirmButton = { TextButton(onClick = { Game.deleteGoal(goal.id); confirmDelete = false; onDismiss() }) { Text("Apagar", color = Sys.Red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar", color = Sys.Muted) } }
        )
    }
}

@Composable
private fun GoalTemplatesDialog(onDismiss: () -> Unit) {
    var cat by remember { mutableStateOf(0) }
    val existing = Game.data.goals.filter { it.doneOn == null }.map { it.title }.toSet()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Modelos de objetivo", color = Sys.Gold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FlowChips {
                    Templates.goals.forEachIndexed { i, c -> Chip("${c.icon} ${c.name}", cat == i, color = Sys.Gold) { cat = i } }
                }
                Spacer(Modifier.height(6.dp))
                Templates.goals[cat].items.forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, color = Sys.Text, fontSize = 14.sp)
                            Text("${fmtNum(t.target)} ${t.unit} · ${t.stat.short}", color = Sys.Muted, fontSize = 11.sp)
                        }
                        if (t.title in existing) Text("✓ já tem", color = Sys.Green, fontSize = 12.sp)
                        else SysButton("+", color = Sys.Gold) {
                            Game.addGoal(t.title, t.stat, t.target, t.unit, null)
                            Game.notify("Objetivo adicionado: ${t.title}")
                        }
                    }
                }
                SectionHint("Depois toque em ⋯ no objetivo para ajustar a meta ou colocar prazo.")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Pronto", color = Sys.Blue) } }
    )
}
