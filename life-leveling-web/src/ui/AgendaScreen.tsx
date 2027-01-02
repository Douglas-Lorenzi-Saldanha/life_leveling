// Agenda do dia e Modo Raid. Mesma tela do Android (AgendaScreen.kt).
import { useState } from 'preact/hooks'
import * as G from '../game/game'
import * as AG from '../game/agenda'
import type { AgendaEntry } from '../game/agenda'
import type { Appointment, FixedBlock, Quest } from '../game/models'
import { addDays, addMonths, isoWeekday } from '../game/dates'
import type { GameData } from '../game/models'
import { Bar, Btn, Chip, Chips, Confirm, DateField, Dialog, Field, Hint, Panel, Stepper, TimeField, useGame } from './components'

/** Modelos de horário fixo (genéricos; o Jogador ajusta os horários dele). */
const FIXED_MODELS: FixedBlock[] = [
  { id: 0, name: 'Sono', start: '23:00', end: '07:00', weekdays: [], kind: 'SONO' },
  { id: 0, name: 'Trabalho', start: '08:00', end: '18:00', weekdays: [1, 2, 3, 4, 5], kind: 'TRABALHO' },
  { id: 0, name: 'Trajeto', start: '07:00', end: '08:00', weekdays: [1, 2, 3, 4, 5], kind: 'TRAJETO' },
  { id: 0, name: 'Almoço', start: '12:00', end: '13:00', weekdays: [], kind: 'REFEICAO' }
]

function dayLabel(date: string, today: string) {
  const wd = G.WEEKDAY_SHORT[(Number(new Date(date + 'T12:00:00').getDay()) + 6) % 7].toLowerCase()
  const dm = `${date.slice(8, 10)}/${date.slice(5, 7)}`
  return date === today ? `Hoje · ${wd} ${dm}` : date === addDays(today, 1) ? `Amanhã · ${wd} ${dm}` : `${wd} ${dm}`
}

