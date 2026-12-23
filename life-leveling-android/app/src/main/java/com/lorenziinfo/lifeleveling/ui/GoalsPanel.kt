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
import com.lorenziinfo.lifeleveling.data.GoalLink
import com.lorenziinfo.lifeleveling.data.maskMoney
import com.lorenziinfo.lifeleveling.data.money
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

private val SECTION_LABEL = mapOf("QUESTS" to "Quests", "FINANCAS" to "Finanças", "DIETA" to "Dieta", "TREINO" to "Treino", "ESTUDOS" to "Estudos")

private fun kgText(v: Double) = String.format(ptBR, "%.1f kg", v)

/** "R$ 1.200,00 de R$ 5.000,00", "perdeu 3,2 de 7 kg · 82,0 kg → 75,0 kg"... */
private fun progressText(g: Goal): String {
    val link = GoalLink.of(g.link)
    if (link == GoalLink.SALDO || link == GoalLink.CONTA || g.unit == "R$") return "${Game.maskMoney(Game.money(g.current))} de ${Game.maskMoney(Game.money(g.target))}"
    val dest = Game.goalWeightTarget(g)
    if (dest != null) return "${if (link == GoalLink.PESO_PERDER) "perdeu" else "ganhou"} ${fmtNum(g.current)} de ${fmtNum(g.target)} kg · ${kgText(g.base)} → ${kgText(dest)}"
    return "${fmtNum(g.current)} / ${fmtNum(g.target)} ${g.unit}"
}

private fun linkDetail(g: Goal): String {
    val d = Game.data
    return when (GoalLink.of(g.link)) {
        GoalLink.CONTA -> "Saldo de ${d.wallets.find { it.id == g.linkId }?.name ?: "conta apagada"}"
        GoalLink.QUEST -> "Quest: ${d.quests.find { it.id == g.linkId }?.title ?: "apagada"}"
        null -> ""
        else -> GoalLink.of(g.link)!!.label
    }
}

/**
 * Objetivos de longo prazo: barra de progresso, marcos de 25% e prêmio ao concluir.
 * Os ligados a outras telas (dinheiro, peso, treinos, estudo, quests) se atualizam sozinhos.
 * [only] mostra só os ligados a essas fontes; [preset] é o tipo já escolhido ao criar dali.
 */
