import type { ComponentChildren } from 'preact'

export type CSS = Record<string, string | number>
import { useEffect, useRef, useState } from 'preact/hooks'
import { S, subscribe } from '../game/game'
import type { GameData } from '../game/models'
import { dateDigitsToIso, isoToDateDigits, maskDate } from '../game/dates'
import { play } from './sfx'
import { SYS_ICONS } from './sysIcons'
import { setHideMoney } from '../game/finance'
import { cleanTime } from '../game/agenda'

/** Redesenha o componente sempre que o estado do jogo muda. */
export function useGame(): GameData {
  const [, setN] = useState(0)
  useEffect(() => subscribe(() => setN(x => x + 1)), [])
  return S.data
}

/** Janela do Sistema (estilo Solo Leveling): cantos cortados, contorno duplo brilhante e título com o ícone "!". */
export function Panel(p: { title?: string; right?: ComponentChildren; accent?: string; children: ComponentChildren; id?: string }) {
  return (
    <section class="panel" id={p.id} style={p.accent ? { '--accent': p.accent } as CSS : undefined}>
      <div class="pfx" aria-hidden="true"><div class="glow"><i /></div><div class="frame" /></div>
      {p.title && (
        <div class="sys-title">
          <span class="bang">!</span>
          <span class="t">{p.title}</span>
          {p.right && <span class="right">{p.right}</span>}
        </div>
      )}
      {p.children}
    </section>
  )
}

/** Separador com título no meio, como nas janelas do Sistema. */
export function Divider(p: { title: string; accent?: string }) {
  return <div class="panel-title" style={p.accent ? { '--accent': p.accent } as CSS : undefined}>{p.title}</div>
}

export function Hint(p: { children: ComponentChildren }) {
  return <div class="hint">{p.children}</div>
}

export function Btn(p: {
  children: ComponentChildren; onClick?: () => void; color?: string; full?: boolean; sm?: boolean; solid?: boolean
  disabled?: boolean; silent?: boolean; style?: CSS; type?: 'submit' | 'button'; 'aria-label'?: string
}) {
  return (
    <button
      type={p.type ?? 'button'}
      aria-label={p['aria-label']}
      class={`btn${p.full ? ' full' : ''}${p.sm ? ' sm' : ''}${p.solid ? ' solid' : ''}`}
      style={{ ...(p.color ? { '--c': p.color } : {}), ...p.style } as CSS}
      disabled={p.disabled}
      onClick={() => { if (!p.silent) play('click', 0.5); p.onClick?.() }}
    >{p.children}</button>
  )
}

export function Chip(p: { label: ComponentChildren; on: boolean; onClick: () => void; color?: string }) {
  return (
    <button type="button" class={`chip${p.on ? ' on' : ''}`} style={p.color ? { '--c': p.color } as CSS : undefined}
      onClick={() => { play('click', 0.4); p.onClick() }}>{p.label}</button>
  )
}

export function Chips(p: { children: ComponentChildren }) {
  return <div class="chips">{p.children}</div>
}

export function Bar(p: { value: number; color?: string; height?: number }) {
  const v = isFinite(p.value) ? Math.max(0, Math.min(1, p.value)) : 0
  return (
    <div class="bar" style={p.height ? { height: `${p.height}px` } : undefined}>
      <i style={{ width: `${v * 100}%`, ...(p.color ? { '--c': p.color } : {}) } as CSS} />
    </div>
  )
}

export function TaskRow(p: {
  title: ComponentChildren; subtitle?: ComponentChildren; done: boolean; badge?: string
  onCheck: () => void; onMore?: () => void; moreIcon?: string
  /** Tocar na caixa de uma tarefa feita: desmarcar (marcada por engano). */
  onUncheck?: () => void
}) {
  return (
    <div class={`task${p.done ? ' done' : ''}`}>
      <button type="button" class={`check${p.done ? ' on' : ''}`} aria-label="Marcar como feita"
        onClick={() => { if (!p.done) { play('check'); p.onCheck() } else p.onUncheck?.() }}>{p.done ? '✓' : ''}</button>
      <div class="grow">
        <div class="t">{p.title}</div>
        {p.subtitle && <div class="muted small">{p.subtitle}</div>}
      </div>
      {p.badge && !p.done && <span class="badge">{p.badge}</span>}
      {p.onMore && <button type="button" class="icon-btn" aria-label="Opções" onClick={p.onMore}>{p.moreIcon ?? '⋯'}</button>}
    </div>
  )
}

