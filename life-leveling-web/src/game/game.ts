// O "Sistema": guarda o estado do jogo, aplica as regras e salva no aparelho.
// Mesmas regras do app Android (data/Game.kt), traduzidas para TypeScript.

import type {
  Archive, BadHabit, GoodHabit, CleanTask, DietProfile, DungeonStep, GameData, Goal, Player, Quest, Reward, Stat, StatMap,
  TimerState, Transaction, WeightEntry, WorkoutPlan, LiftRecord } from './models'
import { DIFF_XP, GOAL_LINK_INFO, STATS, STAT_INFO, oneRepMax } from './models'
import type { GoalLink } from './models'
import type { Muscle } from './models'
import type { Difficulty, Meal } from './models'
import { NAV_MAX, NAV_SECTIONS, PENALTIES, newGameData, normalize } from './defaults'
import { addDays, dayOfYear, isoWeekday, daysBetween, lengthOfMonth, stamp, thisMonth, todayIso } from './dates'
import { ACHIEVEMENTS } from './achievements'
import { cleanTime, raidHit, tickRaid } from './agenda'

// ------------------------------------------------------------------ estado

export interface Notice { id: number; text: string }

type SoundName = 'boot' | 'check' | 'click' | 'complete' | 'levelup' | 'notice' | 'penalty' | 'timer' | 'uncheck'

/** Ganchos para o que não é regra do jogo (som, vibração, gravação). As telas preenchem. */
export const hooks = {
  play: (_s: SoundName, _vol?: number) => {},
  save: (_d: GameData) => {},
  phaseEnd: () => {},
  levelUpFx: () => {}
}

export const S = {
  data: newGameData(),
  now: Date.now(),
  notices: [] as Notice[],
  levelUp: null as number | null,
  /** Atributos que subiram: faixa pequena no topo (mais discreta que o LEVEL UP). */
  statUps: [] as { id: number; stat: Stat; from: number; to: number }[],
  undoLabel: null as string | null,
  undoUntil: 0,
  initialized: false
}

let undoSnapshot: GameData | null = null
let noticeCounter = 0
const listeners = new Set<() => void>()

export function subscribe(fn: () => void): () => void {
  listeners.add(fn)
  return () => { listeners.delete(fn) }
}

let emitQueued = false
export function emit() {
  if (emitQueued) return
  emitQueued = true
  queueMicrotask(() => { emitQueued = false; listeners.forEach(l => l()) })
}

export const today = () => todayIso()

let lastId = 0
/** Identificador único: nunca repete, mesmo com duas criações no mesmo milissegundo. */
export function nextId(): number {
  const id = Math.max(Date.now(), lastId + 1)
  lastId = id
  return id
}

/** Só para os testes. */
export function setDataForTest(d: GameData) { S.data = d; S.notices = []; undoSnapshot = null }

export function update(block: (d: GameData) => GameData) {
  S.data = syncGoals(checkAchievements(block(S.data)))
  if (S.initialized) hooks.save(S.data)
  emit()
}

/** Ação do jogador que pode ser desfeita por 7 segundos. */
export function act(label: string, block: (d: GameData) => GameData) {
  const before = S.data
  update(block)
  if (S.data !== before) {
    undoSnapshot = before
    S.undoLabel = label
    S.undoUntil = Date.now() + 7000
    emit()
  }
}

export function undo() {
  const snap = undoSnapshot
  if (!snap || Date.now() > S.undoUntil) return
  update(d => ({ ...snap, timer: d.timer }))
  undoSnapshot = null
  S.undoLabel = null
  S.undoUntil = 0
  S.levelUp = null
  S.notices = []
  hooks.play('uncheck')
  notify('Ação desfeita.')
}

export function notify(text: string) {
  // fila curta: se chegar muita coisa de uma vez, os avisos mais antigos saem
  S.notices = [...S.notices, { id: noticeCounter++, text }].slice(-4)
  emit()
}

export function dismissNotice(id: number) {
  S.notices = S.notices.filter(n => n.id !== id)
  emit()
}

export function clearLevelUp() { S.levelUp = null; emit() }

let statUpCounter = 0
function statUp(stat: Stat, from: number, to: number) {
  const cur = S.statUps.find(x => x.stat === stat)
  // o mesmo atributo subindo de novo antes de a faixa sair: junta numa só (11 → 13)
  if (cur) S.statUps = S.statUps.map(x => (x === cur ? { ...x, to } : x))
  else S.statUps = [...S.statUps, { id: ++statUpCounter, stat, from, to }]
  emit()
}
export function shiftStatUp(id: number) { S.statUps = S.statUps.filter(x => x.id !== id); emit() }

// ------------------------------------------------------------ utilidades

/** Arredonda como o Kotlin (empate vai para o par). */
export function roundHalfEven(x: number): number {
  const f = Math.floor(x)
  const diff = x - f
  if (Math.abs(diff - 0.5) < 1e-9) return f % 2 === 0 ? f : f + 1
  return Math.round(x)
}

export const clamp = (v: number, lo: number, hi: number) => Math.min(hi, Math.max(lo, v))

export function fmtKg(v: number): string {
  return v % 1 === 0 ? `${v} kg` : `${v.toFixed(1).replace('.', ',')} kg`
}

export function addLog(d: GameData, text: string): GameData {
  return { ...d, log: [{ date: stamp(), text }, ...d.log].slice(0, 100) }
}

// ------------------------------------------------------------- progressão

export const MAX_LEVEL = 100
export const MAX_HP = 100
export const MAX_SHIELDS = 3
export const SHIELD_COST = 150
export const GOAL_XP = 300
export const GOAL_MILESTONE_XP = 25

/**
 * Cansaço do dia: o Sistema dá XP cheio até 400 no dia; de 400 a 700, metade; acima de 700, um quarto.
 * Evita subir vários níveis marcando tudo de uma vez. Missão diária e conquistas não cansam.
 * (Mesma conta no Android.)
 */
export const FATIGUE_FULL = 400
export const FATIGUE_HALF = 700
export function fatigueXp(raw: number, earnedToday: number, reason: string, mult = 1): number {
  if (raw <= 0 || reason.startsWith('MISSÃO DIÁRIA') || reason.startsWith('CONQUISTA')) return raw
  const t1 = FATIGUE_FULL * mult, t2 = FATIGUE_HALF * mult
  let e = earnedToday, left = raw, out = 0
  while (left > 1e-9) {
    const rate = e < t1 ? 1 : e < t2 ? 0.5 : 0.25
    const end = e < t1 ? t1 : e < t2 ? t2 : Infinity
    const take = Math.min(left, (end - e) / rate)
    out += take * rate; e += take * rate; left -= take
  }
  return Math.max(1, Math.floor(out + 1e-9))
}

export const xpToNext = (level: number) => 150 + (level - 1) * 60

/**
 * XP para um atributo subir do valor [value] para o próximo. Escalona como o nível, mas 4x mais devagar:
 * 100 no começo, +15 a cada ponto (valor 10: 235; valor 30: 535). Mesma regra do Android.
 */
export const statXpToNext = (value: number) => 100 + (Math.max(1, value) - 1) * 15
export const crystalsFor = (xp: number) => Math.max(1, Math.floor(xp / 5))
export const prestigeMultiplier = (p: Player = S.data.player) => 1 + 0.1 * p.prestige
export const canPrestige = () => S.data.player.level >= MAX_LEVEL
export const totalPower = (p: Player) => Object.values(p.stats).reduce((a, b) => a + (b ?? 0), 0)

export function prestigeStars(p: Player = S.data.player): string {
  if (p.prestige <= 0) return ''
  if (p.prestige > 5) return `★★★★★ x${p.prestige}`
  return '★'.repeat(p.prestige)
}

export function rank(level: number): string {
  if (level >= 70) return 'S'
  if (level >= 50) return 'A'
  if (level >= 35) return 'B'
  if (level >= 20) return 'C'
  if (level >= 10) return 'D'
  return 'E'
}

export function title(level: number): string {
  if (level >= 70) return 'Monarca'
  if (level >= 50) return 'Monarca em formação'
  if (level >= 35) return 'Elite'
  if (level >= 20) return 'Disciplinado'
  if (level >= 10) return 'Caçador em ascensão'
  if (level >= 5) return 'Persistente'
  return 'Recém-despertado'
}

export function doPrestige() {
  update(d => {
    const p = d.player
    if (p.level < MAX_LEVEL) return d
    const stars = p.prestige + 1
    notify(`PRESTÍGIO ${stars} ALCANÇADO! Bônus de XP agora: +${stars * 10}%`)
    hooks.levelUpFx()
    return addLog({ ...d, player: { ...p, level: 1, xp: 0, prestige: stars } }, `Prestígio ${stars}: voltou ao nível 1`)
  })
}

/** Tem quest de penalidade por cumprir? */
export const penaltyActive = (d: GameData = S.data) => d.quests.some(q => q.penalty && q.lastDone === null)

/**
 * Com penalidade pendente, todo XP cai pela metade até ela ser cumprida.
 * A própria quest de penalidade já conta como feita quando dá o XP, então vale cheio. Igual ao Android.
 */
export function penaltyXp(amount: number, d: GameData, reason: string): number {
  return amount <= 0 || reason.startsWith('CONQUISTA') || !penaltyActive(d) ? amount : Math.max(1, Math.floor(amount / 2))
}

