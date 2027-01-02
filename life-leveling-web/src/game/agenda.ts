// Agenda do dia: horários fixos (sono, trabalho, trajeto...), compromissos, quests com horário e
// horários sugeridos para as quests sem horário. E o Modo Raid: seguir a agenda à risca.
// Mesmas regras do Android (GameAgenda.kt).
import type { Appointment, Difficulty, FixedBlock, GameData, Quest, RaidDay, RaidItem, Stat } from './models'
import { DIFF_XP } from './models'
import { S, act, activeOn, addLog, gainXp, loseHp, nextId, notify, today, update } from './game'
import { addDays, isoWeekday } from './dates'

/** Minutos antes ou depois do horário em que o item ainda conta como "no horário". */
export const RAID_TOLERANCE = 30
/** HP perdido por item do raid que passou do horário sem ser feito. */
export const RAID_MISS_HP = 10

/** Relógio do raid e da agenda (os testes trocam por um horário fixo). */
export const AgendaClock = { now: (): Date => new Date() }

const pad = (n: number) => String(n).padStart(2, '0')
export const isoOf = (dt: Date) => `${dt.getFullYear()}-${pad(dt.getMonth() + 1)}-${pad(dt.getDate())}`
const minOf = (dt: Date) => dt.getHours() * 60 + dt.getMinutes()

/**
 * Um item da agenda de um dia. start e end em minutos desde 00:00; start = -1 quando a quest não coube no dia.
 * kind: FIXO, COMPROMISSO ou QUEST. suggested: horário escolhido pela agenda, não marcado pelo Jogador.
 */
export interface AgendaEntry { key: string; start: number; end: number; title: string; kind: string; refId: number; suggested: boolean; done: boolean; fixedKind: string }

export const FIXED_KINDS = ['SONO', 'TRABALHO', 'TRAJETO', 'REFEICAO', 'OUTRO']
export const fixedKindLabel = (k: string) =>
  k === 'SONO' ? 'Sono' : k === 'TRABALHO' ? 'Trabalho' : k === 'TRAJETO' ? 'Trajeto' : k === 'REFEICAO' ? 'Refeição' : 'Outro'

/** Tempo que a agenda reserva para uma quest, pela dificuldade. */
export const questMinutes = (df: Difficulty) => ({ E: 15, D: 20, C: 30, B: 45, A: 60, S: 90 } as Record<Difficulty, number>)[df]

/** "HH:MM" em minutos desde 00:00, ou null se inválido. */
export function toMin(t: string): number | null {
  const p = (t ?? '').trim().split(':')
  if (p.length !== 2 || !/^\d+$/.test(p[0]) || !/^\d+$/.test(p[1])) return null
  const h = Number(p[0]), m = Number(p[1])
  return h >= 0 && h <= 23 && m >= 0 && m <= 59 ? h * 60 + m : null
}
export const fmtMin = (m: number) => `${pad(Math.floor(m / 60) % 24)}:${pad(m % 60)}`
/** Horário limpo ("7:5" vira "07:05"); inválido vira "". */
export const cleanTime = (t: string) => { const m = toMin(t); return m === null ? '' : fmtMin(m) }

/** Pedaços [início, fim) que o bloco ocupa no dia. Um bloco que passa da meia-noite (como o sono) vira dois. */
export function blockSegments(b: FixedBlock, date: string): [number, number][] {
  const s = toMin(b.start), e = toMin(b.end)
  if (s === null || e === null) return []
  const wd = isoWeekday(date) ?? 1
  const prev = wd === 1 ? 7 : wd - 1
  const on = b.weekdays.length === 0 || b.weekdays.includes(wd)
  const prevOn = b.weekdays.length === 0 || b.weekdays.includes(prev)
  if (e > s) return on ? [[s, e]] : []
  const out: [number, number][] = []
  if (prevOn && e > 0) out.push([0, e])
  if (on) out.push([s, 1440])
  return out
}

/** Primeiro horário livre a partir de from com len minutos que termina até to (sempre em múltiplos de 5 min). */
export function freeSlot(busy: [number, number][], from: number, to: number, len: number): number | null {
  const sorted = [...busy].sort((a, b) => a[0] - b[0])
  let s = from
  let moved = true
  while (moved) {
    moved = false
    for (const [a, b] of sorted) if (s < b && s + len > a) { s = Math.ceil(b / 5) * 5; moved = true }
  }
  return s + len <= to ? s : null
}

/** A quest foi concluída neste dia? */
export const questDoneOn = (q: Quest, iso: string) => (q.daily || q.recur ? q.lastDone === iso : q.lastDone !== null)

