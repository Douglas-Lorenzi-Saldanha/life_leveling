import { useState } from 'preact/hooks'
import * as G from '../game/game'
import type { BadHabit, GoodHabit, Difficulty, Goal, Quest, Stat } from '../game/models'
import { DIFFICULTIES, DIFF_XP, STATS, STAT_INFO } from '../game/models'
import { GOAL_TEMPLATES, QUEST_TEMPLATES } from '../game/templates'
import { daysBetween, shortDateBr, todayIso } from '../game/dates'
import { GoalsPanel } from './Goals'
import { doneLast, TimeField } from './components'
import { Bar, Btn, Chip, Chips, Confirm, DateField, Dialog, Field, Hint, Panel, Stepper, SwitchRow, TaskRow, SysIcon, useGame } from './components'

export function QuestsScreen(p: { open?: (section: string) => void } = {}) {
  const d = useGame()
  const [creating, setCreating] = useState(false)
  const [options, setOptions] = useState<Quest | null>(null)
  const [editing, setEditing] = useState<Quest | null>(null)
  const [toDelete, setToDelete] = useState<Quest | null>(null)
  const [showDone, setShowDone] = useState(false)
  const [uncheck, setUncheck] = useState<Quest | null>(null)
  const penalties = d.quests.filter(q => q.penalty && q.lastDone === null)
  const daily = G.dailyToday(d)
  // diárias de outros dias da semana (ex.: lixo só terça e sexta)
  const otherDays = d.quests.filter(q => q.daily && !G.activeOn(q))
  const others = d.quests.filter(q => !q.daily && !q.penalty)
  const pending = doneLast(others.filter(q => !G.isDone(q) && !G.isScheduled(q)).sort((a, b) => (a.dueDate ?? '9999').localeCompare(b.dueDate ?? '9999')), q => q.countDate === G.today() && q.doneCount > 0)
  const scheduled = others.filter(q => G.isScheduled(q)).sort((a, b) => a.dueDate!.localeCompare(b.dueDate!))
  const finished = d.quests.filter(q => !q.daily && G.isDone(q))

  return (
    <div>
      {penalties.length > 0 && (
        <Panel title="PENALIDADE" accent="var(--red)">
          {penalties.map(q => <QuestRow q={q} onMore={() => setOptions(q)} onUncheck={() => setUncheck(q)} />)}
          <Hint>Cumpra para limpar a penalidade. Enquanto ela não for cumprida, todo XP que você ganha cai pela metade.</Hint>
        </Panel>
      )}

      <Panel title="MISSÃO DIÁRIA" right={<><SysIcon name="fogo" size={15} glow="var(--orange)" /> {d.player.streak}</>}>
        {doneLast(daily, G.isDone).map(q => <QuestRow q={q} short onMore={() => setOptions(q)} onUncheck={() => setUncheck(q)} />)}
        {daily.length === 0 && <Hint>Nenhuma quest diária hoje. Crie uma marcando "Repetir todo dia".</Hint>}
        {otherDays.length > 0 && <>
          <div class="muted small" style={{ marginTop: '8px' }}>Em outros dias da semana:</div>
          {otherDays.map(q => <div class="row small" style={{ padding: '3px 0', cursor: 'pointer' }} onClick={() => setOptions(q)}><span class="grow muted">{q.title}</span><span class="blue">{G.weekdaysLabel(q.weekdays)}</span></div>)}
        </>}
        <Hint>Cumpra todas hoje: +100 XP, +20 HP e a sequência sobe. Se falhar, vem uma penalidade.</Hint>
      </Panel>

      <Panel title="QUESTS">
        {pending.map(q => <QuestRow q={q} onMore={() => setOptions(q)} onUncheck={() => setUncheck(q)} />)}
        {pending.length === 0 && <Hint>Nenhuma quest avulsa pendente.</Hint>}
        {scheduled.length > 0 && <>
          <div class="muted small" style={{ marginTop: '8px' }}>Agendadas</div>
          {scheduled.map(q => <div class="row small" style={{ padding: '3px 0', cursor: 'pointer' }} onClick={() => setOptions(q)}><span class="grow muted">{q.title}</span><span class="gold">{q.recur ? `${G.recurLabel(q.recur)} · ` : ''}{dayBr(q.dueDate!)}</span></div>)}
        </>}
        {finished.length > 0 && <button class="link" onClick={() => setShowDone(!showDone)}>{showDone ? '▾' : '▸'} Concluídas ({finished.length})</button>}
        {showDone && finished.map(q => <TaskRow title={q.title} done onCheck={() => {}} onMore={() => setOptions(q)} onUncheck={() => setUncheck(q)} />)}
        <div class="gap" />
        <Btn full onClick={() => setCreating(true)}>+ Nova quest</Btn>
        <Hint>Toque em ⋯ numa quest para editar, duplicar ou apagar.</Hint>
        <Hint>Dica: quests grandes travam. "Arrumar o quarto" vira "Guardar as roupas da cadeira".</Hint>
      </Panel>

      <GoalsPanel open={p.open} here="QUESTS" />
      <GoodHabitsPanel />
      <HabitsPanel />

      {creating && <QuestDialog quest={null} onClose={() => setCreating(false)} />}
      {editing && <QuestDialog quest={editing} onClose={() => setEditing(null)} />}
      {options && (
        <Dialog title={options.title} onClose={() => setOptions(null)}>
          <div class="col">
            {G.canUncheck(options) && <Btn full color="var(--orange)" onClick={() => { setUncheck(options); setOptions(null) }}>↺ Desmarcar (marquei por engano)</Btn>}
            <Btn full onClick={() => { setEditing(options); setOptions(null) }}>✎ Editar</Btn>
            <Btn full onClick={() => { G.duplicateQuest(options.id); G.notify('Quest duplicada.'); setOptions(null) }}>⧉ Duplicar</Btn>
            <Btn full color="var(--red)" onClick={() => { setToDelete(options); setOptions(null) }}>✕ Apagar</Btn>
          </div>
          {options.times <= 1 && !options.penalty && <Hint>Precisa fazer várias vezes? Em Editar, use "Quantas vezes" (ex.: encher a garrafa 4x) em vez de duplicar.</Hint>}
        </Dialog>
      )}
      {uncheck && <Confirm title="Desmarcar quest?" okLabel="Desmarcar"
        text={`"${uncheck.title}" volta a ficar pendente e o XP e os cristais que ela deu hoje são devolvidos${uncheck.daily && d.lastDailyClear === G.today() ? '. O bônus da Missão Diária de hoje também volta.' : '.'}`}
        onOk={() => G.uncheckQuest(uncheck.id)} onClose={() => setUncheck(null)} />}
      {toDelete && <Confirm title="Apagar quest?" text={toDelete.title} okLabel="Apagar" danger onOk={() => G.deleteQuest(toDelete.id)} onClose={() => setToDelete(null)} />}
    </div>
  )
}