export function gainXp(d: GameData, amount: number, stat: Stat | null, reason: string): GameData {
  return gainXpSplit(d, amount, stat ? { [stat]: 1 } : {}, reason)
}

/** Dá XP e divide entre os atributos conforme split (ex.: FOR 60, VIT 40). */
export function gainXpSplit(d: GameData, base: number, split: StatMap, reason: string): GameData {
  const p = d.player
  const raw = roundHalfEven(base * prestigeMultiplier(p))
  const amount = penaltyXp(fatigueXp(raw, d.xpByDate[today()] ?? 0, reason, prestigeMultiplier(p)), d, reason)
  let xp = p.xp + amount
  let level = p.level
  let leveled = false
  while (level < MAX_LEVEL && xp >= xpToNext(level)) {
    xp -= xpToNext(level)
    level++
    leveled = true
  }
  if (level >= MAX_LEVEL) xp = Math.min(xp, xpToNext(MAX_LEVEL))

  const stats = { ...p.stats }
  const statXp = { ...p.statXp }
  const weights = Object.entries(split).filter(([, w]) => (w ?? 0) > 0) as [Stat, number][]
  const totalWeight = weights.reduce((a, [, w]) => a + w, 0)
  if (totalWeight > 0) {
    for (const [stat, w] of weights) {
      let sx = (statXp[stat] ?? 0) + Math.floor(amount * w / totalWeight)
      let sv = stats[stat] ?? 1
      let ups = 0
      while (sx >= statXpToNext(sv)) { sx -= statXpToNext(sv); sv++; ups++ }
      statXp[stat] = sx
      stats[stat] = sv
      if (ups > 0) { if (S.initialized) statUp(stat, sv - ups, sv); else notify(`${STAT_INFO[stat].label} aumentou! +${ups}`) }
    }
  }

  if (leveled && d.settings.careerTheme && careerTheme(p) !== careerTheme({ ...p, level })) {
    notify(`EVOLUÇÃO! Seu Sistema agora usa o tema ${THEME_LABEL[careerTheme({ ...p, level })] ?? ''}.`)
  }
  const bonus = p.prestige > 0 ? ` (bônus ★${p.prestige})` : ''
  notify(`${reason}  +${amount} XP · +${crystalsFor(amount)} 💎${bonus}${amount < raw ? ' · cansaço do dia: XP reduzido' : ''}`)
  if (leveled && level >= MAX_LEVEL) notify('NÍVEL MÁXIMO! O Prestígio foi liberado na aba Status.')
  if (leveled) {
    S.levelUp = level
    hooks.levelUpFx()
  } else {
    hooks.play('complete')
  }

  const day = today()
  const cutoff = addDays(day, -90)
  const xpByDate: Record<string, number> = {}
  for (const [k, v] of Object.entries(d.xpByDate)) if (k >= cutoff) xpByDate[k] = v
  xpByDate[day] = (xpByDate[day] ?? 0) + amount

  const statLastXp = { ...d.statLastXp }
  for (const [stat] of weights) statLastXp[stat] = day
  return {
    ...d,
    xpByDate,
    statLastXp,
    crystals: d.crystals + crystalsFor(amount),
    hp: Math.min(MAX_HP, d.hp + Math.max(1, Math.floor(amount / 10))),
    player: { ...p, level, xp, totalXp: p.totalXp + amount, stats, statXp },
    log: [{ date: stamp(), text: `${reason} (+${amount} XP)` }, ...d.log].slice(0, 100)
  }
}

export function rename(name: string) {
  update(d => ({ ...d, player: { ...d.player, name: name.trim() || 'Caçador' } }))
}

// ---------------------------------------------------------- missão diária

export function checkNewDay() {
  if (S.data.lastDayChecked === today()) return
  update(d0 => rolloverDay(d0, today()))
}

const penaltyTitle = (t: string) => PENALTIES[dayOfYear(t) % PENALTIES.length]

/** Virada de dia: confere a Missão Diária dos dias anteriores; usa Escudos ou aplica penalidade. */
export function rolloverDay(d0: GameData, now: string): GameData {
  if (d0.lastDayChecked === now) return d0
  let d = d0
  // Ontem tinha Missão Diária? (diárias só de alguns dias da semana podem deixar um dia livre)
  const hasDaily = dailyToday(d, addDays(now, -1)).length > 0
  if (d.lastDayChecked !== '' && hasDaily) {
    const yesterday = addDays(now, -1)
    const clearedYesterday = d.lastDailyClear === yesterday || d.lastDailyClear === now
    const sinceClear = d.lastDailyClear ? daysBetween(d.lastDailyClear, now) : null
    const sinceCheck = daysBetween(d.lastDayChecked, now) ?? 1
    // Dias sem Missão Diária cumprida; os de folga não contam.
    const gapLen = sinceClear !== null ? sinceClear - 1 : sinceCheck
    const gapStart = sinceClear !== null ? addDays(d.lastDailyClear, 1) : d.lastDayChecked
    const gap = clearedYesterday ? [] : Array.from({ length: Math.max(0, gapLen) }, (_, i) => addDays(gapStart, i))
    const off = new Set(d.dayOffs)
    if (!clearedYesterday && gap.length > 0 && gap.every(x => off.has(x))) {
      notify('🏖 Folga: a Missão Diária não cobrou penalidade e sua sequência continua.')
      d = addLog(d, 'Folga: Missão Diária sem penalidade')
      d = { ...d, lastDailyClear: yesterday }
      d = applyStatDecay(d, now)
      return { ...d, lastDayChecked: now }
    }
    const missed = gap.filter(x => !off.has(x)).length
    if (!clearedYesterday && d.player.streak > 0 && missed >= 1 && missed <= d.streakShields) {
      const days = Array.from({ length: missed }, (_, i) => addDays(now, -(i + 1)))
      notify(`🛡 Escudo usado! Sua sequência de ${d.player.streak} dia(s) foi protegida.`)
      d = addLog(d, `Escudo de sequência usado (${missed} dia(s))`)
      d = {
        ...d,
        streakShields: d.streakShields - missed,
        shieldDays: [...new Set([...d.shieldDays, ...days])].slice(-400),
        lastDailyClear: yesterday
      }
    } else if (!clearedYesterday) {
      notify('[PENALIDADE] A Missão Diária não foi concluída. Sequência zerada e quest de penalidade recebida.')
      hooks.play('penalty', 1)
      d = addLog(d, `Penalidade: Missão Diária não concluída (sequência de ${d.player.streak} perdida)`)
      const alreadyPending = d.quests.some(q => q.penalty && q.lastDone === null)
      d = {
        ...d,
        player: { ...d.player, streak: 0 },
        quests: alreadyPending ? d.quests : [...d.quests, newQuest(penaltyTitle(now), 'DISCIPLINA', 'C', false, 1, true)]
      }
    }
  }
  d = applyStatDecay(d, now)
  return { ...d, lastDayChecked: now }
}

// ------------------------------------------ atributos enfraquecem sem uso

/** Dias de tolerância sem XP num atributo antes de ele começar a enfraquecer. */
export const DECAY_GRACE_DAYS = 7
/** XP perdido por dia no atributo depois da tolerância (100 XP = 1 ponto). */
export const DECAY_PER_DAY = 5

export function daysWithoutXp(stat: Stat, d: GameData = S.data, now: string = today()): number | null {
  const last = d.statLastXp[stat]
  return last ? daysBetween(last, now) : null
}

/** Depois de 7 dias sem XP num atributo, ele perde 5 XP por dia. Nunca cai abaixo de 1. */
export function applyStatDecay(d0: GameData, now: string): GameData {
  const lastMap = { ...d0.statLastXp }
  const through = { ...d0.statDecayedThrough }
  for (const s of STATS) if (!lastMap[s]) lastMap[s] = now
  if (!d0.settings.statDecay) {
    for (const s of STATS) through[s] = now
    return { ...d0, statLastXp: lastMap, statDecayedThrough: through }
  }
  const stats = { ...d0.player.stats }
  const statXp = { ...d0.player.statXp }
  let d = d0
  for (const stat of STATS) {
    const last = lastMap[stat]!
    const graceEnd = addDays(last, DECAY_GRACE_DAYS)
    const prev = through[stat]
    const start = prev && prev > graceEnd ? prev : graceEnd
    const days = daysBetween(start, now) ?? 0
    if (days <= 0) continue
    let sx = (statXp[stat] ?? 0) - days * DECAY_PER_DAY
    let sv = stats[stat] ?? 1
    let lost = 0
    while (sx < 0 && sv > 1) { sv--; sx += statXpToNext(sv); lost++ }
    if (sx < 0) sx = 0
    statXp[stat] = sx
    stats[stat] = sv
    through[stat] = now
    const idle = daysBetween(last, now) ?? 0
    if (lost > 0) {
      notify(`[SISTEMA] ${STAT_INFO[stat].label} enfraqueceu: -${lost} (sem uso há ${idle} dias)`)
      d = addLog(d, `${STAT_INFO[stat].label} enfraqueceu -${lost} por falta de uso (${idle} dias)`)
    } else if (!prev || !(prev > graceEnd)) {
      notify(`[SISTEMA] ${STAT_INFO[stat].label} está enfraquecendo: ${idle} dias sem uso.`)
    }
  }
  return { ...d, player: { ...d.player, stats, statXp }, statLastXp: lastMap, statDecayedThrough: through }
}

