import { useEffect, useMemo, useRef, useState } from 'preact/hooks'
import * as G from '../game/game'
import * as D from '../game/diet'
import type { ActivityLevel, DietGoal, DietStyle, HealthCondition, MealType, Sex, Item } from '../game/models'
import { ACTIVITY_INFO, CONDITION_LABEL, DIET_STYLES, GOAL_INFO, HEALTH_CONDITIONS, MEAL_LABEL, MEAL_TYPES, STYLE_LABEL } from '../game/models'
import * as H from '../game/health'
import { MONTHS_SHORT, addDays, parseIso, shortDateBr, todayIso, weekId, WEEKDAYS } from '../game/dates'
import { BIRTH_MIN, BIRTH_RANGE_MSG, Bar, Btn, Chip, Chips, DateField, Dialog, Divider, Field, Hint, LineChart, Panel, Stepper, SwitchRow, parseHeight, useGame } from './components'

const num = (s: string) => { const v = Number(s.replace(',', '.')); return s.trim() && isFinite(v) ? v : null }
const kg1 = (v: number) => v.toFixed(1).replace('.', ',')

export function DietScreen() {
  const d = useGame()
  const [meal, setMeal] = useState(false)
  const [profile, setProfile] = useState(false)
  const [weighing, setWeighing] = useState(false)
  const t = todayIso()
  const target = D.calorieTarget(d)
  const kcal = D.kcalToday(d)
  const ptarget = D.proteinTarget(d)
  const prot = D.proteinToday(d)
  const meals = d.meals.filter(m => m.date === t)
  const water = D.waterToday(d)

  return (
    <div>
      <HealthPanel onProfile={() => setProfile(true)} />

      <Panel title="CALORIAS DE HOJE" right={<button class="link" style={{ padding: 0 }} onClick={() => setProfile(true)}>perfil</button>}>
        {target === null ? (
          <><Hint>Complete seu perfil (data de nascimento, altura e um peso registrado) para o Sistema calcular sua meta.</Hint><Btn full onClick={() => setProfile(true)}>Completar perfil</Btn></>
        ) : (
          <>
            <div class="row" style={{ alignItems: 'baseline' }}><span class="big blue">{kcal}</span><span class="muted">/ {target} kcal</span></div>
            <Bar value={kcal / target} color={kcal > target + 100 ? 'var(--red)' : kcal >= target * 0.7 ? 'var(--green)' : 'var(--blue)'} />
            <div class="small muted">TMB {D.bmr(d)} kcal · gasto estimado {D.tdee(d)} kcal · {GOAL_INFO[d.dietProfile.goal].label}</div>
            {ptarget !== null && <>
              <div class="row small" style={{ marginTop: '8px' }}><span class="grow">Proteína</span><span>{prot} / {ptarget} g</span></div>
              <Bar value={prot / ptarget} color="var(--purple)" />
            </>}
            <div class="gap" />
            {d.calorieDayClosed === t ? <div class="green small">Dia de hoje fechado.</div>
              : <Btn full color="var(--green)" onClick={D.closeCalorieDay}>Fechar o dia (+30 XP se ficar na meta)</Btn>}
          </>
        )}
      </Panel>

      <Panel title="REFEIÇÕES DE HOJE">
        {H.tracksCarbs(d) && <>
          <div class="gold" style={{ fontWeight: 800 }}>Carboidratos hoje: {H.carbsToday(d)} g</div>
          <Hint>A meta de carboidratos é individual: combine com seu médico ou nutricionista.</Hint>
        </>}
        {meals.length === 0 && <Hint>Registre o que comeu. Comida de verdade: +10 XP. Besteira registrada com honestidade: +2 XP.</Hint>}
        {meals.map(m => (
          <div class="task">
            <span>{m.healthy ? '🥗' : '🍟'}</span>
            <div class="grow"><div>{MEAL_LABEL[m.type]}{m.description ? `: ${m.description}` : ''}</div><div class="muted tiny">{m.kcal} kcal{m.protein ? ` · ${m.protein} g proteína` : ''}{m.carbs ? ` · ${m.carbs} g carboidrato` : ''}</div></div>
            <button class="icon-btn" onClick={() => D.deleteMeal(m.id)} aria-label="Apagar">✕</button>
          </div>
        ))}
        <div class="gap" />
        <Btn full onClick={() => setMeal(true)}>+ Refeição</Btn>
      </Panel>

      <WaterPanel />

      <BmiPanel />

      <FastPanel />

      <WeightPanel onWeigh={() => setWeighing(true)} />

      <Panel title="MARMITA DA SEMANA">
        {d.mealPrepWeek === weekId() ? <div class="green">Comida da semana preparada. ✓</div>
          : <Btn full color="var(--gold)" onClick={D.mealPrepDone}>Preparei a comida da semana (+50 XP)</Btn>}
      </Panel>

      <WeekPanel />

      <Panel title="RELÓGIO">
        <Hint>A leitura de passos e calorias do relógio (Samsung Health / Health Connect) só existe no app Android. No iPhone, registre o peso e as refeições à mão.</Hint>
      </Panel>

      {meal && <MealDialog onClose={() => setMeal(false)} />}
      {profile && <ProfileDialog onClose={() => setProfile(false)} />}
      {weighing && <WeighDialog onClose={() => setWeighing(false)} />}
    </div>
  )
}

