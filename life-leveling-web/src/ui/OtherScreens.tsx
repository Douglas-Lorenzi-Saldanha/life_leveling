import { useState } from 'preact/hooks'
import * as G from '../game/game'
import * as D from '../game/diet'
import type { Item, ItemCategory, Reward, ShoppingItem } from '../game/models'
import { ITEM_CATEGORIES, ITEM_INFO } from '../game/models'
import { addDays, dayLabel, shortDateBr, todayIso } from '../game/dates'
import { showMoney as money, parseMoney } from '../game/finance'
import { Btn, Chip, Chips, Confirm, DateField, Dialog, Field, Hint, Panel, Stepper, SysIcon, REWARD_ICONS, rewardIcon, useGame } from './components'

// ------------------------------------------------------------------- estudos

export function StudyScreen() {
  const d = useGame()
  const [subject, setSubject] = useState(d.subjects[0] ?? '')
  const [minutes, setMinutes] = useState(25)
  const [questions, setQuestions] = useState(0)
  const [newSubject, setNewSubject] = useState('')
  const [exam, setExam] = useState(false)
  const [showAll, setShowAll] = useState(false)
  const t = todayIso()
  const weekStart = addDays(t, -6)
  const weekMin = d.studySessions.filter(s => s.date >= weekStart).reduce((a, s) => a + s.minutes, 0)
  const total = d.studySessions.reduce((a, s) => a + s.minutes, 0)
  const exams = d.exams.filter(e => !e.done)
  return (
    <div>
      <Panel title="REGISTRAR ESTUDO" right={`semana: ${weekMin} min`}>
        <Chips>{d.subjects.map(s => <Chip label={s} on={subject === s} onClick={() => setSubject(s)} />)}</Chips>
        <div class="row">
          <div class="grow"><Field label="Nova matéria" value={newSubject} onInput={setNewSubject} /></div>
          <Btn sm disabled={!newSubject.trim()} onClick={() => { D.addSubject(newSubject); setSubject(newSubject.trim()); setNewSubject('') }}>+</Btn>
        </div>
        <Stepper label="Tempo" value={minutes} unit="min" min={5} max={240} step={5} onChange={setMinutes} />
        <Stepper label="Questões feitas" value={questions} min={0} max={200} onChange={setQuestions} />
        <Btn full solid disabled={!subject} onClick={() => D.logStudy(subject, minutes, questions)}>Registrar (+{D.studyXp(minutes, questions)} XP)</Btn>
        <Hint>Total: {Math.floor(total / 60)}h {total % 60}min estudadas. Dica: use o timer de foco com a atividade "Estudo".</Hint>
      </Panel>

      <Panel title="PROVAS E ENTREGAS">
        {exams.length === 0 && <Hint>Nenhuma prova ou entrega marcada.</Hint>}
        {exams.map(e => {
          const days = D.daysUntil(e.date)
          return (
            <div class="task">
              <div class="grow"><div>{e.title}</div><div class={`tiny ${days < 0 ? 'red' : days <= 3 ? 'orange' : 'muted'}`}>{e.subject} · {shortDateBr(e.date)} · {days < 0 ? `passou há ${-days} dia(s)` : days === 0 ? 'hoje!' : `em ${days} dia(s)`}</div></div>
              <Btn sm color="var(--green)" onClick={() => D.completeExam(e.id)}>Feito</Btn>
              <button class="icon-btn" onClick={() => D.deleteExam(e.id)} aria-label="Apagar">✕</button>
            </div>
          )
        })}
        <div class="gap" />
        <Btn full onClick={() => setExam(true)}>+ Prova ou entrega</Btn>
      </Panel>

      <Panel title="HISTÓRICO">
        {d.studySessions.slice(0, showAll ? 60 : 8).map(s => (
          <div class="row small" style={{ margin: '4px 0' }}>
            <span class="muted" style={{ width: '84px' }}>{dayLabel(s.date)}</span>
            <span class="grow">{s.subject} · {s.minutes} min{s.questions ? ` · ${s.questions} questões` : ''}</span>
            <button class="icon-btn" onClick={() => D.deleteStudy(s.id)} aria-label="Apagar">✕</button>
          </div>
        ))}
        {d.studySessions.length === 0 && <Hint>Nenhum estudo registrado ainda.</Hint>}
        {d.studySessions.length > 8 && <button class="link" onClick={() => setShowAll(!showAll)}>{showAll ? '▾ Menos' : '▸ Ver mais'}</button>}
      </Panel>
      {exam && <ExamDialog onClose={() => setExam(false)} />}
    </div>
  )
}

