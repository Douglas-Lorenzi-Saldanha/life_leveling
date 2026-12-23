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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Bill
import com.lorenziinfo.lifeleveling.data.BillDue
import com.lorenziinfo.lifeleveling.data.BillKind
import com.lorenziinfo.lifeleveling.data.ExpenseCategory
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.GoalLink
import com.lorenziinfo.lifeleveling.data.Transaction
import com.lorenziinfo.lifeleveling.data.Wallet
import com.lorenziinfo.lifeleveling.data.WalletKind
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import com.lorenziinfo.lifeleveling.data.addExpense
import com.lorenziinfo.lifeleveling.data.addIncome
import com.lorenziinfo.lifeleveling.data.closeNoSpendDay
import com.lorenziinfo.lifeleveling.data.confirmPending
import com.lorenziinfo.lifeleveling.data.currentNoSpendStreak
import com.lorenziinfo.lifeleveling.data.deleteBill
import com.lorenziinfo.lifeleveling.data.deleteTransaction
import com.lorenziinfo.lifeleveling.data.deleteWallet
import com.lorenziinfo.lifeleveling.data.dismissPending
import com.lorenziinfo.lifeleveling.data.duesForMonth
import com.lorenziinfo.lifeleveling.data.editTransaction
import com.lorenziinfo.lifeleveling.data.gold
import com.lorenziinfo.lifeleveling.data.money
import com.lorenziinfo.lifeleveling.data.showMoney
import com.lorenziinfo.lifeleveling.data.monthIncome
import com.lorenziinfo.lifeleveling.data.monthSpending
import com.lorenziinfo.lifeleveling.data.overdueDues
import com.lorenziinfo.lifeleveling.data.parseMoney
import com.lorenziinfo.lifeleveling.data.payBill
import com.lorenziinfo.lifeleveling.data.saveBill
import com.lorenziinfo.lifeleveling.data.saveWallet
import com.lorenziinfo.lifeleveling.data.setBankReading
import com.lorenziinfo.lifeleveling.data.setBudget
import com.lorenziinfo.lifeleveling.data.setNonEssentialLimit
import com.lorenziinfo.lifeleveling.data.spentNonEssentialToday
import com.lorenziinfo.lifeleveling.data.transfer
import com.lorenziinfo.lifeleveling.data.walletName
import com.lorenziinfo.lifeleveling.data.walletTotal
import com.lorenziinfo.lifeleveling.data.creditSummary
import com.lorenziinfo.lifeleveling.data.creditUsed
import com.lorenziinfo.lifeleveling.data.creditAvailable
import com.lorenziinfo.lifeleveling.data.isCredit

private val ptBR = Locale("pt", "BR")

private fun monthTitle(ym: YearMonth): String =
    ym.month.getDisplayName(TextStyle.FULL, ptBR).replaceFirstChar { it.uppercase() } + " ${ym.year}"

private fun moneyFilter(v: String) = v.filter { it.isDigit() || it == ',' || it == '.' }

private fun creditColor(used: Double, limit: Double) = when {
    limit > 0 && used > limit -> Sys.Red
    limit > 0 && used >= limit * 0.8 -> Sys.Orange
    else -> Sys.Purple
}