export function setStatDecay(on: boolean) {
  update(d => {
    const t = today()
    return { ...d, settings: { ...d.settings, statDecay: on }, statDecayedThrough: Object.fromEntries(STATS.map(s => [s, t])) }
  })
}

// ------------------------------------------------------- mapa muscular

export function musclesOf(exercise: string, d: GameData = S.data): Muscle[] {
  const e = exercise.toLowerCase()
  return [...new Set(d.plans.flatMap(p => p.exercises).filter(x => x.name.toLowerCase() === e).flatMap(x => x.muscles))]
}

/** Quantas sessões trabalharam cada músculo nos últimos N dias (treinos + séries registradas). */
export function muscleActivity(days = 7, d: GameData = S.data): Partial<Record<Muscle, number>> {
  const cut = addDays(today(), -(days - 1))
  const counts: Partial<Record<Muscle, number>> = {}
  d.workouts.filter(w => w.date >= cut).forEach(w => w.muscles.forEach(m => { counts[m] = (counts[m] ?? 0) + 1 }))
  const sessions = new Set(d.lifts.filter(l => l.date >= cut).map(l => `${l.date}|${l.exercise}`))
  sessions.forEach(k => musclesOf(k.split('|')[1], d).forEach(m => { counts[m] = (counts[m] ?? 0) + 1 }))
  return counts
}

export function lastTrained(m: Muscle, d: GameData = S.data): string | null {
  const dates = [
    ...d.workouts.filter(w => w.muscles.includes(m)).map(w => w.date),
    ...d.lifts.filter(l => musclesOf(l.exercise, d).includes(m)).map(l => l.date)
  ]
  return dates.length ? dates.sort().pop()! : null
}

/** Sugere a divisão de XP entre atributos pelos músculos do treino. */
export function splitForMuscles(muscles: Muscle[]): StatMap {
  if (muscles.length === 0) return {}
  const acc: Partial<Record<Stat, number>> = {}
  const add = (s: Stat, w: number) => { acc[s] = (acc[s] ?? 0) + w }
  for (const m of muscles) {
    if (['QUADRICEPS', 'POSTERIORES', 'GLUTEOS', 'PANTURRILHAS', 'ADUTORES', 'ABDUTORES', 'FLEXORES_QUADRIL', 'TIBIAL'].includes(m)) { add('FORCA', 0.6); add('AGILIDADE', 0.4) }
    else if (['ABDOMEN', 'OBLIQUOS', 'LOMBAR', 'SERRATIL'].includes(m)) { add('VITALIDADE', 0.6); add('AGILIDADE', 0.4) }
    else add('FORCA', 1)
  }
  const total = Object.values(acc).reduce((a, b) => a + (b ?? 0), 0)
  const out: StatMap = {}
  for (const [k, v] of Object.entries(acc) as [Stat, number][]) { const r = roundHalfEven(v / total * 10) * 10; if (r > 0) out[k] = r }
  const sum = Object.values(out).reduce((a, b) => a + (b ?? 0), 0)
  const top = (Object.entries(out) as [Stat, number][]).sort((a, b) => b[1] - a[1])[0]
  if (top) out[top[0]] = top[1] + (100 - sum)
  return out
}

// ------------------------------------------------------------ loja e vida

export function buyReward(id: number) {
  act('compra', d => {
    const r = d.rewards.find(x => x.id === id)
    if (!r) return d
    if (d.crystals < r.cost) {
      notify(`Cristais insuficientes: faltam ${r.cost - d.crystals} 💎. Cumpra mais missões.`)
      return d
    }
    hooks.play('complete')
    notify(`Recompensa liberada: ${r.name}. Aproveite sem culpa!`)
    return addLog({ ...d, crystals: d.crystals - r.cost }, `Recompensa: ${r.name} (-${r.cost} 💎)`)
  })
}

export function buyShield() {
  act('escudo', d => {
    if (d.streakShields >= MAX_SHIELDS) { notify(`Você já tem o máximo de escudos (${MAX_SHIELDS}).`); return d }
    if (d.crystals < SHIELD_COST) { notify(`Cristais insuficientes: faltam ${SHIELD_COST - d.crystals} 💎.`); return d }
    hooks.play('complete')
    notify(`🛡 Escudo de sequência comprado (${d.streakShields + 1}/${MAX_SHIELDS}).`)
    return addLog({ ...d, crystals: d.crystals - SHIELD_COST, streakShields: d.streakShields + 1 }, `Escudo comprado (-${SHIELD_COST} 💎)`)
  })
}

export function saveReward(r: Reward) {
  update(d => {
    if (!r.name.trim() || r.cost <= 0) return d
    return d.rewards.some(x => x.id === r.id)
      ? { ...d, rewards: d.rewards.map(x => (x.id === r.id ? r : x)) }
      : { ...d, rewards: [...d.rewards, { ...r, id: nextId() }] }
  })
}

export const deleteReward = (id: number) => update(d => ({ ...d, rewards: d.rewards.filter(r => r.id !== id) }))

/** Quantas vezes o hábito foi feito hoje. */
export const habitCount = (h: GoodHabit) => (h.countDate === today() ? h.count : 0)

/** Fez um hábito bom: conta +1 e ganha XP (que recupera HP) até o limite do dia. O hábito nunca some. */
export function doGoodHabit(id: number) {
  act('hábito', d0 => {
    const h = d0.goodHabits.find(x => x.id === id)
    if (!h) return d0
    const t = today()
    const c = habitCount(h) + 1
    let d: GameData = { ...d0, goodHabits: d0.goodHabits.map(x => (x.id === id ? { ...x, count: c, countDate: t, total: x.total + 1 } : x)) }
    if (c > h.maxPerDay) {
      notify(`Anotado: ${h.name} (${c}x hoje). O XP deste hábito já bateu o limite de ${h.maxPerDay}x hoje.`)
      return addLog(d, `Hábito: ${h.name} (${c}x, sem XP)`)
    }
    return gainXp(d, DIFF_XP[h.difficulty], h.stat, `Hábito: ${h.name}` + (c > 1 ? ` (${c}x)` : ''))
  })
}

export function saveGoodHabit(h: GoodHabit) {
  update(d => {
    if (!h.name.trim()) return d
    const clean = { ...h, name: h.name.trim(), maxPerDay: Math.min(20, Math.max(1, Math.round(h.maxPerDay))) }
    return d.goodHabits.some(x => x.id === h.id)
      ? { ...d, goodHabits: d.goodHabits.map(x => (x.id === h.id ? { ...clean, count: x.count, countDate: x.countDate, total: x.total } : x)) }
      : { ...d, goodHabits: [...d.goodHabits, { ...clean, id: nextId(), count: 0, countDate: '', total: 0 }] }
  })
}

export const deleteGoodHabit = (id: number) => update(d => ({ ...d, goodHabits: d.goodHabits.filter(h => h.id !== id) }))

/** Hábito ruim: perde HP. Se zerar, penalidade. */
export function registerBadHabit(id: number) {
  act('hábito ruim', d0 => {
    const h = d0.badHabits.find(x => x.id === id)
    if (!h) return d0
    return loseHp(d0, h.damage, `Hábito ruim: ${h.name} (-${h.damage} HP)`, `-${h.damage} HP`)
  })
}

/** Perde HP. Se zerar, cai a penalidade: -50 cristais e uma quest de penalidade (se não houver uma pendente). */
export function loseHp(d0: GameData, damage: number, log: string, label: string): GameData {
    let d = addLog({ ...d0, hp: d0.hp - damage }, log)
    if (d.hp <= 0) {
      hooks.play('penalty', 1)
      notify('☠ SEU HP CHEGOU A ZERO. Penalidade aplicada: -50 💎 e uma quest de penalidade. Até cumprir, todo XP cai pela metade.')
      const pending = d.quests.some(q => q.penalty && q.lastDone === null)
      d = {
        ...d,
        hp: 50,
        crystals: Math.max(0, d.crystals - 50),
        quests: pending ? d.quests : [...d.quests, newQuest(penaltyTitle(today()), 'DISCIPLINA', 'C', false, 1, true)]
      }
      d = addLog(d, 'HP zerado: penalidade')
    } else {
      hooks.play('uncheck', 1)
      notify(`${label} (${d.hp}/${MAX_HP}). Cumpra missões para recuperar.`)
    }
    return d
}

export function saveBadHabit(h: BadHabit) {
  update(d => {
    if (!h.name.trim()) return d
    return d.badHabits.some(x => x.id === h.id)
      ? { ...d, badHabits: d.badHabits.map(x => (x.id === h.id ? h : x)) }
      : { ...d, badHabits: [...d.badHabits, { ...h, id: nextId() }] }
  })
}

export const deleteBadHabit = (id: number) => update(d => ({ ...d, badHabits: d.badHabits.filter(h => h.id !== id) }))

// ----------------------------------------------------------------- quests

function newQuest(title: string, stat: Stat, difficulty: Difficulty, daily: boolean, times = 1, penalty = false): Quest {
  return { id: nextId(), title, stat, difficulty, daily, lastDone: null, penalty, times, doneCount: 0, countDate: null, weekdays: [], dueDate: null, recur: '', earned: 0, prevDueDate: null, petId: null, timesDone: 0, planId: null, exercise: '', time: '' }
}

