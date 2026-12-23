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

// --------------------------------------------------------------- finanças

fun Game.money(v: Double): String = String.format(java.util.Locale("pt", "BR"), "R\$ %,.2f", v)

const val HIDDEN_MONEY = "R\$ •••••"
private val MONEY_IN_TEXT = Regex("""-?R\$ ?-?[\d.]+,\d{2}""")

/** Valor para MOSTRAR na tela: respeita o botão de olho (privacidade). Não usar em registros salvos. */
fun Game.showMoney(v: Double): String = if (data.settings.hideMoney) HIDDEN_MONEY else money(v)

/** Esconde os valores em dinheiro dentro de um texto (registro do Sistema, avisos). */
fun Game.maskMoney(text: String): String = if (data.settings.hideMoney) MONEY_IN_TEXT.replace(text) { HIDDEN_MONEY } else text

fun Game.setHideMoney(hide: Boolean) = update { d -> d.copy(settings = d.settings.copy(hideMoney = hide)) }

/** Aceita "12,50", "12.50" e "1.234,56". */
fun Game.parseMoney(text: String): Double? {
    val t = text.trim().replace("R$", "").replace(" ", "")
    val normalized = if (t.contains(',')) t.replace(".", "").replace(',', '.') else t
    return normalized.toDoubleOrNull()?.takeIf { it > 0 }
}

/** Gold: soma de todas as contas, caixinhas, vales e dinheiro vivo. Cartão de crédito fica de fora. */
fun Game.gold(): Double = data.wallets.filter { it.kind != WalletKind.CREDITO }.sumOf { it.balance }

val Wallet.isCredit: Boolean get() = kind == WalletKind.CREDITO
/** Quanto do limite já foi usado (o saldo do cartão fica negativo com o que você deve). */
val Wallet.creditUsed: Double get() = maxOf(0.0, -balance)
val Wallet.creditAvailable: Double get() = limit - creditUsed

data class CreditSummary(val cards: List<Wallet>, val limit: Double, val used: Double) {
    val available: Double get() = limit - used
}

/** Somatório de todos os cartões: limite, usado e disponível. Mesma regra da versão web. */
fun Game.creditSummary(d: GameData = data): CreditSummary {
    val cards = d.wallets.filter { it.isCredit }
    return CreditSummary(cards, cards.sumOf { it.limit }, cards.sumOf { it.creditUsed })
}

fun Game.walletTotal(w: Wallet): Double = w.balance + data.wallets.filter { it.parentId == w.id }.sumOf { it.balance }

fun Game.walletName(id: Long?): String = data.wallets.find { it.id == id }?.name ?: ""

internal fun Game.applyToWallet(d: GameData, walletId: Long?, delta: Double): GameData {
    if (walletId == null) return d
    val w = d.wallets.find { it.id == walletId }
    if (w != null && w.isCredit && delta < 0 && w.limit > 0) {
        val before = w.creditUsed
        val after = w.copy(balance = w.balance + delta).creditUsed
        if (before <= w.limit && after > w.limit) notify("⚠ ${w.name}: passou do limite! Usado ${money(after)} de ${money(w.limit)}.")
        else if (before < w.limit * 0.8 && after >= w.limit * 0.8) notify("⚠ ${w.name}: já usou 80% do limite (${money(after)} de ${money(w.limit)}).")
    }
    return d.copy(wallets = d.wallets.map { if (it.id == walletId) it.copy(balance = it.balance + delta) else it })
}

fun Game.saveWallet(w: Wallet) = update { d ->
    if (w.name.isBlank()) return@update d
    if (d.wallets.any { it.id == w.id }) d.copy(wallets = d.wallets.map { if (it.id == w.id) w else it })
    else d.copy(wallets = d.wallets + w.copy(id = nextId()))
}

/** Apaga a carteira e as caixinhas dentro dela (o extrato continua). */
fun Game.deleteWallet(id: Long) = update { d ->
    d.copy(wallets = d.wallets.filterNot { it.id == id || it.parentId == id })
}