@Composable
fun FinanceScreen() {
    val d = Game.data
    var month by remember { mutableStateOf(YearMonth.now()) }

    var walletDialog by remember { mutableStateOf<Wallet?>(null) }
    var transferFrom by remember { mutableStateOf<Wallet?>(null) }
    var billDialog by remember { mutableStateOf<Bill?>(null) }
    var paying by remember { mutableStateOf<BillDue?>(null) }
    var invoiceFor by remember { mutableStateOf<Wallet?>(null) }

    var isExpense by remember { mutableStateOf(true) }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ExpenseCategory.MERCADO) }
    var essential by remember { mutableStateOf(true) }
    var description by remember { mutableStateOf("") }
    var walletId by remember { mutableStateOf(d.wallets.firstOrNull { it.parentId == null }?.id) }
    var shownTx by remember { mutableStateOf(40) }
    var confirming by remember { mutableStateOf<com.lorenziinfo.lifeleveling.data.PendingTx?>(null) }
    var editBudgets by remember { mutableStateOf(false) }
    var archived by remember { mutableStateOf<List<Transaction>?>(null) }
    var shownArchived by remember { mutableStateOf(40) }

    // Cálculos guardados em memória: só refazem quando o extrato (ou o mês) muda.
    val tx = d.transactions
    val todayIso = Game.today()
    val thisMonth = remember(todayIso) { YearMonth.now().toString() }
    val spentByCat = remember(tx, thisMonth) {
        tx.filter { it.date.startsWith(thisMonth) && !it.income && it.transferTo == null }
            .groupBy { it.category ?: ExpenseCategory.OUTROS }
            .mapValues { e -> e.value.sumOf { it.amount } }
    }
    val spentToday = remember(tx, todayIso) { Game.spentNonEssentialToday() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val listenerOn = androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        QuickSetupButton(QuickSection.FINANCAS)
        Spacer(Modifier.height(10.dp))
        GoalsPanel(here = "FINANCAS", only = listOf(GoalLink.SALDO, GoalLink.CONTA), preset = GoalLink.SALDO, title = "METAS DE DINHEIRO", emptyHint = "Ex.: juntar R$ 5.000 para a reserva. O progresso segue o saldo das suas contas e caixinhas, sem precisar atualizar.")
        // ------------------------------------------------------------ GOLD
        SystemPanel(title = "GOLD", accent = Sys.Gold) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SysIcon("gold", size = 30.dp, glow = Sys.Gold)
                Spacer(Modifier.width(8.dp))
                Text(Game.showMoney(Game.gold()), color = Sys.Gold, fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                MoneyEye()
            }
            Text("Soma de todas as contas, caixinhas e carteiras. Cartão de crédito fica de fora.", color = Sys.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            val roots = d.wallets.filter { it.parentId == null && !it.isCredit }
            if (roots.isEmpty()) SectionHint("Cadastre suas contas (Nubank, Caixa, Flash...) com o saldo atual. As caixinhas ficam dentro da conta.")
            roots.forEach { w ->
                WalletRow(w, indent = false, onClick = { walletDialog = w })
                d.wallets.filter { it.parentId == w.id }.forEach { c ->
                    WalletRow(c, indent = true, onClick = { walletDialog = c })
                }
            }
            Spacer(Modifier.height(8.dp))
            SysButton("+ Conta ou carteira", Modifier.fillMaxWidth(), color = Sys.Gold, filled = true) {
                walletDialog = Wallet(0, "", WalletKind.BANCO)
            }
        }

        // ---------------------------------------------------------- CRÉDITO
        val credit = Game.creditSummary(d)
        SystemPanel(title = "CRÉDITO", accent = Sys.Purple) {
            if (credit.cards.isEmpty()) {
                SectionHint("Cadastre seus cartões com o limite para ver quanto já usou e quanto ainda tem. Crédito não é dinheiro seu: não entra no Gold.")
            } else {
                Row {
                    Column(Modifier.weight(1f)) {
                        Text("Limite", color = Sys.Muted, fontSize = 12.sp)
                        Text(Game.showMoney(credit.limit), color = Sys.Text, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Usado", color = Sys.Muted, fontSize = 12.sp)
                        Text(Game.showMoney(credit.used), color = Sys.Red, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Disponível", color = Sys.Muted, fontSize = 12.sp)
                        Text(Game.showMoney(credit.available), color = if (credit.available < 0) Sys.Red else Sys.Green, fontWeight = FontWeight.Bold)
                    }
                }
                if (credit.limit > 0) ProgressBar((credit.used / credit.limit).toFloat(), color = creditColor(credit.used, credit.limit))
                credit.cards.forEach { w ->
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Sys.PanelDark)
                            .border(1.dp, Sys.BlueDim, RoundedCornerShape(6.dp))
                            .clickableSfx { walletDialog = w }
                            .padding(12.dp)
                    ) {
                        SysIcon("credito", size = 22.dp, glow = Sys.Purple)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(w.name, color = Sys.Text, fontWeight = FontWeight.Bold)
                            Text(
                                "usado ${Game.showMoney(w.creditUsed)}" +
                                    if (w.limit > 0) " de ${Game.showMoney(w.limit)} · disponível ${Game.showMoney(w.creditAvailable)}" else " · sem limite cadastrado",
                                color = Sys.Muted, fontSize = 11.sp
                            )
                            if (w.limit > 0) ProgressBar((w.creditUsed / w.limit).toFloat(), color = creditColor(w.creditUsed, w.limit))
                        }
                        if (w.creditUsed > 0) {
                            Spacer(Modifier.width(8.dp))
                            SysButton("Pagar fatura", color = Sys.Green) { invoiceFor = w }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            SysButton("+ Cartão de crédito", Modifier.fillMaxWidth(), color = Sys.Purple) {
                walletDialog = Wallet(0, "", WalletKind.CREDITO)
            }
            SectionHint("Gasto no cartão: escolha o cartão como conta do gasto. Ele aumenta o usado e não mexe no Gold. Pagar a fatura tira da conta e libera o limite.")
        }

        // ------------------------------------------ lançamentos detectados
        if (d.pendingTx.isNotEmpty()) {
            SystemPanel(title = "LANÇAMENTOS DETECTADOS", accent = Sys.Orange) {
                SectionHint("Vieram das notificações do banco. Confirme ou ignore.")
                d.pendingTx.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                (if (p.income) "+ " else "− ") + Game.showMoney(p.amount),
                                color = if (p.income) Sys.Green else Sys.Text, fontWeight = FontWeight.Bold
                            )
                            Text(
                                listOf(p.merchant, p.source, java.time.Instant.ofEpochMilli(p.at).atZone(java.time.ZoneId.systemDefault())
                                    .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM HH:mm"))).filter { it.isNotBlank() }.joinToString(" · "),
                                color = Sys.Muted, fontSize = 12.sp
                            )
                        }
                        SysButton("✓", color = Sys.Green, filled = true) { confirming = p }
                        Spacer(Modifier.width(6.dp))
                        SysButton("✕", color = Sys.Muted) { Game.dismissPending(p.id) }
                    }
                }
            }
        }

        // ------------------------------------------- registro automático
        if (!listenerOn || !d.settings.bankReading) {
            SystemPanel(title = "REGISTRO AUTOMÁTICO", accent = Sys.Muted) {
                Text("O Sistema pode ler as notificações do Nubank e sugerir os gastos sozinho.", color = Sys.Text, fontSize = 14.sp)
                SectionHint("Só as notificações do app do Nubank são lidas. Todas as outras são ignoradas na hora. Nada é lançado sem você confirmar, e nada sai do celular.")
                if (!listenerOn) {
                    SysButton("Ativar leitura das notificações", Modifier.fillMaxWidth(), filled = true) {
                        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                    SectionHint("Na tela que abrir, ative \"Life Leveling\" e volte.")
                } else {
                    SysButton("Ligar registro automático", Modifier.fillMaxWidth(), filled = true) { Game.setBankReading(true) }
                }
            }
        }

        // ----------------------------------------------------- orçamento
        SystemPanel(title = "ORÇAMENTO DO MÊS") {
            val budgets = d.settings.budgets.filterValues { it > 0 }
            if (budgets.isEmpty()) SectionHint("Defina quanto quer gastar por categoria. O Sistema avisa aos 80% e quando estourar.")
            budgets.entries.sortedBy { it.key.ordinal }.forEach { (cat, limitCat) ->
                val spentCat = spentByCat[cat] ?: 0.0
                val ratio = (spentCat / limitCat).toFloat()
                Row(Modifier.padding(top = 6.dp)) {
                    Text(cat.label, color = Sys.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text("${Game.showMoney(spentCat)} / ${Game.showMoney(limitCat.toDouble())}", color = if (ratio > 1f) Sys.Red else Sys.Muted, fontSize = 12.sp)
                }
                ProgressBar(ratio, color = when {
                    ratio > 1f -> Sys.Red
                    ratio >= 0.8f -> Sys.Orange
                    else -> Sys.Green
                })
            }
            Spacer(Modifier.height(8.dp))
            SysButton(if (budgets.isEmpty()) "Definir orçamentos" else "Editar orçamentos", Modifier.fillMaxWidth()) { editBudgets = true }
        }

        // ------------------------------------------------------- pagamentos
        val dues = Game.duesForMonth(month)
        val overdue = Game.overdueDues()
        SystemPanel(title = "PAGAMENTOS") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallSquareButton("‹") { month = month.minusMonths(1) }
                Text(
                    monthTitle(month), color = Sys.Text, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                SmallSquareButton("›") { month = month.plusMonths(1) }
            }
            Spacer(Modifier.height(8.dp))
            val total = dues.sumOf { it.bill.amount }
            val paid = dues.filter { it.paid }.sumOf { it.bill.amount }
            Row {
                Column(Modifier.weight(1f)) {
                    Text("Total do mês", color = Sys.Muted, fontSize = 12.sp)
                    Text(Game.showMoney(total), color = Sys.Text, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f)) {
                    Text("Falta pagar", color = Sys.Muted, fontSize = 12.sp)
                    Text(Game.showMoney(total - paid), color = if (total - paid > 0) Sys.Orange else Sys.Green, fontWeight = FontWeight.Bold)
                }
            }
            if (total > 0) ProgressBar((paid / total).toFloat(), color = Sys.Green)
            Spacer(Modifier.height(6.dp))

            if (month == YearMonth.now() && overdue.isNotEmpty()) {
                Text("Atrasados", color = Sys.Red, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                overdue.forEach { due -> DueRow(due, onPay = { paying = due }, onEdit = { billDialog = due.bill }) }
                Spacer(Modifier.height(6.dp))
            }
            if (dues.isEmpty()) SectionHint("Nenhum pagamento em ${monthTitle(month)}.")
            dues.forEach { due -> DueRow(due, onPay = { paying = due }, onEdit = { billDialog = due.bill }) }
            val later = d.bills.filter { it.active && it.startMonth > month.toString() }.sortedBy { it.startMonth }
            if (later.isNotEmpty()) {
                Text("Começam depois", color = Sys.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                later.forEach { b ->
                    val start = runCatching { YearMonth.parse(b.startMonth) }.getOrNull()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickableSfx { billDialog = b }.padding(vertical = 6.dp)
                    ) {
                        SysIcon("calendario_mes", size = 18.dp)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(b.name, color = Sys.Text)
                            Text(
                                if (b.kind == BillKind.PARCELADA) "1ª parcela em ${start?.let { monthTitle(it) } ?: b.startMonth} · ${b.installments}x"
                                else "a partir de ${start?.let { monthTitle(it) } ?: b.startMonth}",
                                color = Sys.Muted, fontSize = 11.sp
                            )
                        }
                        Text(Game.showMoney(b.amount), color = Sys.Text, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            SysButton("+ Conta fixa, parcela ou pagamento", Modifier.fillMaxWidth(), filled = true) {
                billDialog = Bill(0, "", 0.0, BillKind.FIXA, LocalDate.now().dayOfMonth, month.toString())
            }
            SectionHint("Pagar em dia: +20 XP. Quitar um parcelamento: +100 XP.")
        }

        // ------------------------------------------------ dia sem supérfluo
        val closedToday = d.lastNoSpendDay == Game.today()
        SystemPanel(title = "DIA SEM SUPÉRFLUO", accent = if (closedToday) Sys.Green else Sys.Gold) {
            IconText("fogo", "Sequência: ${Game.currentNoSpendStreak()} dia(s)", Sys.Orange, size = 18.dp, fontSize = 14.sp, bold = false)
            Spacer(Modifier.height(6.dp))
            when {
                closedToday -> Text("Dia fechado! Volte amanhã.", color = Sys.Green, fontWeight = FontWeight.Bold)
                spentToday -> Text("Hoje teve gasto supérfluo. Amanhã é outra chance.", color = Sys.Red, fontSize = 13.sp)
                else -> {
                    SectionHint("No fim do dia, se você não gastou com nada evitável, feche o dia.")
                    SysButton("Fechar o dia  (+25 XP)", Modifier.fillMaxWidth(), color = Sys.Gold, filled = true) { Game.closeNoSpendDay() }
                }
            }
        }

        // -------------------------------------------------------- registrar
        SystemPanel(title = "REGISTRAR") {
            FlowChips {
                Chip("Gasto", isExpense, color = Sys.Red) { isExpense = true }
                Chip("Entrada (salário, iFood...)", !isExpense, color = Sys.Green) { isExpense = false }
            }
            OutlinedTextField(
                value = amountText, onValueChange = { amountText = moneyFilter(it) },
                label = { Text("Valor (R$)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            if (d.wallets.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(if (isExpense) "Saiu de" else "Entrou em", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    Chip("Nenhuma", walletId == null) { walletId = null }
                    d.wallets.forEach { w -> Chip(w.name, walletId == w.id, color = Sys.Gold) { walletId = w.id } }
                }
            }
            if (isExpense) {
                Text("Categoria", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    ExpenseCategory.entries.forEach { c ->
                        Chip(c.label, category == c) { category = c; essential = c.essential }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (essential) "Essencial" else "Supérfluo", color = if (essential) Sys.Text else Sys.Orange)
                        Text("Supérfluo = dava pra evitar", color = Sys.Muted, fontSize = 12.sp)
                    }
                    SysSwitch(checked = essential, onCheckedChange = { essential = it })
                }
            }
            OutlinedTextField(
                value = description, onValueChange = { description = it },
                label = { Text("Descrição (opcional)") }, singleLine = true,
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
                    if (isExpense) Game.addExpense(amount, category, description, essential, walletId)
                    else Game.addIncome(amount, description, walletId)
                    amountText = ""
                    description = ""
                }
            }
        }

        // ----------------------------------------------------------- mês
        val prefix = month.toString()
        val spending = remember(tx, prefix) { Game.monthSpending(prefix) }
        val incomeTotal = remember(tx, prefix) { Game.monthIncome(prefix).sumOf { it.amount } }
        val spent = spending.sumOf { it.amount }
        val nonEssential = spending.filter { !it.essential }.sumOf { it.amount }
        val limit = d.settings.monthlyNonEssentialLimit
        SystemPanel(title = "RESUMO DE ${monthTitle(month).uppercase()}", accent = Sys.Muted) {
            MoneyRow("Entradas", Game.showMoney(incomeTotal), Sys.Green)
            MoneyRow("Gastos", Game.showMoney(spent), Sys.Red)
            MoneyRow("Resultado", Game.showMoney(incomeTotal - spent), if (incomeTotal - spent >= 0) Sys.Blue else Sys.Red, bold = true)
            Spacer(Modifier.height(8.dp))
            Text("Supérfluos: ${Game.showMoney(nonEssential)}", color = Sys.Text, fontSize = 13.sp)
            if (limit > 0) {
                val ratio = (nonEssential / limit).toFloat()
                ProgressBar(ratio, color = if (ratio > 1f) Sys.Red else if (ratio > 0.8f) Sys.Orange else Sys.Green)
                Text(
                    if (ratio > 1f) "Limite estourado em ${Game.showMoney(nonEssential - limit)}"
                    else "Ainda pode: ${Game.showMoney(limit - nonEssential)} de ${Game.showMoney(limit.toDouble())}",
                    color = if (ratio > 1f) Sys.Red else Sys.Muted, fontSize = 12.sp
                )
            }
            Stepper("Limite de supérfluos", limit, "R$", min = 0, max = 3000, step = 50) { Game.setNonEssentialLimit(it) }
            if (spending.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                spending.groupBy { it.category ?: ExpenseCategory.OUTROS }
                    .mapValues { e -> e.value.sumOf { it.amount } }
                    .entries.sortedByDescending { it.value }
                    .forEach { (cat, v) ->
                        Row(Modifier.padding(vertical = 2.dp)) {
                            Text(cat.label, color = Sys.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(Game.showMoney(v), color = if (cat.essential) Sys.Text else Sys.Orange, fontSize = 13.sp)
                        }
                        ProgressBar((v / spent).toFloat(), height = 4, color = if (cat.essential) Sys.Blue else Sys.Orange)
                    }
            }
        }

        // ---------------------------------------------------------- extrato
        SystemPanel(title = "EXTRATO", accent = Sys.Muted) {
            val recent = d.transactions.take(shownTx)
            if (recent.isEmpty()) SectionHint("Nada registrado ainda.")
            recent.groupBy { it.date }.forEach { (date, list) ->
                val dayTotal = list.sumOf { if (it.transferTo != null) 0.0 else if (it.income) it.amount else -it.amount }
                Row(Modifier.padding(top = 10.dp, bottom = 2.dp)) {
                    Text(dayLabel(date), color = Sys.Blue, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(
                        (if (dayTotal >= 0) "+ " else "− ") + Game.showMoney(kotlin.math.abs(dayTotal)),
                        color = Sys.Muted, fontSize = 12.sp
                    )
                }
                list.forEach { t -> TransactionRow(t) }
            }
            if (d.transactions.size > shownTx) {
                Spacer(Modifier.height(8.dp))
                SysButton("Mostrar mais (${d.transactions.size - shownTx})", Modifier.fillMaxWidth(), color = Sys.Muted) { shownTx += 40 }
            }
            SectionHint("Toque num lançamento para corrigir ou apagar.")
            if (d.archivedTx > 0) {
                Spacer(Modifier.height(10.dp))
                val list = archived
                if (list == null) {
                    SectionHint("${d.archivedTx} lançamento(s) com mais de 12 meses estão no arquivo histórico. Eles continuam no backup.")
                    SysButton("Ver arquivo histórico", Modifier.fillMaxWidth(), color = Sys.Muted) {
                        archived = Game.archivedTransactions()
                    }
                } else {
                    Text("ARQUIVO HISTÓRICO (só leitura)", color = Sys.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    list.take(shownArchived).groupBy { it.date }.forEach { (date, items) ->
                        Text(dayLabel(date), color = Sys.Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
                        items.forEach { t -> TransactionRow(t, editable = false) }
                    }
                    if (list.size > shownArchived) {
                        SysButton("Mostrar mais (${list.size - shownArchived})", Modifier.fillMaxWidth(), color = Sys.Muted) { shownArchived += 40 }
                    }
                    SysButton("Fechar arquivo", Modifier.fillMaxWidth(), color = Sys.Muted) { archived = null; shownArchived = 40 }
                }
            }
        }
        SectionHint("Os dados financeiros ficam só neste celular (e no backup que você salvar).")
    }

    walletDialog?.let { w ->
        WalletDialog(w, onDismiss = { walletDialog = null }, onTransfer = { walletDialog = null; transferFrom = w })
    }
    transferFrom?.let { w -> TransferDialog(w, onDismiss = { transferFrom = null }) }
    billDialog?.let { b -> BillDialog(b, onDismiss = { billDialog = null }) }
    paying?.let { due -> PayDialog(due, onDismiss = { paying = null }) }
    invoiceFor?.let { w -> InvoiceDialog(w, onDismiss = { invoiceFor = null }) }
    confirming?.let { p -> ConfirmPendingDialog(p, onDismiss = { confirming = null }) }
    if (editBudgets) BudgetDialog(onDismiss = { editBudgets = false })
}

private fun dayLabel(iso: String): String {
    val date = runCatching { LocalDate.parse(iso) }.getOrNull() ?: return iso
    val today = LocalDate.now()
    return when (date) {
        today -> "Hoje"
        today.minusDays(1) -> "Ontem"
        else -> "${date.dayOfMonth} de ${date.month.getDisplayName(TextStyle.SHORT, ptBR).trimEnd('.')}"
    }
}

@Composable
private fun WalletRow(w: Wallet, indent: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (indent) 28.dp else 0.dp, top = 3.dp, bottom = 3.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Sys.PanelDark)
            .border(1.dp, Sys.BlueDim, RoundedCornerShape(6.dp))
            .clickableSfx(onClick)
            .padding(12.dp)
    ) {
        SysIcon(w.kind.icon, size = 22.dp, glow = Sys.Gold)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(w.name, color = Sys.Text, fontWeight = if (indent) FontWeight.Normal else FontWeight.Bold)
            if (!indent) {
                val children = Game.data.wallets.count { it.parentId == w.id }
                Text(
                    if (children > 0) "$children caixinha(s) · total ${Game.showMoney(Game.walletTotal(w))}" else w.kind.label,
                    color = Sys.Muted, fontSize = 11.sp
                )
            }
        }
        Text(Game.showMoney(w.balance), color = if (w.balance >= 0) Sys.Gold else Sys.Red, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DueRow(due: BillDue, onPay: () -> Unit, onEdit: () -> Unit) {
    val today = LocalDate.now()
    val (status, color) = when {
        due.paid -> "Pago" to Sys.Green
        due.dueDate.isBefore(today) -> "Atrasado" to Sys.Red
        due.dueDate == today -> "Vence hoje" to Sys.Red
        due.dueDate.isBefore(today.plusDays(4)) ->
            "Vence em ${java.time.temporal.ChronoUnit.DAYS.between(today, due.dueDate)} dia(s)" to Sys.Orange
        else -> "Vence ${shortDateBr(due.dueDate.toString())}" to Sys.Muted
    }
    val parcel = when (due.bill.kind) {
        BillKind.PARCELADA -> "Parcela ${due.index} de ${due.total}"
        BillKind.FIXA -> "Conta fixa"
        BillKind.UNICA -> "Pagamento único"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickableSfx(onEdit)
            .padding(vertical = 8.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                due.bill.name, color = if (due.paid) Sys.Muted else Sys.Text, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text("$parcel · $status", color = color, fontSize = 12.sp)
            if (due.bill.kind == BillKind.PARCELADA && due.total > 0) {
                ProgressBar(
                    due.index.toFloat() / due.total, height = 3, color = Sys.Purple,
                    modifier = Modifier.padding(top = 3.dp, end = 10.dp)
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Game.showMoney(due.bill.amount), color = if (due.paid) Sys.Muted else Sys.Text, fontWeight = FontWeight.Bold)
            if (!due.paid) {
                Text(
                    "PAGAR",
                    color = Sys.Blue,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .border(1.dp, Sys.Blue, RoundedCornerShape(4.dp))
                        .clickableSfx(onPay)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            } else {
                Text("✓", color = Sys.Green, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TransactionRow(t: Transaction, editable: Boolean = true) {
    var confirm by remember { mutableStateOf(false) }
    val isTransfer = t.transferTo != null
    val title = when {
        isTransfer -> "Transferência"
        t.description.isNotBlank() -> t.description
        t.income -> "Entrada"
        else -> t.category?.label ?: "Gasto"
    }
    val sub = if (isTransfer) {
        "${Game.walletName(t.walletId)} → ${Game.walletName(t.transferTo)}"
    } else {
        listOf(
            if (!t.income && t.description.isNotBlank()) t.category?.label ?: "" else "",
            if (!t.income && !t.essential) "supérfluo" else "",
            Game.walletName(t.walletId)
        ).filter { it.isNotBlank() }.joinToString(" · ")
    }
    val color: Color = when {
        isTransfer -> Sys.Blue
        t.income -> Sys.Green
        !t.essential -> Sys.Orange
        else -> Sys.Text
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickableSilent { if (editable) confirm = true }
            .padding(vertical = 5.dp)
    ) {
        Text(
            when {
                isTransfer -> "⇄"
                t.income -> "↓"
                else -> "↑"
            },
            color = color, fontSize = 16.sp, modifier = Modifier.width(26.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(title, color = Sys.Text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotBlank()) Text(sub, color = Sys.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            (if (t.income) "+ " else if (isTransfer) "" else "− ") + Game.showMoney(t.amount),
            color = color, fontWeight = FontWeight.Bold, fontSize = 14.sp
        )
    }
    if (confirm) EditTransactionDialog(t, onDismiss = { confirm = false })
}

@Composable
private fun EditTransactionDialog(t: Transaction, onDismiss: () -> Unit) {
    val isTransfer = t.transferTo != null
    var amountText by remember { mutableStateOf("%.2f".format(t.amount)) }
    var description by remember { mutableStateOf(t.description) }
    var category by remember { mutableStateOf(t.category ?: ExpenseCategory.OUTROS) }
    var essential by remember { mutableStateOf(t.essential) }
    var walletId by remember { mutableStateOf(t.walletId) }
    var confirmDelete by remember { mutableStateOf(false) }
    val amount = Game.parseMoney(amountText)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (isTransfer) "Transferência" else if (t.income) "Corrigir entrada" else "Corrigir gasto", color = Sys.Blue) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(shortDateBr(t.date), color = Sys.Muted, fontSize = 12.sp)
                OutlinedTextField(
                    amountText, { amountText = moneyFilter(it) }, label = { Text("Valor (R$)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                )
                if (!isTransfer) {
                    OutlinedTextField(description, { description = it }, label = { Text("Descrição") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (Game.data.wallets.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(if (t.income) "Entrou em" else "Saiu de", color = Sys.Muted, fontSize = 12.sp)
                        FlowChips {
                            Chip("Nenhuma", walletId == null) { walletId = null }
                            Game.data.wallets.forEach { w -> Chip(w.name, walletId == w.id, color = Sys.Gold) { walletId = w.id } }
                        }
                    }
                    if (!t.income) {
                        Text("Categoria", color = Sys.Muted, fontSize = 12.sp)
                        FlowChips { ExpenseCategory.entries.forEach { c -> Chip(c.label, category == c) { category = c } } }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (essential) "Essencial" else "Supérfluo", color = if (essential) Sys.Text else Sys.Orange, modifier = Modifier.weight(1f))
                            SysSwitch(checked = essential, onCheckedChange = { essential = it })
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                SysButton("Apagar lançamento", Modifier.fillMaxWidth(), color = Sys.Red) { confirmDelete = true }
                SectionHint("Corrigir ou apagar ajusta o saldo da carteira automaticamente.")
            }
        },
        confirmButton = {
            TextButton(enabled = amount != null, onClick = {
                if (amount != null) {
                    Game.editTransaction(
                        if (isTransfer) t.copy(amount = amount)
                        else t.copy(
                            amount = amount, description = description.trim(), walletId = walletId,
                            category = if (t.income) null else category, essential = if (t.income) true else essential
                        )
                    )
                }
                onDismiss()
            }) { Text("Salvar", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Sys.PanelDark,
            title = { Text("Apagar lançamento?", color = Sys.Text) },
            text = { Text("${Game.showMoney(t.amount)}\nO saldo da carteira volta como estava.", color = Sys.Muted) },
            confirmButton = { TextButton(onClick = { Game.deleteTransaction(t.id); confirmDelete = false; onDismiss() }) { Text("Apagar", color = Sys.Red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar", color = Sys.Muted) } }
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
private fun WalletDialog(wallet: Wallet, onDismiss: () -> Unit, onTransfer: () -> Unit) {
    val isNew = wallet.id == 0L
    var name by remember { mutableStateOf(wallet.name) }
    var kind by remember { mutableStateOf(wallet.kind) }
    var balanceText by remember { mutableStateOf(if (isNew) "" else "%.2f".format(if (wallet.isCredit) wallet.creditUsed else wallet.balance)) }
    var limitText by remember { mutableStateOf(if (wallet.limit > 0) "%.2f".format(wallet.limit) else "") }
    var parentId by remember { mutableStateOf(wallet.parentId) }
    var confirmDelete by remember { mutableStateOf(false) }
    val banks = Game.data.wallets.filter { it.parentId == null && it.kind == WalletKind.BANCO && it.id != wallet.id }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (isNew) (if (kind == WalletKind.CREDITO) "Novo cartão de crédito" else "Nova conta ou carteira") else wallet.name, color = if (kind == WalletKind.CREDITO) Sys.Purple else Sys.Gold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    name, { name = it }, label = { Text("Nome (ex.: Nubank, Caixa, Reserva)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text("Tipo", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    WalletKind.entries.forEach { k ->
                        Chip(k.label, kind == k, color = Sys.Gold) {
                            kind = k
                            if (k != WalletKind.CAIXINHA) parentId = null
                        }
                    }
                }
                if (kind == WalletKind.CAIXINHA && banks.isNotEmpty()) {
                    Text("Dentro de qual conta?", color = Sys.Muted, fontSize = 12.sp)
                    FlowChips {
                        Chip("Nenhuma", parentId == null) { parentId = null }
                        banks.forEach { b -> Chip(b.name, parentId == b.id, color = Sys.Gold) { parentId = b.id } }
                    }
                }
                if (kind == WalletKind.CREDITO) {
                    OutlinedTextField(
                        limitText, { limitText = moneyFilter(it) }, label = { Text("Limite do cartão (R$)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        balanceText, { balanceText = moneyFilter(it) }, label = { Text("Quanto já está usado (fatura + parcelas)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                    )
                    val lim = Game.parseMoney(limitText)
                    val used = Game.parseMoney(balanceText) ?: 0.0
                    if (lim != null) SectionHint("Disponível: ${Game.money(lim - used)}. O cartão não entra no Gold: é limite, não dinheiro seu.")
                } else {
                    OutlinedTextField(
                        balanceText,
                        { v -> balanceText = v.filter { it.isDigit() || it == ',' || it == '.' || it == '-' } },
                        label = { Text(if (isNew) "Saldo atual (R$)" else "Ajustar saldo (R$)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    SectionHint("Ajustar o saldo não cria lançamento: use para corrigir quando o valor do app não bater com o do banco.")
                }
                if (!isNew) {
                    Spacer(Modifier.height(6.dp))
                    SysButton("⇄ Transferir / guardar", Modifier.fillMaxWidth(), color = Sys.Blue) { onTransfer() }
                    Spacer(Modifier.height(6.dp))
                    SysButton("Apagar", Modifier.fillMaxWidth(), color = Sys.Red) { confirmDelete = true }
                }
            }
        },
        confirmButton = {
            val credit = kind == WalletKind.CREDITO
            TextButton(enabled = name.isNotBlank() && (!credit || Game.parseMoney(limitText) != null), onClick = {
                val raw = balanceText.trim()
                val negative = raw.startsWith("-")
                val value = (Game.parseMoney(raw.removePrefix("-")) ?: 0.0) * (if (negative) -1 else 1)
                Game.saveWallet(
                    wallet.copy(
                        name = name.trim(), kind = kind,
                        balance = if (credit) -kotlin.math.abs(value) else value,
                        limit = if (credit) Game.parseMoney(limitText) ?: 0.0 else 0.0,
                        parentId = if (kind == WalletKind.CAIXINHA) parentId else null
                    )
                )
                onDismiss()
            }) { Text("Salvar", color = Sys.Gold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Sys.PanelDark,
            title = { Text("Apagar ${wallet.name}?", color = Sys.Text) },
            text = { Text("As caixinhas dentro dela também somem do Gold. O extrato continua.", color = Sys.Muted) },
            confirmButton = {
                TextButton(onClick = { Game.deleteWallet(wallet.id); confirmDelete = false; onDismiss() }) { Text("Apagar", color = Sys.Red) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar", color = Sys.Muted) } }
        )
    }
}

/** Pagar a fatura = transferir de uma conta para o cartão (libera o limite; não é gasto novo). */
@Composable
private fun InvoiceDialog(card: Wallet, onDismiss: () -> Unit) {
    val accounts = Game.data.wallets.filter { !it.isCredit }
    var fromId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
    var amountText by remember { mutableStateOf("%.2f".format(card.creditUsed)) }
    val amount = Game.parseMoney(amountText)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Pagar fatura · ${card.name}", color = Sys.Green) },
        text = {
            Column {
                OutlinedTextField(
                    amountText, { amountText = moneyFilter(it) }, label = { Text("Valor pago (R$)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                )
                if (accounts.isEmpty()) SectionHint("Cadastre a conta de onde sai o pagamento.")
                else {
                    Text("Pago com", color = Sys.Muted, fontSize = 12.sp)
                    FlowChips { accounts.forEach { w -> Chip(w.name, fromId == w.id, color = Sys.Gold) { fromId = w.id } } }
                }
                SectionHint("Os gastos do cartão já foram contados quando você registrou cada um. Pagar a fatura só tira o dinheiro da conta e libera o limite.")
            }
        },
        confirmButton = {
            TextButton(enabled = amount != null && fromId != null, onClick = {
                val from = fromId
                if (amount != null && from != null) Game.transfer(from, card.id, amount)
                onDismiss()
            }) { Text("Pagar", color = Sys.Green) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

@Composable
private fun TransferDialog(from: Wallet, onDismiss: () -> Unit) {
    val targets = Game.data.wallets.filter { it.id != from.id }
    var toId by remember { mutableStateOf(targets.firstOrNull()?.id) }
    var amountText by remember { mutableStateOf("") }
    val amount = Game.parseMoney(amountText)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Transferir de ${from.name}", color = Sys.Blue) },
        text = {
            Column {
                if (targets.isEmpty()) Text("Cadastre outra conta ou caixinha primeiro.", color = Sys.Muted)
                FlowChips {
                    targets.forEach { w -> Chip(w.name, toId == w.id, color = Sys.Gold) { toId = w.id } }
                }
                OutlinedTextField(
                    amountText, { amountText = moneyFilter(it) }, label = { Text("Valor (R$)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                )
                SectionHint("Guardar dinheiro numa caixinha vale +15 XP.")
            }
        },
        confirmButton = {
            TextButton(enabled = amount != null && toId != null, onClick = {
                val to = toId
                if (amount != null && to != null) Game.transfer(from.id, to, amount)
                onDismiss()
            }) { Text("Transferir", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

/** Escolha de mês: atalhos "Este mês" / "Próximo mês" e setas para qualquer outro. */
@Composable
private fun MonthPicker(label: String, value: YearMonth, onChange: (YearMonth) -> Unit) {
    val now = YearMonth.now()
    Text(label, color = Sys.Muted, fontSize = 12.sp)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        SmallSquareButton("‹") { onChange(value.minusMonths(1)) }
        Text(monthTitle(value), color = Sys.Text, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f))
        SmallSquareButton("›") { onChange(value.plusMonths(1)) }
    }
    FlowChips {
        Chip("Este mês", value == now) { onChange(now) }
        Chip("Próximo mês", value == now.plusMonths(1)) { onChange(now.plusMonths(1)) }
    }
}

/** Resumo do que foi escolhido: 1ª e última parcela, total e qual parcela cai neste mês. */
@Composable
private fun BillSummary(kind: BillKind, start: YearMonth, dueDay: Int, installments: Int, amount: Double?) {
    fun day(ym: YearMonth) = "%02d/%02d/%d".format(minOf(dueDay, ym.lengthOfMonth()), ym.monthValue, ym.year)
    val now = YearMonth.now()
    val index = java.time.temporal.ChronoUnit.MONTHS.between(start, now).toInt() + 1
    Column(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(6.dp)).background(Sys.Bg)
            .border(1.dp, Sys.BlueDim, RoundedCornerShape(6.dp)).padding(10.dp)
    ) {
        when (kind) {
            BillKind.PARCELADA -> {
                Text("1ª parcela: ${day(start)} · última: ${day(start.plusMonths((installments - 1).toLong()))}", color = Sys.Text, fontSize = 13.sp)
                if (amount != null) Text("${installments}x de ${Game.money(amount)} = ${Game.money(amount * installments)}", color = Sys.Muted, fontSize = 12.sp)
                Text(
                    when {
                        index < 1 -> "Começa daqui a ${1 - index} mês(es): nada a pagar em ${monthTitle(now)}."
                        index > installments -> "Todas as parcelas já venceram."
                        else -> "Este mês: parcela $index de $installments."
                    },
                    color = Sys.Purple, fontSize = 12.sp
                )
            }
            BillKind.UNICA -> Text("Vence em ${day(start)}.", color = Sys.Text, fontSize = 13.sp)
            else -> Text("Primeiro vencimento: ${day(start)}, depois todo mês.", color = Sys.Text, fontSize = 13.sp)
        }
    }
}

@Composable
private fun BillDialog(bill: Bill, onDismiss: () -> Unit) {
    val isNew = bill.id == 0L
    var name by remember { mutableStateOf(bill.name) }
    var amountText by remember { mutableStateOf(if (bill.amount > 0) "%.2f".format(bill.amount) else "") }
    var kind by remember { mutableStateOf(bill.kind) }
    var dueDay by remember { mutableStateOf(bill.dueDay) }
    var installments by remember { mutableStateOf(bill.installments.coerceAtLeast(2)) }
    // Mês da 1ª parcela (ou de início): pode ser este mês, um mês que já passou ou um mês que ainda vem.
    var start by remember { mutableStateOf(runCatching { YearMonth.parse(bill.startMonth) }.getOrDefault(YearMonth.now())) }
    var category by remember { mutableStateOf(bill.category) }
    var walletId by remember { mutableStateOf(bill.walletId) }
    var confirmDelete by remember { mutableStateOf(false) }
    val amount = Game.parseMoney(amountText)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (isNew) "Novo pagamento" else "Editar pagamento", color = Sys.Blue) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    name, { name = it }, label = { Text("Nome (ex.: Internet, Cartão Zaffari)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    amountText, { amountText = moneyFilter(it) },
                    label = { Text(if (kind == BillKind.PARCELADA) "Valor de cada parcela (R$)" else "Valor (R$)") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                FlowChips { BillKind.entries.forEach { k -> Chip(k.label, kind == k) { kind = k } } }
                if (kind == BillKind.PARCELADA) {
                    Spacer(Modifier.height(6.dp))
                    Stepper("Total de parcelas", installments, "x", min = 2, max = 72) { installments = it }
                }
                Spacer(Modifier.height(6.dp))
                MonthPicker(
                    when (kind) { BillKind.PARCELADA -> "Mês da 1ª parcela"; BillKind.UNICA -> "Mês do pagamento"; else -> "Começa em" },
                    start
                ) { start = it }
                Stepper("Vence todo dia", dueDay, "", min = 1, max = 31) { dueDay = it }
                BillSummary(kind, start, dueDay, installments, amount)
                Spacer(Modifier.height(8.dp))
                Text("Categoria", color = Sys.Muted, fontSize = 12.sp)
                FlowChips { ExpenseCategory.entries.forEach { c -> Chip(c.label, category == c) { category = c } } }
                if (Game.data.wallets.isNotEmpty()) {
                    Text("Pagar normalmente com", color = Sys.Muted, fontSize = 12.sp)
                    FlowChips {
                        Chip("Escolher na hora", walletId == null) { walletId = null }
                        Game.data.wallets.forEach { w -> Chip(w.name, walletId == w.id, color = Sys.Gold) { walletId = w.id } }
                    }
                }
                if (!isNew) {
                    Spacer(Modifier.height(10.dp))
                    SysButton("Apagar pagamento", Modifier.fillMaxWidth(), color = Sys.Red) { confirmDelete = true }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && amount != null, onClick = {
                Game.saveBill(
                    bill.copy(
                        name = name.trim(), amount = amount ?: 0.0, kind = kind, dueDay = dueDay,
                        startMonth = start.toString(),
                        installments = if (kind == BillKind.PARCELADA) installments else 1,
                        category = category, walletId = walletId, active = true
                    )
                )
                onDismiss()
            }) { Text("Salvar", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Sys.PanelDark,
            title = { Text("Apagar ${bill.name}?", color = Sys.Text) },
            text = { Text("Os pagamentos já feitos continuam no extrato.", color = Sys.Muted) },
            confirmButton = {
                TextButton(onClick = { Game.deleteBill(bill.id); confirmDelete = false; onDismiss() }) { Text("Apagar", color = Sys.Red) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar", color = Sys.Muted) } }
        )
    }
}

@Composable
private fun PayDialog(due: BillDue, onDismiss: () -> Unit) {
    var amountText by remember { mutableStateOf("%.2f".format(due.bill.amount)) }
    var walletId by remember { mutableStateOf(due.bill.walletId ?: Game.data.wallets.firstOrNull()?.id) }
    val amount = Game.parseMoney(amountText)
    val label = if (due.bill.kind == BillKind.PARCELADA) "${due.bill.name} · parcela ${due.index}/${due.total}" else due.bill.name
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Pagar", color = Sys.Blue) },
        text = {
            Column {
                Text(label, color = Sys.Text, fontWeight = FontWeight.Bold)
                Text("Vencimento: ${shortDateBr(due.dueDate.toString())}/${due.dueDate.year}", color = Sys.Muted, fontSize = 12.sp)
                OutlinedTextField(
                    amountText, { amountText = moneyFilter(it) }, label = { Text("Valor pago (R$)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
                )
                if (Game.data.wallets.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Pagar com", color = Sys.Muted, fontSize = 12.sp)
                    FlowChips {
                        Chip("Não descontar", walletId == null) { walletId = null }
                        Game.data.wallets.forEach { w -> Chip(w.name, walletId == w.id, color = Sys.Gold) { walletId = w.id } }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = amount != null, onClick = {
                if (amount != null) Game.payBill(due, amount, walletId)
                onDismiss()
            }) { Text("Confirmar pagamento", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

@Composable
private fun ConfirmPendingDialog(p: com.lorenziinfo.lifeleveling.data.PendingTx, onDismiss: () -> Unit) {
    var category by remember { mutableStateOf(com.lorenziinfo.lifeleveling.bank.BankNotif.guessCategory(p.merchant)) }
    var essential by remember { mutableStateOf(category.essential) }
    var walletId by remember { mutableStateOf(Game.data.wallets.firstOrNull { it.name.contains("nu", ignoreCase = true) }?.id ?: Game.data.wallets.firstOrNull()?.id) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text((if (p.income) "Entrada de " else "Gasto de ") + Game.showMoney(p.amount), color = Sys.Blue) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (p.merchant.isNotBlank()) Text(p.merchant, color = Sys.Text, fontWeight = FontWeight.Bold)
                if (!p.income) {
                    Spacer(Modifier.height(6.dp))
                    Text("Categoria", color = Sys.Muted, fontSize = 12.sp)
                    FlowChips { ExpenseCategory.entries.forEach { c -> Chip(c.label, category == c) { category = c; essential = c.essential } } }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (essential) "Essencial" else "Supérfluo", color = if (essential) Sys.Text else Sys.Orange, modifier = Modifier.weight(1f))
                        SysSwitch(checked = essential, onCheckedChange = { essential = it })
                    }
                }
                if (Game.data.wallets.isNotEmpty()) {
                    Text(if (p.income) "Entrou em" else "Saiu de", color = Sys.Muted, fontSize = 12.sp)
                    FlowChips {
                        Chip("Nenhuma", walletId == null) { walletId = null }
                        Game.data.wallets.forEach { w -> Chip(w.name, walletId == w.id, color = Sys.Gold) { walletId = w.id } }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { Game.confirmPending(p.id, category, essential, walletId); onDismiss() }) { Text("Lançar", color = Sys.Blue) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

@Composable
private fun BudgetDialog(onDismiss: () -> Unit) {
    val budgets = Game.data.settings.budgets
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Orçamento por categoria", color = Sys.Blue) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SectionHint("Valor por mês. Zero = sem orçamento.")
                ExpenseCategory.entries.forEach { c ->
                    Stepper(c.label, budgets[c] ?: 0, "R$", min = 0, max = 5000, step = 50) { Game.setBudget(c, it) }
                    Spacer(Modifier.height(4.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Pronto", color = Sys.Blue) } }
    )
}