export const isDone = (q: Quest) =>
  q.daily ? q.lastDone === today() : q.recur ? false /* quest que repete vai para a próxima data */ : q.lastDone !== null

/** Dá para desmarcar? (feita ou com progresso hoje) */
export function canUncheck(q: Quest): boolean {
  const t = today()
  if (q.recur) return q.lastDone === t && q.prevDueDate !== null
  if (q.daily) return q.countDate === t && (q.doneCount > 0 || q.lastDone === t)
  return q.lastDone !== null || (q.countDate === t && q.doneCount > 0)
}

export const RECURS = ['SEMANAL', 'MENSAL', 'ANUAL']
export const recurLabel = (r: string) => (r === 'SEMANAL' ? 'toda semana' : r === 'MENSAL' ? 'todo mês' : r === 'ANUAL' ? 'todo ano' : '')

/** Próxima data de uma quest que repete (igual ao Android: mês curto usa o último dia). */
export function nextRecur(iso: string, recur: string): string {
  if (recur === 'SEMANAL') return addDays(iso, 7)
  const [y, m, d] = iso.split('-').map(Number)
  const months = recur === 'MENSAL' ? 1 : recur === 'ANUAL' ? 12 : 0
  const total = y * 12 + (m - 1) + months
  const ny = Math.floor(total / 12), nm = total % 12 + 1
  const last = new Date(Date.UTC(ny, nm, 0)).getUTCDate()
  return `${ny}-${String(nm).padStart(2, '0')}-${String(Math.min(d, last)).padStart(2, '0')}`
}

/** A diária vale neste dia? (diárias com dias da semana só contam nesses dias) */
export const activeOn = (q: Quest, date: string = today()) =>
  q.daily && (q.weekdays.length === 0 || q.weekdays.includes(isoWeekday(date) ?? 0))
/** Diárias que fazem parte da Missão Diária de hoje (ou de outra data). */
export const dailyToday = (d: GameData = S.data, date: string = today()) => d.quests.filter(q => activeOn(q, date))
/** Quest única agendada para depois de hoje. */
export const isScheduled = (q: Quest) => !q.daily && q.dueDate !== null && q.dueDate > today()
/** Quest única com data que já passou e ainda não foi feita. */
export const isLate = (q: Quest) => !q.daily && (q.lastDone === null || q.recur !== '') && q.dueDate !== null && q.dueDate < today()

export const WEEKDAY_SHORT = ['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom']
export function weekdaysLabel(days: number[]): string {
  const s = [...days].sort()
  if (s.length === 0 || s.length === 7) return 'todo dia'
  if (s.join() === '1,2,3,4,5') return 'seg a sex'
  if (s.join() === '6,7') return 'fim de semana'
  return s.map(x => WEEKDAY_SHORT[x - 1].toLowerCase()).join(', ')
}
const cleanDays = (days: number[]) => [...new Set(days.filter(x => x >= 1 && x <= 7))].sort()
const questDays = (daily: boolean, days: number[]) => { const s = cleanDays(days); return daily && s.length < 7 ? s : [] }

/** Quantas vezes a quest já foi feita (quests que repetem, como "encher a garrafa 4x"). */
export function questCount(q: Quest): number {
  if (isDone(q)) return Math.max(1, q.times)
  if (q.daily && q.countDate !== today()) return 0
  return q.doneCount
}

export function completeQuest(id: number) {
  act('quest', d0 => completeQuestIn(d0, id))
}

/** Conclui a quest dentro de outra ação (ex.: registrar um treino ligado a ela). */
export function completeQuestIn(d0: GameData, id: number): GameData {
  {
    const q = d0.quests.find(x => x.id === id)
    if (!q || isDone(q)) return d0
    const t = today()
    const count = questCount(q) + 1
    const finished = count >= q.times
    const earnedBefore = q.countDate === t ? q.earned : 0
    let d: GameData = {
      ...d0,
      quests: d0.quests.map(x => (x.id === id ? { ...x, doneCount: count, countDate: t, lastDone: finished ? t : x.lastDone, timesDone: x.timesDone + (finished ? 1 : 0) } : x))
    }
    const before = d.player.totalXp
    d = gainXp(d, DIFF_XP[q.difficulty], q.stat, q.times > 1 ? `Quest: ${q.title} (${count}/${q.times})` : `Quest: ${q.title}`)
    const got = d.player.totalXp - before
    d = { ...d, quests: d.quests.map(x => (x.id === id ? { ...x, earned: earnedBefore + got } : x)) }
    // Pet: cuidar aumenta o vínculo
    if (q.petId !== null) d = { ...d, pets: d.pets.map(p => (p.id === q.petId ? { ...p, bond: p.bond + 1 } : p)) }
    // Quest que repete (semanal, mensal, anual): vai para a próxima data
    if (finished && q.recur) {
      let next = nextRecur(q.dueDate ?? t, q.recur)
      while (next <= t) next = nextRecur(next, q.recur)
      d = { ...d, quests: d.quests.map(x => (x.id === id ? { ...x, prevDueDate: q.dueDate ?? t, dueDate: next, doneCount: 0 } : x)) }
      notify(`Próxima vez: ${next.substring(8, 10)}/${next.substring(5, 7)}/${next.substring(0, 4)}`)
    }
    if (!finished) return d
    // Modo Raid: feita no horário da agenda dá +50% do XP
    d = raidHit(d, `Q${q.id}`, Math.max(1, Math.floor(DIFF_XP[q.difficulty] * q.times / 2)), q.stat)

    const daily = dailyToday(d)
    if (q.daily && daily.length > 0 && daily.every(x => x.lastDone === t) && d.lastDailyClear !== t) {
      const streak = d.player.streak + 1
      d = {
        ...d,
        lastDailyClear: t,
        dailyClears: [...new Set([...d.dailyClears, t])].slice(-400),
        player: { ...d.player, streak, bestStreak: Math.max(streak, d.player.bestStreak) }
      }
      const beforeBonus = d.player.totalXp
      d = gainXp(d, 100, null, 'MISSÃO DIÁRIA CONCLUÍDA')
      d = { ...d, hp: Math.min(MAX_HP, d.hp + 20), dailyBonusXp: d.player.totalXp - beforeBonus }
      notify(`Sequência: ${streak} dia(s)`)
      if (streak % 7 === 0 && d.streakShields < MAX_SHIELDS) {
        d = { ...d, streakShields: d.streakShields + 1 }
        notify(`🛡 ${streak} dias seguidos! Você ganhou um Escudo de sequência (${d.streakShields}/${MAX_SHIELDS}).`)
      }
    }
    return d
  }
}

export function addQuest(title: string, stat: Stat, difficulty: Difficulty, daily: boolean, times = 1, weekdays: number[] = [], dueDate: string | null = null, recur = '', petId: number | null = null, planId: number | null = null, exercise = '', time = '') {
  const r = daily || !RECURS.includes(recur) ? '' : recur
  update(d => (!title.trim() ? d : {
    ...d,
    quests: [...d.quests, {
      ...newQuest(title.trim(), stat, difficulty, daily, clamp(times, 1, 20)), weekdays: questDays(daily, weekdays),
      dueDate: daily ? null : dueDate ?? (r ? today() : null), recur: r, petId, planId, exercise: exercise.trim(), time: cleanTime(time)
    }]
  }))
}

/**
 * Desmarca uma quest marcada por engano: volta o progresso de hoje e devolve o XP e os cristais que ela deu.
 * Se ela completou a Missão Diária, o bônus e a sequência de hoje também voltam.
 */
export function uncheckQuest(id: number) {
  act('desmarcar', d0 => {
    const q = d0.quests.find(x => x.id === id)
    if (!q || !canUncheck(q)) return d0
    const t = today()
    const xp = q.countDate === t || q.lastDone === t ? q.earned : 0
    const wasDaily = q.daily && q.lastDone === t
    const wasFinished = q.lastDone === t
    let d: GameData = {
      ...d0,
      quests: d0.quests.map(x => x.id !== id ? x : x.recur
        ? { ...x, dueDate: x.prevDueDate, prevDueDate: null, lastDone: null, doneCount: 0, earned: 0, timesDone: Math.max(0, x.timesDone - (wasFinished ? 1 : 0)) }
        : { ...x, lastDone: null, doneCount: 0, earned: 0, timesDone: Math.max(0, x.timesDone - (wasFinished ? 1 : 0)) })
    }
    if (xp > 0) d = removeXp(d, xp, q.stat)
    if (q.petId !== null) d = { ...d, pets: d.pets.map(p => (p.id === q.petId ? { ...p, bond: Math.max(0, p.bond - 1) } : p)) }
    if (wasDaily && d.lastDailyClear === t) {
      if (d.player.streak > 0 && d.player.streak % 7 === 0) d = { ...d, streakShields: Math.max(0, d.streakShields - 1) }
      d = removeXp(d, d.dailyBonusXp, null)
      d = { ...d, lastDailyClear: '', dailyBonusXp: 0, dailyClears: d.dailyClears.filter(x => x !== t), hp: Math.max(1, d.hp - 20), player: { ...d.player, streak: Math.max(0, d.player.streak - 1) } }
    }
    notify(`Quest desmarcada: ${q.title}${xp > 0 ? ` (-${xp} XP)` : ''}`)
    return d
  })
}