function FastPanel() {
  const d = useGame()
  const [hours, setHours] = useState(16)
  const [confirm, setConfirm] = useState(false)
  const f = d.activeFast
  const block = H.fastingBlockReason(d)
  if (!f) return (
    <Panel title="JEJUM" accent="var(--purple)">
      {block ? <div class="orange small">⛔ {block}</div> : <>
        <Chips>{[12, 14, 16, 18].map(h => <Chip label={`${h}h`} on={hours === h} onClick={() => setHours(h)} />)}</Chips>
        <Btn full onClick={() => setConfirm(true)}>Iniciar jejum de {hours}h</Btn>
        <Hint>Concluir a meta: +30 XP. Jejum é opcional.</Hint>
      </>}
      <div class="orange small" style={{ marginTop: '8px' }}>⚠ {H.FAST_STOP_SIGNS}</div>
      <div class="muted tiny" style={{ marginTop: '4px' }}>Jejum não é indicado sem acompanhamento para quem tem diabetes, doença nos rins, pressão descontrolada, histórico de transtorno alimentar, gestantes, quem amamenta e menores de 18 anos. Na dúvida, fale com um médico ou nutricionista.</div>
      {confirm && <FastConfirmDialog hours={hours} onClose={() => setConfirm(false)} />}
    </Panel>
  )
  const elapsed = (G.S.now - f.start) / 3_600_000
  const h = Math.floor(elapsed), m = Math.floor((elapsed - h) * 60)
  return (
    <Panel title="JEJUM EM ANDAMENTO">
      <div class="timer" style={{ fontSize: '44px' }}>{h}h {String(m).padStart(2, '0')}m</div>
      <Bar value={elapsed / f.targetHours} color={elapsed >= f.targetHours ? 'var(--green)' : 'var(--blue)'} />
      <div class="small muted center">Meta: {f.targetHours}h {elapsed >= f.targetHours ? '· concluída! ✓' : ''}</div>
      <div class="row" style={{ marginTop: '8px' }}>
        <div class="grow"><Btn full solid onClick={D.endFast}>Encerrar jejum</Btn></div>
        <Btn color="var(--muted)" onClick={D.cancelFast}>Cancelar</Btn>
      </div>
      <div class="orange small" style={{ marginTop: '8px' }}>⚠ {H.FAST_STOP_SIGNS}</div>
    </Panel>
  )
}

