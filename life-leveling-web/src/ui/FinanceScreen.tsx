import { useMemo, useState } from 'preact/hooks'
import * as G from '../game/game'
import * as F from '../game/finance'
import type { Bill, BillDue, BillKind, ExpenseCategory, Transaction, Wallet, WalletKind } from '../game/models'
import { BILL_LABEL, CATEGORY_INFO, EXPENSE_CATEGORIES, WALLET_INFO, WALLET_KINDS } from '../game/models'
import { addMonths, dayLabel, lengthOfMonth, monthLabel, monthsBetween, shortDateBr, thisMonth } from '../game/dates'
import { archivedTransactions } from '../game/storage'
import { Bar, Btn, Chip, Chips, Confirm, Dialog, Field, Hint, MoneyEye, Panel, Stepper, SwitchRow, SysIcon, useGame } from './components'

const money = F.showMoney

function MoneyField(p: { label: string; value: string; onInput: (v: string) => void }) {
  return <Field label={p.label} value={p.value} inputMode="decimal" placeholder="0,00" onInput={v => p.onInput(v.replace(/[^\d,.]/g, ''))} />
}

function WalletChips(p: { value: number | null; onChange: (id: number | null) => void; allowNone?: boolean }) {
  const d = useGame()
  return (
    <Chips>
      {p.allowNone !== false && <Chip label="Sem conta" on={p.value === null} onClick={() => p.onChange(null)} />}
      {d.wallets.map(w => <Chip label={<><SysIcon name={WALLET_INFO[w.kind].icon} size={15} /> {w.name}</>} on={p.value === w.id} onClick={() => p.onChange(w.id)} />)}
    </Chips>
  )
}