export function AgendaScreen() {
  const d = useGame()
  const now = AG.AgendaClock.now()
  const today = AG.isoOf(now)
  const [day, setDay] = useState(today)
  const [editAppt, setEditAppt] = useState<Appointment | null>(null)
  const [editBlock, setEditBlock] = useState<FixedBlock | null>(null)
  const [timeFor, setTimeFor] = useState<number | null>(null)
  const [askAbandon, setAskAbandon] = useState(false)
  const [view, setView] = useState<'DIA' | 'SEMANA' | 'MES'>('DIA')
  const isToday = day === today
  const off = AG.isDayOff(day, d)
  const wd = isoWeekday(day) ?? 1
  const weekStart = addDays(day, -(wd - 1))
  const dm = (iso: string) => `${iso.slice(8, 10)}/${iso.slice(5, 7)}`
  const monthTitle = () => {
    const s = new Date(day + 'T12:00:00').toLocaleDateString('pt-BR', { month: 'long', year: 'numeric' })
    return s.charAt(0).toUpperCase() + s.slice(1)
  }
  const step = (n: number) => setDay(view === 'SEMANA' ? addDays(day, 7 * n) : view === 'MES' ? `${addMonths(day.slice(0, 7), n)}-01` : addDays(day, n))
  const open = (iso: string) => { setDay(iso); setView('DIA') }
  const nowMin = now.getHours() * 60 + now.getMinutes()
  const entries = AG.agendaFor(d, day, now)
  const raid = AG.raidToday(d)
  const targets = entries.filter(e => e.kind !== 'FIXO' && !e.done && e.start >= 0 && e.start + AG.RAID_TOLERANCE >= nowMin).length
  const timeQuest = timeFor !== null ? d.quests.find(q => q.id === timeFor) : undefined

  return (
    <div>
      <Chips>{([['DIA', 'Dia'], ['SEMANA', 'Semana'], ['MES', 'Mês']] as const).map(([k, l]) => <Chip label={l} on={view === k} onClick={() => setView(k)} />)}</Chips>
      <div class="row">
        <Btn sm onClick={() => step(-1)} aria-label="Anterior">◀</Btn>
        <div class="grow center bold">{view === 'SEMANA' ? `Semana de ${dm(weekStart)} a ${dm(addDays(weekStart, 6))}` : view === 'MES' ? monthTitle() : dayLabel(day, today)}</div>
        <Btn sm onClick={() => step(1)} aria-label="Próximo">▶</Btn>
      </div>
      {!isToday && <Btn full sm onClick={() => setDay(today)}>Voltar para hoje</Btn>}
      <div class="gap" />

      {view === 'SEMANA' && <WeekView d={d} start={weekStart} now={now} today={today} onOpen={open} />}
      {view === 'MES' && <MonthView d={d} day={day} now={now} today={today} onOpen={open} />}

      {view === 'DIA' && (off || day >= today) && (
        <Panel title={off ? '🏖 FOLGA' : 'FOLGA'} accent="var(--green)">
          <Hint>{off ? 'Dia de folga: a Missão Diária não cobra penalidade e a sequência continua. Sem Modo Raid neste dia.'
            : `Vai precisar de um dia livre? Marque folga: a Missão Diária não cobra penalidade e a sequência continua. Até ${AG.DAY_OFFS_PER_MONTH} por mês (${AG.dayOffsInMonth(day.slice(0, 7), d)} usadas neste mês).`}</Hint>
          {day >= today && <Btn full sm solid={!off} color="var(--green)" onClick={() => AG.toggleDayOff(day)}>{off ? 'Desmarcar folga' : '🏖 Marcar folga neste dia'}</Btn>}
        </Panel>
      )}

      {view === 'DIA' && isToday && !off && (
        <Panel title="MODO RAID" accent="var(--red)">
          {!raid ? <>
            <Hint>Siga a agenda de hoje à risca. Cada item feito até {AG.RAID_TOLERANCE} min do horário dá +50% de XP. Item que passar do horário sem ser feito: -{AG.RAID_MISS_HP} HP. Fechou tudo no horário: bônus de Raid completa.</Hint>
            <Btn full solid color="var(--red)" disabled={targets === 0} onClick={() => AG.startRaid()}>{targets > 0 ? `⚔ Iniciar Raid (${targets} alvos)` : '⚔ Iniciar Raid'}</Btn>
            {targets === 0 && <Hint>Nada para fazer hoje ainda. Adicione quests ou compromissos.</Hint>}
          </> : <RaidPanel raid={raid} wins={d.raidWins} onAbandon={() => setAskAbandon(true)} />}
        </Panel>
      )}

      {view === 'DIA' && <Panel title="AGENDA">
        {d.fixedBlocks.length === 0 && <Hint>Cadastre seus horários fixos (sono, trabalho, trajeto) lá embaixo. Assim a Agenda sugere as quests só nos horários livres.</Hint>}
        {entries.length === 0 && <Hint>Nada marcado para este dia.</Hint>}
        {entries.map(e => <AgendaRow e={e} isToday={isToday} nowMin={nowMin}
          onTime={() => setTimeFor(e.refId)} onAppt={() => setEditAppt(d.appointments.find(a => a.id === e.refId) ?? null)} />)}
        {entries.some(e => e.suggested) && <Hint>"sugestão": horário livre escolhido pela Agenda. Toque em ⏰ para marcar o seu.</Hint>}
        <Btn full sm onClick={() => setEditAppt({ id: 0, date: day, time: '', title: '', minutes: 60, note: '', done: false })}>+ Compromisso</Btn>
      </Panel>}

      <Panel title="HORÁRIOS FIXOS" accent="var(--purple)">
        <Hint>Sua rotina que não muda: sono, trabalho, trajeto, refeições. A Agenda não sugere quests por cima deles.</Hint>
        {d.fixedBlocks.map(b => (
          <div class="task">
            <div class="grow"><div>{b.name}</div><div class="muted small">{b.start}–{b.end} · {G.weekdaysLabel(b.weekdays)} · {AG.fixedKindLabel(b.kind)}</div></div>
            <button class="icon-btn" onClick={() => setEditBlock(b)} aria-label={`Editar ${b.name}`}>⋯</button>
          </div>
        ))}
        <div class="muted small">Modelos</div>
        <Chips>{FIXED_MODELS.map(m => <Chip label={`${m.name} ${m.start}–${m.end}`} on={false} color="var(--purple)" onClick={() => setEditBlock(m)} />)}</Chips>
        <Btn full sm color="var(--purple)" onClick={() => setEditBlock({ id: 0, name: '', start: '', end: '', weekdays: [], kind: 'OUTRO' })}>+ Horário fixo</Btn>
      </Panel>

      {editAppt && <AppointmentDialog a={editAppt} onClose={() => setEditAppt(null)} />}
      {editBlock && <FixedBlockDialog b={editBlock} onClose={() => setEditBlock(null)} />}
      {timeQuest && <QuestTimeDialog q={timeQuest} entry={entries.find(e => e.key === `Q${timeQuest.id}`)} onClose={() => setTimeFor(null)} />}
      {askAbandon && <Confirm title="Desistir do raid?" text={`O que ainda falta conta como perdido: -${AG.RAID_MISS_HP} HP por item.`} danger okLabel="Desistir"
        onOk={() => { AG.abandonRaid(); setAskAbandon(false) }} onClose={() => setAskAbandon(false)} />}
    </div>
  )
}