export function Switch(p: { on: boolean; onChange: (v: boolean) => void; label?: string }) {
  return (
    <button type="button" role="switch" aria-checked={p.on} aria-label={p.label} class={`switch${p.on ? ' on' : ''}`}
      onClick={() => { play(p.on ? 'uncheck' : 'check', 0.6); p.onChange(!p.on) }} />
  )
}

export function SwitchRow(p: { title: string; subtitle?: string; on: boolean; onChange: (v: boolean) => void }) {
  return (
    <div class="row" style={{ margin: '8px 0' }}>
      <div class="grow"><div>{p.title}</div>{p.subtitle && <div class="muted small">{p.subtitle}</div>}</div>
      <Switch on={p.on} onChange={p.onChange} label={p.title} />
    </div>
  )
}

export function Stepper(p: { label: string; value: number; unit?: string; min: number; max: number; step?: number; onChange: (v: number) => void }) {
  const step = p.step ?? 1
  return (
    <div class="row" style={{ margin: '8px 0' }}>
      <div class="grow">{p.label}</div>
      <div class="stepper">
        <Btn sm color="var(--muted)" onClick={() => p.onChange(Math.max(p.min, p.value - step))}>−</Btn>
        <span class="v">{p.value}{p.unit ? ` ${p.unit}` : ''}</span>
        <Btn sm onClick={() => p.onChange(Math.min(p.max, p.value + step))}>+</Btn>
      </div>
    </div>
  )
}

export function Field(p: {
  label: string; value: string; onInput: (v: string) => void; type?: 'text' | 'password' | 'email'; inputMode?: 'text' | 'decimal' | 'numeric' | 'tel' | 'email'
  placeholder?: string; error?: boolean; autoFocus?: boolean; maxLength?: number; list?: string
}) {
  const ref = useRef<HTMLInputElement>(null)
  useEffect(() => { if (p.autoFocus) setTimeout(() => ref.current?.focus(), 150) }, [])
  return (
    <label class="field">
      <span>{p.label}</span>
      <input ref={ref} class={`input${p.error ? ' err' : ''}`} {...({ type: p.type ?? 'text', list: p.list } as Record<string, string | undefined>)}
        inputMode={p.inputMode} value={p.value} placeholder={p.placeholder} maxLength={p.maxLength} aria-label={p.label}
        onInput={e => p.onInput((e.target as HTMLInputElement).value)} />
    </label>
  )
}

/** Campo de horário com máscara hh:mm (só números). onChange recebe "HH:MM" válido ou "" e se o campo está ok (vazio ou válido). */
export function TimeField(p: { label: string; value: string; onChange: (time: string, ok: boolean) => void }) {
  const [digits, setDigits] = useState(p.value.replace(':', ''))
  const shown = digits.length > 2 ? `${digits.slice(0, 2)}:${digits.slice(2)}` : digits
  const valid = (dg: string) => dg.length === 4 && cleanTime(`${dg.slice(0, 2)}:${dg.slice(2)}`) !== ''
  return <Field label={p.label} value={shown} inputMode="numeric" maxLength={5} placeholder="hh:mm" error={digits.length === 4 && !valid(digits)}
    onInput={v => {
      const dg = v.replace(/\D/g, '').slice(0, 4)
      setDigits(dg)
      const t = valid(dg) ? cleanTime(`${dg.slice(0, 2)}:${dg.slice(2)}`) : ''
      p.onChange(t, dg.length === 0 || t !== '')
    }} />
}

/** Campo de data com máscara dd/mm/aaaa (o teclado numérico do iPhone não tem "/"). */
/** Limites para não bugar idade e altura (sugestão do William): nascimento de 01/01/1930 até hoje; altura de 54 a 280 cm. */
export const BIRTH_MIN = '1930-01-01'
export const HEIGHT_MIN = 54
export const HEIGHT_MAX = 280
export const BIRTH_RANGE_MSG = 'Use uma data entre 01/01/1930 e hoje'
/** Altura válida em cm (54 a 280), ou null. */
export const parseHeight = (s: string): number | null => { const n = Number(s); return s !== '' && n >= HEIGHT_MIN && n <= HEIGHT_MAX ? n : null }