export function FinanceScreen() {
  const d = useGame()
  const [wallet, setWallet] = useState<Wallet | null>(null)
  const [transfer, setTransfer] = useState(false)
  const [register, setRegister] = useState<'gasto' | 'entrada' | null>(null)
  const [bill, setBill] = useState<Bill | null>(null)
  const [pay, setPay] = useState<BillDue | null>(null)
  const [budgets, setBudgets] = useState(false)
  const [edit, setEdit] = useState<Transaction | null>(null)
  const [month, setMonth] = useState(thisMonth())
  const [shown, setShown] = useState(40)
  const [archived, setArchived] = useState<Transaction[] | null>(null)
  const [payMonth, setPayMonth] = useState(thisMonth())
  const [invoice, setInvoice] = useState<Wallet | null>(null)
  const tx = d.transactions
  const cur = thisMonth()

  const spentByCat = useMemo(() => {
    const m: Partial<Record<ExpenseCategory, number>> = {}
    F.monthSpending(cur, d).forEach(t => { const c = t.category ?? 'OUTROS'; m[c] = (m[c] ?? 0) + t.amount })
    return m
  }, [tx, cur])
  const summary = useMemo(() => {
    const sp = F.monthSpending(month, d)
    return {
      spent: sp.reduce((a, t) => a + t.amount, 0),
      nonEssential: sp.filter(t => !t.essential).reduce((a, t) => a + t.amount, 0),
      income: F.monthIncome(month, d).reduce((a, t) => a + t.amount, 0),
      byCat: EXPENSE_CATEGORIES.map(c => [c, sp.filter(t => (t.category ?? 'OUTROS') === c).reduce((a, t) => a + t.amount, 0)] as const).filter(([, v]) => v > 0).sort((a, b) => b[1] - a[1])
    }
  }, [tx, month])

  const dues = F.duesForMonth(payMonth, d)
  const overdue = payMonth === cur ? F.overdueDues() : []
  const later = d.bills.filter(b => b.active && b.startMonth > payMonth).sort((a, b) => a.startMonth.localeCompare(b.startMonth))
  const roots = d.wallets.filter(w => !F.isCredit(w) && (w.parentId === null || !d.wallets.some(x => x.id === w.parentId)))
  const credit = F.creditSummary(d)
  const spentToday = F.spentNonEssentialToday(d)
  const limit = d.settings.monthlyNonEssentialLimit

  return (
    <div>
      <Panel title="GOLD" accent="var(--gold)">
        <div class="row"><div class="big gold grow">{money(F.gold(d))}</div><MoneyEye /></div>
        <div class="hint">Soma de todas as contas, caixinhas e carteiras. Cartão de crédito fica de fora.</div>
        {roots.map(w => (
          <div>
            <div class="task" onClick={() => setWallet(w)}>
              <SysIcon name={WALLET_INFO[w.kind].icon} size={22} glow="var(--gold)" />
              <div class="grow"><b>{w.name}</b><div class="muted tiny">{WALLET_INFO[w.kind].label}</div></div>
              <div class="right"><div class="bold">{money(F.walletTotal(w))}</div>{d.wallets.some(x => x.parentId === w.id) && <div class="muted tiny">livre {money(w.balance)}</div>}</div>
            </div>
            {d.wallets.filter(x => x.parentId === w.id).map(c => (
              <div class="task" style={{ paddingLeft: '22px' }} onClick={() => setWallet(c)}>
                <span>📦</span><div class="grow small">{c.name}</div><div class="small">{money(c.balance)}</div>
              </div>
            ))}
          </div>
        ))}
        {roots.length === 0 && <Hint>Cadastre suas contas (ex.: Nubank, Caixa), caixinhas e o dinheiro vivo. O Gold é a soma de tudo.</Hint>}
        <div class="row" style={{ marginTop: '8px' }}>
          <div class="grow"><Btn full color="var(--gold)" onClick={() => setWallet({ id: 0, name: '', kind: 'BANCO', balance: 0, parentId: null, limit: 0 })}>+ Conta</Btn></div>
          {d.wallets.length >= 2 && <div class="grow"><Btn full onClick={() => setTransfer(true)}>⇄ Transferir</Btn></div>}
        </div>
      </Panel>

      <Panel title="CRÉDITO" accent="var(--purple)">
        {credit.cards.length === 0 ? <Hint>Cadastre seus cartões com o limite para ver quanto já usou e quanto ainda tem. Crédito não é dinheiro seu: não entra no Gold.</Hint> : <>
          <div class="cells">
            <div class="cell"><div class="k">LIMITE</div><div class="v small">{money(credit.limit)}</div></div>
            <div class="cell"><div class="k">USADO</div><div class="v red small">{money(credit.used)}</div></div>
            <div class="cell"><div class="k">DISPONÍVEL</div><div class={`v small ${credit.available < 0 ? 'red' : 'green'}`}>{money(credit.available)}</div></div>
          </div>
          {credit.limit > 0 && <Bar value={credit.used / credit.limit} color={credit.used > credit.limit ? 'var(--red)' : credit.used >= credit.limit * 0.8 ? 'var(--orange)' : 'var(--purple)'} />}
          {credit.cards.map(w => {
            const used = F.creditUsed(w)
            const col = w.limit > 0 && used > w.limit ? 'var(--red)' : w.limit > 0 && used >= w.limit * 0.8 ? 'var(--orange)' : 'var(--purple)'
            return (
              <div style={{ margin: '10px 0 4px' }}>
                <div class="task" onClick={() => setWallet(w)}>
                  <SysIcon name="credito" size={22} glow="var(--purple)" />
                  <div class="grow"><b>{w.name}</b><div class="muted tiny">usado {money(used)}{w.limit > 0 ? ` de ${money(w.limit)} · disponível ${money(F.creditAvailable(w))}` : ' · sem limite cadastrado'}</div></div>
                  {used > 0 && <span onClick={e => e.stopPropagation()}><Btn sm color="var(--green)" onClick={() => setInvoice(w)}>Pagar fatura</Btn></span>}
                </div>
                {w.limit > 0 && <Bar value={used / w.limit} height={5} color={col} />}
              </div>
            )
          })}
        </>}
        <div class="gap" />
        <Btn full color="var(--purple)" onClick={() => setWallet({ id: 0, name: '', kind: 'CREDITO', balance: 0, parentId: null, limit: 0 })}>+ Cartão de crédito</Btn>
        <Hint>Gasto no cartão: escolha o cartão em "Saiu de". Ele aumenta o usado, não mexe no Gold. Pagar a fatura tira da conta e libera o limite.</Hint>
      </Panel>

      <div class="row" style={{ marginBottom: '12px' }}>
        <div class="grow"><Btn full solid color="var(--red)" onClick={() => setRegister('gasto')}>− Gasto</Btn></div>
        <div class="grow"><Btn full solid color="var(--green)" onClick={() => setRegister('entrada')}>+ Entrada</Btn></div>
      </div>

      <Panel title="PAGAMENTOS" right={
        <span class="row" style={{ gap: '4px' }}>
          <button class="icon-btn" onClick={() => setPayMonth(addMonths(payMonth, -1))} aria-label="Voltar um mês">‹</button>
          <span class="small">{monthLabel(payMonth)}</span>
          <button class="icon-btn" onClick={() => setPayMonth(addMonths(payMonth, 1))} aria-label="Avançar um mês">›</button>
        </span>}>
        {overdue.length > 0 && <>
          <div class="red small bold">Atrasados</div>
          {overdue.map(due => <DueRow due={due} onPay={() => setPay(due)} />)}
          <hr class="sep" />
        </>}
        {dues.map(due => <DueRow due={due} onPay={() => setPay(due)} onEdit={() => setBill(due.bill)} />)}
        {dues.length === 0 && <Hint>{payMonth === cur ? 'Nenhuma conta neste mês. Cadastre contas fixas (luz, internet), parcelas e pagamentos únicos.' : `Nenhuma conta em ${monthLabel(payMonth)}.`}</Hint>}
        {later.length > 0 && <>
          <div class="muted small bold" style={{ marginTop: '8px' }}>Começam depois</div>
          {later.map(b => (
            <div class="task" onClick={() => setBill(b)}>
              <SysIcon name="calendario_mes" size={18} />
              <div class="grow"><div>{b.name}</div><div class="muted tiny">{b.kind === 'PARCELADA' ? `1ª parcela em ${monthLabel(b.startMonth)} · ${b.installments}x` : `a partir de ${monthLabel(b.startMonth)}`}</div></div>
              <b>{money(b.amount)}</b>
            </div>
          ))}
        </>}
        <div class="gap" />
        <Btn full onClick={() => setBill({ id: 0, name: '', amount: 0, kind: 'FIXA', dueDay: 10, startMonth: payMonth, installments: 2, paidMonths: [], category: 'CONTAS', walletId: null, active: true })}>+ Conta a pagar</Btn>
        <Hint>Pagar em dia: +20 XP. Quitar um parcelamento: +100 XP.</Hint>
      </Panel>

      <Panel title="ORÇAMENTO DO MÊS" right={<button class="link" style={{ padding: 0 }} onClick={() => setBudgets(true)}>editar</button>}>
        {Object.keys(d.settings.budgets).length === 0 && <Hint>Defina um limite por categoria (ex.: Delivery R$ 200). O app avisa aos 80% e quando estourar.</Hint>}
        {EXPENSE_CATEGORIES.filter(c => (d.settings.budgets[c] ?? 0) > 0).map(c => {
          const b = d.settings.budgets[c]!
          const s = spentByCat[c] ?? 0
          const col = s > b ? 'var(--red)' : s >= b * 0.8 ? 'var(--orange)' : 'var(--green)'
          return (
            <div style={{ margin: '6px 0' }}>
              <div class="row small"><span class="grow">{CATEGORY_INFO[c].label}</span><span style={{ color: col }}>{money(s)} / {money(b)}</span></div>
              <Bar value={s / b} color={col} />
            </div>
          )
        })}
      </Panel>

      <Panel title="DIA SEM SUPÉRFLUO" right={<><SysIcon name="fogo" size={15} glow="var(--orange)" /> {F.currentNoSpendStreak()}</>}>
        {d.lastNoSpendDay === G.today() ? <div class="green">Dia de hoje fechado sem supérfluo. 👊</div>
          : spentToday ? <div class="orange small">Hoje teve gasto supérfluo. Amanhã tem outra chance.</div>
            : <Btn full color="var(--green)" onClick={F.closeNoSpendDay}>Fechar o dia sem supérfluo (+25 XP)</Btn>}
        {limit > 0 && (() => {
          const ne = F.monthSpending(cur, d).filter(t => !t.essential).reduce((a, t) => a + t.amount, 0)
          return <div style={{ marginTop: '8px' }}><div class="row small"><span class="grow">Supérfluos no mês</span><span>{money(ne)} / {money(limit)}</span></div><Bar value={ne / limit} color={ne > limit ? 'var(--red)' : 'var(--gold)'} /></div>
        })()}
      </Panel>

      <Panel title="RESUMO" right={
        <span class="row" style={{ gap: '4px' }}>
          <button class="icon-btn" onClick={() => setMonth(addMonths(month, -1))} aria-label="Anterior">‹</button>
          <span class="small">{monthLabel(month)}</span>
          <button class="icon-btn" onClick={() => setMonth(addMonths(month, 1))} aria-label="Próximo">›</button>
        </span>}>
        <div class="cells">
          <div class="cell"><div class="k">ENTRADAS</div><div class="v green small">{money(summary.income)}</div></div>
          <div class="cell"><div class="k">GASTOS</div><div class="v red small">{money(summary.spent)}</div></div>
          <div class="cell"><div class="k">SUPÉRFLUO</div><div class="v orange small">{money(summary.nonEssential)}</div></div>
        </div>
        {summary.byCat.map(([c, v]) => (
          <div style={{ margin: '5px 0' }}>
            <div class="row small"><span class="grow">{CATEGORY_INFO[c].label}</span><span>{money(v)}</span></div>
            <Bar value={summary.spent ? v / summary.spent : 0} height={5} color="var(--purple)" />
          </div>
        ))}
      </Panel>

      <Panel title="EXTRATO">
        {tx.length === 0 && <Hint>Nenhum lançamento ainda.</Hint>}
        <TxList list={tx.slice(0, shown)} onEdit={setEdit} />
        {tx.length > shown && <Btn full color="var(--muted)" onClick={() => setShown(shown + 40)}>Mostrar mais ({tx.length - shown})</Btn>}
        <Hint>Toque num lançamento para corrigir ou apagar.</Hint>
        {d.archivedTx > 0 && (archived === null
          ? <><Hint>{d.archivedTx} lançamento(s) com mais de 12 meses estão no arquivo histórico. Eles continuam no backup.</Hint><Btn full color="var(--muted)" onClick={() => setArchived(archivedTransactions())}>Ver arquivo histórico</Btn></>
          : <><div class="panel-title" style={{ marginTop: '10px' }}>ARQUIVO HISTÓRICO (só leitura)</div><TxList list={archived.slice(0, 80)} /><Btn full color="var(--muted)" onClick={() => setArchived(null)}>Fechar arquivo</Btn></>)}
      </Panel>

      {wallet && <WalletDialog wallet={wallet} onClose={() => setWallet(null)} />}
      {transfer && <TransferDialog onClose={() => setTransfer(false)} />}
      {register && <RegisterDialog kind={register} onClose={() => setRegister(null)} />}
      {bill && <BillDialog bill={bill} onClose={() => setBill(null)} />}
      {pay && <PayDialog due={pay} onClose={() => setPay(null)} />}
      {invoice && <InvoiceDialog card={invoice} onClose={() => setInvoice(null)} />}
      {budgets && <BudgetDialog onClose={() => setBudgets(false)} />}
      {edit && <EditTxDialog tx={edit} onClose={() => setEdit(null)} />}
    </div>
  )
}