/** Semana de segunda a domingo: os itens de cada dia (sem os horários fixos). Tocar no dia abre a visão Dia. */
function WeekView(p: { d: GameData; start: string; now: Date; today: string; onOpen: (iso: string) => void }) {
  return (
    <Panel title="SEMANA">
      {G.WEEKDAY_SHORT.map((w, i) => {
        const date = addDays(p.start, i)
        const items = AG.agendaFor(p.d, date, p.now).filter(e => e.kind !== 'FIXO')
        const off = AG.isDayOff(date, p.d)
        return (
          <div class="week-day" onClick={() => p.onOpen(date)} role="button" aria-label={`Abrir ${w} ${date.slice(8, 10)}/${date.slice(5, 7)}`}>
            <div class="row">
              <div class={`grow bold ${date === p.today ? 'blue' : ''}`}>{w} {date.slice(8, 10)}/{date.slice(5, 7)}</div>
              {off && <span class="green small">🏖 folga</span>}
              <span class="muted small">{items.length} ›</span>
            </div>
            {items.slice(0, 4).map(e => <div class={`small ${e.kind === 'COMPROMISSO' ? 'gold' : e.done ? 'muted' : ''}`}>{e.start < 0 ? '--:--' : AG.fmtMin(e.start)}  {e.done ? '✓ ' : ''}{e.title}</div>)}
            {items.length > 4 && <div class="muted small">+ {items.length - 4} item(ns)</div>}
            {items.length === 0 && <div class="muted small">Nada marcado</div>}
          </div>
        )
      })}
    </Panel>
  )
}

/** Calendário do mês: ● dourado = compromisso, ● azul = quest com data (não diária), 🏖 = folga. Tocar no dia abre a visão Dia. */
function MonthView(p: { d: GameData; day: string; now: Date; today: string; onOpen: (iso: string) => void }) {
  const first = p.day.slice(0, 8) + '01'
  const lead = (isoWeekday(first) ?? 1) - 1
  const [y, m] = first.split('-').map(Number)
  const days = new Date(y, m, 0).getDate()
  const cells = Array.from({ length: Math.ceil((lead + days) / 7) * 7 }, (_, i) => i - lead + 1)
  return (
    <Panel title="MÊS">
      <div class="month-grid">
        {G.WEEKDAY_SHORT.map(w => <div class="muted tiny center">{w}</div>)}
        {cells.map(n => {
          if (n < 1 || n > days) return <div />
          const date = `${first.slice(0, 8)}${String(n).padStart(2, '0')}`
          const items = AG.agendaFor(p.d, date, p.now).filter(e => e.kind !== 'FIXO')
          const appts = items.filter(e => e.kind === 'COMPROMISSO').length
          const quests = items.filter(e => e.kind === 'QUEST' && !p.d.quests.find(q => q.id === e.refId)?.daily).length
          const off = AG.isDayOff(date, p.d)
          return (
            <button class={`month-cell${date === p.today ? ' today' : ''}`} onClick={() => p.onOpen(date)}
              aria-label={`Dia ${n}: ${appts} compromisso(s), ${quests} quest(s)${off ? ', folga' : ''}`}>
              <span>{n}</span>
              <span class="tiny">{off ? '🏖' : ''}{appts > 0 && <b class="gold">●</b>}{quests > 0 && <b class="blue">●</b>}</span>
            </button>
          )
        })}
      </div>
      <Hint><b class="gold">●</b> compromisso · <b class="blue">●</b> quest com data (as diárias ficam no Dia e na Semana) · 🏖 folga. Toque num dia para abrir.</Hint>
    </Panel>
  )
}

