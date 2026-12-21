// Datas no formato do Android (yyyy-MM-dd), sempre no fuso do aparelho.
// As contas de dias usam meio-dia UTC para não sofrer com horário de verão.

const pad = (n: number, l = 2) => String(n).padStart(l, '0')

export function isoOf(d: Date): string {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

let fixedToday: string | null = null
/** Só para os testes: fixa o "hoje". */
export function setTodayForTest(iso: string | null) { fixedToday = iso }

export function todayIso(): string {
  return fixedToday ?? isoOf(new Date())
}

export function parseIso(iso: string): number | null {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso)
  if (!m) return null
  const t = Date.UTC(+m[1], +m[2] - 1, +m[3], 12)
  const d = new Date(t)
  if (d.getUTCMonth() !== +m[2] - 1) return null
  return Math.round(t / 86_400_000 - 0.5) // número do dia
}

export function fromDayNumber(n: number): string {
  const d = new Date((n + 0.5) * 86_400_000)
  return `${d.getUTCFullYear()}-${pad(d.getUTCMonth() + 1)}-${pad(d.getUTCDate())}`
}

/** Dia da semana ISO: 1 = segunda ... 7 = domingo (null se a data for inválida). */
export function isoWeekday(iso: string): number | null {
  const n = parseIso(iso)
  return n === null ? null : (((n + 3) % 7) + 7) % 7 + 1
}

export function addDays(iso: string, days: number): string {
  const n = parseIso(iso)
  return n === null ? iso : fromDayNumber(n + days)
}

/** Dias de a até b (b - a). null se alguma data for inválida. */
export function daysBetween(a: string, b: string): number | null {
  const x = parseIso(a), y = parseIso(b)
  return x === null || y === null ? null : y - x
}

export function isValidIso(iso: string): boolean { return parseIso(iso) !== null }

// ---- meses (yyyy-MM)

export const monthOf = (iso: string) => iso.substring(0, 7)
export const thisMonth = () => monthOf(todayIso())

export function addMonths(ym: string, k: number): string {
  const [y, m] = ym.split('-').map(Number)
  const total = y * 12 + (m - 1) + k
  return `${Math.floor(total / 12)}-${pad((total % 12) + 1)}`
}

export function monthsBetween(a: string, b: string): number {
  const [y1, m1] = a.split('-').map(Number)
  const [y2, m2] = b.split('-').map(Number)
  return (y2 * 12 + m2) - (y1 * 12 + m1)
}

export function lengthOfMonth(ym: string): number {
  const [y, m] = ym.split('-').map(Number)
  return new Date(Date.UTC(y, m, 0)).getUTCDate()
}

export const isValidMonth = (ym: string) => /^\d{4}-\d{2}$/.test(ym) && +ym.substring(5) >= 1 && +ym.substring(5) <= 12

/** Idade completa em anos na data de hoje. */
export function yearsBetween(birthIso: string, today: string): number | null {
  if (!isValidIso(birthIso) || !isValidIso(today)) return null
  const [by, bm, bd] = birthIso.split('-').map(Number)
  const [ty, tm, td] = today.split('-').map(Number)
  let y = ty - by
  if (tm < bm || (tm === bm && td < bd)) y--
  return y
}

/** Dia do ano (1-366), usado para sortear a penalidade como no Android. */
export function dayOfYear(iso: string): number {
  const n = parseIso(iso)!
  const jan1 = parseIso(iso.substring(0, 4) + '-01-01')!
  return n - jan1 + 1
}

/** Semana ISO (ex.: 2026-W51). */
export function weekId(iso: string = todayIso()): string {
  const n = parseIso(iso)!
  const d = new Date((n + 0.5) * 86_400_000)
  const day = (d.getUTCDay() + 6) % 7 // segunda = 0
  const thursday = new Date(d.getTime() + (3 - day) * 86_400_000)
  const year = thursday.getUTCFullYear()
  const jan1 = Date.UTC(year, 0, 1, 12)
  const week = Math.floor(Math.round((thursday.getTime() - jan1) / 86_400_000) / 7) + 1
  return `${year}-W${pad(week)}`
}

/** "dd/MM HH:mm", usado no histórico. */
export function stamp(): string {
  const d = new Date()
  return `${pad(d.getDate())}/${pad(d.getMonth() + 1)} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

export const MONTHS_SHORT = ['jan', 'fev', 'mar', 'abr', 'mai', 'jun', 'jul', 'ago', 'set', 'out', 'nov', 'dez']
export const MONTHS_LONG = ['janeiro', 'fevereiro', 'março', 'abril', 'maio', 'junho', 'julho', 'agosto', 'setembro', 'outubro', 'novembro', 'dezembro']
export const WEEKDAYS = ['dom', 'seg', 'ter', 'qua', 'qui', 'sex', 'sáb']

/** "20/12" */
export function shortDateBr(iso: string): string {
  return iso.length >= 10 ? `${iso.substring(8, 10)}/${iso.substring(5, 7)}` : iso
}

/** "Hoje", "Ontem" ou "seg, 14/12" */
export function dayLabel(iso: string): string {
  const t = todayIso()
  if (iso === t) return 'Hoje'
  if (iso === addDays(t, -1)) return 'Ontem'
  const n = parseIso(iso)
  if (n === null) return iso
  const wd = new Date((n + 0.5) * 86_400_000).getUTCDay()
  return `${WEEKDAYS[wd]}, ${shortDateBr(iso)}${iso.substring(0, 4) !== t.substring(0, 4) ? '/' + iso.substring(0, 4) : ''}`
}

export function monthLabel(ym: string): string {
  const [y, m] = ym.split('-').map(Number)
  return `${MONTHS_LONG[m - 1]} de ${y}`
}

// ---- máscara dd/mm/aaaa (só números)

export function isoToDateDigits(iso: string): string {
  return isValidIso(iso) ? iso.substring(8, 10) + iso.substring(5, 7) + iso.substring(0, 4) : ''
}

export function dateDigitsToIso(digits: string): string | null {
  if (digits.length !== 8) return null
  const iso = `${digits.substring(4, 8)}-${digits.substring(2, 4)}-${digits.substring(0, 2)}`
  return isValidIso(iso) ? iso : null
}

export function maskDate(digits: string): string {
  const d = digits.replace(/\D/g, '').substring(0, 8)
  if (d.length <= 2) return d
  if (d.length <= 4) return d.substring(0, 2) + '/' + d.substring(2)
  return d.substring(0, 2) + '/' + d.substring(2, 4) + '/' + d.substring(4)
}