fun Game.transfer(fromId: Long, toId: Long, amount: Double) = act("transferência") { d0 ->
    if (fromId == toId || amount <= 0) return@act d0
    val t = Transaction(nextId(), today(), amount, income = false, walletId = fromId, transferTo = toId, description = "Transferência")
    var d = applyToWallet(applyToWallet(d0, fromId, -amount), toId, amount)
    d = d.copy(transactions = listOf(t) + d.transactions)
    val to = d.wallets.find { it.id == toId }
    if (to?.kind == WalletKind.CREDITO) addLog(d, "Fatura paga: ${to.name} ${money(amount)}")
    else if (to?.kind == WalletKind.CAIXINHA) gainXp(d, 15, Stat.DISCIPLINA, "Dinheiro guardado em ${to.name}: ${money(amount)}")
    else addLog(d, "Transferência de ${money(amount)}")
}

internal fun Game.isSpending(t: Transaction) = !t.income && t.transferTo == null

fun Game.spentNonEssentialToday(): Boolean =
    data.transactions.any { it.date == today() && isSpending(it) && !it.essential }

fun Game.monthSpending(prefix: String): List<Transaction> =
    data.transactions.filter { it.date.startsWith(prefix) && isSpending(it) }

fun Game.monthIncome(prefix: String): List<Transaction> =
    data.transactions.filter { it.date.startsWith(prefix) && it.income }

fun Game.addExpense(amount: Double, category: ExpenseCategory, description: String, essential: Boolean, walletId: Long?) {
    val budget = data.settings.budgets[category] ?: 0
    val before = categorySpentThisMonth(category)
    addExpenseInternal(amount, category, description, essential, walletId)
    when (budgetAlert(before, before + amount, budget)) {
        "estourou" -> {
            val msg = "Orçamento de ${category.label} estourado: ${money(before + amount)} de ${money(budget.toDouble())}."
            notify("⚠ $msg")
            if (initialized) com.lorenziinfo.lifeleveling.timer.Daily.notify(appContext, 405, "[SISTEMA] Orçamento estourado", msg)
        }
        "80" -> {
            val msg = "Você já usou 80% do orçamento de ${category.label}: ${money(before + amount)} de ${money(budget.toDouble())}."
            notify("⚠ $msg")
            if (initialized) com.lorenziinfo.lifeleveling.timer.Daily.notify(appContext, 405, "[SISTEMA] Orçamento quase no limite", msg)
        }
    }
}

internal fun Game.addExpenseInternal(amount: Double, category: ExpenseCategory, description: String, essential: Boolean, walletId: Long?) = act("gasto") { d0 ->
    val t = Transaction(nextId(), today(), amount, income = false, walletId = walletId, category = category, description = description.trim(), essential = essential)
    var d = applyToWallet(d0, walletId, -amount).let { it.copy(transactions = listOf(t) + it.transactions) }
    val registeredToday = d0.transactions.count { it.date == today() && isSpending(it) }
    // Registrar gastos é um hábito: vale XP (até 5 registros por dia).
    d = if (registeredToday < 5) gainXp(d, 5, Stat.DISCIPLINA, "Gasto registrado: ${money(amount)}")
    else addLog(d, "Gasto registrado: ${money(amount)}")
    if (!essential && d.lastNoSpendDay == today()) {
        notify("Você já tinha fechado o dia sem supérfluo. O dia continua contado, mas fica o aviso.")
    }
    d
}

fun Game.addIncome(amount: Double, description: String, walletId: Long?) = act("entrada") { d0 ->
    val t = Transaction(nextId(), today(), amount, income = true, walletId = walletId, description = description.trim())
    val d = applyToWallet(d0, walletId, amount).let { it.copy(transactions = listOf(t) + it.transactions) }
    addLog(d, "Entrada: ${money(amount)}")
}