function WeightPanel(p: { onWeigh: () => void }) {
  const d = useGame()
  const [range, setRange] = useState(90)
  const [shown, setShown] = useState(6)
  const t = todayIso()
  const progress = useMemo(() => G.weightProgress(d.weights, d.weightGoal, t), [d.weights, d.weightGoal, t])
  const chartPts = useMemo(() => {
    const cut = range ? addDays(t, -range) : ''
    return d.weights.filter(w => w.date >= cut).map(w => ({ x: parseIso(w.date) ?? 0, y: w.kg }))
  }, [d.weights, range, t])
  const sorted = [...d.weights].sort((a, b) => a.date.localeCompare(b.date))
  const losing = d.weightGoal > 0 && progress !== null && d.weightGoal < progress.start.kg
  return (
    <Panel title="PESO">
      {!progress ? <><div class="big blue">—</div><Hint>Registre seu peso para começar a linha do tempo.</Hint></> : (
        <>
          <div class="row" style={{ alignItems: 'baseline' }}>
            <span class="big blue">{G.fmtKg(progress.current.kg)}</span>
            {progress.start.date !== progress.current.date && (
              <span class={`small ${(d.weightGoal > 0 ? (losing ? progress.change <= 0 : progress.change >= 0) : progress.change <= 0) ? 'green' : 'orange'}`}>
                {progress.change <= 0 ? '▼' : '▲'} {G.fmtKg(Math.abs(Math.round(progress.change * 10) / 10))} desde {shortDateBr(progress.start.date)}
              </span>
            )}
          </div>
          {d.weightGoal > 0 && progress.goalFraction !== null ? (
            <>
              <div class="row small gold bold" style={{ marginTop: '6px' }}><span class="grow">PROGRESSO DA META</span><span>{Math.floor(progress.goalFraction * 100)}%</span></div>
              <Bar value={progress.goalFraction} color={progress.goalReachedOn ? 'var(--green)' : 'var(--gold)'} />
              <div class="row tiny muted"><span class="grow">Início {G.fmtKg(progress.start.kg)}</span><span>Meta {G.fmtKg(d.weightGoal)}</span></div>
              <div class={`small ${progress.goalReachedOn ? 'green' : ''}`}>
                {progress.goalReachedOn ? `🎯 Meta alcançada em ${shortDateBr(progress.goalReachedOn)}${Math.abs(progress.current.kg - d.weightGoal) < 0.05 ? '!' : '. Agora é manter.'}`
                  : `Faltam ${G.fmtKg(Math.round(Math.abs(progress.current.kg - d.weightGoal) * 10) / 10)} para a meta.`}
              </div>
            </>
          ) : <Hint>Defina um peso-meta para ver a barra de progresso e a previsão.</Hint>}
          {progress.weeklyRate !== null && (
            <>
              <div class="small" style={{ marginTop: '6px' }}>Ritmo (últimas 6 semanas): {Math.abs(progress.weeklyRate) < 0.05 ? 'Estável' : `${progress.weeklyRate < 0 ? '▼' : '▲'} ${kg1(Math.abs(progress.weeklyRate))} kg por semana`}</div>
              {progress.weeklyRate < 0 && Math.abs(progress.weeklyRate) > progress.current.kg * 0.01 && <div class="orange small">⚠ Ritmo rápido demais. Perder mais de 1% do peso por semana costuma custar músculo e energia.</div>}
            </>
          )}
          {progress.eta && <div class="muted small">No ritmo atual, a meta chega por volta de {Number(progress.eta.substring(8))} de {MONTHS_SHORT[Number(progress.eta.substring(5, 7)) - 1]}/{progress.eta.substring(0, 4)}.</div>}
          {progress.weeklyRate === null && progress.start.date !== progress.current.date && <Hint>Pese-se pelo menos 1 vez por semana para o Sistema calcular o ritmo e a previsão.</Hint>}
        </>
      )}
      {d.weights.length >= 2 && <>
        <Chips>{([[30, '30 dias'], [90, '90 dias'], [365, '1 ano'], [0, 'Tudo']] as [number, string][]).map(([v, l]) => <Chip label={l} on={range === v} onClick={() => setRange(v)} />)}</Chips>
        {chartPts.length >= 2 ? <LineChart points={chartPts} goal={d.weightGoal || null} fmt={v => v.toFixed(0)} /> : <Hint>Poucas pesagens nesse período para desenhar o gráfico.</Hint>}
      </>}
      {sorted.length > 0 && <>
        <div class="panel-title" style={{ marginTop: '10px' }}>LINHA DO TEMPO</div>
        {sorted.map((w, i) => ({ w, i })).reverse().slice(0, shown).map(({ w, i }) => {
          const prev = sorted[i - 1]
          const delta = prev ? w.kg - prev.kg : null
          const marks = [i === 0 ? '🏁 Início' : '', progress && sorted.length > 2 && w.date === progress.lowest.date && i !== 0 ? '⭐ Menor peso' : '', progress?.goalReachedOn === w.date ? '🎯 Meta' : ''].filter(Boolean).join('  ')
          const gaining = d.weightGoal > 0 && progress !== null && d.weightGoal > progress.start.kg
          return (
            <div class="row" style={{ margin: '5px 0' }}>
              <span class={marks ? 'gold' : 'blue'} style={{ fontSize: '10px' }}>●</span>
              <div class="grow">
                <span class="muted small" style={{ display: 'inline-block', width: '52px' }}>{shortDateBr(w.date)}</span>
                <b>{G.fmtKg(w.kg)}</b>
                {delta !== null && (Math.abs(delta) >= 0.05
                  ? <span class={`small ${(gaining ? delta > 0 : delta < 0) ? 'green' : 'orange'}`}>  {delta < 0 ? '▼' : '▲'} {kg1(Math.abs(delta))}</span>
                  : <span class="small muted">  = igual</span>)}
                {marks && <div class="gold tiny">{marks}</div>}
              </div>
              <button class="icon-btn" onClick={() => G.deleteWeight(w.date)} aria-label="Apagar">✕</button>
            </div>
          )
        })}
        {sorted.length > shown && <Btn full color="var(--muted)" onClick={() => setShown(shown + 10)}>Ver mais pesagens ({sorted.length - shown})</Btn>}
      </>}
      <div class="gap" />
      <Btn full onClick={p.onWeigh}>⚖ Registrar peso</Btn>
    </Panel>
  )
}