function QuestRow(p: { q: Quest; short?: boolean; onMore: () => void; onUncheck?: () => void }) {
  const q = p.q
  const count = G.questCount(q)
  const done = G.isDone(q)
  let base = `${p.short ? STAT_INFO[q.stat].short : STAT_INFO[q.stat].label} · Rank ${q.difficulty}`
  if (q.daily && q.weekdays.length > 0) base += ` · ${G.weekdaysLabel(q.weekdays)}`
  if (q.recur) base += ` · ${G.recurLabel(q.recur)}`
  if (!q.daily && q.dueDate) base += G.isLate(q) ? ` · ATRASADA (${dayBr(q.dueDate)})` : ` · para ${dayBr(q.dueDate)}`
  const plan = G.S.data.plans.find(x => x.id === q.planId)
  if (q.exercise) base += ` · 🏋 ${q.exercise}`
  else if (plan) base += ` · 🏋 ${plan.name}`
  if (q.time) base += ` · ⏰ ${q.time}`
  return (
    <div>
      <TaskRow
        title={q.times > 1 ? `${q.title}  (${count}/${q.times})` : q.title}
        subtitle={q.times > 1 ? `${base} · toque a cada vez` : base}
        done={done} badge={`+${DIFF_XP[q.difficulty]} XP`}
        onCheck={() => G.completeQuest(q.id)} onMore={p.onMore} onUncheck={G.canUncheck(q) ? p.onUncheck : undefined} />
      {q.times > 1 && !done && <Bar value={count / q.times} height={4} />}
    </div>
  )
}

