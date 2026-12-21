import { useEffect, useState } from 'preact/hooks'
import * as G from '../game/game'
import type { Exercise, Muscle, Stat, WorkoutPlan } from '../game/models'
import { MUSCLE_LABEL, PLACE_INFO, STATS, STAT_INFO, TRAIN_PLACES, oneRepMax } from '../game/models'
import { BodyMap, MusclePicker } from './BodyMap'
import { addDays, daysBetween, todayIso } from '../game/dates'
import { EXERCISE_SUGGESTIONS } from '../game/defaults'
import { dayLabel, parseIso } from '../game/dates'
import { Btn, Chip, Chips, Confirm, Dialog, Field, Hint, LineChart, Panel, Stepper, TaskRow, useGame } from './components'
import { play, vibrate } from './sfx'

export function TrainingScreen() {
  const d = useGame()
  const [logging, setLogging] = useState<WorkoutPlan | null>(null)
  const [editing, setEditing] = useState<WorkoutPlan | null>(null)
  const [lift, setLift] = useState(false)
  const [chart, setChart] = useState<string | null>(null)
  const [showAll, setShowAll] = useState(false)
  const exercises = [...new Set(d.lifts.map(l => l.exercise))]

  return (
    <div>
      <Panel title="MEUS TREINOS">
        {d.plans.map(p => (
          <div class="task">
            <div class="grow" onClick={() => setLogging(p)}>
              <div class="bold">{PLACE_INFO[p.place].glyph} {p.name}</div>
              <div class="muted small">{p.exercises.length} exercício(s) · {G.splitLabel(p.statSplit)}</div>
            </div>
            <Btn sm solid onClick={() => setLogging(p)}>Treinar</Btn>
            <button class="icon-btn" onClick={() => setEditing(p)}>✎</button>
          </div>
        ))}
        <div class="gap" />
        <Btn full onClick={() => setEditing({ id: 0, name: '', place: 'ACADEMIA', exercises: [], statSplit: { FORCA: 100 }, notes: '' })}>+ Montar treino</Btn>
        <Hint>XP do treino: metade dos minutos (10 a 60), dividido entre os atributos do plano.</Hint>
      </Panel>

      <MuscleMapPanel />

      <Panel title="RECORDES DE CARGA">
        {exercises.length === 0 && <Hint>Registre uma série (exercício, peso e repetições) para acompanhar sua força.</Hint>}
        {exercises.map(ex => {
          const best = G.bestLift(ex)!
          return (
            <div class="task" onClick={() => setChart(ex)}>
              <div class="grow"><b>{ex}</b><div class="muted small">{G.fmtKg(best.weightKg)} x {best.reps} · 1RM estimado {G.fmtKg(Math.round(oneRepMax(best) * 10) / 10)}</div></div>
              <span class="blue small">📈</span>
            </div>
          )
        })}
        <div class="gap" />
        <Btn full onClick={() => setLift(true)}>+ Registrar série</Btn>
      </Panel>

      <Panel title="HISTÓRICO">
        {d.workouts.length === 0 && <Hint>Nenhum treino registrado ainda.</Hint>}
        {d.workouts.slice(0, showAll ? 60 : 6).map(w => (
          <div class="row small" style={{ margin: '5px 0' }}>
            <span class="muted" style={{ width: '84px' }}>{dayLabel(w.date)}</span>
            <span class="grow">{w.planName || w.type} · {w.minutes} min</span>
            <button class="icon-btn" onClick={() => G.deleteWorkout(w.id)}>✕</button>
          </div>
        ))}
        {d.workouts.length > 6 && <button class="link" onClick={() => setShowAll(!showAll)}>{showAll ? '▾ Menos' : '▸ Ver mais'}</button>}
      </Panel>

      {logging && <LogPlanDialog plan={logging} onClose={() => setLogging(null)} />}
      {editing && <PlanEditor plan={editing} onClose={() => setEditing(null)} />}
      {lift && <LiftDialog onClose={() => setLift(false)} />}
      {chart && <LiftChartDialog exercise={chart} onClose={() => setChart(null)} />}
    </div>
  )
}