function RaidPanel(p: { raid: NonNullable<ReturnType<typeof AG.raidToday>>; wins: number; onAbandon: () => void }) {
  const r = p.raid
  const ok = r.items.filter(i => i.status === 'FEITO').length
  const left = r.items.filter(i => i.status === 'PENDENTE').length
  const full = r.finished && ok === r.items.length
  const icon: Record<string, [string, string]> = { FEITO: ['✓', 'green'], FORA: ['◐', 'gold'], PERDIDO: ['✕', 'red'], PENDENTE: ['○', ''] }
  return <>
    <div class={`bold ${full ? 'gold' : 'red'}`}>
      {r.finished ? (full ? `⚔ RAID COMPLETA! +${r.bonusXp} XP de bônus.` : `Raid encerrado: ${ok} de ${r.items.length} no horário.`)
        : `⚔ Raid em andamento: ${ok} de ${r.items.length} no horário · faltam ${left}`}
    </div>
    <Bar value={ok / Math.max(1, r.items.length)} color="var(--red)" height={6} />
    {r.items.map(i => <div class={`small ${icon[i.status]?.[1] ?? ''}`}>{icon[i.status]?.[0] ?? '○'} {i.time}  {i.title}</div>)}
    {!r.finished ? <>
      <Hint>✓ no horário · ◐ fora do horário (sem bônus) · ✕ perdido (-{AG.RAID_MISS_HP} HP)</Hint>
      <Btn full sm color="var(--muted)" onClick={p.onAbandon}>Desistir do raid</Btn>
    </> : <Hint>Amanhã tem outro raid. Raids completos: {p.wins}.</Hint>}
  </>
}

function AgendaRow(p: { e: AgendaEntry; isToday: boolean; nowMin: number; onTime: () => void; onAppt: () => void }) {
  const e = p.e
  const past = p.isToday && e.end >= 0 && e.end < p.nowMin
  const color = e.done ? 'muted' : e.kind === 'FIXO' ? 'purple' : e.kind === 'COMPROMISSO' ? 'gold' : ''
  const sub = e.kind === 'FIXO' ? `${AG.fixedKindLabel(e.fixedKind)} · até ${AG.fmtMin(e.end % 1440)}`
    : e.kind === 'COMPROMISSO' ? `Compromisso · até ${AG.fmtMin(e.end % 1440)}`
      : e.start < 0 ? 'Quest · sem horário livre hoje' : `Quest${e.suggested ? ' · sugestão' : ''}`
  return (
    <div class="task agenda-row">
      <div class={`bold small mono ${e.kind === 'FIXO' ? 'purple' : 'blue'}`} style={{ width: '46px' }}>{e.start < 0 ? '--:--' : AG.fmtMin(e.start)}</div>
      <div class="grow">
        <div class={past && !e.done && e.kind !== 'FIXO' ? 'red' : color} style={e.done ? { textDecoration: 'line-through' } : undefined}>{e.done ? '✓ ' : ''}{e.title}</div>
        <div class="muted small">{sub}</div>
      </div>
      {e.kind === 'QUEST' && <>
        <button class="icon-btn" onClick={p.onTime} aria-label={`Horário de ${e.title}`}>⏰</button>
        {p.isToday && !e.done && <Btn sm color="var(--green)" onClick={() => G.completeQuest(e.refId)} aria-label={`Concluir ${e.title}`}>✓</Btn>}
      </>}
      {e.kind === 'COMPROMISSO' && <>
        <button class="icon-btn" onClick={p.onAppt} aria-label={`Editar ${e.title}`}>⋯</button>
        {p.isToday && !e.done && <Btn sm color="var(--green)" onClick={() => AG.completeAppointment(e.refId)} aria-label={`Concluir ${e.title}`}>✓</Btn>}
      </>}
    </div>
  )
}