function QuestDialog(p: { quest: Quest | null; onClose: () => void }) {
  const q = p.quest
  const [title, setTitle] = useState(q?.title ?? '')
  const [stat, setStat] = useState<Stat>(q?.stat ?? 'DISCIPLINA')
  const [diff, setDiff] = useState<Difficulty>(q?.difficulty ?? 'D')
  const [daily, setDaily] = useState(q?.daily ?? false)
  const [times, setTimes] = useState(q?.times ?? 1)
  const [templates, setTemplates] = useState(false)
  const [weekdays, setWeekdays] = useState<number[]>(q?.weekdays ?? [])
  const [due, setDue] = useState<string | null>(q?.dueDate ?? null)
  const [dueOk, setDueOk] = useState(true)
  const [recur, setRecur] = useState(q?.recur ?? '')
  const [planId, setPlanId] = useState<number | null>(q?.planId ?? null)
  const [exercise, setExercise] = useState(q?.exercise ?? '')
  const [time, setTime] = useState(q?.time ?? '')
  const [timeOk, setTimeOk] = useState(true)
  const plans = G.S.data.plans
  const plan = plans.find(x => x.id === planId)
  if (templates) return <QuestTemplates onClose={p.onClose} />
  return (
    <Dialog title={q ? 'Editar quest' : 'Nova quest'} onClose={p.onClose}
      actions={<>
        <Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn>
        <Btn solid disabled={!title.trim() || !dueOk || !timeOk || (!daily && recur !== '' && !due)} onClick={() => {
          const dueIso = daily ? null : due
          const r = daily ? '' : recur
          if (q) G.editQuest({ ...q, title, stat, difficulty: diff, daily, times, weekdays, dueDate: dueIso, recur: r, planId, exercise, time })
          else G.addQuest(title, stat, diff, daily, times, weekdays, dueIso, r, null, planId, exercise, time)
          p.onClose()
        }}>{q ? 'Salvar' : 'Criar'}</Btn>
      </>}>
      {!q && <Btn full color="var(--gold)" onClick={() => setTemplates(true)}>📦 Modelos prontos</Btn>}
      <Field label="O que precisa ser feito?" value={title} onInput={setTitle} autoFocus={!!q} />
      <div class="muted small">Atributo</div>
      <Chips>{STATS.map(s => <Chip label={STAT_INFO[s].label} on={stat === s} onClick={() => setStat(s)} />)}</Chips>
      <div class="muted small">Dificuldade (define o XP)</div>
      <Chips>{DIFFICULTIES.map(df => <Chip label={`${df} · ${DIFF_XP[df]}`} on={diff === df} color="var(--gold)" onClick={() => setDiff(df)} />)}</Chips>
      <Stepper label="Quantas vezes" value={times} unit="x" min={1} max={20} onChange={setTimes} />
      <Hint>{times > 1 ? `Cada vez vale +${DIFF_XP[diff]} XP (total ${DIFF_XP[diff] * times} XP). Conclui na ${times}ª.` : 'Para tarefas que se repetem no dia, como encher a garrafa de água.'}</Hint>
      {!q?.penalty && plans.length > 0 && <>
        <div class="muted small">Ligar a um treino (opcional)</div>
        <Chips>
          <Chip label="Nenhum" on={planId === null && !exercise} onClick={() => { setPlanId(null); setExercise('') }} />
          {plans.map(x => <Chip label={x.name} on={planId === x.id} color="var(--purple)" onClick={() => { setPlanId(x.id); setExercise('') }} />)}
        </Chips>
        {plan && plan.exercises.length > 0 && <>
          <div class="muted small">Conclui quando eu fizer</div>
          <Chips>
            <Chip label="O treino inteiro" on={!exercise} color="var(--purple)" onClick={() => setExercise('')} />
            {plan.exercises.map(e => <Chip label={e.name} on={exercise.toLowerCase() === e.name.toLowerCase()} color="var(--purple)" onClick={() => setExercise(e.name)} />)}
          </Chips>
        </>}
        {plan && <Hint>{exercise ? `Marcar "${exercise}" no treino (ou registrar uma série dele) conclui esta quest sozinha.` : `Registrar "${plan.name}" conclui esta quest sozinha.`}</Hint>}
      </>}
      <TimeField label="Horário na Agenda (opcional)" value={time} onChange={(t, ok) => { setTime(t); setTimeOk(ok) }} />
      <Hint>{time ? 'Aparece na Agenda neste horário.' : 'Sem horário, a Agenda sugere um horário livre.'}</Hint>
      {!q?.penalty && <>
        <div class="muted small">Frequência</div>
        <Chips>{([['', 'Uma vez'], ['DIARIA', 'Todo dia'], ['SEMANAL', 'Semanal'], ['MENSAL', 'Mensal'], ['ANUAL', 'Anual']] as [string, string][]).map(([k, l]) =>
          <Chip label={l} on={k === 'DIARIA' ? daily : !daily && recur === k} onClick={() => {
            if (k === 'DIARIA') { setDaily(true); setRecur('') } else { setDaily(false); setRecur(k) }
            if (G.RECURS.includes(k) && !due) setDue(G.today())
          }} />)}</Chips>
      </>}
      {!q?.penalty && (daily ? <>
        <div class="muted small">Dias da semana (nenhum marcado = todo dia)</div>
        <Chips>{G.WEEKDAY_SHORT.map((w, i) => <Chip label={w} on={weekdays.includes(i + 1)} onClick={() => setWeekdays(weekdays.includes(i + 1) ? weekdays.filter(x => x !== i + 1) : [...weekdays, i + 1])} />)}</Chips>
        <Hint>Ex.: levar o lixo só na terça e na sexta. Nos outros dias ela não conta na Missão Diária.</Hint>
      </> : <>
        <DateField key={recur + (due ? '1' : '0')} label={recur ? 'Próxima vez em' : 'Para o dia (opcional)'} iso={due} onChange={(iso, ok) => { setDue(iso); setDueOk(ok) }} />
        <Hint>{recur === 'SEMANAL' ? 'Aparece nesse dia e, ao concluir, volta na semana seguinte (mesmo dia da semana).'
          : recur === 'MENSAL' ? 'Aparece nesse dia e, ao concluir, volta no mês seguinte (ex.: pagar o aluguel todo dia 10).'
          : recur === 'ANUAL' ? 'Aparece nesse dia e, ao concluir, volta no ano seguinte (ex.: renovar documento, IPVA).'
          : 'Com data, a quest fica em "Agendadas" e só aparece a partir desse dia.'}</Hint>
      </>)}
    </Dialog>
  )
}