function WeighDialog(p: { onClose: () => void }) {
  const d = useGame()
  const [kg, setKg] = useState('')
  const [goal, setGoal] = useState(d.weightGoal ? String(d.weightGoal).replace('.', ',') : '')
  const v = num(kg), g = num(goal)
  return (
    <Dialog title="Peso" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid onClick={() => {
        if (v !== null) D.logWeight(v)
        if (goal.trim() === '') D.setWeightGoal(0); else if (g !== null) D.setWeightGoal(g)
        p.onClose()
      }}>Salvar</Btn></>}>
      <Field label="Peso de hoje (kg)" value={kg} inputMode="decimal" onInput={x => setKg(x.replace(/[^\d,.]/g, ''))} autoFocus />
      <Field label="Peso-meta (kg, opcional)" value={goal} inputMode="decimal" onInput={x => setGoal(x.replace(/[^\d,.]/g, ''))} />
      <Hint>Pese-se sempre no mesmo horário (de manhã, em jejum). Primeira pesagem do dia: +10 XP.</Hint>
    </Dialog>
  )
}

function WeekPanel() {
  const d = useGame()
  const target = D.calorieTarget(d)
  const t = todayIso()
  const days = Array.from({ length: 7 }, (_, i) => addDays(t, i - 6))
  const vals = days.map(day => d.meals.filter(m => m.date === day).reduce((a, m) => a + m.kcal, 0))
  const max = Math.max(target ?? 0, ...vals, 1)
  return (
    <Panel title="SEMANA">
      <div class="row" style={{ alignItems: 'flex-end', height: '90px', gap: '6px' }}>
        {days.map((day, i) => {
          const n = parseIso(day)!
          const over = target !== null && vals[i] > target + 100
          return (
            <div class="grow center" style={{ display: 'flex', flexDirection: 'column', justifyContent: 'flex-end', height: '100%' }}>
              <div style={{ height: `${(vals[i] / max) * 70}px`, background: over ? 'var(--red)' : 'var(--blue)', borderRadius: '3px 3px 0 0', minHeight: vals[i] ? '3px' : 0 }} />
              <div class="tiny muted">{WEEKDAYS[new Date((n + 0.5) * 86_400_000).getUTCDay()]}</div>
            </div>
          )
        })}
      </div>
      {target !== null && <div class="tiny muted">Meta diária: {target} kcal. Vermelho = acima da meta.</div>}
    </Panel>
  )
}