function QuestTimeDialog(p: { q: Quest; entry?: AgendaEntry; onClose: () => void }) {
  const initial = p.q.time || (p.entry && p.entry.start >= 0 ? AG.fmtMin(p.entry.start) : '')
  const [time, setTime] = useState(initial)
  return (
    <Dialog title={`Horário: ${p.q.title}`} onClose={p.onClose}
      actions={<>
        {p.q.time && <Btn color="var(--red)" onClick={() => { G.editQuest({ ...p.q, time: '' }); p.onClose() }}>Tirar horário</Btn>}
        <Btn solid disabled={!time} onClick={() => { G.editQuest({ ...p.q, time }); p.onClose() }}>Salvar</Btn>
      </>}>
      <TimeField label="Horário" value={initial} onChange={t => setTime(t)} />
      <Hint>Fica marcado na quest e aparece na Agenda todo dia em que ela valer.</Hint>
    </Dialog>
  )
}

function AppointmentDialog(p: { a: Appointment; onClose: () => void }) {
  const a = p.a
  const isNew = a.id === 0
  const [title, setTitle] = useState(a.title)
  const [date, setDate] = useState<string | null>(a.date || null)
  const [time, setTime] = useState(a.time)
  const [minutes, setMinutes] = useState(a.minutes)
  const [note, setNote] = useState(a.note)
  return (
    <Dialog title={isNew ? 'Novo compromisso' : 'Editar compromisso'} color="var(--gold)" onClose={p.onClose}
      actions={<>
        {!isNew && <Btn color="var(--red)" onClick={() => { AG.deleteAppointment(a.id); p.onClose() }}>Apagar</Btn>}
        <Btn solid disabled={!title.trim() || !date || !time} onClick={() => { AG.saveAppointment({ ...a, title, date: date!, time, minutes, note }); p.onClose() }}>Salvar</Btn>
      </>}>
      <Field label="O quê? (ex.: dentista, reunião)" value={title} onInput={setTitle} autoFocus />
      <DateField label="Dia" iso={date} onChange={(iso, ok) => setDate(ok ? iso : null)} />
      <TimeField label="Horário" value={time} onChange={t => setTime(t)} />
      <Stepper label="Duração" value={minutes} unit="min" min={15} max={480} step={15} onChange={setMinutes} />
      <Field label="Observação (opcional)" value={note} onInput={setNote} />
      <Hint>Cumprir um compromisso dá XP de Disciplina. No Modo Raid, conta como alvo.</Hint>
    </Dialog>
  )
}

function FixedBlockDialog(p: { b: FixedBlock; onClose: () => void }) {
  const b = p.b
  const isNew = b.id === 0
  const [name, setName] = useState(b.name)
  const [start, setStart] = useState(b.start)
  const [end, setEnd] = useState(b.end)
  const [weekdays, setWeekdays] = useState<number[]>(b.weekdays)
  const [kind, setKind] = useState(b.kind)
  return (
    <Dialog title={isNew ? 'Novo horário fixo' : 'Editar horário fixo'} color="var(--purple)" onClose={p.onClose}
      actions={<>
        {!isNew && <Btn color="var(--red)" onClick={() => { AG.deleteFixedBlock(b.id); p.onClose() }}>Apagar</Btn>}
        <Btn solid disabled={!name.trim() || !start || !end || start === end} onClick={() => { AG.saveFixedBlock({ ...b, name, start, end, weekdays, kind }); p.onClose() }}>Salvar</Btn>
      </>}>
      <Field label="Nome (ex.: trabalho)" value={name} onInput={setName} />
      <div class="muted small">Tipo</div>
      <Chips>{AG.FIXED_KINDS.map(k => <Chip label={AG.fixedKindLabel(k)} on={kind === k} color="var(--purple)" onClick={() => setKind(k)} />)}</Chips>
      <div class="row">
        <div class="grow"><TimeField label="Início" value={start} onChange={t => setStart(t)} /></div>
        <div class="grow"><TimeField label="Fim" value={end} onChange={t => setEnd(t)} /></div>
      </div>
      {start && end && end < start && <Hint>Passa da meia-noite (ex.: dormir 23:00 e acordar 07:00).</Hint>}
      <div class="muted small">Dias da semana (nenhum marcado = todo dia)</div>
      <Chips>{G.WEEKDAY_SHORT.map((w, i) => <Chip label={w} on={weekdays.includes(i + 1)} onClick={() => setWeekdays(weekdays.includes(i + 1) ? weekdays.filter(x => x !== i + 1) : [...weekdays, i + 1])} />)}</Chips>
      {kind === 'SONO' && <Hint>O sono define a hora de acordar e de dormir: a Agenda só sugere quests entre elas.</Hint>}
    </Dialog>
  )
}