function QuestTemplates(p: { onClose: () => void }) {
  const d = useGame()
  const [cat, setCat] = useState(0)
  const existing = new Set(d.quests.map(q => q.title))
  return (
    <Dialog title="Modelos de quest" color="var(--gold)" onClose={p.onClose} actions={<Btn solid onClick={p.onClose}>Pronto</Btn>}>
      <Chips>{QUEST_TEMPLATES.map((c, i) => <Chip label={`${c.icon} ${c.name}`} on={cat === i} color="var(--gold)" onClick={() => setCat(i)} />)}</Chips>
      {QUEST_TEMPLATES[cat].items.map(t => (
        <div class="task">
          <div class="grow">
            <div>{t.times > 1 ? `${t.title} (${t.times}x)` : t.title}</div>
            <div class="muted tiny">{STAT_INFO[t.stat].short} · Rank {t.difficulty} · sugestão: {t.daily ? 'diária' : 'única'}</div>
          </div>
          {existing.has(t.title)
            ? <span class="green small">✓ já tem</span>
            : <>
              <Btn sm color="var(--gold)" solid={!t.daily} onClick={() => { G.addQuest(t.title, t.stat, t.difficulty, false, t.times); G.notify(`Quest única adicionada: ${t.title}`) }}>Única</Btn>
              <Btn sm color="var(--blue)" solid={t.daily} onClick={() => { G.addQuest(t.title, t.stat, t.difficulty, true, t.times); G.notify(`Missão diária adicionada: ${t.title}`) }}>Diária</Btn>
            </>}
        </div>
      ))}
      <Hint>Única: aparece uma vez e sai da lista quando você conclui. Diária: volta todo dia nas Missões diárias. O botão aceso é a sugestão. Depois dá para ajustar em ⋯ na quest.</Hint>
    </Dialog>
  )
}

// --------------------------------------------------------------- hábitos bons

const newGoodHabit = (): GoodHabit => ({ id: 0, name: '', stat: 'DISCIPLINA', difficulty: 'E', maxPerDay: 5, count: 0, countDate: '', total: 0 })

function GoodHabitsPanel() {
  const d = useGame()
  const [editing, setEditing] = useState<GoodHabit | null>(null)
  return (
    <Panel title="HÁBITOS" accent="var(--green)">
      <Hint>Pequenos hábitos do dia a dia. Toque em +1 cada vez que fizer: ganha XP, cristais e recupera um pouco de HP. Eles nunca somem da lista.</Hint>
      {d.goodHabits.map(h => {
        const n = G.habitCount(h)
        return (
          <div class="task">
            <div class="grow"><div>{h.name}</div>
              <div class={n > 0 ? 'green tiny' : 'muted tiny'}>+{DIFF_XP[h.difficulty]} XP · {STAT_INFO[h.stat].label} · hoje {n}x{n >= h.maxPerDay ? ' (XP no limite)' : ''} · total {h.total}</div></div>
            <Btn sm color="var(--green)" solid={n === 0} onClick={() => G.doGoodHabit(h.id)}>+1</Btn>
            <button class="icon-btn" onClick={() => setEditing(h)} aria-label="Mais opções">⋯</button>
          </div>
        )
      })}
      {d.goodHabits.length === 0 && <Hint>Nenhum hábito ainda. Ex.: beber água, arrumar a cama, alongar.</Hint>}
      <Btn full sm color="var(--green)" onClick={() => setEditing(newGoodHabit())}>+ Novo hábito</Btn>
      {editing && <GoodHabitDialog habit={editing} onClose={() => setEditing(null)} />}
    </Panel>
  )
}