function MealDialog(p: { onClose: () => void }) {
  const d = useGame()
  const h = new Date().getHours()
  const [type, setType] = useState<MealType>(h < 10 ? 'CAFE' : h < 15 ? 'ALMOCO' : h < 18 ? 'LANCHE' : 'JANTA')
  const [desc, setDesc] = useState('')
  const [healthy, setHealthy] = useState(true)
  const [kcal, setKcal] = useState('')
  const [protein, setProtein] = useState('')
  const [carbs, setCarbs] = useState('')
  const [save, setSave] = useState(false)
  const [scan, setScan] = useState(false)
  const [sel, setSel] = useState<number[]>([])
  const pantry = D.pantry(d)
  const k = Math.round(num(kcal) ?? 0), pr = Math.round(num(protein) ?? 0)
  const togglePantry = (i: Item) => {
    const on = sel.includes(i.id)
    const sign = on ? -1 : 1
    setSel(on ? sel.filter(x => x !== i.id) : [...sel, i.id])
    const add = (cur: string, v: number) => { const n = Math.max(0, (Number(cur) || 0) + sign * v); return n > 0 ? String(n) : '' }
    if (i.kcal > 0) setKcal(add(kcal, i.kcal))
    if (i.protein > 0) setProtein(add(protein, i.protein))
  }
  return (
    <Dialog title="Refeição" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid onClick={() => {
        D.addMeal(type, desc, healthy, k, pr, Math.round(num(carbs) ?? 0), sel)
        if (save && desc.trim()) D.saveFood(desc, k, pr)
        p.onClose()
      }}>Registrar</Btn></>}>
      <Chips>{MEAL_TYPES.map(m => <Chip label={MEAL_LABEL[m]} on={type === m} onClick={() => setType(m)} />)}</Chips>
      <Btn full color="var(--gold)" onClick={() => setScan(true)}>▦ Ler código de barras</Btn>
      {d.savedFoods.length > 0 && <>
        <div class="muted small" style={{ marginTop: '8px' }}>Comidas salvas</div>
        <Chips>{d.savedFoods.map(f => <Chip label={`${f.name} · ${f.kcal}`} on={desc === f.name} onClick={() => { setDesc(f.name); setKcal(String(f.kcal)); setProtein(f.protein ? String(f.protein) : '') }} />)}</Chips>
      </>}
      {pantry.length > 0 && <>
        <div class="muted small" style={{ marginTop: '8px' }}>Da despensa (inventário) · toque para usar</div>
        <Chips>{pantry.map(i => <Chip label={`${i.name} (${i.quantity})${i.kcal ? ` · ${i.kcal}` : ''}`} on={sel.includes(i.id)} color="var(--green)" onClick={() => togglePantry(i)} />)}</Chips>
        {sel.length > 0 && <Hint>Ao registrar, sai 1 unidade de cada item do inventário. Se acabar, vai para a lista de compras.</Hint>}
      </>}
      <Field label="O que comeu?" value={desc} onInput={setDesc} />
      <div class="row">
        <div class="grow"><Field label="Calorias (kcal)" value={kcal} inputMode="numeric" onInput={v => setKcal(v.replace(/[^\d]/g, ''))} /></div>
        <div class="grow"><Field label="Proteína (g)" value={protein} inputMode="numeric" onInput={v => setProtein(v.replace(/[^\d]/g, ''))} /></div>
      </div>
      {H.tracksCarbs(d) && <Field label="Carboidratos (g)" value={carbs} inputMode="numeric" onInput={v => setCarbs(v.replace(/[^\d]/g, '').substring(0, 3))} />}
      <SwitchRow title="Comida de verdade" subtitle="Desligado = besteira (registre mesmo assim)" on={healthy} onChange={setHealthy} />
      <SwitchRow title="Salvar nas comidas frequentes" on={save} onChange={setSave} />
      {scan && <ScanDialog onClose={() => setScan(false)} onFood={(name, kc, pt) => { setDesc(name); setKcal(String(kc)); setProtein(String(pt)); setScan(false) }} />}
    </Dialog>
  )
}