function TxList(p: { list: Transaction[]; onEdit?: (t: Transaction) => void }) {
  const groups = new Map<string, Transaction[]>()
  p.list.forEach(t => groups.set(t.date, [...(groups.get(t.date) ?? []), t]))
  return (
    <>
      {[...groups.entries()].map(([date, items]) => (
        <div>
          <div class="muted small bold" style={{ marginTop: '10px' }}>{dayLabel(date)}</div>
          {items.map(t => {
            const isT = t.transferTo !== null
            const title = t.description || (t.category ? CATEGORY_INFO[t.category].label : t.income ? 'Entrada' : 'Gasto')
            const sub = isT ? `${F.walletName(t.walletId)} → ${F.walletName(t.transferTo)}` : [t.category ? CATEGORY_INFO[t.category].label : '', F.walletName(t.walletId), !t.income && !t.essential ? 'supérfluo' : ''].filter(Boolean).join(' · ')
            return (
              <div class="task" onClick={() => p.onEdit?.(t)}>
                <span>{isT ? '⇄' : t.income ? '↓' : '↑'}</span>
                <div class="grow"><div class="ellipsis">{title}</div><div class="muted tiny">{sub}</div></div>
                <b class={isT ? 'muted' : t.income ? 'green' : 'red'}>{isT ? '' : t.income ? '+' : '−'}{money(t.amount)}</b>
              </div>
            )
          })}
        </div>
      ))}
    </>
  )
}