function GoodHabitDialog(p: { habit: GoodHabit; onClose: () => void }) {
  const [name, setName] = useState(p.habit.name)
  const [stat, setStat] = useState<Stat>(p.habit.stat)
  const [diff, setDiff] = useState<Difficulty>(p.habit.difficulty)
  const [max, setMax] = useState(p.habit.maxPerDay)
  const isNew = p.habit.id === 0
  return (
    <Dialog title={isNew ? 'Novo hábito' : 'Editar hábito'} color="var(--green)" onClose={p.onClose}
      actions={<>
        {!isNew && <Btn color="var(--red)" onClick={() => { G.deleteGoodHabit(p.habit.id); p.onClose() }}>Apagar</Btn>}
        <Btn solid disabled={!name.trim()} onClick={() => { G.saveGoodHabit({ ...p.habit, name, stat, difficulty: diff, maxPerDay: max }); p.onClose() }}>Salvar</Btn>
      </>}>
      <Field label="Hábito" value={name} onInput={setName} />
      <div class="muted small">Atributo</div>
      <Chips>{STATS.map(s => <Chip label={STAT_INFO[s].label} on={stat === s} onClick={() => setStat(s)} />)}</Chips>
      <div class="muted small">Dificuldade (XP por toque)</div>
      <Chips>{DIFFICULTIES.map(df => <Chip label={`${df} · ${DIFF_XP[df]}`} on={diff === df} color="var(--gold)" onClick={() => setDiff(df)} />)}</Chips>
      <Stepper label="XP até quantas vezes por dia" value={max} unit="x" min={1} max={20} onChange={setMax} />
      <Hint>Depois disso o toque ainda conta, mas sem XP. Assim não vira farm.{!isNew ? ` Feito ${p.habit.total}x no total.` : ''}</Hint>
    </Dialog>
  )
}

// --------------------------------------------------------------- hábitos ruins

function HabitsPanel() {
  const d = useGame()
  const [editing, setEditing] = useState<BadHabit | null>(null)
  return (
    <Panel title="HÁBITOS RUINS" accent="var(--red)" right={`HP ${d.hp}/${G.MAX_HP}`}>
      <Bar value={d.hp / G.MAX_HP} color="var(--red)" />
      {d.badHabits.map(h => (
        <div class="task">
          <div class="grow"><div>{h.name}</div><div class="muted tiny">-{h.damage} HP</div></div>
          <Btn sm color="var(--red)" onClick={() => G.registerBadHabit(h.id)}>Caí</Btn>
          <button class="icon-btn" onClick={() => setEditing(h)} aria-label="Mais opções">⋯</button>
        </div>
      ))}
      <Hint>Marque com honestidade. Missões recuperam HP; se zerar, vem penalidade (-50 💎).</Hint>
      <Btn full sm color="var(--red)" onClick={() => setEditing({ id: 0, name: '', damage: 10 })}>+ Hábito ruim</Btn>
      {editing && <HabitDialog habit={editing} onClose={() => setEditing(null)} />}
    </Panel>
  )
}

function HabitDialog(p: { habit: BadHabit; onClose: () => void }) {
  const [name, setName] = useState(p.habit.name)
  const [damage, setDamage] = useState(p.habit.damage)
  const isNew = p.habit.id === 0
  return (
    <Dialog title={isNew ? 'Novo hábito ruim' : 'Editar hábito'} color="var(--red)" onClose={p.onClose}
      actions={<>
        {!isNew && <Btn color="var(--red)" onClick={() => { G.deleteBadHabit(p.habit.id); p.onClose() }}>Apagar</Btn>}
        <Btn solid disabled={!name.trim()} onClick={() => { G.saveBadHabit({ ...p.habit, name: name.trim(), damage }); p.onClose() }}>Salvar</Btn>
      </>}>
      <Field label="Hábito" value={name} onInput={setName} />
      <Stepper label="Dano" value={damage} unit="HP" min={5} max={50} step={5} onChange={setDamage} />
    </Dialog>
  )
}

/** "2026-12-25" -> "25/12" */
const dayBr = (iso: string) => `${iso.substring(8, 10)}/${iso.substring(5, 7)}`