@Composable
fun GoalsPanel(
    here: String,
    only: List<GoalLink>? = null,
    preset: GoalLink? = null,
    title: String = "OBJETIVOS",
    emptyHint: String? = null
) {
    val d = Game.data
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Goal?>(null) }
    var updating by remember { mutableStateOf<Goal?>(null) }
    var showDone by remember { mutableStateOf(false) }
    val mine = if (only == null) d.goals else d.goals.filter { GoalLink.of(it.link) in only }
    val active = mine.filter { it.doneOn == null }
    val done = mine.filter { it.doneOn != null }

    SystemPanel(title = title, accent = Sys.Gold) {
        if (active.isEmpty()) SectionHint(emptyHint ?: "Metas grandes, com número: juntar R$ 5.000, perder 8 kg, treinar 100 vezes. As ligadas a outras telas se atualizam sozinhas. Cada 25% dá +${Game.GOAL_MILESTONE_XP} XP; concluir dá +${Game.GOAL_XP} XP e +50 💎.")
        active.forEach { g ->
            val frac = (g.current / g.target).toFloat().coerceIn(0f, 1f)
            val link = GoalLink.of(g.link)
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(g.title, color = Sys.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(
                        "⋯", color = Sys.Muted, fontSize = 16.sp,
                        modifier = Modifier.clickableSfx { editing = g }.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                if (link != null) IconText("ligado", "Automático · ${linkDetail(g)}", Sys.Gold, size = 14.dp, glow = Sys.Gold, bold = false)
                ProgressBar(frac, color = Sys.Gold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${progressText(g)} · ${(frac * 100).toInt()}% · ${g.stat.short}", color = Sys.Muted, fontSize = 12.sp)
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
                    if (link == null) {
                        SysButton("−", color = Sys.Muted) { Game.setGoalProgress(g.id, g.current - 1) }
                        Spacer(Modifier.width(6.dp))
                        SysButton("+1", color = Sys.Gold) { Game.setGoalProgress(g.id, g.current + 1) }
                        Spacer(Modifier.width(6.dp))
                        SysButton("Valor", color = Sys.Blue) { updating = g }
                    } else if (link.section != here) {
                        SysButton("Abrir ${SECTION_LABEL[link.section]} ›", color = Sys.Gold) { Nav.go(link.section) }
                    }
                }
                if ((link == GoalLink.PESO_PERDER || link == GoalLink.PESO_GANHAR) && g.base <= 0) SectionHint("Registre seu peso na Dieta para começar a contar.")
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
        SysButton(
            if (preset != null) "+ Nova meta (${preset.label.substringBefore(" (").lowercase()})" else "+ Novo objetivo",
            Modifier.fillMaxWidth(), color = Sys.Gold
        ) { creating = true }
    }

    if (creating) GoalDialog(null, preset, onDismiss = { creating = false })
    editing?.let { g -> GoalDialog(g, null, onDismiss = { editing = null }) }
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

private fun targetLabel(l: GoalLink?): String = when (l) {
    null -> "Meta"
    GoalLink.SALDO -> "Quanto quer juntar (R$)"
    GoalLink.CONTA -> "Quanto quer ter na conta (R$)"
    GoalLink.PESO_PERDER -> "Quantos kg quer perder"
    GoalLink.PESO_GANHAR -> "Quantos kg quer ganhar"
    GoalLink.TREINOS -> "Quantos treinos"
    GoalLink.ESTUDO -> "Quantas horas"
    GoalLink.QUEST -> "Quantas vezes"
    GoalLink.MISSAO -> "Quantas missões diárias"
    GoalLink.SEQUENCIA -> "Quantos dias seguidos"
}

private fun statFor(l: GoalLink?): Stat = when (l) {
    GoalLink.PESO_PERDER, GoalLink.PESO_GANHAR -> Stat.VITALIDADE
    GoalLink.TREINOS -> Stat.FORCA
    GoalLink.ESTUDO -> Stat.INTELIGENCIA
    else -> Stat.DISCIPLINA
}

/** Nome sugerido, para não precisar digitar. Igual à versão web. */
private fun autoTitle(l: GoalLink, target: Double, linkId: Long?): String {
    val d = Game.data
    val n = fmtNum(target)
    return when (l) {
        GoalLink.SALDO -> "Juntar ${Game.money(target)}"
        GoalLink.CONTA -> "Juntar ${Game.money(target)} em ${d.wallets.find { it.id == linkId }?.name ?: "uma conta"}"
        GoalLink.PESO_PERDER -> "Perder $n kg"
        GoalLink.PESO_GANHAR -> "Ganhar $n kg"
        GoalLink.TREINOS -> "Treinar $n vezes"
        GoalLink.ESTUDO -> "Estudar $n horas"
        GoalLink.QUEST -> "${d.quests.find { it.id == linkId }?.title ?: "Quest"}: $n vezes"
        GoalLink.MISSAO -> "Completar $n missões diárias"
        GoalLink.SEQUENCIA -> "$n dias seguidos"
    }
}

/** Criar (goal = null) ou editar um objetivo. */
@Composable
private fun GoalDialog(goal: Goal?, preset: GoalLink?, onDismiss: () -> Unit) {
    val d = Game.data
    var link by remember { mutableStateOf(goal?.let { GoalLink.of(it.link) } ?: preset) }
    var linkId by remember { mutableStateOf(goal?.linkId) }
    var title by remember { mutableStateOf(goal?.title ?: "") }
    var stat by remember { mutableStateOf(goal?.stat ?: statFor(preset)) }
    var target by remember { mutableStateOf(goal?.target?.let { editNum(it) } ?: "") }
    var unit by remember { mutableStateOf(goal?.unit ?: "") }
    var deadline by remember { mutableStateOf(goal?.deadline?.let { isoToDateDigits(it) } ?: "") }
    var templates by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val targetV = target.replace(',', '.').toDoubleOrNull()
    val deadlineDate = dateDigitsToDate(deadline)
    val deadlineOk = deadline.isEmpty() || deadlineDate != null
    val weight = d.weights.maxByOrNull { it.date }?.kg
    val isWeight = link == GoalLink.PESO_PERDER || link == GoalLink.PESO_GANHAR
    val needsWeight = isWeight && weight == null && goal == null
    val needsId = (link == GoalLink.CONTA || link == GoalLink.QUEST) && linkId == null
    val finalTitle = title.trim().ifBlank { if (link != null && targetV != null && targetV > 0) autoTitle(link!!, targetV, linkId) else "" }
    val valid = finalTitle.isNotBlank() && targetV != null && targetV > 0 && deadlineOk && !needsWeight && !needsId

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (goal == null) "Novo objetivo" else "Editar objetivo", color = Sys.Gold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (goal == null && preset == null) {
                    SysButton("📦 Modelos prontos", Modifier.fillMaxWidth(), color = Sys.Gold) { templates = true }
                    Spacer(Modifier.height(10.dp))
                }
                if (goal == null) {
                    Text("Acompanhar automaticamente", color = Sys.Muted, fontSize = 12.sp)
                    FlowChips {
                        Chip("Manual (eu atualizo)", link == null, color = Sys.Gold) { link = null; linkId = null; stat = statFor(null) }
                        GoalLink.entries.forEach { l -> Chip(l.label, link == l, color = Sys.Gold) { link = l; linkId = null; stat = statFor(l) } }
                    }
                    when (link) {
                        GoalLink.CONTA -> if (d.wallets.isEmpty()) SectionHint("Crie uma conta ou caixinha em Finanças primeiro.") else {
                            Text("Qual conta ou caixinha?", color = Sys.Muted, fontSize = 12.sp)
                            FlowChips { d.wallets.filter { it.kind != com.lorenziinfo.lifeleveling.data.WalletKind.CREDITO }.forEach { w -> Chip(w.name, linkId == w.id, color = Sys.Gold) { linkId = w.id } } }
                        }
                        GoalLink.QUEST -> if (d.quests.isEmpty()) SectionHint("Crie a quest primeiro.") else {
                            Text("Qual quest?", color = Sys.Muted, fontSize = 12.sp)
                            FlowChips { d.quests.forEach { q -> Chip(q.title, linkId == q.id, color = Sys.Gold) { linkId = q.id } } }
                        }
                        else -> {}
                    }
                    if (needsWeight) SectionHint("Registre seu peso na Dieta primeiro: é dele que o app mede o progresso.")
                } else if (link != null) {
                    IconText("ligado", "Automático · ${linkDetail(goal)}", Sys.Gold, size = 14.dp, glow = Sys.Gold, bold = false)
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    target, { target = numFilterGoal(it) }, label = { Text(targetLabel(link)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (goal == null && isWeight && weight != null && targetV != null) SectionHint(
                    "Você está com ${kgText(weight)}: a meta é chegar a ${kgText(if (link == GoalLink.PESO_PERDER) weight - targetV else weight + targetV)}. " +
                        "Confira com um profissional de saúde se a meta é segura para você."
                )
                if (goal == null && link == GoalLink.SALDO) SectionHint("Conta o saldo de todas as contas e caixinhas em Finanças. Hoje: ${Game.maskMoney(Game.money(d.wallets.filter { it.kind != com.lorenziinfo.lifeleveling.data.WalletKind.CREDITO }.sumOf { it.balance }))}. Cartão de crédito não conta.")
                if (goal == null && (link == GoalLink.TREINOS || link == GoalLink.ESTUDO || link == GoalLink.MISSAO || link == GoalLink.QUEST)) SectionHint("Começa a contar de hoje.")
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    title, { title = it },
                    label = { Text(if (link != null) "Nome (opcional)" else "Objetivo") },
                    placeholder = { if (link != null && finalTitle.isNotBlank()) Text(finalTitle, color = Sys.Muted) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                if (link == null) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(unit, { unit = it.take(12) }, label = { Text("Unidade") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                if (goal == null) Game.addGoal(finalTitle, stat, targetV!!, if (link != null) link!!.unit else unit, dl, link, linkId)
                else Game.editGoal(goal.copy(title = finalTitle, stat = stat, target = targetV!!, unit = if (link != null) goal.unit else unit, deadline = dl))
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
                            Text("${fmtNum(t.target)} ${t.unit} · ${t.stat.short}" + if (t.link != null) " · automático" else "", color = Sys.Muted, fontSize = 11.sp)
                        }
                        if (t.title in existing) Text("✓ já tem", color = Sys.Green, fontSize = 12.sp)
                        else SysButton("+", color = Sys.Gold) {
                            Game.addGoal(t.title, t.stat, t.target, t.unit, null, t.link)
                            Game.notify("Objetivo adicionado: ${t.title}")
                        }
                    }
                }
                SectionHint("Os marcados como automático se atualizam sozinhos pelas outras telas. Depois toque em ⋯ para ajustar a meta ou colocar prazo.")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Pronto", color = Sys.Blue) } }
    )
}