function DueRow(p: { due: BillDue; onPay: () => void; onEdit?: () => void }) {
  const { due } = p
  const b = due.bill
  const late = !due.paid && due.dueDate < G.today()
  return (
    <div class="task">
      <div class="grow" onClick={p.onEdit}>
        <div class={due.paid ? 'muted' : ''}>{b.name}{b.kind === 'PARCELADA' ? ` (${due.index}/${due.total})` : ''}</div>
        <div class={`tiny ${late ? 'red' : 'muted'}`}>{due.paid ? '✓ pago' : `vence ${shortDateBr(due.dueDate)}`} · {BILL_LABEL[b.kind]}</div>
      </div>
      <b class={due.paid ? 'muted' : ''}>{money(b.amount)}</b>
      {!due.paid && <Btn sm color="var(--green)" onClick={p.onPay}>Pagar</Btn>}
    </div>
  )
}

function WalletDialog(p: { wallet: Wallet; onClose: () => void }) {
  const d = useGame()
  const w = p.wallet
  const isNew = w.id === 0
  const [name, setName] = useState(w.name)
  const [kind, setKind] = useState<WalletKind>(w.kind)
  const credit = kind === 'CREDITO'
  const startBalance = w.kind === 'CREDITO' ? F.creditUsed(w) : w.balance
  const [balance, setBalance] = useState(isNew ? '' : String(startBalance.toFixed(2)).replace('.', ','))
  const [limit, setLimit] = useState(w.limit > 0 ? w.limit.toFixed(2).replace('.', ',') : '')
  const [parent, setParent] = useState<number | null>(w.parentId)
  const [del, setDel] = useState(false)
  const v = balance.trim() === '' ? 0 : F.parseMoney(balance) ?? (/^0+([,.]0*)?$/.test(balance.trim()) ? 0 : null)
  const lim = limit.trim() === '' ? 0 : F.parseMoney(limit)
  const banks = d.wallets.filter(x => x.kind === 'BANCO' && x.id !== w.id)
  const ok = !!name.trim() && v !== null && (!credit || (lim !== null && lim > 0))
  return (
    <Dialog title={isNew ? (credit ? 'Novo cartão de crédito' : 'Nova conta') : w.name} color={credit ? 'var(--purple)' : 'var(--gold)'} onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={!ok} onClick={() => {
        F.saveWallet({ ...w, name: name.trim(), kind, balance: credit ? -(v ?? 0) : v ?? 0, limit: credit ? lim ?? 0 : 0, parentId: kind === 'CAIXINHA' ? parent : null }); p.onClose()
      }}>Salvar</Btn></>}>
      <Field label={credit ? 'Nome (ex.: Nubank crédito, Inter)' : 'Nome (ex.: Nubank, Caixa, Reserva)'} value={name} onInput={setName} />
      <Chips>{WALLET_KINDS.map(k => <Chip label={<><SysIcon name={WALLET_INFO[k].icon} size={15} /> {WALLET_INFO[k].label}</>} on={kind === k} onClick={() => setKind(k)} />)}</Chips>
      {kind === 'CAIXINHA' && banks.length > 0 && <>
        <div class="muted small">Dentro de qual conta?</div>
        <Chips><Chip label="Nenhuma" on={parent === null} onClick={() => setParent(null)} />{banks.map(b => <Chip label={b.name} on={parent === b.id} onClick={() => setParent(b.id)} />)}</Chips>
      </>}
      {credit ? <>
        <MoneyField label="Limite do cartão" value={limit} onInput={setLimit} />
        <MoneyField label="Quanto já está usado (fatura em aberto + parcelas)" value={balance} onInput={setBalance} />
        {lim !== null && lim > 0 && v !== null && <Hint>Disponível: {money(lim - v)}. O cartão não entra no Gold: é limite, não dinheiro seu.</Hint>}
      </> : <>
        <MoneyField label="Saldo atual" value={balance} onInput={setBalance} />
        <Hint>Para corrigir o saldo, edite aqui. Gastos e entradas mudam o saldo sozinhos.</Hint>
      </>}
      {!isNew && <Btn full color="var(--red)" onClick={() => setDel(true)}>{credit ? 'Apagar cartão' : 'Apagar conta'}</Btn>}
      {del && <Confirm title={credit ? 'Apagar cartão?' : 'Apagar conta?'} text="As caixinhas dentro dela também saem. O extrato continua." danger okLabel="Apagar" onOk={() => { F.deleteWallet(w.id); p.onClose() }} onClose={() => setDel(false)} />}
    </Dialog>
  )
}

