package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Debt
import com.lorenziinfo.lifeleveling.data.ExpenseCategory
import com.lorenziinfo.lifeleveling.data.Game
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun FinanceScreen() {
    val d = Game.data
    val monthPrefix = LocalDate.now().toString().substring(0, 7) // yyyy-MM
    val monthName = LocalDate.now().month.getDisplayName(TextStyle.FULL, Locale("pt", "BR"))
        .replaceFirstChar { it.uppercase() }

    val monthExpenses = d.expenses.filter { it.date.startsWith(monthPrefix) }
    val monthIncomes = d.incomes.filter { it.date.startsWith(monthPrefix) }
    val spent = monthExpenses.sumOf { it.amount }
    val earned = monthIncomes.sumOf { it.amount }
    val nonEssential = monthExpenses.filter { !it.essential }.sumOf { it.amount }
    val limit = d.settings.monthlyNonEssentialLimit

    var isExpense by remember { mutableStateOf(true) }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ExpenseCategory.MERCADO) }
    var essential by remember { mutableStateOf(true) }
    var description by remember { mutableStateOf("") }

    var newDebt by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf<Debt?>(null) }
    var deletingDebt by remember { mutableStateOf<Debt?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // ---------------------------------------------------------- mês
        SystemPanel(title = monthName.uppercase()) {
            MoneyRow("Entradas", Game.money(earned), Sys.Green)
            MoneyRow("Gastos", Game.money(spent), Sys.Red)
            MoneyRow("Saldo", Game.money(earned - spent), if (earned - spent >= 0) Sys.Blue else Sys.Red, bold = true)
            Spacer(Modifier.height(10.dp))
            Text("Supérfluos no mês: ${Game.money(nonEssential)}", color = Sys.Text, fontSize = 13.sp)
            if (limit > 0) {
                val ratio = (nonEssential / limit).toFloat()
                ProgressBar(ratio, color = if (ratio > 1f) Sys.Red else if (ratio > 0.8f) Sys.Orange else Sys.Green)
                Text(
                    if (ratio > 1f) "Limite estourado em ${Game.money(nonEssential - limit)}"
                    else "Ainda pode: ${Game.money(limit - nonEssential)} de ${Game.money(limit.toDouble())}",
                    color = if (ratio > 1f) Sys.Red else Sys.Muted, fontSize = 12.sp
                )
            }
            Spacer(Modifier.height(8.dp))
            Stepper("Limite de supérfluos", limit, "R$", min = 0, max = 3000, step = 50) { Game.setNonEssentialLimit(it) }
            if (limit == 0) SectionHint("Defina um limite pra ver uma barra de controle.")
        }

        // ------------------------------------------------ dia sem supérfluo
        val closedToday = d.lastNoSpendDay == Game.today()
        val spentToday = Game.spentNonEssentialToday()
        SystemPanel(title = "DIA SEM SUPÉRFLUO", accent = if (closedToday) Sys.Green else Sys.Gold) {
            Text("🔥 Sequência: ${Game.currentNoSpendStreak()} dia(s)", color = Sys.Orange)
            Spacer(Modifier.height(6.dp))
            when {
                closedToday -> Text("Dia fechado! Volte amanhã.", color = Sys.Green, fontWeight = FontWeight.Bold)
                spentToday -> Text("Hoje teve gasto supérfluo. Amanhã é outra chance.", color = Sys.Red, fontSize = 13.sp)
                else -> {
                    SectionHint("No fim do dia, se você não gastou com nada evitável, feche o dia.")
                    SysButton("Fechar o dia  (+25 XP)", Modifier.fillMaxWidth(), color = Sys.Gold, filled = true) {
                        Game.closeNoSpendDay()
                    }
                }
            }
        }

        // ------------------------------------------------------ registrar
        SystemPanel(title = "REGISTRAR") {
            FlowChips {
                Chip("Gasto", isExpense, color = Sys.Red) { isExpense = true }
                Chip("Entrada (salário, iFood...)", !isExpense, color = Sys.Green) { isExpense = false }
            }
            OutlinedTextField(
                value = amountText,
                onValueChange = { v -> amountText = v.filter { it.isDigit() || it == ',' || it == '.' } },
                label = { Text("Valor (R$)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            if (isExpense) {
                Text("Categoria", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    ExpenseCategory.entries.forEach { c ->
                        Chip(c.label, category == c) {
                            category = c
                            essential = c.essential
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (essential) "Essencial" else "Supérfluo", color = if (essential) Sys.Text else Sys.Orange)
                        Text("Supérfluo = dava pra evitar", color = Sys.Muted, fontSize = 12.sp)
                    }
                    Switch(checked = essential, onCheckedChange = { essential = it })
                }
            }
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Descrição (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            val amount = Game.parseMoney(amountText)
            SysButton(
                if (isExpense) "Registrar gasto" else "Registrar entrada",
                Modifier.fillMaxWidth(),
                color = if (isExpense) Sys.Red else Sys.Green,
                filled = true,
                enabled = amount != null
            ) {
                if (amount != null) {
                    if (isExpense) Game.addExpense(amount, category, description, essential)
                    else Game.addIncome(amount, description)
                    amountText = ""
                    description = ""
                }
            }
        }

        // -------------------------------------------------------- dívidas
        SystemPanel(title = "DÍVIDAS: CHEFES", accent = Sys.Purple) {
            SectionHint("Cada pagamento é um golpe no chefe (+30 XP). Derrotar a dívida: +200 XP.")
            val active = d.debts.filter { !it.defeated }
            val defeated = d.debts.filter { it.defeated }
            if (active.isEmpty()) SectionHint("Nenhum chefe ativo.")
            active.forEach { debt ->
                Column(Modifier.padding(vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(debt.name, color = Sys.Text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(
                            "✕",
                            color = Sys.Muted,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .clickable { deletingDebt = debt }
                                .padding(6.dp)
                        )
                    }
                    ProgressBar((debt.remaining / debt.total).toFloat(), color = Sys.Red, height = 12)
                    Row {
                        Text(
                            "HP ${Game.money(debt.remaining)} / ${Game.money(debt.total)}",
                            color = Sys.Muted, fontSize = 12.sp, modifier = Modifier.weight(1f)
                        )
                        Text("${(debt.paid / debt.total * 100).toInt()}% derrotado", color = Sys.Purple, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    SysButton("Registrar pagamento", Modifier.fillMaxWidth(), color = Sys.Purple) { paying = debt }
                }
            }
            if (defeated.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Chefes derrotados", color = Sys.Green, fontWeight = FontWeight.Bold)
                defeated.forEach { Text("✓ ${it.name} (${Game.money(it.total)})", color = Sys.Muted, fontSize = 13.sp) }
            }
            Spacer(Modifier.height(8.dp))
            SysButton("+ Nova dívida", Modifier.fillMaxWidth(), color = Sys.Purple, filled = true) { newDebt = true }
        }

        // ---------------------------------------------------- por categoria
        if (monthExpenses.isNotEmpty()) {
            SystemPanel(title = "GASTOS POR CATEGORIA", accent = Sys.Muted) {
                val byCat = monthExpenses.groupBy { it.category }
                    .mapValues { e -> e.value.sumOf { it.amount } }
                    .entries.sortedByDescending { it.value }
                byCat.forEach { (cat, total) ->
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Text(cat.label, color = Sys.Text, modifier = Modifier.weight(1f))
                        Text(Game.money(total), color = if (cat.essential) Sys.Text else Sys.Orange)
                    }
                    ProgressBar((total / spent).toFloat(), height = 4, color = if (cat.essential) Sys.Blue else Sys.Orange)
                }
            }
        }

        // ------------------------------------------------------ lançamentos
        SystemPanel(title = "ÚLTIMOS LANÇAMENTOS", accent = Sys.Muted) {
            val items = (d.expenses.map { Triple(it.id, it.date, true) } + d.incomes.map { Triple(it.id, it.date, false) })
                .sortedByDescending { it.first }
                .take(20)
            if (items.isEmpty()) SectionHint("Nada registrado ainda.")
            items.forEach { (id, _, expense) ->
                if (expense) {
                    val e = d.expenses.first { it.id == id }
                    TaskRow(
                        title = "${Game.money(e.amount)} · ${e.category.label}",
                        subtitle = listOf(shortDate(e.date), if (e.essential) "" else "supérfluo", e.description)
                            .filter { it.isNotBlank() }.joinToString(" · "),
                        subtitleColor = if (e.essential) Sys.Muted else Sys.Orange,
                        done = true,
                        onCheck = {},
                        onDelete = { Game.deleteExpense(e.id) }
                    )
                } else {
                    val i = d.incomes.first { it.id == id }
                    TaskRow(
                        title = "+ ${Game.money(i.amount)}",
                        subtitle = listOf(shortDate(i.date), i.description).filter { it.isNotBlank() }.joinToString(" · "),
                        subtitleColor = Sys.Green,
                        done = true,
                        onCheck = {},
                        onDelete = { Game.deleteIncome(i.id) }
                    )
                }
            }
        }
        SectionHint("Os dados financeiros ficam só neste celular (e no backup que você salvar).")
    }

    if (newDebt) NewDebtDialog(onDismiss = { newDebt = false })
    paying?.let { debt -> PayDebtDialog(debt, onDismiss = { paying = null }) }
    deletingDebt?.let { debt ->
        AlertDialog(
            onDismissRequest = { deletingDebt = null },
            containerColor = Sys.PanelDark,
            title = { Text("Apagar dívida?", color = Sys.Text) },
            text = { Text(debt.name, color = Sys.Muted) },
            confirmButton = { TextButton(onClick = { Game.deleteDebt(debt.id); deletingDebt = null }) { Text("Apagar", color = Sys.Red) } },
            dismissButton = { TextButton(onClick = { deletingDebt = null }) { Text("Cancelar", color = Sys.Muted) } }
        )
    }
}

@Composable
private fun MoneyRow(label: String, value: String, color: Color, bold: Boolean = false) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text(label, color = Sys.Muted, modifier = Modifier.weight(1f))
        Text(value, color = color, fontWeight = if (bold) FontWeight.Black else FontWeight.Bold, fontSize = if (bold) 18.sp else 15.sp)
    }
}

@Composable
private fun NewDebtDialog(onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var totalText by remember { mutableStateOf("") }
    val total = Game.parseMoney(totalText)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Nova dívida", color = Sys.Purple) },
        text = {
            Column {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Nome (ex.: cartão, empréstimo)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = totalText,
                    onValueChange = { v -> totalText = v.filter { it.isDigit() || it == ',' || it == '.' } },
                    label = { Text("Valor que falta pagar (R$)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && total != null, onClick = {
                if (total != null) Game.addDebt(name, total)
                onDismiss()
            }) { Text("Criar", color = Sys.Purple) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

@Composable
private fun PayDebtDialog(debt: Debt, onDismiss: () -> Unit) {
    var amountText by remember { mutableStateOf("") }
    val amount = Game.parseMoney(amountText)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Pagamento: ${debt.name}", color = Sys.Purple) },
        text = {
            Column {
                Text("Falta ${Game.money(debt.remaining)}", color = Sys.Muted)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { v -> amountText = v.filter { it.isDigit() || it == ',' || it == '.' } },
                    label = { Text("Valor pago (R$)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(enabled = amount != null, onClick = {
                if (amount != null) Game.payDebt(debt.id, amount)
                onDismiss()
            }) { Text("Registrar", color = Sys.Purple) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

private fun shortDate(iso: String): String =
    runCatching { LocalDate.parse(iso).let { "%02d/%02d".format(it.dayOfMonth, it.monthValue) } }.getOrDefault(iso)