/** Campo de data dd/mm/aaaa. [min]/[max] (aaaa-mm-dd) limitam a data aceita. */
export function DateField(p: { label: string; iso: string | null; min?: string; max?: string; onChange: (iso: string | null, complete: boolean) => void }) {
  const [digits, setDigits] = useState(isoToDateDigits(p.iso ?? ''))
  const valid = (x: string | null) => x !== null && (!p.min || x >= p.min) && (!p.max || x <= p.max)
  const iso = dateDigitsToIso(digits)
  return (
    <label class="field">
      <span>{p.label}</span>
      <input class={`input${digits.length === 8 && !valid(iso) ? ' err' : ''}`} inputMode="numeric" placeholder="dd/mm/aaaa" aria-label={p.label}
        value={maskDate(digits)}
        onInput={e => {
          const d = (e.target as HTMLInputElement).value.replace(/\D/g, '').substring(0, 8)
          setDigits(d)
          ;(e.target as HTMLInputElement).value = maskDate(d)
          const x = dateDigitsToIso(d)
          p.onChange(valid(x) ? x : null, d.length === 0 || valid(x))
        }} />
    </label>
  )
}

export function Select<T extends string>(p: { label: string; value: T; options: [T, string][]; onChange: (v: T) => void }) {
  return (
    <label class="field">
      <span>{p.label}</span>
      <select class="input" value={p.value} aria-label={p.label} onChange={e => p.onChange((e.target as HTMLSelectElement).value as T)}>
        {p.options.map(([v, l]) => <option value={v}>{l}</option>)}
      </select>
    </label>
  )
}

/** Janela que sobe de baixo (estilo folha do iPhone). */
export function Dialog(p: { title: ComponentChildren; children: ComponentChildren; onClose: () => void; actions?: ComponentChildren; color?: string }) {
  useEffect(() => {
    const prev = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => { document.body.style.overflow = prev }
  }, [])
  return (
    <div class="overlay" onClick={e => { if (e.target === e.currentTarget) p.onClose() }}>
      <div class="dialog" role="dialog" style={p.color ? { borderColor: p.color } : undefined}>
        <h2 style={p.color ? { color: p.color } : undefined}>{p.title}</h2>
        {p.children}
        {p.actions && <div class="actions">{p.actions}</div>}
      </div>
    </div>
  )
}

export function Confirm(p: { title: string; text?: string; okLabel?: string; danger?: boolean; onOk: () => void; onClose: () => void }) {
  return (
    <Dialog title={p.title} onClose={p.onClose} color={p.danger ? 'var(--red)' : undefined}
      actions={<>
        <Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn>
        <Btn color={p.danger ? 'var(--red)' : undefined} solid onClick={() => { p.onOk(); p.onClose() }}>{p.okLabel ?? 'Confirmar'}</Btn>
      </>}>
      {p.text && <p class="muted">{p.text}</p>}
    </Dialog>
  )
}

/** Gráfico de linha simples num canvas (pontos posicionados pela data). */
export function LineChart(p: { points: { x: number; y: number }[]; goal?: number | null; color?: string; height?: number; fmt?: (v: number) => string }) {
  const ref = useRef<HTMLCanvasElement>(null)
  useEffect(() => {
    const c = ref.current
    if (!c || p.points.length === 0) return
    const dpr = window.devicePixelRatio || 1
    const w = c.clientWidth, h = p.height ?? 150
    c.width = w * dpr; c.height = h * dpr
    const g = c.getContext('2d')!
    g.scale(dpr, dpr)
    g.clearRect(0, 0, w, h)
    const css = getComputedStyle(document.documentElement)
    const col = p.color ?? css.getPropertyValue('--blue').trim()
    const muted = css.getPropertyValue('--muted').trim()
    const gold = css.getPropertyValue('--gold').trim()
    const ys = p.points.map(q => q.y).concat(p.goal ? [p.goal] : [])
    let lo = Math.min(...ys), hi = Math.max(...ys)
    if (hi - lo < 0.5) { lo -= 1; hi += 1 }
    const pad = (hi - lo) * 0.12
    lo -= pad; hi += pad
    const x0 = p.points[0].x, x1 = p.points[p.points.length - 1].x
    const span = Math.max(1, x1 - x0)
    const L = 34, R = 8, T = 8, B = 14
    const X = (x: number) => p.points.length === 1 ? (L + w - R) / 2 : L + (w - L - R) * (x - x0) / span
    const Y = (y: number) => T + (h - T - B) * (1 - (y - lo) / (hi - lo))
    g.font = '10px -apple-system, sans-serif'
    g.fillStyle = muted
    const f = p.fmt ?? ((v: number) => v.toFixed(0))
    g.fillText(f(hi - pad), 0, T + 8)
    g.fillText(f(lo + pad), 0, h - B)
    if (p.goal) {
      g.strokeStyle = gold; g.setLineDash([4, 4]); g.beginPath(); g.moveTo(L, Y(p.goal)); g.lineTo(w - R, Y(p.goal)); g.stroke(); g.setLineDash([])
    }
    g.strokeStyle = col; g.lineWidth = 2; g.shadowColor = col; g.shadowBlur = 6
    g.beginPath()
    p.points.forEach((q, i) => (i ? g.lineTo(X(q.x), Y(q.y)) : g.moveTo(X(q.x), Y(q.y))))
    g.stroke()
    g.shadowBlur = 0; g.fillStyle = col
    p.points.forEach(q => { g.beginPath(); g.arc(X(q.x), Y(q.y), 2.5, 0, 7); g.fill() })
  }, [p.points, p.goal, p.color])
  return <canvas ref={ref} class="chart" style={{ height: `${p.height ?? 150}px` }} />
}

