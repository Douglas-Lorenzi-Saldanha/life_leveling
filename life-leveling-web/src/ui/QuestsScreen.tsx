import { useState } from 'preact/hooks'
import * as G from '../game/game'
import type { BadHabit, Difficulty, Goal, Quest, Stat } from '../game/models'
import { DIFFICULTIES, DIFF_XP, STATS, STAT_INFO } from '../game/models'
import { GOAL_TEMPLATES, QUEST_TEMPLATES } from '../game/templates'
import { daysBetween, shortDateBr, todayIso } from '../game/dates'
import { Bar, Btn, Chip, Chips, Confirm, DateField, Dialog, Field, Hint, Panel, Stepper, SwitchRow, TaskRow, SysIcon, useGame } from './components'

export function QuestsScreen() {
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
  const pending = others.filter(q => !G.isDone(q) && !G.isScheduled(q)).sort((a, b) => (a.dueDate ?? '9999').localeCompare(b.dueDate ?? '9999'))
  const scheduled = others.filter(q => G.isScheduled(q)).sort((a, b) => a.dueDate!.localeCompare(b.dueDate!))
  const finished = d.quests.filter(q => !q.daily && G.isDone(q))

  return (
    <div>
      {penalties.length > 0 && (
        <Panel title="PENALIDADE" accent="var(--red)">
          {penalties.map(q => <QuestRow q={q} onMore={() => setOptions(q)} onUncheck={() => setUncheck(q)} />)}
          <Hint>Cumpra para limpar a penalidade.</Hint>
        </Panel>
      )}

      <Panel title="MISSÃO DIÁRIA" right={<><SysIcon name="fogo" size={15} glow="var(--orange)" /> {d.player.streak}</>}>
        {daily.map(q => <QuestRow q={q} short onMore={() => setOptions(q)} onUncheck={() => setUncheck(q)} />)}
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

      <GoalsPanel />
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
  if (templates) return <QuestTemplates onClose={p.onClose} />
  return (
    <Dialog title={q ? 'Editar quest' : 'Nova quest'} onClose={p.onClose}
      actions={<>
        <Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn>
        <Btn solid disabled={!title.trim() || !dueOk || (!daily && recur !== '' && !due)} onClick={() => {
          const dueIso = daily ? null : due
          const r = daily ? '' : recur
          if (q) G.editQuest({ ...q, title, stat, difficulty: diff, daily, times, weekdays, dueDate: dueIso, recur: r })
          else G.addQuest(title, stat, diff, daily, times, weekdays, dueIso, r)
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

// ------------------------------------------------------------------ objetivos

const fmtNum = (v: number) => (v % 1 === 0 ? v.toLocaleString('pt-BR') : v.toLocaleString('pt-BR', { maximumFractionDigits: 1 }))
const editNum = (v: number) => (v % 1 === 0 ? String(v) : String(v).replace('.', ','))
const parseNum = (s: string) => { const v = Number(s.replace(/\./g, '').replace(',', '.')); return s.trim() && isFinite(v) ? v : null }

function GoalsPanel() {
  const d = useGame()
  const [creating, setCreating] = useState(false)
  const [editing, setEditing] = useState<Goal | null>(null)
  const [valueOf, setValueOf] = useState<Goal | null>(null)
  const [showDone, setShowDone] = useState(false)
  const active = d.goals.filter(g => g.doneOn === null)
  const done = d.goals.filter(g => g.doneOn !== null)
  return (
    <Panel title="OBJETIVOS" accent="var(--gold)">
      {active.length === 0 && <Hint>Metas grandes, com número: ler 12 livros, guardar R$ 5.000, treinar 100 vezes. Cada 25% dá +{G.GOAL_MILESTONE_XP} XP; concluir dá +{G.GOAL_XP} XP e +50 💎.</Hint>}
      {active.map(g => {
        const frac = Math.min(1, g.current / g.target)
        const days = g.deadline ? daysBetween(todayIso(), g.deadline) : null
        return (
          <div style={{ margin: '8px 0' }}>
            <div class="row"><b class="grow">{g.title}</b><button class="icon-btn" onClick={() => setEditing(g)} aria-label="Mais opções">⋯</button></div>
            <Bar value={frac} color="var(--gold)" />
            <div class="row">
              <div class="grow">
                <div class="muted small">{fmtNum(g.current)} / {fmtNum(g.target)} {g.unit} · {Math.floor(frac * 100)}% · {STAT_INFO[g.stat].short}</div>
                {days !== null && <div class={`small ${days < 0 ? 'red' : days <= 14 ? 'orange' : 'muted'}`}>
                  {days < 0 ? `Prazo passou há ${-days} dia(s)` : days === 0 ? 'Prazo: hoje' : `Faltam ${days} dia(s) · até ${shortDateBr(g.deadline!)}`}
                </div>}
              </div>
              <Btn sm color="var(--muted)" onClick={() => G.setGoalProgress(g.id, g.current - 1)}>−</Btn>
              <Btn sm color="var(--gold)" onClick={() => G.setGoalProgress(g.id, g.current + 1)}>+1</Btn>
              <Btn sm onClick={() => setValueOf(g)}>Valor</Btn>
            </div>
          </div>
        )
      })}
      {done.length > 0 && <button class="link" onClick={() => setShowDone(!showDone)}>{showDone ? '▾' : '▸'} Conquistados ({done.length})</button>}
      {showDone && done.map(g => (
        <div class="row small"><span class="grow green"><SysIcon name="trofeu" size={15} glow="var(--gold)" /> {g.title}</span><span class="muted">{shortDateBr(g.doneOn!)}</span><button class="icon-btn" onClick={() => G.deleteGoal(g.id)} aria-label="Apagar">✕</button></div>
      ))}
      <div class="gap" />
      <Btn full color="var(--gold)" onClick={() => setCreating(true)}>+ Novo objetivo</Btn>
      {creating && <GoalDialog goal={null} onClose={() => setCreating(false)} />}
      {editing && <GoalDialog goal={editing} onClose={() => setEditing(null)} />}
      {valueOf && <GoalValueDialog goal={valueOf} onClose={() => setValueOf(null)} />}
    </Panel>
  )
}

function GoalValueDialog(p: { goal: Goal; onClose: () => void }) {
  const [text, setText] = useState(editNum(p.goal.current))
  const v = parseNum(text)
  return (
    <Dialog title={p.goal.title} color="var(--gold)" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={v === null} onClick={() => { G.setGoalProgress(p.goal.id, v!); p.onClose() }}>Salvar</Btn></>}>
      <Field label={`Quanto já tem (${p.goal.unit})`} value={text} inputMode="decimal" onInput={t => setText(t.replace(/[^\d,.]/g, ''))} autoFocus />
      <Hint>Meta: {fmtNum(p.goal.target)} {p.goal.unit}</Hint>
    </Dialog>
  )
}

function GoalDialog(p: { goal: Goal | null; onClose: () => void }) {
  const g = p.goal
  const [title, setTitle] = useState(g?.title ?? '')
  const [stat, setStat] = useState<Stat>(g?.stat ?? 'DISCIPLINA')
  const [target, setTarget] = useState(g ? editNum(g.target) : '')
  const [unit, setUnit] = useState(g?.unit ?? '')
  const [deadline, setDeadline] = useState<string | null>(g?.deadline ?? null)
  const [deadlineOk, setDeadlineOk] = useState(true)
  const [templates, setTemplates] = useState(false)
  const [del, setDel] = useState(false)
  const t = parseNum(target)
  const valid = !!title.trim() && t !== null && t > 0 && deadlineOk
  if (templates) return <GoalTemplates onClose={p.onClose} />
  return (
    <Dialog title={g ? 'Editar objetivo' : 'Novo objetivo'} color="var(--gold)" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={!valid} onClick={() => {
        if (g) G.editGoal({ ...g, title, stat, target: t!, unit, deadline })
        else G.addGoal(title, stat, t!, unit, deadline)
        p.onClose()
      }}>{g ? 'Salvar' : 'Criar'}</Btn></>}>
      {!g && <Btn full color="var(--gold)" onClick={() => setTemplates(true)}>📦 Modelos prontos</Btn>}
      <Field label="Objetivo" value={title} onInput={setTitle} />
      <div class="row">
        <div class="grow"><Field label="Meta" value={target} inputMode="decimal" onInput={v => setTarget(v.replace(/[^\d,.]/g, ''))} /></div>
        <div class="grow"><Field label="Unidade" value={unit} maxLength={12} onInput={setUnit} /></div>
      </div>
      <DateField label="Prazo (opcional) dd/mm/aaaa" iso={deadline} onChange={(iso, ok) => { setDeadline(iso); setDeadlineOk(ok) }} />
      <div class="muted small">Atributo que ganha o XP</div>
      <Chips>{STATS.map(s => <Chip label={STAT_INFO[s].label} on={stat === s} onClick={() => setStat(s)} />)}</Chips>
      {g && <><div class="gap" /><Btn full onClick={() => { G.duplicateGoal(g.id); G.notify('Objetivo duplicado.'); p.onClose() }}>⧉ Duplicar objetivo</Btn><div class="gap" /><Btn full color="var(--red)" onClick={() => setDel(true)}>✕ Apagar objetivo</Btn></>}
      {del && g && <Confirm title="Apagar objetivo?" text={g.title} okLabel="Apagar" danger onOk={() => { G.deleteGoal(g.id); p.onClose() }} onClose={() => setDel(false)} />}
    </Dialog>
  )
}

function GoalTemplates(p: { onClose: () => void }) {
  const d = useGame()
  const [cat, setCat] = useState(0)
  const existing = new Set(d.goals.filter(g => g.doneOn === null).map(g => g.title))
  return (
    <Dialog title="Modelos de objetivo" color="var(--gold)" onClose={p.onClose} actions={<Btn solid onClick={p.onClose}>Pronto</Btn>}>
      <Chips>{GOAL_TEMPLATES.map((c, i) => <Chip label={`${c.icon} ${c.name}`} on={cat === i} color="var(--gold)" onClick={() => setCat(i)} />)}</Chips>
      {GOAL_TEMPLATES[cat].items.map(t => (
        <div class="task">
          <div class="grow"><div>{t.title}</div><div class="muted tiny">{fmtNum(t.target)} {t.unit} · {STAT_INFO[t.stat].short}</div></div>
          {existing.has(t.title) ? <span class="green small">✓ já tem</span>
            : <Btn sm color="var(--gold)" onClick={() => { G.addGoal(t.title, t.stat, t.target, t.unit, null); G.notify(`Objetivo adicionado: ${t.title}`) }}>+</Btn>}
        </div>
      ))}
      <Hint>Depois toque em ⋯ no objetivo para ajustar a meta ou colocar prazo.</Hint>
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