/** Apaga um lançamento e desfaz o efeito dele no saldo. */
fun Game.deleteTransaction(id: Long) = update { d0 ->
    val t = d0.transactions.find { it.id == id } ?: return@update d0
    var d = d0
    when {
        t.transferTo != null -> {
            d = applyToWallet(d, t.walletId, t.amount)
            d = applyToWallet(d, t.transferTo, -t.amount)
        }
        t.income -> d = applyToWallet(d, t.walletId, -t.amount)
        else -> d = applyToWallet(d, t.walletId, t.amount)
    }
    if (t.billId != null) {
        d = d.copy(bills = d.bills.map { b ->
            if (b.id == t.billId) b.copy(paidMonths = b.paidMonths - (t.billMonth ?: t.date.substring(0, 7)), active = true) else b
        })
    }
    d.copy(transactions = d.transactions.filterNot { it.id == id })
}

// ---- pagamentos (contas fixas, parceladas e únicas)

fun Game.dueFor(bill: Bill, ym: YearMonth): BillDue? {
    val start = runCatching { YearMonth.parse(bill.startMonth) }.getOrNull() ?: return null
    if (ym.isBefore(start)) return null
    val index = ChronoUnit.MONTHS.between(start, ym).toInt() + 1
    val total = when (bill.kind) {
        BillKind.FIXA -> 0
        BillKind.PARCELADA -> bill.installments
        BillKind.UNICA -> 1
    }
    if (bill.kind != BillKind.FIXA && index > total) return null
    val day = bill.dueDay.coerceIn(1, ym.lengthOfMonth())
    return BillDue(bill, ym.toString(), index, total, ym.atDay(day), ym.toString() in bill.paidMonths)
}

fun Game.duesForMonth(ym: YearMonth): List<BillDue> =
    data.bills.filter { it.active }.mapNotNull { dueFor(it, ym) }.sortedBy { it.dueDate }

/** Cobranças de meses anteriores que ficaram sem pagar (até 12 meses atrás). */
fun Game.overdueDues(): List<BillDue> {
    val now = YearMonth.now()
    return (1..12).flatMap { k -> duesForMonth(now.minusMonths(k.toLong())) }.filter { !it.paid }
}

fun Game.saveBill(bill: Bill) = update { d ->
    if (bill.name.isBlank() || bill.amount <= 0) return@update d
    if (d.bills.any { it.id == bill.id }) d.copy(bills = d.bills.map { if (it.id == bill.id) bill else it })
    else d.copy(bills = d.bills + bill.copy(id = nextId()))
}

fun Game.deleteBill(id: Long) = update { d -> d.copy(bills = d.bills.filterNot { it.id == id }) }

fun Game.payBill(due: BillDue, amount: Double, walletId: Long?) = act("pagamento") { d0 ->
    val bill = d0.bills.find { it.id == due.bill.id } ?: return@act d0
    if (due.month in bill.paidMonths) return@act d0
    val label = when (bill.kind) {
        BillKind.PARCELADA -> "${bill.name} (${due.index}/${due.total})"
        else -> bill.name
    }
    val t = Transaction(
        nextId(), today(), amount, income = false, walletId = walletId,
        category = bill.category, description = label, essential = true, billId = bill.id, billMonth = due.month
    )
    var d = applyToWallet(d0, walletId, -amount)
    d = d.copy(
        transactions = listOf(t) + d.transactions,
        bills = d.bills.map { if (it.id == bill.id) it.copy(paidMonths = it.paidMonths + due.month) else it }
    )
    val onTime = !LocalDate.now().isAfter(due.dueDate)
    d = gainXp(d, if (onTime) 20 else 10, Stat.DISCIPLINA, if (onTime) "Pago em dia: $label" else "Pago (atrasado): $label")
    if (bill.kind == BillKind.PARCELADA && due.index == due.total) {
        d = gainXp(d, 100, Stat.DISCIPLINA, "PARCELAMENTO QUITADO: ${bill.name}")
    }
    if (bill.kind == BillKind.UNICA) {
        d = d.copy(bills = d.bills.map { if (it.id == bill.id) it.copy(active = false) else it })
    }
    d
}