/** Pagar a fatura = transferir de uma conta para o cartão (libera o limite; não é gasto novo). */
function InvoiceDialog(p: { card: Wallet; onClose: () => void }) {
  const d = useGame()
  const accounts = d.wallets.filter(w => !F.isCredit(w))
  const [from, setFrom] = useState<number | null>(accounts[0]?.id ?? null)
  const [amount, setAmount] = useState(F.creditUsed(p.card).toFixed(2).replace('.', ','))
  const v = F.parseMoney(amount)
  return (
    <Dialog title={`Pagar fatura · ${p.card.name}`} color="var(--green)" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid color="var(--green)" disabled={!v || from === null} onClick={() => { F.transfer(from!, p.card.id, v!); p.onClose() }}>Pagar</Btn></>}>
      <MoneyField label="Valor pago" value={amount} onInput={setAmount} />
      {accounts.length === 0 ? <Hint>Cadastre a conta de onde sai o pagamento.</Hint> : <>
        <div class="muted small">Pago com</div>
        <Chips>{accounts.map(w => <Chip label={<><SysIcon name={WALLET_INFO[w.kind].icon} size={15} /> {w.name}</>} on={from === w.id} onClick={() => setFrom(w.id)} />)}</Chips>
      </>}
      <Hint>Os gastos do cartão já foram contados quando você registrou cada um. Pagar a fatura só tira o dinheiro da conta e libera o limite.</Hint>
    </Dialog>
  )
}