/** Tira XP (desmarcar): pode voltar de nível e de atributo. Cristais também voltam. */
export function removeXp(d: GameData, amount: number, stat: Stat | null): GameData {
  if (amount <= 0) return d
  const p = d.player
  let level = p.level
  let xp = p.xp - amount
  while (xp < 0 && level > 1) { level--; xp += xpToNext(level) }
  if (xp < 0) xp = 0
  const stats = { ...p.stats }
  const statXp = { ...p.statXp }
  if (stat) {
    let sx = (statXp[stat] ?? 0) - amount
    let sv = stats[stat] ?? 1
    while (sx < 0 && sv > 1) { sv--; sx += statXpToNext(sv) }
    statXp[stat] = Math.max(0, sx)
    stats[stat] = sv
  }
  const day = today()
  return {
    ...d,
    crystals: Math.max(0, d.crystals - crystalsFor(amount)),
    xpByDate: { ...d.xpByDate, [day]: Math.max(0, (d.xpByDate[day] ?? 0) - amount) },
    player: { ...p, level, xp, totalXp: Math.max(0, p.totalXp - amount), stats, statXp },
    log: [{ date: stamp(), text: `Desmarcado (-${amount} XP)` }, ...d.log].slice(0, 100)
  }
}

export function editQuest(q: Quest) {
  update(d => (!q.title.trim() ? d : {
    ...d,
    quests: d.quests.map(x => (x.id === q.id ? {
      ...q, title: q.title.trim(), times: clamp(q.times, 1, 20), weekdays: questDays(q.daily, q.weekdays), time: cleanTime(q.time ?? ''),
      recur: q.daily || !RECURS.includes(q.recur) ? '' : q.recur,
      dueDate: q.daily ? null : q.dueDate ?? (RECURS.includes(q.recur) ? today() : null)
    } : x))
  }))
}

export function duplicateQuest(id: number) {
  update(d => {
    const i = d.quests.findIndex(q => q.id === id)
    if (i < 0) return d
    const copy: Quest = { ...d.quests[i], id: nextId(), lastDone: null, doneCount: 0, countDate: null, penalty: false }
    const quests = [...d.quests]
    quests.splice(i + 1, 0, copy)
    return { ...d, quests }
  })
}

export const deleteQuest = (id: number) => update(d => ({ ...d, quests: d.quests.filter(q => q.id !== id) }))

// ---- objetivos

export function addGoal(title: string, stat: Stat, target: number, unit: string, deadline: string | null, link: GoalLink = '', linkId: number | null = null) {
  update(d => {
    if (!title.trim() || !(target > 0)) return d
    const g: Goal = {
      id: nextId(), title: title.trim(), stat, target, unit: (unit.trim() || GOAL_LINK_INFO[link].unit), current: 0, deadline, milestones: 0, doneOn: null,
      link, linkId: link === 'CONTA' || link === 'QUEST' ? linkId : null, base: goalBase(d, link, linkId), since: today()
    }
    return { ...d, goals: [...d.goals, g] }
  })
}

/** Ponto de partida de um objetivo ligado (peso de hoje, vezes que a quest já foi feita). */
export function goalBase(d: GameData, link: GoalLink, linkId: number | null): number {
  if (link === 'PESO_PERDER' || link === 'PESO_GANHAR') return d.weights[d.weights.length - 1]?.kg ?? 0
  if (link === 'QUEST') return d.quests.find(q => q.id === linkId)?.timesDone ?? 0
  return 0
}

/**
 * Valor atual de um objetivo ligado a outra tela, calculado dos dados (null = manual ou sem dados).
 * Mesma regra do Android (Game.linkedValue).
 */
export function linkedValue(d: GameData, g: Goal): number | null {
  const since = g.since || '0000-00-00'
  const lastKg = d.weights[d.weights.length - 1]?.kg
  switch (g.link) {
    case 'SALDO': return round2(d.wallets.filter(w => w.kind !== 'CREDITO').reduce((a, w) => a + w.balance, 0))
    case 'CONTA': {
      const w = d.wallets.find(x => x.id === g.linkId)
      return w ? round2(w.balance + d.wallets.filter(x => x.parentId === w.id).reduce((a, x) => a + x.balance, 0)) : null
    }
    case 'PESO_PERDER': return lastKg === undefined || g.base <= 0 ? null : Math.max(0, round1(g.base - lastKg))
    case 'PESO_GANHAR': return lastKg === undefined || g.base <= 0 ? null : Math.max(0, round1(lastKg - g.base))
    case 'TREINOS': return d.workouts.filter(w => w.date >= since).length
    case 'ESTUDO': return round1(d.studySessions.filter(s => s.date >= since).reduce((a, s) => a + s.minutes, 0) / 60)
    case 'QUEST': { const q = d.quests.find(x => x.id === g.linkId); return q ? Math.max(0, q.timesDone - g.base) : null }
    case 'MISSAO': return d.dailyClears.filter(x => x >= since).length
    case 'SEQUENCIA': return d.player.streak
    default: return null
  }
}
const round1 = (v: number) => Math.round(v * 10) / 10
const round2 = (v: number) => Math.round(v * 100) / 100

/** Peso que o objetivo de peso quer alcançar (para mostrar "82,0 → 75,0 kg"). */
export const goalWeightTarget = (g: Goal) => g.link === 'PESO_PERDER' ? round1(g.base - g.target) : g.link === 'PESO_GANHAR' ? round1(g.base + g.target) : null

export function editGoal(g: Goal) {
  update(d => (!g.title.trim() || !(g.target > 0) ? d : { ...d, goals: d.goals.map(x => (x.id === g.id ? { ...g, title: g.title.trim(), unit: g.unit.trim() } : x)) }))
}

export const deleteGoal = (id: number) => act('objetivo', d => ({ ...d, goals: d.goals.filter(g => g.id !== id) }))

/** Coloca um valor no objetivo: cada 25% dá XP; chegar a 100% dá o prêmio grande. */
function applyGoalValue(d0: GameData, id: number, value: number): GameData {
  const g = d0.goals.find(x => x.id === id)
  if (!g || g.doneOn !== null) return d0
  const v = clamp(value, 0, g.target * 10)
  let d = d0
  let updated: Goal = { ...g, current: v }
  const reached = clamp(Math.floor((v / g.target) * 4), 0, 3)
  if (reached > g.milestones && v < g.target) {
    for (let i = 0; i < reached - g.milestones; i++) {
      d = gainXp(d, GOAL_MILESTONE_XP, g.stat, `Objetivo ${g.title}: marco de ${(g.milestones + i + 1) * 25}%`)
    }
    updated = { ...updated, milestones: reached }
  }
  if (v >= g.target) {
    updated = { ...updated, doneOn: today(), milestones: 3 }
    d = gainXp(d, GOAL_XP, g.stat, `OBJETIVO CONCLUÍDO: ${g.title}`)
    d = { ...d, crystals: d.crystals + 50 }
    notify(`🏆 Objetivo concluído: ${g.title}! +${GOAL_XP} XP e +50 💎`)
  }
  return { ...d, goals: d.goals.map(x => (x.id === id ? updated : x)) }
}

export function setGoalProgress(id: number, value: number) {
  act('progresso', d0 => applyGoalValue(d0, id, value))
}

/** Atualiza sozinho os objetivos ligados a outras telas (roda depois de toda mudança). */
export function syncGoals(d0: GameData): GameData {
  let d = d0
  for (const g0 of d0.goals) {
    if (!g0.link || g0.doneOn !== null) continue
    let g = g0
    // Objetivo de peso criado antes da primeira pesagem: começa a contar da primeira.
    if ((g.link === 'PESO_PERDER' || g.link === 'PESO_GANHAR') && g.base <= 0 && d.weights.length > 0) {
      g = { ...g, base: d.weights[d.weights.length - 1].kg }
      d = { ...d, goals: d.goals.map(x => (x.id === g.id ? g : x)) }
    }
    const v = linkedValue(d, g)
    if (v === null || Math.abs(v - g.current) < 1e-9) continue
    d = applyGoalValue(d, g.id, v)
  }
  return d
}

// ---------------------------------------------------------------- limpeza

export function daysSince(task: CleanTask): number | null {
  return task.lastDone ? daysBetween(task.lastDone, today()) : null
}

export function dueIn(task: CleanTask): number | null {
  if (task.weekdays.length > 0) return weekdayDueIn(task.weekdays, task.lastDone, today())
  const s = daysSince(task)
  return s === null ? null : task.everyDays - s
}

/** Dias fixos da semana: 0 = é hoje; negativo = um dia marcado passou sem fazer; positivo = faltam X dias. */
export function weekdayDueIn(days: number[], lastDone: string | null, now: string): number {
  let last = now
  for (let i = 0; i < 7; i++) { const x = addDays(now, -i); if (days.includes(isoWeekday(x) ?? 0)) { last = x; break } }
  if (lastDone === null || lastDone < last) return 0 - (daysBetween(last, now) ?? 0) || 0
  for (let i = 1; i <= 7; i++) if (days.includes(isoWeekday(addDays(now, i)) ?? 0)) return i
  return 7
}

export const isOverdue = (task: CleanTask) => (dueIn(task) ?? 0) <= 0 && task.lastDone !== today()

export const cleanXp = (task: CleanTask) => (task.everyDays <= 1 ? 20 : task.everyDays <= 7 ? 40 : 60)