/** Lê o código de barras com a câmera e busca as calorias no Open Food Facts. */
function ScanDialog(p: { onClose: () => void; onFood: (name: string, kcal: number, protein: number) => void }) {
  const video = useRef<HTMLVideoElement>(null)
  const [code, setCode] = useState('')
  const [status, setStatus] = useState('Aponte a câmera para o código de barras.')
  const [food, setFood] = useState<D.FoodInfo | null>(null)
  const [grams, setGrams] = useState('100')
  useEffect(() => {
    let stop: (() => void) | null = null
    let cancelled = false
    ;(async () => {
      try {
        const { BrowserMultiFormatReader } = await import('@zxing/browser')
        const reader = new BrowserMultiFormatReader()
        const controls = await reader.decodeFromConstraints({ video: { facingMode: 'environment' } }, video.current!, (res) => {
          if (res && !cancelled) { cancelled = true; controls.stop(); lookup(res.getText()) }
        })
        stop = () => controls.stop()
        if (cancelled) controls.stop()
      } catch {
        setStatus('Não consegui abrir a câmera. Digite o número do código abaixo.')
      }
    })()
    return () => { cancelled = true; stop?.() }
  }, [])
  async function lookup(c: string) {
    setCode(c)
    setStatus(`Código ${c}: buscando...`)
    try {
      const f = await D.lookupFood(c)
      if (!f) { setStatus('Produto não encontrado na base. Digite as calorias à mão.'); return }
      setFood(f)
      if (f.servingG) setGrams(String(Math.round(f.servingG)))
      setStatus('')
    } catch {
      setStatus('Sem internet ou a base não respondeu. Tente de novo.')
    }
  }
  const g = num(grams) ?? 0
  return (
    <Dialog title="Código de barras" color="var(--gold)" onClose={p.onClose}
      actions={food && food.kcalPer100 !== null
        ? <Btn solid color="var(--gold)" disabled={!(g > 0)} onClick={() => p.onFood(food.name, Math.round(food.kcalPer100! * g / 100), Math.round((food.proteinPer100 ?? 0) * g / 100))}>Usar</Btn>
        : <Btn color="var(--muted)" onClick={p.onClose}>Fechar</Btn>}>
      {!food && <div class="scanner"><video ref={video} playsInline muted /></div>}
      {status && <Hint>{status}</Hint>}
      {!food && <div class="row">
        <div class="grow"><Field label="Ou digite o número" value={code} inputMode="numeric" onInput={v => setCode(v.replace(/\D/g, ''))} /></div>
        <Btn disabled={code.length < 8} onClick={() => lookup(code)}>Buscar</Btn>
      </div>}
      {food && <>
        <p class="bold">{food.name}</p>
        {food.kcalPer100 === null ? <Hint>Esse produto não tem calorias na base. Digite à mão.</Hint> : <>
          <div class="small muted">{food.kcalPer100} kcal e {kg1(food.proteinPer100 ?? 0)} g de proteína a cada 100 g</div>
          <Field label="Quantos gramas você comeu?" value={grams} inputMode="decimal" onInput={v => setGrams(v.replace(/[^\d,.]/g, ''))} />
          <div class="gold bold">{Math.round(food.kcalPer100 * g / 100)} kcal · {Math.round((food.proteinPer100 ?? 0) * g / 100)} g de proteína</div>
        </>}
      </>}
      <Hint>Dados do Open Food Facts, uma base aberta e gratuita.</Hint>
    </Dialog>
  )
}

function ProfileDialog(p: { onClose: () => void }) {
  const d = useGame()
  const pr = d.dietProfile
  const [sex, setSex] = useState<Sex>(pr.sex)
  const [birth, setBirth] = useState<string | null>(pr.birthDate || null)
  const [birthOk, setBirthOk] = useState(true)
  const [height, setHeight] = useState(pr.heightCm ? String(pr.heightCm) : '')
  const [activity, setActivity] = useState<ActivityLevel>(pr.activity)
  const [goal, setGoal] = useState<DietGoal>(pr.goal)
  const [conditions, setConditions] = useState<HealthCondition[]>(pr.conditions)
  const [style, setStyle] = useState<DietStyle>(pr.style)
  return (
    <Dialog title="Perfil da dieta" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={!birthOk || (height !== '' && parseHeight(height) === null)} onClick={() => {
        D.saveDietProfile({ ...pr, sex, birthDate: birth ?? '', heightCm: parseHeight(height) ?? 0, activity, goal,
          conditions: HEALTH_CONDITIONS.filter(c => conditions.includes(c)), style }); p.onClose()
      }}>Salvar</Btn></>}>
      <Chips><Chip label="Masculino" on={sex === 'MASCULINO'} onClick={() => setSex('MASCULINO')} /><Chip label="Feminino" on={sex === 'FEMININO'} onClick={() => setSex('FEMININO')} /></Chips>
      <DateField label="Data de nascimento" iso={birth} min={BIRTH_MIN} max={G.today()} onChange={(iso, ok) => { setBirth(iso); setBirthOk(ok) }} />
      {!birthOk && <div class="red small">{BIRTH_RANGE_MSG}</div>}
      <Field label="Altura (cm)" value={height} inputMode="numeric" onInput={v => setHeight(v.replace(/\D/g, '').substring(0, 3))} />
      {height !== '' && parseHeight(height) === null && <div class="red small">Altura entre 54 e 280 cm</div>}
      <div class="muted small">Objetivo</div>
      <Chips>{(Object.keys(GOAL_INFO) as DietGoal[]).map(g => <Chip label={GOAL_INFO[g].label} on={goal === g} onClick={() => setGoal(g)} />)}</Chips>
      <div class="muted small">Nível de atividade</div>
      <div class="col">{(Object.keys(ACTIVITY_INFO) as ActivityLevel[]).map(a => <Chip label={ACTIVITY_INFO[a].label} on={activity === a} onClick={() => setActivity(a)} />)}</div>
      <div class="muted small">Tipo de alimentação</div>
      <Chips>{DIET_STYLES.map(s => <Chip label={STYLE_LABEL[s]} on={style === s} color="var(--green)" onClick={() => setStyle(s)} />)}</Chips>
      <div class="muted small">Condições de saúde (opcional)</div>
      <Chips>{HEALTH_CONDITIONS.map(c => <Chip label={CONDITION_LABEL[c]} on={conditions.includes(c)} color="var(--orange)"
        onClick={() => setConditions(conditions.includes(c) ? conditions.filter(x => x !== c) : [...conditions, c])} />)}</Chips>
      <Hint>Fica só neste aparelho. Serve para o app mostrar orientações e travar o que pode ser perigoso (jejum, déficit de calorias).</Hint>
      <Hint>A meta usa a fórmula de Mifflin-St Jeor e nunca fica abaixo da sua taxa metabólica basal (nem de 1500 kcal para homens / 1200 para mulheres).</Hint>
    </Dialog>
  )
}