function TransferDialog(p: { onClose: () => void }) {
  const d = useGame()
  const [from, setFrom] = useState<number | null>(d.wallets[0]?.id ?? null)
  const [to, setTo] = useState<number | null>(d.wallets[1]?.id ?? null)
  const [amount, setAmount] = useState('')
  const v = F.parseMoney(amount)
  return (
    <Dialog title="Transferir" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={!v || from === null || to === null || from === to} onClick={() => { F.transfer(from!, to!, v!); p.onClose() }}>Transferir</Btn></>}>
      <div class="muted small">De</div><WalletChips value={from} onChange={setFrom} allowNone={false} />
      <div class="muted small">Para</div><WalletChips value={to} onChange={setTo} allowNone={false} />
      <MoneyField label="Valor" value={amount} onInput={setAmount} />
      <Hint>Transferência não é gasto: o Gold não muda. Guardar numa caixinha: +15 XP.</Hint>
    </Dialog>
  )
}

function RegisterDialog(p: { kind: 'gasto' | 'entrada'; onClose: () => void }) {
  const d = useGame()
  const [amount, setAmount] = useState('')
  const [desc, setDesc] = useState('')
  const [cat, setCat] = useState<ExpenseCategory>('MERCADO')
  const [essential, setEssential] = useState(true)
  const [wallet, setWallet] = useState<number | null>(d.wallets[0]?.id ?? null)
  const v = F.parseMoney(amount)
  const expense = p.kind === 'gasto'
  return (
    <Dialog title={expense ? 'Registrar gasto' : 'Registrar entrada'} color={expense ? 'var(--red)' : 'var(--green)'} onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid color={expense ? 'var(--red)' : 'var(--green)'} disabled={!v} onClick={() => {
        if (expense) F.addExpense(v!, cat, desc, essential, wallet); else F.addIncome(v!, desc, wallet)
        p.onClose()
      }}>Registrar</Btn></>}>
      <MoneyField label="Valor" value={amount} onInput={setAmount} />
      <Field label={expense ? 'Descrição (ex.: mercado do mês)' : 'Descrição (ex.: salário, bico iFood)'} value={desc} onInput={setDesc} />
      {expense && <>
        <div class="muted small">Categoria</div>
        <Chips>{EXPENSE_CATEGORIES.map(c => <Chip label={CATEGORY_INFO[c].label} on={cat === c} onClick={() => { setCat(c); setEssential(CATEGORY_INFO[c].essential) }} />)}</Chips>
        <SwitchRow title="Era necessário?" subtitle="Desligado = supérfluo (dava pra evitar)" on={essential} onChange={setEssential} />
      </>}
      {d.wallets.length > 0 && <><div class="muted small">{expense ? 'Saiu de' : 'Entrou em'}</div><WalletChips value={wallet} onChange={setWallet} /></>}
      {expense && <Hint>Registrar gastos é um hábito: +5 XP (até 5 por dia).</Hint>}
    </Dialog>
  )
}