export function Empty(p: { children: ComponentChildren }) {
  return <div class="hint center" style={{ padding: '10px 0' }}>{p.children}</div>
}

/** Botão de olho: mostra ou esconde os valores em dinheiro (privacidade ao mostrar o app).
 *  Desenhado em linha fina, no estilo do HUD do Sistema; cortado por um traço quando oculto. */
export function MoneyEye(p: { small?: boolean }) {
  const hidden = S.data.settings.hideMoney
  const w = p.small ? 18 : 24, h = p.small ? 13 : 18
  return (
    <button type="button" class={`eye${hidden ? ' off' : ''}`} aria-label={hidden ? 'Mostrar valores' : 'Esconder valores'}
      onClick={e => { e.stopPropagation(); play('click', 0.4); setHideMoney(!hidden) }}>
      <svg width={w} height={h} viewBox="0 0 24 18" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" aria-hidden="true">
        <path d="M1 9 Q12 -3 23 9 Q12 21 1 9 Z" />
        {hidden ? <path d="M4 16 L20 2" /> : <><circle cx="12" cy="9" r="3.6" /><circle cx="12" cy="9" r="1.2" fill="currentColor" /></>}
      </svg>
    </button>
  )
}

/** Ícone do Sistema: símbolo branco preenchido com brilho, como nas janelas do anime/manhwa. */
export function SysIcon(p: { name: string; color?: string; size?: number; frame?: boolean; label?: string; glow?: string }) {
  const size = p.size ?? 24
  return (
    <span class="sys-icon" style={{ color: p.color, '--glow': p.glow ?? p.color ?? 'var(--blue)' } as CSS} role={p.label ? 'img' : undefined} aria-label={p.label} aria-hidden={p.label ? undefined : 'true'}>
      <svg viewBox="0 -960 960 960" width={size} height={size} fill="currentColor"><path d={SYS_ICONS[p.name] ?? SYS_ICONS.caixa} /></svg>
    </span>
  )
}

/** Ícone das recompensas da Loja: aceita o nome do ícone ou um emoji antigo (convertido). */
const REWARD_EMOJI: Record<string, string> = {
  '📺': 'tv', '🎮': 'jogo', '🍫': 'doce', '🍦': 'doce', '🛋': 'descanso', '🍔': 'lanche', '🍕': 'pizza', '☕': 'cafe', '🎬': 'filme',
  '🎵': 'musica', '🛍': 'compras', '🎉': 'festa', '✈': 'viagem', '🍺': 'cerveja', '😴': 'sono', '🎧': 'fone', '🌳': 'parque', '📚': 'livro', '🎁': 'presente'
}
export const REWARD_ICONS = ['presente', 'tv', 'jogo', 'filme', 'doce', 'lanche', 'pizza', 'cafe', 'cerveja', 'descanso', 'sono', 'musica', 'fone', 'compras', 'festa', 'viagem', 'parque', 'livro']
export const rewardIcon = (glyph: string) => (SYS_ICONS[glyph] ? glyph : REWARD_EMOJI[glyph.replace('\uFE0F', '')] ?? 'presente')

/** Itens já feitos vão para o fim da lista (sem mudar a ordem dentro de cada grupo): o que falta fica em cima. */
export function doneLast<T>(list: T[], isDone: (x: T) => boolean): T[] {
  return [...list.filter(x => !isDone(x)), ...list.filter(isDone)]
}