function ExamDialog(p: { onClose: () => void }) {
  const d = useGame()
  const [subject, setSubject] = useState(d.subjects[0] ?? '')
  const [title, setTitle] = useState('')
  const [date, setDate] = useState<string | null>(null)
  return (
    <Dialog title="Prova ou entrega" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={!title.trim() || !date} onClick={() => { D.addExam(subject, title, date!); p.onClose() }}>Salvar</Btn></>}>
      <Chips>{d.subjects.map(s => <Chip label={s} on={subject === s} onClick={() => setSubject(s)} />)}</Chips>
      <Field label="O quê? (ex.: Prova de redes)" value={title} onInput={setTitle} />
      <DateField label="Data" iso={date} onChange={iso => setDate(iso)} />
      <Hint>Concluir: +50 XP.</Hint>
    </Dialog>
  )
}

// ---------------------------------------------------------------- inventário

export function InventoryScreen() {
  const d = useGame()
  const [cat, setCat] = useState<ItemCategory | null>(null)
  const [editing, setEditing] = useState<Item | null>(null)
  const [discard, setDiscard] = useState<Item | null>(null)
  const [shopEdit, setShopEdit] = useState<ShoppingItem | null>(null)
  const [buying, setBuying] = useState<ShoppingItem | null>(null)
  const expiring = D.expiringItems(3, d)
  const items = d.items.filter(i => cat === null || i.category === cat)
  const total = d.items.reduce((a, i) => a + i.value * i.quantity, 0)
  return (
    <div>
      {expiring.length > 0 && (
        <Panel title="VALIDADE" accent="var(--red)">
          {expiring.map(i => {
            const days = D.daysToExpiry(i)!
            return (
              <div class="task">
                <SysIcon name={days < 0 ? 'caveira' : 'alerta'} frame={false} size={22} color={days < 0 ? 'var(--red)' : 'var(--orange)'} />
                <div class="grow"><div class={days < 0 ? 'red bold' : 'orange'}>{i.name}</div><div class="tiny muted">{days < 0 ? `VENCIDO há ${-days} dia(s). Não coma.` : days === 0 ? 'vence hoje' : `vence em ${days} dia(s)`}</div></div>
                <Btn sm color="var(--red)" onClick={() => setDiscard(i)}>Jogar fora</Btn>
              </div>
            )
          })}
        </Panel>
      )}
      <Panel title="LISTA DE COMPRAS" accent="var(--gold)" right={d.shopping.length ? `${d.shopping.length} item(ns)` : undefined}>
        {d.shopping.length === 0 && <Hint>Anote o que precisa comprar. Quando comprar, toque em ✓ e o item vai para o inventário. Alimento que acaba entra aqui sozinho.</Hint>}
        {d.shopping.map(s => (
          <div class="task">
            <div class="grow" onClick={() => setShopEdit(s)} style={{ cursor: 'pointer' }}>
              <div>{s.quantity}× {s.name}</div>
              <div class="muted small">{[ITEM_INFO[s.category].label, s.notes].filter(Boolean).join(' · ')}</div>
            </div>
            <Btn sm color="var(--green)" onClick={() => (s.category === 'ALIMENTOS' ? setBuying(s) : D.buyShopping(s.id))} aria-label={`Comprei ${s.name}`}>✓ Comprei</Btn>
          </div>
        ))}
        <Btn full sm color="var(--gold)" onClick={() => setShopEdit({ id: 0, name: '', category: 'ALIMENTOS', quantity: 1, notes: '', addedAt: '' })}>+ Adicionar à lista</Btn>
      </Panel>
      <Panel title="INVENTÁRIO" right={`${d.items.length} itens · ${money(total)}`}>
        <Chips>
          <Chip label="Tudo" on={cat === null} onClick={() => setCat(null)} />
          {ITEM_CATEGORIES.filter(c => d.items.some(i => i.category === c)).map(c => <Chip label={<><SysIcon name={ITEM_INFO[c].icon} frame={false} size={15} /> {ITEM_INFO[c].label}</>} on={cat === c} onClick={() => setCat(c)} />)}
        </Chips>
        <div class="slots">
          {items.map(i => {
            const days = D.daysToExpiry(i)
            return (
              <div class={`slot${days !== null && days < 0 ? ' bad' : days !== null && days <= 3 ? ' warn' : ''}`} onClick={() => setEditing(i)}>
                <span class="g">{days !== null && days < 0
                  ? <SysIcon name="caveira" frame={false} size={26} color="var(--red)" label="Vencido" />
                  : <SysIcon name={ITEM_INFO[i.category].icon} frame={false} size={26} color={days !== null && days <= 3 ? 'var(--orange)' : undefined} label={ITEM_INFO[i.category].label} />}</span>
                <span class="n">{i.name}</span>
                {i.quantity > 1 && <span class="q">x{i.quantity}</span>}
              </div>
            )
          })}
          <div class="slot" onClick={() => setEditing({ id: 0, name: '', category: cat ?? 'OUTROS', quantity: 1, value: 0, location: '', notes: '', addedAt: '', expiry: null, kcal: 0, protein: 0 })}>
            <span class="g blue">+</span><span class="n muted">Novo</span>
          </div>
        </div>
        <Hint>Catalogar um item: +3 XP (até 10 por dia). Alimentos com validade ficam vermelhos quando vencem.</Hint>
      </Panel>
      {editing && <ItemDialog item={editing} onClose={() => setEditing(null)} onDiscard={() => { setDiscard(editing); setEditing(null) }} />}
      {shopEdit && <ShoppingDialog s={shopEdit} onClose={() => setShopEdit(null)} />}
      {buying && <BuyDialog s={buying} onClose={() => setBuying(null)} />}
      {discard && <Confirm title="Jogar fora?" text={`${discard.name}${D.isExpired(discard) ? ' (vencido)' : ''} sai do inventário.`} okLabel="Jogar fora" danger onOk={() => D.discardItem(discard.id)} onClose={() => setDiscard(null)} />}
    </div>
  )
}