function EditTxDialog(p: { tx: Transaction; onClose: () => void }) {
  const t = p.tx
  const [amount, setAmount] = useState(t.amount.toFixed(2).replace('.', ','))
  const [desc, setDesc] = useState(t.description)
  const [cat, setCat] = useState<ExpenseCategory | null>(t.category)
  const [essential, setEssential] = useState(t.essential)
  const [wallet, setWallet] = useState<number | null>(t.walletId)
  const [del, setDel] = useState(false)
  const v = F.parseMoney(amount)
  const isT = t.transferTo !== null
  return (
    <Dialog title="Lançamento" onClose={p.onClose}
      actions={<><Btn color="var(--red)" onClick={() => setDel(true)}>Apagar</Btn><Btn solid disabled={!v} onClick={() => { F.editTransaction({ ...t, amount: v!, description: desc, category: cat, essential, walletId: wallet }); p.onClose() }}>Salvar</Btn></>}>
      <div class="muted small">{dayLabel(t.date)}{t.billId !== null ? ' · pagamento de conta' : ''}</div>
      <MoneyField label="Valor" value={amount} onInput={setAmount} />
      <Field label="Descrição" value={desc} onInput={setDesc} />
      {!t.income && !isT && <>
        <Chips>{EXPENSE_CATEGORIES.map(c => <Chip label={CATEGORY_INFO[c].label} on={cat === c} onClick={() => setCat(c)} />)}</Chips>
        <SwitchRow title="Era necessário?" on={essential} onChange={setEssential} />
      </>}
      {!isT && <><div class="muted small">Conta</div><WalletChips value={wallet} onChange={setWallet} /></>}
      <Hint>Corrigir ou apagar ajusta o saldo da conta automaticamente.</Hint>
      {del && <Confirm title="Apagar lançamento?" text={`${money(t.amount)} · ${t.description}`} danger okLabel="Apagar" onOk={() => { F.deleteTransaction(t.id); p.onClose() }} onClose={() => setDel(false)} />}
    </Dialog>
  )
}

/** Escolha de mês: atalhos "Este mês" / "Próximo mês" e setas para qualquer outro. */
function MonthPicker(p: { label: string; value: string; onChange: (m: string) => void }) {
  const cur = thisMonth(), next = addMonths(cur, 1)
  return (
    <div style={{ margin: '8px 0' }}>
      <div class="muted small">{p.label}</div>
      <div class="row" style={{ gap: '6px', margin: '4px 0' }}>
        <button class="icon-btn" aria-label="Voltar um mês" onClick={() => p.onChange(addMonths(p.value, -1))}>‹</button>
        <b class="grow" style={{ textAlign: 'center' }}>{monthLabel(p.value).replace(/^./, c => c.toUpperCase())}</b>
        <button class="icon-btn" aria-label="Avançar um mês" onClick={() => p.onChange(addMonths(p.value, 1))}>›</button>
      </div>
      <Chips>
        <Chip label="Este mês" on={p.value === cur} onClick={() => p.onChange(cur)} />
        <Chip label="Próximo mês" on={p.value === next} onClick={() => p.onChange(next)} />
      </Chips>
    </div>
  )
}

function BillDialog(p: { bill: Bill; onClose: () => void }) {
  const b = p.bill
  const isNew = b.id === 0
  const [name, setName] = useState(b.name)
  const [amount, setAmount] = useState(isNew ? '' : b.amount.toFixed(2).replace('.', ','))
  const [kind, setKind] = useState<BillKind>(b.kind)
  const [dueDay, setDueDay] = useState(b.dueDay)
  const [installments, setInstallments] = useState(Math.max(2, b.installments))
  const [cat, setCat] = useState<ExpenseCategory>(b.category)
  const [startMonth, setStartMonth] = useState(b.startMonth || thisMonth())
  const [walletId, setWalletId] = useState<number | null>(b.walletId)
  const [del, setDel] = useState(false)
  const v = F.parseMoney(amount)
  const cur = thisMonth()
  const day = (ym: string) => `${String(Math.min(dueDay, lengthOfMonth(ym))).padStart(2, '0')}/${ym.substring(5, 7)}/${ym.substring(0, 4)}`
  const last = addMonths(startMonth, installments - 1)
  const index = monthsBetween(startMonth, cur) + 1
  return (
    <Dialog title={isNew ? 'Nova conta a pagar' : b.name} onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={!name.trim() || !v} onClick={() => {
        F.saveBill({ ...b, name: name.trim(), amount: v!, kind, dueDay, installments: kind === 'PARCELADA' ? installments : 1, category: cat, startMonth, walletId }); p.onClose()
      }}>Salvar</Btn></>}>
      <Field label="Nome (ex.: Internet, Celular parcelado)" value={name} onInput={setName} />
      <Chips>{(['FIXA', 'PARCELADA', 'UNICA'] as BillKind[]).map(k => <Chip label={BILL_LABEL[k]} on={kind === k} onClick={() => setKind(k)} />)}</Chips>
      <MoneyField label={kind === 'PARCELADA' ? 'Valor de cada parcela' : 'Valor'} value={amount} onInput={setAmount} />
      {kind === 'PARCELADA' && <Stepper label="Total de parcelas" value={installments} unit="x" min={2} max={72} onChange={setInstallments} />}
      <MonthPicker label={kind === 'PARCELADA' ? 'Mês da 1ª parcela' : kind === 'UNICA' ? 'Mês do pagamento' : 'Começa em'} value={startMonth} onChange={setStartMonth} />
      <Stepper label="Dia do vencimento" value={dueDay} min={1} max={31} onChange={setDueDay} />
      <div class="panel-note small">
        {kind === 'PARCELADA' ? <>
          <div>1ª parcela: <b>{day(startMonth)}</b> · última: <b>{day(last)}</b></div>
          {v && <div class="muted">{installments}x de {money(v)} = {money(v * installments)}</div>}
          <div class="purple">{index < 1 ? `Começa daqui a ${1 - index} mês(es): nada a pagar em ${monthLabel(cur)}.` : index > installments ? 'Todas as parcelas já venceram.' : `Este mês: parcela ${index} de ${installments}.`}</div>
        </> : kind === 'UNICA' ? <div>Vence em <b>{day(startMonth)}</b>.</div>
          : <div>Primeiro vencimento: <b>{day(startMonth)}</b>, depois todo mês.</div>}
      </div>
      <div class="muted small">Categoria</div>
      <Chips>{EXPENSE_CATEGORIES.map(c => <Chip label={CATEGORY_INFO[c].label} on={cat === c} onClick={() => setCat(c)} />)}</Chips>
      <div class="muted small">Pagar normalmente com</div>
      <WalletChips value={walletId} onChange={setWalletId} />
      {!isNew && <><div class="gap" /><Btn full color="var(--red)" onClick={() => setDel(true)}>Apagar conta</Btn></>}
      {del && <Confirm title="Apagar conta a pagar?" text="Os pagamentos já feitos continuam no extrato." danger okLabel="Apagar" onOk={() => { F.deleteBill(b.id); p.onClose() }} onClose={() => setDel(false)} />}
    </Dialog>
  )
}