/** Quests que valem no dia: diárias do dia, únicas sem data (ou atrasadas) e as marcadas para ele. */
export function agendaQuests(d: GameData, date: string): Quest[] {
  const t = isoOf(AgendaClock.now())
  return d.quests.filter(q => {
    if (q.daily) return activeOn(q, date)
    if (date === t) return q.recur ? (q.dueDate ?? t) <= t || q.lastDone === t : q.lastDone === t || (q.lastDone === null && (q.dueDate === null || q.dueDate <= t))
    if (date > t) return q.dueDate === date && (q.recur !== '' || q.lastDone === null)
    return false
  })
}

const entry = (key: string, start: number, end: number, title: string, kind: string, refId: number, extra: Partial<AgendaEntry> = {}): AgendaEntry =>
  ({ key, start, end, title, kind, refId, suggested: false, done: false, fixedKind: '', ...extra })

/** Agenda de um dia, em ordem de horário. As quests sem horário ganham um horário livre sugerido. */
export function agendaFor(d: GameData = S.data, date: string = isoOf(AgendaClock.now()), now: Date = AgendaClock.now()): AgendaEntry[] {
  const out: AgendaEntry[] = []
  const busy: [number, number][] = []
  for (const b of d.fixedBlocks) for (const [s, e] of blockSegments(b, date)) {
    out.push(entry(`F${b.id}-${s}`, s, e, b.name, 'FIXO', b.id, { fixedKind: b.kind }))
    busy.push([s, e])
  }
  for (const a of d.appointments.filter(x => x.date === date)) {
    const s = toMin(a.time)
    if (s === null) continue
    const e = Math.min(1440, s + Math.max(5, a.minutes))
    out.push(entry(`C${a.id}`, s, e, a.title, 'COMPROMISSO', a.id, { done: a.done }))
    busy.push([s, e])
  }
  const raidTimes = new Map<string, number | null>()
  if (d.raid && d.raid.date === date) for (const it of d.raid.items) raidTimes.set(it.key, toMin(it.time))
  const loose: Quest[] = []
  for (const q of agendaQuests(d, date)) {
    const key = `Q${q.id}`
    const done = questDoneOn(q, date)
    const at = raidTimes.get(key) ?? toMin(q.time)
    if (at !== null) {
      const e = Math.min(1440, at + questMinutes(q.difficulty))
      out.push(entry(key, at, e, q.title, 'QUEST', q.id, { done }))
      busy.push([at, e])
    } else if (!done) loose.push(q)
  }
  const sleep = d.fixedBlocks.filter(b => b.kind === 'SONO').flatMap(b => blockSegments(b, date))
  const wakes = sleep.filter(x => x[0] === 0 || x[1] <= 720).map(x => x[1])
  const beds = sleep.filter(x => x[0] >= 720).map(x => x[0])
  const wake = wakes.length ? Math.max(...wakes) : 7 * 60
  const bed = beds.length ? Math.min(...beds) : 23 * 60
  let from = wake
  if (date === isoOf(now)) from = Math.max(from, Math.floor((minOf(now) + 4) / 5) * 5)
  const order = [...loose].sort((a, b) => (Number(!a.penalty) - Number(!b.penalty)) || (Number(!a.daily) - Number(!b.daily)))
  for (const q of order) {
    const len = questMinutes(q.difficulty)
    const s = freeSlot(busy, from, bed, len)
    if (s === null) out.push(entry(`Q${q.id}`, -1, -1, q.title, 'QUEST', q.id, { suggested: true }))
    else {
      out.push(entry(`Q${q.id}`, s, s + len, q.title, 'QUEST', q.id, { suggested: true }))
      busy.push([s, s + len + 5])
    }
  }
  const at = (x: AgendaEntry) => (x.start < 0 ? 99999 : x.start)
  return out.sort((a, b) => (at(a) - at(b)) || (Number(a.kind !== 'FIXO') - Number(b.kind !== 'FIXO')))
}

// ------------------------------------------------------------------ horários fixos e compromissos

export function saveFixedBlock(b: FixedBlock) {
  update(d => {
    const s = cleanTime(b.start), e = cleanTime(b.end)
    if (!b.name.trim() || !s || !e || s === e) return d
    const days = [...new Set(b.weekdays.filter(x => x >= 1 && x <= 7))].sort()
    const c: FixedBlock = { ...b, name: b.name.trim(), start: s, end: e, weekdays: days.length < 7 ? days : [], kind: FIXED_KINDS.includes(b.kind) ? b.kind : 'OUTRO' }
    return d.fixedBlocks.some(x => x.id === b.id)
      ? { ...d, fixedBlocks: d.fixedBlocks.map(x => (x.id === b.id ? c : x)) }
      : { ...d, fixedBlocks: [...d.fixedBlocks, { ...c, id: nextId() }] }
  })
}

