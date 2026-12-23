// Finanças: carteiras (Gold), extrato, pagamentos, orçamento. Mesmas regras do Android.
import type { Bill, BillDue, ExpenseCategory, GameData, Transaction, Wallet } from './models'
import { CATEGORY_INFO } from './models'
import { S, act, addLog, gainXp, nextId, notify, today, update } from './game'
import { addDays, addMonths, isValidMonth, lengthOfMonth, monthsBetween, thisMonth } from './dates'
import { txD } from './defaults'

export function money(v: number): string {
  const s = Math.abs(v).toLocaleString('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
  return (v < 0 ? '-R$ ' : 'R$ ') + s
}

export const HIDDEN_MONEY = 'R$ •••••'

/** Valor para MOSTRAR na tela: respeita o botão de olho. Não usar em registros salvos. */
export const showMoney = (v: number) => (S.data.settings.hideMoney ? HIDDEN_MONEY : money(v))

/** Esconde os valores em dinheiro dentro de um texto (registro do Sistema, avisos). */
export const maskMoney = (text: string) => (S.data.settings.hideMoney ? text.replace(/-?R\$ ?-?[\d.]+,\d{2}/g, HIDDEN_MONEY) : text)

export const setHideMoney = (hide: boolean) => update(d => ({ ...d, settings: { ...d.settings, hideMoney: hide } }))

/** Aceita "12,50", "12.50" e "1.234,56". */
export function parseMoney(text: string): number | null {
  const t = text.trim().replace('R$', '').replace(/\s/g, '')
  const normalized = t.includes(',') ? t.replace(/\./g, '').replace(',', '.') : t
  const v = Number(normalized)
  return normalized !== '' && isFinite(v) && v > 0 ? v : null
}

/** Gold = dinheiro de verdade: contas, caixinhas, vales e dinheiro vivo. Cartão de crédito fica de fora. */
export const gold = (d: GameData = S.data) => d.wallets.filter(w => w.kind !== 'CREDITO').reduce((a, w) => a + w.balance, 0)

export const isCredit = (w: Wallet) => w.kind === 'CREDITO'
/** Quanto do limite já foi usado (o saldo do cartão fica negativo com o que você deve). */
export const creditUsed = (w: Wallet) => Math.max(0, -w.balance)
export const creditAvailable = (w: Wallet) => w.limit - creditUsed(w)
/** Somatório de todos os cartões: limite, usado e disponível. */
export function creditSummary(d: GameData = S.data) {
  const cards = d.wallets.filter(isCredit)
  const limit = cards.reduce((a, w) => a + w.limit, 0)
  const used = cards.reduce((a, w) => a + creditUsed(w), 0)
  return { cards, limit, used, available: limit - used }
}
export const walletTotal = (w: Wallet) => w.balance + S.data.wallets.filter(x => x.parentId === w.id).reduce((a, x) => a + x.balance, 0)
export const walletName = (id: number | null) => S.data.wallets.find(w => w.id === id)?.name ?? ''

function applyToWallet(d: GameData, walletId: number | null, delta: number): GameData {
  if (walletId === null) return d
  const w = d.wallets.find(x => x.id === walletId)
  if (w && isCredit(w) && delta < 0 && w.limit > 0) {
    const before = creditUsed(w), after = creditUsed({ ...w, balance: w.balance + delta })
    if (before <= w.limit && after > w.limit) notify(`⚠ ${w.name}: passou do limite! Usado ${money(after)} de ${money(w.limit)}.`)
    else if (before < w.limit * 0.8 && after >= w.limit * 0.8) notify(`⚠ ${w.name}: já usou 80% do limite (${money(after)} de ${money(w.limit)}).`)
  }
  return { ...d, wallets: d.wallets.map(x => (x.id === walletId ? { ...x, balance: x.balance + delta } : x)) }
}

export function saveWallet(w: Wallet) {
  update(d => {
    if (!w.name.trim()) return d
    return d.wallets.some(x => x.id === w.id)
      ? { ...d, wallets: d.wallets.map(x => (x.id === w.id ? w : x)) }
      : { ...d, wallets: [...d.wallets, { ...w, id: nextId() }] }
  })
}

export const deleteWallet = (id: number) => update(d => ({ ...d, wallets: d.wallets.filter(w => w.id !== id && w.parentId !== id) }))

const tx = (p: Partial<Transaction>): Transaction => ({ ...txD, id: nextId(), date: today(), ...p })

export function transfer(fromId: number, toId: number, amount: number) {
  act('transferência', d0 => {
    if (fromId === toId || !(amount > 0)) return d0
    const t = tx({ amount, income: false, walletId: fromId, transferTo: toId, description: 'Transferência' })
    let d = applyToWallet(applyToWallet(d0, fromId, -amount), toId, amount)
    d = { ...d, transactions: [t, ...d.transactions] }
    const to = d.wallets.find(w => w.id === toId)
    if (to?.kind === 'CREDITO') return addLog(d, `Fatura paga: ${to.name} ${money(amount)}`)
    return to?.kind === 'CAIXINHA'
      ? gainXp(d, 15, 'DISCIPLINA', `Dinheiro guardado em ${to.name}: ${money(amount)}`)
      : addLog(d, `Transferência de ${money(amount)}`)
  })
}

export const isSpending = (t: Transaction) => !t.income && t.transferTo === null

export const spentNonEssentialToday = (d: GameData = S.data) => d.transactions.some(t => t.date === today() && isSpending(t) && !t.essential)
export const monthSpending = (prefix: string, d: GameData = S.data) => d.transactions.filter(t => t.date.startsWith(prefix) && isSpending(t))
export const monthIncome = (prefix: string, d: GameData = S.data) => d.transactions.filter(t => t.date.startsWith(prefix) && t.income)

export function categorySpentThisMonth(cat: ExpenseCategory, d: GameData = S.data): number {
  return monthSpending(thisMonth(), d).filter(t => (t.category ?? 'OUTROS') === cat).reduce((a, t) => a + t.amount, 0)
}

export function budgetAlert(before: number, after: number, budget: number): 'estourou' | '80' | null {
  if (budget <= 0) return null
  if (before <= budget && after > budget) return 'estourou'
  if (before < budget * 0.8 && after >= budget * 0.8) return '80'
  return null
}

export function addExpense(amount: number, category: ExpenseCategory, description: string, essential: boolean, walletId: number | null) {
  const budget = S.data.settings.budgets[category] ?? 0
  const before = categorySpentThisMonth(category)
  act('gasto', d0 => {
    const t = tx({ amount, income: false, walletId, category, description: description.trim(), essential })
    let d = applyToWallet(d0, walletId, -amount)
    d = { ...d, transactions: [t, ...d.transactions] }
    const registeredToday = d0.transactions.filter(x => x.date === today() && isSpending(x)).length
    d = registeredToday < 5 ? gainXp(d, 5, 'DISCIPLINA', `Gasto registrado: ${money(amount)}`) : addLog(d, `Gasto registrado: ${money(amount)}`)
    if (!essential && d.lastNoSpendDay === today()) notify('Você já tinha fechado o dia sem supérfluo. O dia continua contado, mas fica o aviso.')
    return d
  })
  const alert = budgetAlert(before, before + amount, budget)
  const label = CATEGORY_INFO[category].label
  if (alert === 'estourou') notify(`⚠ Orçamento de ${label} estourado: ${money(before + amount)} de ${money(budget)}.`)
  if (alert === '80') notify(`⚠ Você já usou 80% do orçamento de ${label}: ${money(before + amount)} de ${money(budget)}.`)
}

export function addIncome(amount: number, description: string, walletId: number | null) {
  act('entrada', d0 => {
    const t = tx({ amount, income: true, walletId, description: description.trim() })
    const d = applyToWallet(d0, walletId, amount)
    return addLog({ ...d, transactions: [t, ...d.transactions] }, `Entrada: ${money(amount)}`)
  })
}

export function deleteTransaction(id: number) {
  update(d0 => {
    const t = d0.transactions.find(x => x.id === id)
    if (!t) return d0
    let d = d0
    if (t.transferTo !== null) {
      d = applyToWallet(d, t.walletId, t.amount)
      d = applyToWallet(d, t.transferTo, -t.amount)
    } else if (t.income) d = applyToWallet(d, t.walletId, -t.amount)
    else d = applyToWallet(d, t.walletId, t.amount)
    if (t.billId !== null) {
      const m = t.billMonth ?? t.date.substring(0, 7)
      d = { ...d, bills: d.bills.map(b => (b.id === t.billId ? { ...b, paidMonths: b.paidMonths.filter(x => x !== m), active: true } : b)) }
    }
    return { ...d, transactions: d.transactions.filter(x => x.id !== id) }
  })
}

function effect(d: GameData, t: Transaction, sign: number): GameData {
  if (t.transferTo !== null) return applyToWallet(applyToWallet(d, t.walletId, -t.amount * sign), t.transferTo, t.amount * sign)
  if (t.income) return applyToWallet(d, t.walletId, t.amount * sign)
  return applyToWallet(d, t.walletId, -t.amount * sign)
}

export function editTransaction(updated: Transaction) {
  act('edição', d0 => {
    const old = d0.transactions.find(t => t.id === updated.id)
    if (!old || !(updated.amount > 0)) return d0
    const d = effect(effect(d0, old, -1), updated, +1)
    return addLog({ ...d, transactions: d.transactions.map(t => (t.id === updated.id ? updated : t)) }, `Lançamento corrigido: ${money(updated.amount)}`)
  })
}

// ---- pagamentos

export function dueFor(bill: Bill, ym: string): BillDue | null {
  if (!isValidMonth(bill.startMonth)) return null
  if (ym < bill.startMonth) return null
  const index = monthsBetween(bill.startMonth, ym) + 1
  const total = bill.kind === 'FIXA' ? 0 : bill.kind === 'PARCELADA' ? bill.installments : 1
  if (bill.kind !== 'FIXA' && index > total) return null
  const day = Math.min(Math.max(bill.dueDay, 1), lengthOfMonth(ym))
  return { bill, month: ym, index, total, dueDate: `${ym}-${String(day).padStart(2, '0')}`, paid: bill.paidMonths.includes(ym) }
}

export function duesForMonth(ym: string, d: GameData = S.data): BillDue[] {
  return d.bills.filter(b => b.active).map(b => dueFor(b, ym)).filter((x): x is BillDue => x !== null)
    .sort((a, b) => a.dueDate.localeCompare(b.dueDate))
}

export function overdueDues(): BillDue[] {
  const now = thisMonth()
  return Array.from({ length: 12 }, (_, k) => duesForMonth(addMonths(now, -(k + 1)))).flat().filter(x => !x.paid)
}

export function billsDueSoon(): BillDue[] {
  const t = today(), tomorrow = addDays(t, 1), ym = thisMonth()
  return [...duesForMonth(ym), ...duesForMonth(addMonths(ym, 1))].filter(x => !x.paid && x.dueDate >= t && x.dueDate <= tomorrow)
}

export function saveBill(bill: Bill) {
  update(d => {
    if (!bill.name.trim() || !(bill.amount > 0)) return d
    return d.bills.some(b => b.id === bill.id)
      ? { ...d, bills: d.bills.map(b => (b.id === bill.id ? bill : b)) }
      : { ...d, bills: [...d.bills, { ...bill, id: nextId() }] }
  })
}

export const deleteBill = (id: number) => update(d => ({ ...d, bills: d.bills.filter(b => b.id !== id) }))

export function payBill(due: BillDue, amount: number, walletId: number | null) {
  act('pagamento', d0 => {
    const bill = d0.bills.find(b => b.id === due.bill.id)
    if (!bill || bill.paidMonths.includes(due.month)) return d0
    const label = bill.kind === 'PARCELADA' ? `${bill.name} (${due.index}/${due.total})` : bill.name
    const t = tx({ amount, income: false, walletId, category: bill.category, description: label, essential: true, billId: bill.id, billMonth: due.month })
    let d = applyToWallet(d0, walletId, -amount)
    d = { ...d, transactions: [t, ...d.transactions], bills: d.bills.map(b => (b.id === bill.id ? { ...b, paidMonths: [...b.paidMonths, due.month] } : b)) }
    const onTime = today() <= due.dueDate
    d = gainXp(d, onTime ? 20 : 10, 'DISCIPLINA', onTime ? `Pago em dia: ${label}` : `Pago (atrasado): ${label}`)
    if (bill.kind === 'PARCELADA' && due.index === due.total) d = gainXp(d, 100, 'DISCIPLINA', `PARCELAMENTO QUITADO: ${bill.name}`)
    if (bill.kind === 'UNICA') d = { ...d, bills: d.bills.map(b => (b.id === bill.id ? { ...b, active: false } : b)) }
    return d
  })
}

export function closeNoSpendDay() {
  act('dia sem supérfluo', d0 => {
    const t = today()
    if (d0.lastNoSpendDay === t || spentNonEssentialToday(d0)) return d0
    const streak = d0.lastNoSpendDay === addDays(t, -1) ? d0.noSpendStreak + 1 : 1
    return gainXp({ ...d0, lastNoSpendDay: t, noSpendStreak: streak }, 25, 'DISCIPLINA', `Dia sem supérfluo (${streak} seguido(s))`)
  })
}

export function currentNoSpendStreak(): number {
  const d = S.data
  return d.lastNoSpendDay === today() || d.lastNoSpendDay === addDays(today(), -1) ? d.noSpendStreak : 0
}

export function setBudget(cat: ExpenseCategory, value: number) {
  update(d => {
    const budgets = { ...d.settings.budgets }
    if (value <= 0) delete budgets[cat]
    else budgets[cat] = value
    return { ...d, settings: { ...d.settings, budgets } }
  })
}

export const setNonEssentialLimit = (v: number) => update(d => ({ ...d, settings: { ...d.settings, monthlyNonEssentialLimit: Math.max(0, v) } }))