function ShoppingDialog(p: { s: ShoppingItem; onClose: () => void }) {
  const s = p.s
  const isNew = s.id === 0
  const [name, setName] = useState(s.name)
  const [category, setCategory] = useState<ItemCategory>(s.category)
  const [quantity, setQuantity] = useState(s.quantity)
  const [notes, setNotes] = useState(s.notes)
  return (
    <Dialog title={isNew ? 'Adicionar à lista' : 'Editar item da lista'} color="var(--gold)" onClose={p.onClose}
      actions={<>
        {!isNew && <Btn color="var(--red)" onClick={() => { D.deleteShopping(s.id); p.onClose() }}>Tirar da lista</Btn>}
        <Btn solid disabled={!name.trim()} onClick={() => { D.saveShopping({ ...s, name, category, quantity, notes }); p.onClose() }}>{isNew ? 'Adicionar' : 'Salvar'}</Btn>
      </>}>
      <Field label="O que comprar?" value={name} onInput={setName} autoFocus />
      <div class="muted small">Categoria (no inventário)</div>
      <Chips>{ITEM_CATEGORIES.map(c => <Chip label={<><SysIcon name={ITEM_INFO[c].icon} frame={false} size={15} /> {ITEM_INFO[c].label}</>} on={category === c} onClick={() => setCategory(c)} />)}</Chips>
      <Stepper label="Quantidade" value={quantity} min={1} max={999} onChange={setQuantity} />
      <Field label="Observação (marca, tamanho...)" value={notes} onInput={setNotes} />
    </Dialog>
  )
}

/** Comprou um alimento: pergunta a validade (opcional) antes de ir para o inventário. */
function BuyDialog(p: { s: ShoppingItem; onClose: () => void }) {
  const [expiry, setExpiry] = useState<string | null>(null)
  const [ok, setOk] = useState(true)
  const [key, setKey] = useState(0)
  const t = todayIso()
  return (
    <Dialog title={`Comprei: ${p.s.name}`} color="var(--green)" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={!ok} onClick={() => { D.buyShopping(p.s.id, expiry); p.onClose() }}>Pôr no inventário</Btn></>}>
      <DateField key={key} label="Validade (opcional)" iso={expiry} onChange={(iso, good) => { setExpiry(iso); setOk(good) }} />
      <Chips>{([['3 dias', 3], ['1 semana', 7], ['1 mês', 30], ['3 meses', 90]] as [string, number][]).map(([l, n]) => <Chip label={l} on={expiry === addDays(t, n)} onClick={() => { setExpiry(addDays(t, n)); setOk(true); setKey(key + 1) }} />)}</Chips>
      <Hint>Vai para o inventário ({p.s.quantity}×). Se já tiver {p.s.name}, soma na quantidade.</Hint>
    </Dialog>
  )
}