function LogPlanDialog(p: { plan: WorkoutPlan; onClose: () => void }) {
  const [done, setDone] = useState<string[]>([])
  const [minutes, setMinutes] = useState(45)
  const [notes, setNotes] = useState('')
  const [rest, setRest] = useState(90)
  const [restEnd, setRestEnd] = useState(0)
  const [, tick] = useState(0)
  useEffect(() => {
    if (!restEnd) return
    const iv = setInterval(() => {
      tick(x => x + 1)
      if (Date.now() >= restEnd) { setRestEnd(0); play('timer'); vibrate([200, 100, 200]); G.notify('Descanso acabou: próxima série!') }
    }, 250)
    return () => clearInterval(iv)
  }, [restEnd])
  const left = restEnd ? Math.max(0, Math.ceil((restEnd - Date.now()) / 1000)) : 0
  return (
    <Dialog title={`${PLACE_INFO[p.plan.place].glyph} ${p.plan.name}`} onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid onClick={() => { G.logPlan(p.plan, minutes, done, notes); p.onClose() }}>Concluir (+{G.workoutXp(minutes)} XP)</Btn></>}>
      {p.plan.exercises.map(e => (
        <TaskRow title={e.name} subtitle={`${e.sets} x ${e.reps}${e.weightKg ? ` · ${G.fmtKg(e.weightKg)}` : ''}`} done={done.includes(e.name)}
          onCheck={() => { setDone([...done, e.name]); setRestEnd(Date.now() + rest * 1000) }} />
      ))}
      <div class="panel" style={{ marginTop: '10px' }}>
        <div class="row"><b class="grow">Descanso entre séries</b>{restEnd ? <span class="blue big" style={{ fontSize: '22px' }}>{left}s</span> : null}</div>
        <Chips>{[45, 60, 90, 120, 180].map(s => <Chip label={`${s}s`} on={rest === s} onClick={() => setRest(s)} />)}</Chips>
        <div class="row">
          <Btn sm onClick={() => setRestEnd(Date.now() + rest * 1000)}>▶ Iniciar descanso</Btn>
          {restEnd ? <Btn sm color="var(--muted)" onClick={() => setRestEnd(0)}>Pular</Btn> : null}
        </div>
        <Hint>Começa sozinho quando você marca um exercício.</Hint>
      </div>
      <Stepper label="Duração" value={minutes} unit="min" min={5} max={240} step={5} onChange={setMinutes} />
      <Field label="Anotação (opcional)" value={notes} onInput={setNotes} />
    </Dialog>
  )
}