export function completeClean(id: number) {
  act('limpeza', d0 => {
    const task = d0.cleanTasks.find(t => t.id === id)
    if (!task || task.lastDone === today()) return d0
    const d = { ...d0, cleanTasks: d0.cleanTasks.map(t => (t.id === id ? { ...t, lastDone: today() } : t)) }
    return gainXp(d, cleanXp(task), 'DISCIPLINA', `Limpeza: ${task.title}`)
  })
}

export function addCleanTask(room: string, title: string, everyDays: number, weekdays: number[] = []) {
  update(d => {
    if (!title.trim() || !room.trim()) return d
    return { ...d, cleanTasks: [...d.cleanTasks, { id: nextId(), room: room.trim(), title: title.trim(), everyDays: Math.max(1, everyDays), lastDone: null, weekdays: cleanDays(weekdays) }] }
  })
}

/** Corrige uma tarefa de limpeza (nome, cômodo, frequência ou dias da semana). */
export function editCleanTask(t: CleanTask) {
  update(d => (!t.title.trim() || !t.room.trim() ? d : {
    ...d,
    cleanTasks: d.cleanTasks.map(x => (x.id === t.id ? { ...t, title: t.title.trim(), room: t.room.trim(), everyDays: Math.max(1, t.everyDays), weekdays: cleanDays(t.weekdays) } : x))
  }))
}

/** Duplica um item logo abaixo do original. */
function dupAt<T extends { id: number }>(items: T[], id: number, change: (x: T) => T): T[] {
  const i = items.findIndex(x => x.id === id)
  if (i < 0) return items
  const out = [...items]
  out.splice(i + 1, 0, { ...change(items[i]), id: nextId() })
  return out
}
export const duplicateCleanTask = (id: number) => update(d => ({ ...d, cleanTasks: dupAt(d.cleanTasks, id, t => ({ ...t, lastDone: null })) }))
export const duplicateGoal = (id: number) => update(d => ({ ...d, goals: dupAt(d.goals, id, g => ({ ...g, current: 0, milestones: 0, doneOn: null })) }))
export const duplicatePlan = (id: number) => update(d => ({ ...d, plans: dupAt(d.plans, id, p => ({ ...p, name: `${p.name} (cópia)`, exercises: p.exercises.map(e => ({ ...e, muscles: [...e.muscles] })) })) }))
export const duplicateReward = (id: number) => update(d => ({ ...d, rewards: dupAt(d.rewards, id, r => ({ ...r })) }))

export const deleteCleanTask = (id: number) => update(d => ({ ...d, cleanTasks: d.cleanTasks.filter(t => t.id !== id) }))

export const nextDungeonStep = (): DungeonStep | undefined => S.data.dungeon.find(s => !s.done)
export const dungeonStepXp = (s: DungeonStep) => 50 * s.blocks

export function completeDungeonStep(id: number) {
  act('dungeon', d0 => {
    const next = d0.dungeon.find(s => !s.done)
    if (!next || next.id !== id) return d0
    let d: GameData = { ...d0, dungeon: d0.dungeon.map(s => (s.id === id ? { ...s, done: true } : s)) }
    d = gainXp(d, dungeonStepXp(next), 'DISCIPLINA', `Dungeon: ${next.title}`)
    if (d.dungeon.every(s => s.done)) {
      d = { ...d, dungeonClears: d.dungeonClears + 1 }
      d = gainXp(d, 300, 'DISCIPLINA', 'DUNGEON RESGATE CONCLUÍDA')
    }
    return d
  })
}

export const resetDungeon = () => update(d => ({ ...d, dungeon: d.dungeon.map(s => ({ ...s, done: false })) }))

export const estimateMinutes = (t: CleanTask) => (t.everyDays <= 1 ? 5 : t.everyDays <= 7 ? 10 : 15)

/** Escolhe as tarefas mais atrasadas que cabem em N minutos. */
export function quickClean(minutes = 15, tasks: CleanTask[] = S.data.cleanTasks): CleanTask[] {
  const candidates = tasks.filter(t => t.lastDone !== today())
    .sort((a, b) => (dueIn(a) ?? -Infinity) - (dueIn(b) ?? -Infinity))
  const picked: CleanTask[] = []
  let left = minutes
  for (const t of candidates) {
    const m = estimateMinutes(t)
    if (m <= left) { picked.push(t); left -= m }
    if (left < 5) break
  }
  return picked
}

// ------------------------------------------------------------------ timer

const setTimer = (d: GameData, t: Partial<TimerState>): GameData => ({ ...d, timer: { ...d.timer, ...t } })

export function setTimerDurations(focusMin: number, breakMin: number) {
  update(d => (d.timer.phase !== 'PARADO' ? d : setTimer(d, { focusMin: clamp(focusMin, 1, 120), breakMin: clamp(breakMin, 1, 60) })))
}

export function setTimerLabel(label: string, stat: Stat) {
  update(d => (d.timer.phase !== 'PARADO' ? d : setTimer(d, { label, stat })))
}

export function startFocus() {
  update(d => setTimer(d, { phase: 'FOCO', endAt: Date.now() + d.timer.focusMin * 60_000, paused: false, pausedRemainingMs: 0 }))
}

export function pauseTimer() {
  update(d => {
    const t = d.timer
    if (t.phase === 'PARADO' || t.paused) return d
    return setTimer(d, { paused: true, pausedRemainingMs: Math.max(0, t.endAt - Date.now()), endAt: 0 })
  })
}

export function resumeTimer() {
  update(d => (!d.timer.paused ? d : setTimer(d, { paused: false, endAt: Date.now() + d.timer.pausedRemainingMs, pausedRemainingMs: 0 })))
}

export const stopTimer = () => update(d => setTimer(d, { phase: 'PARADO', endAt: 0, paused: false, pausedRemainingMs: 0 }))
export const setStrict = (on: boolean) => update(d => setTimer(d, { strict: on }))

/** Modo foco rígido: o jogador saiu do app durante o foco. */
export function failFocus() {
  update(d => {
    const t = d.timer
    if (t.phase !== 'FOCO' || t.paused) return d
    hooks.play('penalty', 1)
    notify('☠ Bloco falhou: você saiu do app durante o foco. Sem XP desta vez.')
    return addLog(setTimer(d, { phase: 'PARADO', endAt: 0, paused: false, pausedRemainingMs: 0 }), `Bloco de foco falhou (saiu do app): ${t.label}`)
  })
}

export function blockXp(t: TimerState = S.data.timer): number {
  const base = Math.max(5, t.focusMin)
  return t.stat === 'DISCIPLINA' ? Math.floor(base * 3 / 2) : base
}

export function remainingMs(t: TimerState = S.data.timer): number {
  if (t.phase === 'PARADO') return t.focusMin * 60_000
  if (t.paused) return t.pausedRemainingMs
  return Math.max(0, t.endAt - S.now)
}

function checkTimer() {
  const t = S.data.timer
  if (t.phase === 'PARADO' || t.paused || t.endAt <= 0) return
  if (Date.now() < t.endAt) return
  update(d0 => {
    const t = d0.timer
    const nowMs = Date.now()
    if (t.phase === 'FOCO') {
      const day = today()
      const blocks = t.blocksDate === day ? t.blocksToday + 1 : 1
      const breakEnd = t.endAt + t.breakMin * 60_000
      const nt: Partial<TimerState> = breakEnd > nowMs
        ? { phase: 'PAUSA', endAt: breakEnd, blocksToday: blocks, blocksDate: day }
        : { phase: 'PARADO', endAt: 0, blocksToday: blocks, blocksDate: day }
      hooks.phaseEnd()
      notify(`Bloco ${blocks} concluído! Pausa de ${t.breakMin} min: levante, beba água. Nada de deitar.`)
      return gainXp(setTimer(d0, nt), blockXp(t), t.stat, `Bloco de foco: ${t.label}`)
    }
    if (t.phase === 'PAUSA') {
      hooks.phaseEnd()
      notify('Pausa encerrada. Próximo bloco te espera.')
      return setTimer(d0, { phase: 'PARADO', endAt: 0 })
    }
    return d0
  })
}

/** Chamado a cada segundo. */
export function tick() {
  if (!S.initialized) return
  S.now = Date.now()
  checkNewDay()
  checkTimer()
  tickRaid()
  emit()
}

// ----------------------------------------------------------------- treino

export const workoutXp = (minutes: number) => clamp(Math.floor(minutes / 2), 10, 60)

export function splitLabel(split: StatMap): string {
  const entries = (Object.entries(split) as [Stat, number][]).filter(([, v]) => v > 0)
  const total = Math.max(1, entries.reduce((a, [, v]) => a + v, 0))
  return entries.sort((a, b) => b[1] - a[1]).map(([k, v]) => `${STAT_INFO[k].short} ${Math.floor(v * 100 / total)}%`).join(' · ')
}

export function logPlan(plan: WorkoutPlan, minutes: number, done: string[], notes: string) {
  act('treino', d0 => {
    const w = {
      id: nextId(), date: today(), type: 'OUTRO' as const, minutes, notes: notes.trim(),
      planName: plan.name, place: plan.place, statSplit: plan.statSplit, exercisesDone: done,
      muscles: [...new Set(plan.exercises.filter(e => done.length === 0 || done.includes(e.name)).flatMap(e => e.muscles))]
    }
    const d = gainXpSplit({ ...d0, workouts: [w, ...d0.workouts] }, workoutXp(minutes), plan.statSplit, `Treino: ${plan.name} (${minutes} min)`)
    return completeLinkedQuests(d, plan.id, done.length ? done : plan.exercises.map(e => e.name))
  })
}