export const deleteFixedBlock = (id: number) => update(d => ({ ...d, fixedBlocks: d.fixedBlocks.filter(b => b.id !== id) }))

export function saveAppointment(a: Appointment) {
  update(d => {
    const time = cleanTime(a.time)
    if (!a.title.trim() || !time || !/^\d{4}-\d{2}-\d{2}$/.test(a.date)) return d
    const c: Appointment = { ...a, title: a.title.trim(), time, minutes: Math.min(720, Math.max(5, Math.round(a.minutes))), note: a.note.trim() }
    const old = addDays(today(), -60)
    const all = d.appointments.some(x => x.id === a.id) ? d.appointments.map(x => (x.id === a.id ? c : x)) : [...d.appointments, { ...c, id: nextId() }]
    return { ...d, appointments: all.filter(x => x.date >= old).sort((x, y) => x.date.localeCompare(y.date) || x.time.localeCompare(y.time)) }
  })
}

export const deleteAppointment = (id: number) => update(d => ({ ...d, appointments: d.appointments.filter(a => a.id !== id) }))

/** Compromisso cumprido: +XP de Disciplina (e o bônus do raid, se for no horário). Erro? Use o Desfazer. */
export function completeAppointment(id: number) {
  act('compromisso', d0 => {
    const a = d0.appointments.find(x => x.id === id)
    if (!a || a.done) return d0
    let d: GameData = { ...d0, appointments: d0.appointments.map(x => (x.id === id ? { ...x, done: true } : x)) }
    d = gainXp(d, DIFF_XP.E, 'DISCIPLINA', `Compromisso: ${a.title}`)
    return raidHit(d, `C${id}`, Math.floor(DIFF_XP.E / 2), 'DISCIPLINA')
  })
}

// ------------------------------------------------------------------ Modo Raid

export const raidToday = (d: GameData = S.data): RaidDay | null => (d.raid && d.raid.date === isoOf(AgendaClock.now()) ? d.raid : null)
export const raidActive = (d: GameData = S.data) => raidToday(d)?.finished === false

/** Começa o raid de hoje com os itens da agenda que ainda dá tempo de fazer no horário. */
export function startRaid() {
  act('raid', d => {
    const now = AgendaClock.now()
    const t = isoOf(now)
    if (d.raid && d.raid.date === t) {
      if (d.raid.finished) notify('O raid de hoje já terminou. Amanhã tem outro.')
      return d
    }
    if (d.dayOffs.includes(t)) { notify('Hoje é folga: sem raid.'); return d }
    const nowMin = minOf(now)
    const items: RaidItem[] = agendaFor(d, t, now)
      .filter(e => e.kind !== 'FIXO' && !e.done && e.start >= 0 && e.start + RAID_TOLERANCE >= nowMin)
      .map(e => ({ key: e.key, title: e.title, time: fmtMin(e.start), kind: e.kind, refId: e.refId, status: 'PENDENTE' }))
    if (!items.length) {
      notify('Nada na agenda para fazer hoje. Adicione quests ou compromissos.')
      return d
    }
    notify(`⚔ RAID INICIADO: ${items.length} alvo(s). Faça cada um até ${RAID_TOLERANCE} min do horário: +50% de XP. Perder um: -${RAID_MISS_HP} HP.`)
    return addLog({ ...d, raid: { date: t, items, finished: false, bonusXp: 0 } }, `Raid iniciado (${items.length} alvos)`)
  })
}

/** Item da agenda feito: no horário (±30 min) dá o bônus; fora do horário só registra. */
export function raidHit(d0: GameData, key: string, bonus: number, stat: Stat | null): GameData {
  const r = d0.raid
  const now = AgendaClock.now()
  if (!r || r.finished || r.date !== isoOf(now)) return d0
  const item = r.items.find(x => x.key === key && x.status === 'PENDENTE')
  if (!item) return d0
  const at = toMin(item.time)
  if (at === null) return d0
  const onTime = Math.abs(minOf(now) - at) <= RAID_TOLERANCE
  let d: GameData = { ...d0, raid: { ...r, items: r.items.map(x => (x.key === key ? { ...x, status: onTime ? 'FEITO' : 'FORA' } : x)) } }
  if (onTime) {
    notify('⚔ No horário! Bônus do raid.')
    d = gainXp(d, Math.max(1, bonus), stat, `RAID: ${item.title} no horário`)
  } else notify(`Fora do horário do raid (${item.time}): sem bônus.`)
  return raidSettle(d, now)
}