function PlanEditor(p: { plan: WorkoutPlan; onClose: () => void }) {
  const [name, setName] = useState(p.plan.name)
  const [place, setPlace] = useState(p.plan.place)
  const [exs, setExs] = useState<Exercise[]>(p.plan.exercises)
  const [split, setSplit] = useState<Partial<Record<Stat, number>>>(p.plan.statSplit)
  const [exName, setExName] = useState('')
  const [sets, setSets] = useState(3)
  const [reps, setReps] = useState('10')
  const [exMuscles, setExMuscles] = useState<Muscle[]>([])
  const [pickNew, setPickNew] = useState(false)
  const [pickIndex, setPickIndex] = useState<number | null>(null)
  const [del, setDel] = useState(false)
  const isNew = p.plan.id === 0
  const total = STATS.reduce((a, s) => a + (split[s] ?? 0), 0)
  return (
    <Dialog title={isNew ? 'Montar treino' : 'Editar treino'} onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn>
        <Btn solid disabled={!name.trim() || total <= 0} onClick={() => { G.savePlan({ ...p.plan, name: name.trim(), place, exercises: exs, statSplit: split }); p.onClose() }}>Salvar</Btn></>}>
      <Field label="Nome do treino" value={name} onInput={setName} />
      <Chips>{TRAIN_PLACES.map(pl => <Chip label={`${PLACE_INFO[pl].glyph} ${PLACE_INFO[pl].label}`} on={place === pl} onClick={() => setPlace(pl)} />)}</Chips>
      <div class="panel-title" style={{ marginTop: '10px' }}>EXERCÍCIOS</div>
      {exs.map((e, i) => (
        <div class="row small" style={{ margin: '4px 0' }}>
          <div class="grow" onClick={() => setPickIndex(i)}>
            <div>{e.name} · {e.sets} x {e.reps}</div>
            {e.muscles.length ? <div class="purple tiny">{e.muscles.map(m => MUSCLE_LABEL[m]).join(', ')}</div> : <div class="orange tiny">Toque para marcar os músculos</div>}
          </div>
          <button class="icon-btn" onClick={() => setExs(exs.filter((_, j) => j !== i))}>✕</button>
        </div>
      ))}
      <Field label="Exercício" value={exName} onInput={setExName} list="ex-sug" />
      <datalist id="ex-sug">{EXERCISE_SUGGESTIONS.map(s => <option value={s} />)}</datalist>
      <div class="row">
        <div class="grow"><Stepper label="Séries" value={sets} min={1} max={10} onChange={setSets} /></div>
      </div>
      <Field label="Repetições (ex.: 10, 8-12, 30 s)" value={reps} onInput={setReps} />
      <Btn full sm color="var(--purple)" onClick={() => setPickNew(true)}>💪 {exMuscles.length ? exMuscles.map(m => MUSCLE_LABEL[m]).join(', ') : 'Escolher grupos musculares'}</Btn>
      <div class="gap" />
      <Btn sm disabled={!exName.trim()} onClick={() => { setExs([...exs, { name: exName.trim(), sets, reps: reps.trim() || '10', weightKg: 0, muscles: exMuscles }]); setExName(''); setExMuscles([]) }}>+ Adicionar exercício</Btn>
      <div class="panel-title" style={{ marginTop: '14px' }}>ATRIBUTOS QUE O TREINO DESENVOLVE</div>
      {exs.some(e => e.muscles.length) && <Btn full sm color="var(--purple)" onClick={() => setSplit(G.splitForMuscles([...new Set(exs.flatMap(e => e.muscles))]))}>💪 Sugerir pelos músculos</Btn>}
      {STATS.map(s => (
        <div class="row small">
          <span style={{ width: '96px' }}>{STAT_INFO[s].label}</span>
          <input type="range" min={0} max={100} step={10} value={split[s] ?? 0} aria-label={STAT_INFO[s].label}
            onInput={e => setSplit({ ...split, [s]: Number((e.target as HTMLInputElement).value) })} />
          <span style={{ width: '40px' }} class="right">{total ? Math.round((split[s] ?? 0) * 100 / total) : 0}%</span>
        </div>
      ))}
      {!isNew && <><div class="gap" /><Btn full color="var(--red)" onClick={() => setDel(true)}>Apagar treino</Btn></>}
      {del && <Confirm title="Apagar treino?" text={p.plan.name} danger okLabel="Apagar" onOk={() => { G.deletePlan(p.plan.id); p.onClose() }} onClose={() => setDel(false)} />}
      {pickNew && <MusclePicker title={exName.trim() || 'Grupos musculares'} initial={exMuscles} onDone={setExMuscles} onClose={() => setPickNew(false)} />}
      {pickIndex !== null && exs[pickIndex] && <MusclePicker title={exs[pickIndex].name} initial={exs[pickIndex].muscles}
        onDone={m => setExs(exs.map((e, j) => (j === pickIndex ? { ...e, muscles: m } : e)))} onClose={() => setPickIndex(null)} />}
    </Dialog>
  )
}