/** A quest está valendo agora (não feita, é dia dela e não está só agendada para depois)? */
const availableNow = (q: Quest) => !q.penalty && !isDone(q) && (!q.daily || activeOn(q)) && !isScheduled(q)

/**
 * Quests ligadas ao treino: registrar o treino [planId] (ou fazer um dos [exercises]) conclui sozinho.
 * Mesma regra do Android (Game.completeLinkedQuests).
 */
export function completeLinkedQuests(d0: GameData, planId: number | null, exercises: string[]): GameData {
  const names = new Set(exercises.map(e => e.trim().toLowerCase()))
  let d = d0
  for (const q of d0.quests) {
    if (!availableNow(q) || (q.planId === null && !q.exercise)) continue
    const hit = q.exercise
      ? names.has(q.exercise.toLowerCase()) && (q.planId === null || planId === null || q.planId === planId)
      : q.planId === planId
    if (!hit) continue
    d = completeQuestIn(d, q.id)
    notify(`✔ Quest concluída pelo treino: ${q.title}`)
  }
  return d
}

/** Cria uma quest ligada a um treino (botão "Virar quest" do treino). */
export function addPlanQuest(plan: WorkoutPlan, weekdays: number[], weekly: boolean) {
  const stat = (Object.entries(plan.statSplit) as [Stat, number][]).sort((a, b) => b[1] - a[1])[0]?.[0] ?? 'FORCA'
  addQuest(`Treino: ${plan.name}`, stat, 'C', !weekly, 1, weekly ? [] : weekdays, null, weekly ? 'SEMANAL' : '', null, plan.id)
}

export function savePlan(plan: WorkoutPlan) {
  update(d => {
    if (!plan.name.trim()) return d
    return d.plans.some(p => p.id === plan.id)
      ? { ...d, plans: d.plans.map(p => (p.id === plan.id ? plan : p)) }
      : { ...d, plans: [...d.plans, { ...plan, id: nextId() }] }
  })
}

/** Apaga o treino; as quests ligadas a ele continuam, só perdem a ligação. */
export const deletePlan = (id: number) => update(d => ({ ...d, plans: d.plans.filter(p => p.id !== id), quests: d.quests.map(q => (q.planId === id ? { ...q, planId: null } : q)) }))
export const deleteWorkout = (id: number) => update(d => ({ ...d, workouts: d.workouts.filter(w => w.id !== id) }))

/**
 * Melhor série do exercício. Com peso: a de maior 1RM estimado. Só com o peso do corpo
 * (flexão, agachamento livre...): a de mais repetições. Igual ao Android.
 */
export function bestLift(exercise: string, d: GameData = S.data) {
  const all = d.lifts.filter(x => x.exercise === exercise)
  const w = all.filter(x => x.weightKg > 0)
  if (w.length) return w.reduce((a, b) => (oneRepMax(b) > oneRepMax(a) ? b : a))
  return all.length ? all.reduce((a, b) => (b.reps > a.reps ? b : a)) : undefined
}

/** Peso 0 = só o peso do corpo: o recorde passa a ser o número de repetições. */
export const liftScore = (l: LiftRecord) => (l.weightKg > 0 ? oneRepMax(l) : l.reps)
export const liftLabel = (l: LiftRecord) => (l.weightKg > 0 ? `${fmtKg(l.weightKg)} x ${l.reps}` : `peso do corpo x ${l.reps}`)

export function logLift(exercise: string, weightKg: number, reps: number) {
  act('série', d0 => {
    if (!exercise.trim() || !(weightKg >= 0) || !(reps > 0)) return d0
    const bodyweight = weightKg <= 0
    const same = d0.lifts.filter(l => l.exercise === exercise && (l.weightKg <= 0) === bodyweight)
    const previous = same.length ? Math.max(...same.map(liftScore)) : null
    const rec = { id: nextId(), date: today(), exercise: exercise.trim(), weightKg: Math.max(0, weightKg), reps }
    let d: GameData = { ...d0, lifts: [rec, ...d0.lifts] }
    d = gainXp(d, 10, 'FORCA', `Série: ${exercise} ${liftLabel(rec)}`)
    if (previous !== null && liftScore(rec) > previous) d = gainXp(d, 40, 'FORCA', `NOVO RECORDE em ${exercise}`)
    return completeLinkedQuests(d, null, [exercise])
  })
}

export const deleteLift = (id: number) => update(d => ({ ...d, lifts: d.lifts.filter(l => l.id !== id) }))

// --------------------------------------------------------------- migração

/** Converte dados de versões antigas para o formato atual, sem perder nada. */
export function migrate(d0: GameData): GameData {
  let d = d0
  if (d.fixVersion < 1) {
    const gifts = d.log.filter(e => e.text.startsWith('Despertar concluído') || e.text.startsWith('CONQUISTA: Despertar'))
    const giftXp = gifts.reduce((a, e) => a + Number(/\+(\d+) XP/.exec(e.text)?.[1] ?? 0), 0)
    let p: Player = { ...d.player, freePoints: 0 }
    if (giftXp > 0 && p.prestige === 0) {
      const total = Math.max(0, p.totalXp - giftXp)
      let level = 1, xp = total
      while (level < MAX_LEVEL && xp >= xpToNext(level)) { xp -= xpToNext(level); level++ }
      let disXp = (p.statXp.DISCIPLINA ?? 0) - 50
      let disLv = p.stats.DISCIPLINA ?? 1
      while (disXp < 0 && disLv > 1) { disLv--; disXp += statXpToNext(disLv) }
      p = { ...p, level, xp, totalXp: total, statXp: { ...p.statXp, DISCIPLINA: Math.max(0, disXp) }, stats: { ...p.stats, DISCIPLINA: disLv } }
      let left = giftXp
      const byDate: Record<string, number> = {}
      for (const k of Object.keys(d.xpByDate).sort()) {
        const v = d.xpByDate[k]
        const take = Math.min(v, left)
        left -= take
        if (v - take > 0) byDate[k] = v - take
      }
      d = { ...d, xpByDate: byDate, log: d.log.filter(e => !gifts.includes(e)) }
    }
    const ach = { ...d.achievements }
    delete ach.despertar
    d = { ...d, player: p, achievements: ach, fixVersion: 1 }
  }
  if (d.fixVersion < 2) {
    // Água passa de copos para ml (copo de 250 ml).
    d = { ...d, waterMl: d.waterDate === today() ? d.waterCups * 250 : 0, waterGoalMl: clamp(d.waterGoal * 250, 500, 6000), fixVersion: 2 }
  }
  if (d.financeVersion < 1) {
    type Old = { id: number; date: string; amount: number; category?: string; description?: string; essential?: boolean; name?: string; total?: number; paid?: number }
    const tx: Transaction[] = [
      ...(d.expenses as Old[]).map(e => ({
        id: e.id, date: e.date, amount: e.amount, income: false, walletId: null, category: (e.category ?? 'OUTROS') as Transaction['category'],
        description: e.description ?? '', essential: e.essential ?? true, billId: null, billMonth: null, transferTo: null
      })),
      ...(d.incomes as Old[]).map(e => ({
        id: e.id, date: e.date, amount: e.amount, income: true, walletId: null, category: null,
        description: e.description ?? '', essential: true, billId: null, billMonth: null, transferTo: null
      }))
    ]
    const ym = thisMonth()
    const bills = (d.debts as Old[]).filter(x => (x.paid ?? 0) < (x.total ?? 0) - 0.005).map(x => ({
      id: x.id, name: x.name ?? 'Dívida', amount: Math.max(0, (x.total ?? 0) - (x.paid ?? 0)), kind: 'UNICA' as const,
      dueDay: lengthOfMonth(ym), startMonth: ym, installments: 1, paidMonths: [], category: 'CONTAS' as const, walletId: null, active: true
    }))
    d = {
      ...d,
      transactions: [...d.transactions, ...tx].sort((a, b) => b.id - a.id),
      bills: [...d.bills, ...bills],
      expenses: [], incomes: [], debts: [],
      financeVersion: 1
    }
  }
  return d
}

// -------------------------------------------------------------- aparência

export const THEME_LABEL: Record<string, string> = {
  SISTEMA: 'Sistema', MONARCA: 'Monarca das Sombras', PORTAL_VERMELHO: 'Portal Vermelho',
  MANHWA: 'Manhwa', RANK_S: 'Rank S', RANK_E: 'Rank E'
}

export function careerTheme(p: Player = S.data.player): string {
  if (p.prestige > 0 || p.level >= 70) return 'RANK_S'
  if (p.level >= 50) return 'MONARCA'
  if (p.level >= 35) return 'PORTAL_VERMELHO'
  if (p.level >= 20) return 'MANHWA'
  if (p.level >= 10) return 'SISTEMA'
  return 'RANK_E'
}

export const CAREER_STEPS: [number, string][] = [[1, 'RANK_E'], [10, 'SISTEMA'], [20, 'MANHWA'], [35, 'PORTAL_VERMELHO'], [50, 'MONARCA'], [70, 'RANK_S']]

