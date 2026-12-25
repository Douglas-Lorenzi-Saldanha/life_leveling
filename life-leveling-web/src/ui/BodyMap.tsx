// Corpo de frente e de costas no estilo do HUD: selecionar músculos ou mostrar o que foi treinado.
import { useState } from 'preact/hooks'
import type { Injury, Muscle } from '../game/models'
import { MUSCLES, MUSCLE_LABEL } from '../game/models'
import { AREA_SHAPES, BODY_SILHOUETTE, MUSCLE_SHAPES } from './bodyMapData'
import { Btn, Chip, Chips, Dialog, Hint } from './components'
import { play } from './sfx'

/**
 * Lado da figura em que a lesão aparece. Na frente, o lado direito da pessoa fica à esquerda da figura;
 * nas costas, fica à direita. "Ambos" ou sem lado: os dois.
 */
export function sideMatches(injurySide: string, shapeSide: 'L' | 'R' | 'C', back: boolean): boolean {
  if (shapeSide === 'C' || !injurySide || injurySide === 'Ambos') return true
  const right = injurySide === 'Direito'
  return back ? shapeSide === (right ? 'R' : 'L') : shapeSide === (right ? 'L' : 'R')
}

export function BodyMap(p: { selected?: Muscle[]; intensity?: Partial<Record<Muscle, number>>; injuries?: Injury[]; onToggle?: (m: Muscle) => void }) {
  const sel = new Set(p.selected ?? [])
  return (
    <div>
      <div class="row tiny muted bold" style={{ letterSpacing: '1px' }}><span class="grow center">FRENTE</span><span class="grow center">COSTAS</span></div>
      <svg viewBox="0 0 210 200" width="100%" style={{ display: 'block' }} role="img" aria-label="Mapa muscular">
        <defs>
          <filter id="glow"><feGaussianBlur stdDeviation="1.4" result="b" /><feMerge><feMergeNode in="b" /><feMergeNode in="SourceGraphic" /></feMerge></filter>
        </defs>
        {[false, true].map(back => (
          <g transform={back ? 'translate(110,0)' : undefined}>
            <path d={BODY_SILHOUETTE} fill="var(--panel-dark)" stroke="var(--blue-dim)" stroke-width="0.8" />
            {MUSCLE_SHAPES.filter(s => s.back === back).map(s => {
              const on = sel.has(s.muscle)
              const heat = p.intensity?.[s.muscle] ?? 0
              const color = heat > 0.6 && !on ? 'var(--gold)' : 'var(--blue)'
              const fill = on ? 'var(--blue)' : heat > 0 ? color : 'var(--blue-dim)'
              const op = on ? 0.75 : heat > 0 ? 0.35 + 0.5 * heat : 0.22
              return (
                <path d={s.d} fill={fill} fill-opacity={op} stroke={on || heat > 0 ? color : 'var(--blue-dim)'} stroke-width="0.8" stroke-linejoin="round"
                  filter={on || heat > 0.5 ? 'url(#glow)' : undefined}
                  style={p.onToggle ? { cursor: 'pointer' } : undefined}
                  onClick={p.onToggle ? () => { play(on ? 'uncheck' : 'check', 0.5); p.onToggle!(s.muscle) } : undefined}>
                  <title>{MUSCLE_LABEL[s.muscle]}</title>
                </path>
              )
            })}
            {(p.injuries ?? []).flatMap(i => i.area === 'MUSCULO'
              ? MUSCLE_SHAPES.filter(s => s.back === back && s.muscle === i.muscle && sideMatches(i.side, s.side, back))
                .map(s => <path d={s.d} fill="var(--red)" fill-opacity="0.25" stroke="var(--red)" stroke-width="1.2" stroke-linejoin="round" filter="url(#glow)" pointer-events="none" />)
              : AREA_SHAPES.filter(a => a.back === back && a.area === i.area && sideMatches(i.side, a.side, back))
                .map(a => <path d={a.d} fill="var(--red)" fill-opacity="0.45" stroke="var(--red)" stroke-width="1" filter="url(#glow)" pointer-events="none" />))}
          </g>
        ))}
      </svg>
    </div>
  )
}

/** Janela para escolher os grupos musculares de um exercício. */
export function MusclePicker(p: { title: string; initial: Muscle[]; onDone: (m: Muscle[]) => void; onClose: () => void }) {
  const [chosen, setChosen] = useState<Muscle[]>(p.initial)
  const toggle = (m: Muscle) => setChosen(c => (c.includes(m) ? c.filter(x => x !== m) : [...c, m]))
  return (
    <Dialog title={p.title} onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid onClick={() => { p.onDone(MUSCLES.filter(m => chosen.includes(m))); p.onClose() }}>Pronto</Btn></>}>
      <Hint>Toque nos músculos do corpo (ou nos nomes abaixo).</Hint>
      <BodyMap selected={chosen} onToggle={toggle} />
      <Chips>{MUSCLES.map(m => <Chip label={MUSCLE_LABEL[m]} on={chosen.includes(m)} onClick={() => toggle(m)} />)}</Chips>
    </Dialog>
  )
}