function LiftDialog(p: { onClose: () => void }) {
  const d = useGame()
  const [ex, setEx] = useState('')
  const [kg, setKg] = useState('')
  const [reps, setReps] = useState('8')
  const w = Number(kg.replace(',', '.'))
  const r = Number(reps)
  const known = [...new Set([...d.lifts.map(l => l.exercise), ...EXERCISE_SUGGESTIONS])]
  return (
    <Dialog title="Registrar série" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={!ex.trim() || !(w > 0) || !(r > 0)} onClick={() => { G.logLift(ex.trim(), w, r); p.onClose() }}>Registrar</Btn></>}>
      <Chips>{known.slice(0, 10).map(k => <Chip label={k} on={ex === k} onClick={() => setEx(k)} />)}</Chips>
      <Field label="Exercício" value={ex} onInput={setEx} />
      <div class="row">
        <div class="grow"><Field label="Peso (kg)" value={kg} inputMode="decimal" onInput={v => setKg(v.replace(/[^\d,.]/g, ''))} /></div>
        <div class="grow"><Field label="Repetições" value={reps} inputMode="numeric" onInput={v => setReps(v.replace(/\D/g, ''))} /></div>
      </div>
      <Hint>+10 XP por série. Novo recorde (1RM estimado maior): +40 XP.</Hint>
    </Dialog>
  )
}

function LiftChartDialog(p: { exercise: string; onClose: () => void }) {
  const d = useGame()
  const lifts = d.lifts.filter(l => l.exercise === p.exercise).sort((a, b) => a.date.localeCompare(b.date))
  const byDay = new Map<string, number>()
  lifts.forEach(l => byDay.set(l.date, Math.max(byDay.get(l.date) ?? 0, oneRepMax(l))))
  const pts = [...byDay.entries()].map(([date, v]) => ({ x: parseIso(date) ?? 0, y: Math.round(v * 10) / 10 }))
  return (
    <Dialog title={`📈 ${p.exercise}`} onClose={p.onClose} actions={<Btn solid onClick={p.onClose}>Fechar</Btn>}>
      {pts.length >= 2 ? <LineChart points={pts} fmt={v => `${v.toFixed(0)}kg`} /> : <Hint>Registre em pelo menos 2 dias para ver a evolução.</Hint>}
      <Hint>Linha: 1RM estimado (carga máxima para 1 repetição) do melhor dia.</Hint>
      {lifts.slice().reverse().slice(0, 15).map(l => (
        <div class="row small"><span class="muted grow">{dayLabel(l.date)}</span><span>{G.fmtKg(l.weightKg)} x {l.reps}</span><button class="icon-btn" onClick={() => G.deleteLift(l.id)}>✕</button></div>
      ))}
    </Dialog>
  )
}

/** Mapa muscular: o que foi treinado nos últimos 7 dias brilha; o esquecido aparece apagado. */
function MuscleMapPanel() {
  const d = useGame()
  const act = G.muscleActivity(7, d)
  const max = Math.max(1, ...Object.values(act).map(v => v ?? 0))
  const intensity = Object.fromEntries(Object.entries(act).map(([m, v]) => [m, Math.min(1, 0.35 + 0.65 * (v ?? 0) / max)]))
  const used = [...new Set(d.plans.flatMap(p => p.exercises.flatMap(e => e.muscles)))]
  const t = todayIso()
  const forgotten = used.map(m => { const last = G.lastTrained(m, d); return [m, last ? daysBetween(last, t) : null] as const })
    .filter(([, days]) => days === null || days >= 10).sort((a, b) => (b[1] ?? 9999) - (a[1] ?? 9999))
  return (
    <Panel title="MAPA MUSCULAR" accent="var(--purple)">
      {used.length === 0 && <Hint>Marque os grupos musculares dos exercícios (Meus treinos → ✎) para o mapa acender conforme você treina.</Hint>}
      <BodyMap intensity={intensity} />
      <div class="tiny muted">Últimos 7 dias: quanto mais treinado, mais brilha (azul → dourado).</div>
      {forgotten.length > 0 && <>
        <div class="orange small bold" style={{ marginTop: '6px' }}>ESQUECIDOS</div>
        {forgotten.slice(0, 6).map(([m, days]) => <div class="small">• {MUSCLE_LABEL[m]}: {days === null ? 'ainda não treinado' : `${days} dias sem treinar`}</div>)}
      </>}
    </Panel>
  )
}