function PayDialog(p: { due: BillDue; onClose: () => void }) {
  const d = useGame()
  const [amount, setAmount] = useState(p.due.bill.amount.toFixed(2).replace('.', ','))
  const [wallet, setWallet] = useState<number | null>(p.due.bill.walletId ?? d.wallets[0]?.id ?? null)
  const v = F.parseMoney(amount)
  return (
    <Dialog title={`Pagar ${p.due.bill.name}`} color="var(--green)" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid color="var(--green)" disabled={!v} onClick={() => { F.payBill(p.due, v!, wallet); p.onClose() }}>Pagar</Btn></>}>
      <div class="muted small">Vencimento {shortDateBr(p.due.dueDate)}{p.due.total > 0 ? ` · parcela ${p.due.index}/${p.due.total}` : ''}</div>
      <MoneyField label="Valor pago" value={amount} onInput={setAmount} />
      {d.wallets.length > 0 && <><div class="muted small">Pago com</div><WalletChips value={wallet} onChange={setWallet} /></>}
    </Dialog>
  )
}

function BudgetDialog(p: { onClose: () => void }) {
  const d = useGame()
  const [vals, setVals] = useState<Record<string, string>>(() => Object.fromEntries(EXPENSE_CATEGORIES.map(c => [c, d.settings.budgets[c] ? String(d.settings.budgets[c]) : ''])))
  const [limit, setLimit] = useState(d.settings.monthlyNonEssentialLimit ? String(d.settings.monthlyNonEssentialLimit) : '')
  return (
    <Dialog title="Orçamento do mês" onClose={p.onClose}
      actions={<Btn solid onClick={() => {
        EXPENSE_CATEGORIES.forEach(c => F.setBudget(c, Math.round(F.parseMoney(vals[c] ?? '') ?? 0)))
        F.setNonEssentialLimit(Math.round(F.parseMoney(limit) ?? 0))
        p.onClose()
      }}>Salvar</Btn>}>
      {EXPENSE_CATEGORIES.map(c => (
        <div class="row"><span class="grow small">{CATEGORY_INFO[c].label}</span>
          <input class="input" style={{ width: '120px' }} inputMode="numeric" placeholder="sem limite" aria-label={CATEGORY_INFO[c].label} value={vals[c]}
            onInput={e => setVals({ ...vals, [c]: (e.target as HTMLInputElement).value.replace(/\D/g, '') })} />
        </div>
      ))}
      <hr class="sep" />
      <Field label="Limite mensal de supérfluos (R$)" value={limit} inputMode="numeric" onInput={v => setLimit(v.replace(/\D/g, ''))} />
      <Hint>Deixe vazio para não ter limite.</Hint>
    </Dialog>
  )
}