/** Marca como perdidos os itens que passaram do horário e encerra o raid quando não sobra nenhum. */
export function raidSettle(d0: GameData, now: Date = AgendaClock.now()): GameData {
  const r = d0.raid
  if (!r || r.finished) return d0
  const t = isoOf(now)
  const nowMin = minOf(now)
  const missed = new Set(r.items.filter(x => x.status === 'PENDENTE' && (r.date < t || (toMin(x.time) ?? 0) + RAID_TOLERANCE < nowMin)).map(x => x.key))
  const raid: RaidDay = { ...r, items: r.items.map(x => (missed.has(x.key) ? { ...x, status: 'PERDIDO' } : x)) }
  let d: GameData = { ...d0, raid }
  for (const m of raid.items.filter(x => missed.has(x.key))) d = loseHp(d, RAID_MISS_HP, `Raid: perdeu ${m.title} (${m.time})`, `Raid: perdeu ${m.title}, -${RAID_MISS_HP} HP`)
  if (raid.items.some(x => x.status === 'PENDENTE')) return d
  const ok = raid.items.filter(x => x.status === 'FEITO').length
  if (ok === raid.items.length) {
    const bonus = Math.min(200, 20 * raid.items.length)
    const before = d.player.totalXp
    d = gainXp(d, bonus, 'DISCIPLINA', 'RAID COMPLETA')
    notify('⚔ RAID COMPLETA! Você seguiu a agenda à risca.')
    return { ...d, raid: { ...raid, finished: true, bonusXp: d.player.totalXp - before }, raidWins: d.raidWins + 1 }
  }
  notify(`Raid encerrado: ${ok} de ${raid.items.length} no horário.`)
  return addLog({ ...d, raid: { ...raid, finished: true } }, `Raid encerrado (${ok}/${raid.items.length})`)
}

/** Chamado de tempos em tempos: só salva se algum item passou do horário. */
export function tickRaid() {
  const r = S.data.raid
  if (!r || r.finished) return
  const now = AgendaClock.now()
  const t = isoOf(now)
  const nowMin = minOf(now)
  if (r.date < t || r.items.some(x => x.status === 'PENDENTE' && (toMin(x.time) ?? 0) + RAID_TOLERANCE < nowMin)) update(d => raidSettle(d, now))
}

/** Desistir do raid: o que faltava conta como perdido. */
export function abandonRaid() {
  act('desistir do raid', d0 => {
    const r = d0.raid
    if (!r || r.finished) return d0
    const pending = r.items.filter(x => x.status === 'PENDENTE')
    let d: GameData = { ...d0, raid: { ...r, finished: true, items: r.items.map(x => (x.status === 'PENDENTE' ? { ...x, status: 'PERDIDO' } : x)) } }
    for (const m of pending) d = loseHp(d, RAID_MISS_HP, `Raid: perdeu ${m.title} (${m.time})`, `Raid: perdeu ${m.title}, -${RAID_MISS_HP} HP`)
    notify('Raid abandonado.')
    return d
  })
}

// ------------------------------------------------------------------ folga

/** Folgas permitidas por mês. */
export const DAY_OFFS_PER_MONTH = 4

export const isDayOff = (iso: string, d: GameData = S.data) => d.dayOffs.includes(iso)
export const dayOffsInMonth = (yearMonth: string, d: GameData = S.data) => d.dayOffs.filter(x => x.startsWith(yearMonth)).length

/**
 * Marca ou desmarca folga num dia (hoje ou futuro). No dia de folga a Missão Diária não cobra penalidade
 * e a sequência continua. Até DAY_OFFS_PER_MONTH por mês.
 */
export function toggleDayOff(iso: string) {
  update(d => {
    const t = isoOf(AgendaClock.now())
    if (d.dayOffs.includes(iso)) {
      if (iso < t) return d
      notify('Folga desmarcada.')
      return { ...d, dayOffs: d.dayOffs.filter(x => x !== iso) }
    }
    if (iso < t) { notify('Não dá para marcar folga num dia que já passou.'); return d }
    if (dayOffsInMonth(iso.slice(0, 7), d) >= DAY_OFFS_PER_MONTH) { notify(`Limite de ${DAY_OFFS_PER_MONTH} folgas neste mês.`); return d }
    if (iso === t && d.raid && d.raid.date === t && !d.raid.finished) { notify('Tem um raid em andamento hoje. Termine ou desista antes de marcar folga.'); return d }
    notify('🏖 Folga marcada. Nesse dia a Missão Diária não cobra penalidade e a sequência continua.')
    const old = addDays(t, -120)
    return { ...d, dayOffs: [...new Set([...d.dayOffs, iso])].filter(x => x >= old).sort() }
  })
}