function ItemDialog(p: { item: Item; onClose: () => void; onDiscard: () => void }) {
  const it = p.item
  const isNew = it.id === 0
  const [name, setName] = useState(it.name)
  const [category, setCategory] = useState<ItemCategory>(it.category)
  const [quantity, setQuantity] = useState(it.quantity)
  const [value, setValue] = useState(it.value ? it.value.toFixed(2).replace('.', ',') : '')
  const [location, setLocation] = useState(it.location)
  const [notes, setNotes] = useState(it.notes)
  const [expiry, setExpiry] = useState<string | null>(it.expiry)
  const [expiryOk, setExpiryOk] = useState(true)
  const [key, setKey] = useState(0)
  const [del, setDel] = useState(false)
  const [kcal, setKcal] = useState(it.kcal ? String(it.kcal) : '')
  const [protein, setProtein] = useState(it.protein ? String(it.protein) : '')
  const food = category === 'ALIMENTOS'
  const t = todayIso()
  return (
    <Dialog title={isNew ? 'Novo item' : it.name} onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={!name.trim() || !expiryOk} onClick={() => {
        D.saveItem({ ...it, name: name.trim(), category, quantity, value: parseMoney(value) ?? 0, location: location.trim(), notes: notes.trim(), expiry,
          kcal: food ? Number(kcal) || 0 : 0, protein: food ? Number(protein) || 0 : 0 }); p.onClose()
      }}>Salvar</Btn></>}>
      <Field label="Nome" value={name} onInput={setName} />
      <Chips>{ITEM_CATEGORIES.map(c => <Chip label={<><SysIcon name={ITEM_INFO[c].icon} frame={false} size={15} /> {ITEM_INFO[c].label}</>} on={category === c} onClick={() => setCategory(c)} />)}</Chips>
      <Stepper label="Quantidade" value={quantity} min={1} max={999} onChange={setQuantity} />
      {(category === 'ALIMENTOS' || expiry) && <>
        <DateField key={key} label="Validade" iso={expiry} onChange={(iso, ok) => { setExpiry(iso); setExpiryOk(ok) }} />
        <Chips>
          {([['3 dias', 3], ['1 semana', 7], ['1 mês', 30], ['6 meses', 180]] as [string, number][]).map(([l, n]) => <Chip label={l} on={expiry === addDays(t, n)} onClick={() => { setExpiry(addDays(t, n)); setExpiryOk(true); setKey(key + 1) }} />)}
          <Chip label="Sem validade" on={expiry === null} onClick={() => { setExpiry(null); setExpiryOk(true); setKey(key + 1) }} />
        </Chips>
      </>}
      {food && <>
        <div class="row">
          <div class="grow"><Field label="kcal (1 porção)" value={kcal} inputMode="numeric" onInput={v => setKcal(v.replace(/[^\d]/g, '').slice(0, 4))} /></div>
          <div class="grow"><Field label="Proteína (g)" value={protein} inputMode="numeric" onInput={v => setProtein(v.replace(/[^\d]/g, '').slice(0, 3))} /></div>
        </div>
        <Hint>Opcional. Na Dieta, ao usar este item numa refeição, as calorias vêm sozinhas.</Hint>
      </>}
      <Field label="Valor de cada (R$, opcional)" value={value} inputMode="decimal" onInput={v => setValue(v.replace(/[^\d,.]/g, ''))} />
      <Field label="Onde está guardado" value={location} onInput={setLocation} />
      <Field label="Anotação" value={notes} onInput={setNotes} />
      {!isNew && <div class="row">
        <div class="grow"><Btn full color="var(--green)" onClick={() => { D.consumeItem(it.id); p.onClose() }}>Consumi 1</Btn></div>
        <div class="grow"><Btn full color="var(--red)" onClick={p.onDiscard}>Jogar fora</Btn></div>
      </div>}
      {!isNew && <Btn full color="var(--gold)" onClick={() => D.addToShopping(it)}>🛒 Pôr na lista de compras</Btn>}
      {!isNew && <button class="link" onClick={() => setDel(true)}>Apagar do inventário (sem registrar)</button>}
      {del && <Confirm title="Apagar item?" text={it.name} danger okLabel="Apagar" onOk={() => { D.deleteItem(it.id); p.onClose() }} onClose={() => setDel(false)} />}
    </Dialog>
  )
}