function WaterPanel() {
  const d = useGame()
  const [custom, setCustom] = useState(false)
  const [ml, setMl] = useState('')
  const water = D.waterToday(d)
  const cup = d.settings.cupMl
  return (
    <Panel title="ÁGUA" accent={water >= d.waterGoalMl ? 'var(--green)' : undefined}>
      <div class="row">
        <div class="grow">
          <div class="bold" style={{ fontSize: '18px' }}>💧 {D.fmtMl(water)} / {D.fmtMl(d.waterGoalMl)}</div>
          <div class="muted small">≈ {Math.floor(water / cup)} de {Math.ceil(d.waterGoalMl / cup)} copos de {cup} ml</div>
        </div>
        <Btn sm color="var(--muted)" disabled={water <= 0} onClick={() => D.addWaterMl(-cup)}>−</Btn>
      </div>
      <Bar value={water / d.waterGoalMl} color="var(--blue)" />
      <div class="row">
        <div class="grow"><Btn full onClick={() => D.addWaterMl(cup)}>+1 copo</Btn></div>
        <div class="grow"><Btn full onClick={() => D.addWaterMl(500)}>+500 ml</Btn></div>
        <div class="grow"><Btn full color="var(--muted)" onClick={() => setCustom(true)}>+ ml</Btn></div>
      </div>
      <Stepper label="Meta diária" value={d.waterGoalMl} unit="ml" min={500} max={6000} step={250} onChange={D.setWaterGoalMl} />
      <Stepper label="Tamanho do copo" value={cup} unit="ml" min={100} max={1000} step={50} onChange={D.setCupMl} />
      <Hint>Bater a meta do dia: +15 XP. Referência comum: cerca de 35 ml por kg de peso por dia.</Hint>
      {custom && (
        <Dialog title="Quanto você bebeu?" onClose={() => setCustom(false)}
          actions={<><Btn color="var(--muted)" onClick={() => setCustom(false)}>Cancelar</Btn><Btn solid disabled={!(Number(ml) > 0)} onClick={() => { D.addWaterMl(Number(ml)); setMl(''); setCustom(false) }}>Somar</Btn></>}>
          <Field label="ml" value={ml} inputMode="numeric" onInput={v => setMl(v.replace(/\D/g, '').substring(0, 4))} autoFocus />
        </Dialog>
      )}
    </Panel>
  )
}