/** Fecha o dia sem gasto supérfluo: +25 XP e conta na sequência. */
fun Game.closeNoSpendDay() = act("dia sem supérfluo") { d0 ->
    val t = today()
    if (d0.lastNoSpendDay == t || spentNonEssentialToday()) return@act d0
    val yesterday = LocalDate.now().minusDays(1).toString()
    val streak = if (d0.lastNoSpendDay == yesterday) d0.noSpendStreak + 1 else 1
    val d = d0.copy(lastNoSpendDay = t, noSpendStreak = streak)
    gainXp(d, 25, Stat.DISCIPLINA, "Dia sem supérfluo ($streak seguido(s))")
}

fun Game.currentNoSpendStreak(): Int {
    val yesterday = LocalDate.now().minusDays(1).toString()
    return if (data.lastNoSpendDay == today() || data.lastNoSpendDay == yesterday) data.noSpendStreak else 0
}

// ---- lançamentos detectados nas notificações do banco

fun Game.addPending(p: com.lorenziinfo.lifeleveling.bank.BankNotif.Parsed, source: String) = update { d ->
    val nowMs = System.currentTimeMillis()
    // a mesma notificação pode chegar duas vezes: ignora repetida em 3 minutos
    val dup = d.pendingTx.any { it.amount == p.amount && it.merchant == p.merchant && nowMs - it.at < 180_000 }
    if (dup) return@update d
    val tx = PendingTx(nextId(), nowMs, p.amount, p.income, p.merchant, source)
    d.copy(pendingTx = (listOf(tx) + d.pendingTx).take(30))
}

fun Game.dismissPending(id: Long) = update { d -> d.copy(pendingTx = d.pendingTx.filterNot { it.id == id }) }

fun Game.confirmPending(id: Long, category: ExpenseCategory, essential: Boolean, walletId: Long?) {
    val p = data.pendingTx.find { it.id == id } ?: return
    dismissPending(id)
    val desc = p.merchant.ifBlank { p.source }
    if (p.income) addIncome(p.amount, desc, walletId) else addExpense(p.amount, category, desc, essential, walletId)
}

fun Game.setBankReading(on: Boolean) = update { d -> d.copy(settings = d.settings.copy(bankReading = on)) }

// ---- orçamento por categoria

fun Game.setBudget(cat: ExpenseCategory, value: Int) = update { d ->
    val b = if (value <= 0) d.settings.budgets - cat else d.settings.budgets + (cat to value)
    d.copy(settings = d.settings.copy(budgets = b))
}

fun Game.categorySpentThisMonth(cat: ExpenseCategory): Double =
    monthSpending(YearMonth.now().toString()).filter { (it.category ?: ExpenseCategory.OUTROS) == cat }.sumOf { it.amount }

/** Aviso quando um gasto faz a categoria passar de 80% ou de 100% do orçamento. */
fun Game.budgetAlert(before: Double, after: Double, budget: Int): String? = when {
    budget <= 0 -> null
    before <= budget && after > budget -> "estourou"
    before < budget * 0.8 && after >= budget * 0.8 -> "80"
    else -> null
}

fun Game.setNonEssentialLimit(value: Int) = update { d ->
    d.copy(settings = d.settings.copy(monthlyNonEssentialLimit = value.coerceAtLeast(0)))
}

// ---- editar lançamentos

internal fun Game.effect(d: GameData, t: Transaction, sign: Int): GameData = when {
    t.transferTo != null -> applyToWallet(applyToWallet(d, t.walletId, -t.amount * sign), t.transferTo, t.amount * sign)
    t.income -> applyToWallet(d, t.walletId, t.amount * sign)
    else -> applyToWallet(d, t.walletId, -t.amount * sign)
}

/** Corrige um lançamento: desfaz o efeito antigo no saldo e aplica o novo. */
fun Game.editTransaction(updated: Transaction) = act("edição") { d0 ->
    val old = d0.transactions.find { it.id == updated.id } ?: return@act d0
    if (updated.amount <= 0) return@act d0
    val d = effect(effect(d0, old, -1), updated, +1)
    addLog(d.copy(transactions = d.transactions.map { if (it.id == updated.id) updated else it }), "Lançamento corrigido: ${money(updated.amount)}")
}

fun Game.markSplash() = update { d -> d.copy(settings = d.settings.copy(lastSplashDate = today())) }