// ---------------------------------------------------------------------- loja

export function ShopScreen() {
  const d = useGame()
  const [editing, setEditing] = useState<Reward | null>(null)
  const [buy, setBuy] = useState<Reward | null>(null)
  return (
    <div>
      <Panel title="LOJA DO SISTEMA" accent="var(--purple)" right={<><SysIcon name="cristal" size={15} glow="var(--purple)" /> {d.crystals}</>}>
        <Hint>Cristais vêm do XP (1 a cada 5 XP). Troque por recompensas reais, sem culpa: você mereceu.</Hint>
        {d.rewards.map(r => (
          <div class="task">
            <SysIcon name={rewardIcon(r.glyph)} size={28} glow="var(--purple)" />
            <div class="grow"><div>{r.name}</div><div class="purple small"><SysIcon name="cristal" size={13} glow="var(--purple)" /> {r.cost}</div></div>
            <Btn sm color="var(--purple)" disabled={d.crystals < r.cost} onClick={() => setBuy(r)}>Comprar</Btn>
            <button class="icon-btn" onClick={() => setEditing(r)} aria-label="Editar">✎</button>
          </div>
        ))}
        <div class="gap" />
        <Btn full color="var(--purple)" onClick={() => setEditing({ id: 0, name: '', cost: 50, glyph: 'presente' })}>+ Recompensa</Btn>
      </Panel>
      <Panel title="ESCUDO DE SEQUÊNCIA" right={<><SysIcon name="escudo" size={15} /> {d.streakShields}/{G.MAX_SHIELDS}</>}>
        <Hint>Se você falhar um dia da Missão Diária, o escudo é usado sozinho e a sequência continua. Você ganha 1 a cada 7 dias seguidos.</Hint>
        <Btn full disabled={d.streakShields >= G.MAX_SHIELDS} onClick={G.buyShield}>Comprar escudo (<SysIcon name="cristal" size={14} glow="var(--purple)" /> {G.SHIELD_COST})</Btn>
      </Panel>
      {editing && <RewardDialog reward={editing} onClose={() => setEditing(null)} />}
      {buy && <Confirm title={buy.name} text={`Gastar ${buy.cost} 💎?`} okLabel="Comprar" onOk={() => G.buyReward(buy.id)} onClose={() => setBuy(null)} />}
    </div>
  )
}


function RewardDialog(p: { reward: Reward; onClose: () => void }) {
  const [name, setName] = useState(p.reward.name)
  const [cost, setCost] = useState(p.reward.cost)
  const [glyph, setGlyph] = useState(p.reward.glyph)
  const isNew = p.reward.id === 0
  return (
    <Dialog title={isNew ? 'Nova recompensa' : 'Editar recompensa'} color="var(--purple)" onClose={p.onClose}
      actions={<>
        {!isNew && <Btn color="var(--red)" onClick={() => { G.deleteReward(p.reward.id); p.onClose() }}>Apagar</Btn>}
        {!isNew && <Btn onClick={() => { G.duplicateReward(p.reward.id); p.onClose() }}>Duplicar</Btn>}
        <Btn solid color="var(--purple)" disabled={!name.trim()} onClick={() => { G.saveReward({ ...p.reward, name: name.trim(), cost, glyph }); p.onClose() }}>Salvar</Btn>
      </>}>
      <Field label="Recompensa (ex.: 1 episódio de série)" value={name} onInput={setName} />
      <Stepper label="Preço" value={cost} unit="💎" min={5} max={2000} step={5} onChange={setCost} />
      <Chips>{REWARD_ICONS.map(g => <Chip label={<SysIcon name={g} size={20} />} on={rewardIcon(glyph) === g} onClick={() => setGlyph(g)} />)}</Chips>
    </Dialog>
  )
}