export const effectiveTheme = () => (S.data.settings.careerTheme ? careerTheme() : S.data.settings.theme)
export const setCareerTheme = (on: boolean) => update(d => ({ ...d, settings: { ...d.settings, careerTheme: on } }))
export const setTheme = (name: string) => update(d => ({ ...d, settings: { ...d.settings, theme: name } }))
export const setSound = (on: boolean) => update(d => ({ ...d, settings: { ...d.settings, soundEnabled: on } }))
export const setVolume = (v: number) => update(d => ({ ...d, settings: { ...d.settings, sfxVolume: clamp(v, 0, 1) } }))
export const avatarChanged = () => update(d => ({ ...d, settings: { ...d.settings, avatarVersion: Date.now() } }))
export const markSplash = () => update(d => ({ ...d, settings: { ...d.settings, lastSplashDate: today() } }))

export function completeOnboarding(name: string, profile: DietProfile, weightKg: number | null, career: boolean, theme: string) {
  update(d => {
    let nd: GameData = {
      ...d,
      player: { ...d.player, name: name.trim() || 'Caçador' },
      dietProfile: profile,
      settings: { ...d.settings, onboarded: true, careerTheme: career, theme }
    }
    if (weightKg !== null && weightKg >= 20 && weightKg <= 400 && !nd.weights.some(w => w.date === today())) {
      nd = { ...nd, weights: [...nd.weights, { date: today(), kg: weightKg }].sort((a, b) => a.date.localeCompare(b.date)) }
    }
    // Sem XP de presente: o Jogador começa no nível 1.
    return addLog(nd, `Jogador registrado: ${nd.player.name}`)
  })
}

// ------------------------------------------------------------- conquistas

function checkAchievements(d0: GameData): GameData {
  const news = ACHIEVEMENTS.filter(a => !(a.id in d0.achievements) && a.done(d0))
  if (news.length === 0) return d0
  let d: GameData = { ...d0, achievements: { ...d0.achievements } }
  for (const a of news) d.achievements[a.id] = today()
  for (const a of news) {
    d = gainXp(d, 50, null, `CONQUISTA: ${a.name}`)
    notify(`Novo título liberado: "${a.title}" (equipe no Status)`)
  }
  return d
}

export const equipTitle = (t: string) => update(d => ({ ...d, equippedTitle: t }))
export const displayTitle = () => S.data.equippedTitle || title(S.data.player.level)

// ------------------------------------------------------- relatório semanal

export function weekReport(d: GameData = S.data) {
  const t = today()
  const start = addDays(t, -6)
  const days = new Set(Array.from({ length: 7 }, (_, i) => addDays(t, -i)))
  const weights = d.weights.filter(w => w.date >= addDays(t, -7))
  return {
    xp: Object.entries(d.xpByDate).filter(([k]) => days.has(k)).reduce((a, [, v]) => a + v, 0),
    dailyDone: new Set([...d.dailyClears, d.lastDailyClear].filter(x => days.has(x))).size,
    spent: d.transactions.filter(x => x.date >= start && !x.income && x.transferTo === null).reduce((a, x) => a + x.amount, 0),
    workouts: d.workouts.filter(w => w.date >= start).length,
    workoutMinutes: d.workouts.filter(w => w.date >= start).reduce((a, w) => a + w.minutes, 0),
    studyMinutes: d.studySessions.filter(s => s.date >= start).reduce((a, s) => a + s.minutes, 0),
    weightDelta: weights.length >= 2 ? weights[weights.length - 1].kg - weights[0].kg : null
  }
}

// ------------------------------------------------------------ arquivo histórico

export const KEEP_TX_DAYS = 365
export const KEEP_MEAL_DAYS = 90

export function splitForArchive(d: GameData, now: string): [GameData, Archive] {
  const txCut = addDays(now, -KEEP_TX_DAYS)
  const mealCut = addDays(now, -KEEP_MEAL_DAYS)
  const oldTx = d.transactions.filter(t => t.date < txCut)
  const oldMeals = d.meals.filter(m => m.date < mealCut)
  return [
    { ...d, transactions: d.transactions.filter(t => t.date >= txCut), meals: d.meals.filter(m => m.date >= mealCut) },
    { transactions: oldTx, meals: oldMeals }
  ]
}

function uniqById<T extends { id: number; date: string }>(xs: T[]): T[] {
  const seen = new Set<number>()
  const out = xs.filter(x => (seen.has(x.id) ? false : (seen.add(x.id), true)))
  return out.map((x, i) => [x, i] as const).sort((a, b) => (b[0].date.localeCompare(a[0].date)) || a[1] - b[1]).map(p => p[0])
}

export function mergeArchive(a: Archive, b: Archive): Archive {
  return { transactions: uniqById([...b.transactions, ...a.transactions]), meals: uniqById<Meal>([...b.meals, ...a.meals]) }
}

export function withArchive(d: GameData, a: Archive): GameData {
  return {
    ...d,
    transactions: uniqById([...d.transactions, ...a.transactions]),
    meals: uniqById<Meal>([...d.meals, ...a.meals]),
    archivedTx: 0,
    archivedMeals: 0
  }
}

// ------------------------------------------------------------ peso

export interface WeightProgress {
  start: WeightEntry; current: WeightEntry; lowest: WeightEntry; change: number
  goalFraction: number | null; weeklyRate: number | null; eta: string | null; goalReachedOn: string | null
}

export function weightProgress(weights: WeightEntry[], goal: number, now: string): WeightProgress | null {
  const ws = [...weights].sort((a, b) => a.date.localeCompare(b.date))
  if (ws.length === 0) return null
  const start = ws[0], current = ws[ws.length - 1]
  const losing = goal > 0 && goal < start.kg
  const fraction = goal > 0 && Math.abs(start.kg - goal) > 0.01 ? clamp((start.kg - current.kg) / (start.kg - goal), 0, 1) : null

  const since = addDays(now, -42)
  const recent = ws.filter(w => w.date >= since && daysBetween(w.date, now) !== null)
  let rate: number | null = null
  if (recent.length >= 2 && (daysBetween(recent[0].date, recent[recent.length - 1].date) ?? 0) >= 7) {
    const xs = recent.map(w => daysBetween(recent[0].date, w.date)!)
    const ys = recent.map(w => w.kg)
    const mx = xs.reduce((a, b) => a + b, 0) / xs.length
    const my = ys.reduce((a, b) => a + b, 0) / ys.length
    const den = xs.reduce((a, x) => a + (x - mx) ** 2, 0)
    if (den > 0) rate = xs.reduce((a, x, i) => a + (x - mx) * (ys[i] - my), 0) / den * 7
  }

  const reached = goal > 0 ? ws.find(w => (losing ? w.kg <= goal : w.kg >= goal))?.date ?? null : null
  let eta: string | null = null
  if (goal > 0 && rate !== null && reached === null && Math.abs(rate) >= 0.05) {
    const remaining = goal - current.kg
    if (remaining / rate > 0) {
      const days = Math.trunc(remaining / (rate / 7))
      if (days >= 1 && days <= 3 * 365) eta = addDays(now, days)
    }
  }
  return {
    start, current, lowest: ws.reduce((a, b) => (b.kg < a.kg ? b : a)), change: current.kg - start.kg,
    goalFraction: fraction, weeklyRate: rate, eta, goalReachedOn: reached
  }
}

export const deleteWeight = (date: string) => act('pesagem', d => ({ ...d, weights: d.weights.filter(w => w.date !== date) }))

// ------------------------------------------------------------ backup / início

export { normalize }

export function resetAll() {
  update(() => newGameData({ lastDayChecked: today() }))
  notify('Progresso zerado. Um novo despertar.')
}

// ---------------------------------------------------------- acessibilidade

export function setA11y(a: import('./models').Accessibility) {
  update(d => ({ ...d, settings: { ...d.settings, a11y: { ...a, fontScale: Math.min(2, Math.max(0.85, a.fontScale)) } } }))
}

// ---------------------------------------------------------------- barra de atalhos

/**
 * Fixa ou tira uma seção da barra de baixo. Com a barra cheia, a nova entra no lugar da última.
 * Mesma regra do Android (Game.togglePin).
 */
export function togglePin(section: string, label: string) {
  update(d => {
    const bar = d.settings.navBar
    if (bar.includes(section)) {
      notify(`${label} saiu da barra. Continua em Mais.`)
      return { ...d, settings: { ...d.settings, navBar: bar.filter(x => x !== section) } }
    }
    const next = bar.length >= NAV_MAX ? [...bar.slice(0, NAV_MAX - 1), section] : [...bar, section]
    notify(bar.length >= NAV_MAX ? `${label} entrou na barra no lugar de ${NAV_LABEL[bar[NAV_MAX - 1]] ?? 'outra seção'}.` : `${label} fixada na barra de baixo.`)
    return { ...d, settings: { ...d.settings, navBar: next } }
  })
}

export function setNavBar(list: string[]) {
  update(d => ({ ...d, settings: { ...d.settings, navBar: [...new Set(list.filter(x => NAV_SECTIONS.includes(x)))].slice(0, NAV_MAX) } }))
}

export const NAV_LABEL: Record<string, string> = {
  QUESTS: 'Quests', AGENDA: 'Agenda', LIMPEZA: 'Limpeza', TREINO: 'Treino', FINANCAS: 'Finanças', DIETA: 'Dieta', ESTUDOS: 'Estudos',
  INVENTARIO: 'Inventário', PETS: 'Pets', LOJA: 'Loja', CONFIG: 'Configurações'
}