/** IMC com a faixa da OMS, régua colorida e alerta quando fora do adequado. */
function BmiPanel() {
  const d = useGame()
  const v = D.bmi(d)
  if (v === null) return <Panel title="IMC"><Hint>Registre a altura (perfil da dieta) e um peso para o Sistema calcular seu IMC.</Hint></Panel>
  const cls = D.bmiClass(v)
  const color = cls === 'ADEQUADO' ? 'var(--green)' : cls === 'ABAIXO' || cls === 'SOBREPESO' ? 'var(--orange)' : 'var(--red)'
  const lo = 15, hi = 42
  const bands: [number, number, string][] = [[15, 18.5, 'var(--orange)'], [18.5, 25, 'var(--green)'], [25, 30, 'var(--orange)'], [30, 42, 'var(--red)']]
  const pos = (x: number) => `${((Math.min(hi, Math.max(lo, x)) - lo) / (hi - lo)) * 100}%`
  const range = D.healthyWeightRange(d.dietProfile.heightCm)
  const info = D.BMI_INFO[cls]
  return (
    <Panel title="IMC" accent={color}>
      <div class="row" style={{ alignItems: 'baseline' }}>
        <span class="big" style={{ color }}>{v.toFixed(1).replace('.', ',')}</span>
        <span class="bold" style={{ color }}>{info.label.toUpperCase()}</span>
      </div>
      <div style={{ position: 'relative', height: '14px', margin: '8px 0 2px', display: 'flex', gap: '2px' }}>
        {bands.map(([a, b, c]) => <div style={{ flex: `${b - a}`, background: c, opacity: 0.55, borderRadius: '2px' }} />)}
        <div style={{ position: 'absolute', left: pos(v), top: '-4px', width: '4px', height: '22px', background: 'var(--text)', transform: 'translateX(-2px)', borderRadius: '2px', boxShadow: '0 0 6px var(--text)' }} />
      </div>
      <div class="row tiny muted" style={{ position: 'relative', height: '14px' }}>
        {[18.5, 25, 30, 35, 40].map(x => <span style={{ position: 'absolute', left: pos(x), transform: 'translateX(-50%)' }}>{String(x).replace('.', ',')}</span>)}
      </div>
      {range && <div class="small">Peso adequado para {d.dietProfile.heightCm} cm: {G.fmtKg(Math.round(range[0] * 10) / 10)} a {G.fmtKg(Math.round(range[1] * 10) / 10)}</div>}
      {info.alert && <div class="small" style={{ color, marginTop: '6px' }}>⚠ {info.alert}</div>}
      <Hint>O IMC é uma referência geral: não separa músculo de gordura. Quem treina pesado pode ter IMC alto com saúde.</Hint>
    </Panel>
  )
}

/** Saúde: aviso geral, orientações pela condição/tipo de dieta e atalho para o perfil. */
function HealthPanel(p: { onProfile: () => void }) {
  const d = useGame()
  const tips = H.healthTips(d)
  return (
    <Panel title="SAÚDE" accent="var(--orange)">
      <div class="small">⚕ {H.HEALTH_DISCLAIMER}</div>
      {H.deficitBlocked(d) && d.dietProfile.goal === 'EMAGRECER' &&
        <div class="orange small" style={{ marginTop: '6px' }}>A meta de calorias está em "manter" por segurança (sem déficit) por causa do seu perfil.</div>}
      {tips.length > 0 ? <>
        <div class="gap" />
        <Divider title="ORIENTAÇÕES" accent="var(--orange)" />
        {tips.map(([t, text]) => <div style={{ marginBottom: '8px' }}><div class="gold small" style={{ fontWeight: 800 }}>{t}</div><div class="small">{text}</div></div>)}
        <Hint>Orientações gerais. Quem define a sua dieta é o seu médico ou nutricionista.</Hint>
      </> : <Hint>Tem diabetes, pressão alta, é vegetariano ou outra situação? Informe no perfil para o app mostrar orientações e travas de segurança.</Hint>}
      <Btn full color="var(--orange)" onClick={p.onProfile}>Condições e tipo de dieta</Btn>
    </Panel>
  )
}

/** Confirmação antes do jejum, com os sinais de alerta e liberação médica quando preciso. */
function FastConfirmDialog(p: { hours: number; onClose: () => void }) {
  const d = useGame()
  const needsDoctor = H.fastingNeedsDoctor(d)
  const [ok, setOk] = useState(!needsDoctor)
  return (
    <Dialog title={`Começar jejum de ${p.hours}h?`} onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={!ok} onClick={() => { D.startFast(p.hours); p.onClose() }}>Começar</Btn></>}>
      {needsDoctor && <>
        <div class="orange small">Seu perfil indica uma condição em que o jejum pode ser perigoso (por exemplo, hipoglicemia no diabetes). Só faça com liberação e orientação do seu médico.</div>
        <SwitchRow title="Meu médico liberou o jejum" on={ok} onChange={setOk} />
      </>}
      <div class="small">{H.FAST_STOP_SIGNS}</div>
    </Dialog>
  )
}
