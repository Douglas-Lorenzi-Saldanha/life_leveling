import { useState } from 'preact/hooks'
import * as G from '../game/game'
import type { CleanTask, Stat } from '../game/models'
import { ROOMS } from '../game/defaults'
import { CLEAN_TEMPLATES } from '../game/templates'
import { Bar, Btn, Chip, Chips, Confirm, Dialog, Field, Hint, Panel, Stepper, SwitchRow, TaskRow, useGame, doneLast } from './components'

export function CleaningScreen(p: { openTimer: () => void }) {
  const d = useGame()
  const [quick, setQuick] = useState(false)
  const [adding, setAdding] = useState(false)
  const [toDelete, setToDelete] = useState<CleanTask | null>(null)
  const [options, setOptions] = useState<CleanTask | null>(null)
  const [editing, setEditing] = useState<CleanTask | null>(null)
  const steps = d.dungeon
  const doneSteps = steps.filter(s => s.done).length
  const next = steps.find(s => !s.done)
  const rooms = [...new Set([...ROOMS, ...d.cleanTasks.map(t => t.room)])].filter(r => d.cleanTasks.some(t => t.room === r))

  return (
    <div>
      <Panel title="DUNGEON: RESGATE" accent="var(--purple)">
        <div class="small">Progresso: {doneSteps} / {steps.length}</div>
        <Bar value={steps.length ? doneSteps / steps.length : 0} color="var(--purple)" />
        {steps.map(s => (
          <TaskRow key={s.id}
            title={`${s.id}. ${s.title}`}
            subtitle={s === next ? s.tip : s.done ? undefined : '🔒 Libera depois da etapa anterior'}
            done={s.done} badge={s === next ? `+${G.dungeonStepXp(s)} XP` : undefined}
            onCheck={() => { if (s === next) G.completeDungeonStep(s.id); else G.notify('Faça as etapas na ordem: a próxima é a liberada.') }} />
        ))}
        {doneSteps === steps.length && steps.length > 0 && (
          <><div class="green bold">DUNGEON CONCLUÍDA ({d.dungeonClears}x)</div><Btn sm color="var(--purple)" onClick={G.resetDungeon}>Reabrir a dungeon</Btn></>
        )}
        <Hint>Cada etapa vale blocos de 25 min. Use o timer: 1 bloco por vez.</Hint>
      </Panel>

      <div class="col" style={{ marginBottom: '12px' }}>
        <Btn full solid color="var(--gold)" onClick={() => setQuick(true)}>⚡ Modo 15 minutos</Btn>
        <Btn full onClick={p.openTimer}>⏱ Abrir timer de limpeza</Btn>
      </div>

      {rooms.map(room => {
        const tasks = doneLast(d.cleanTasks.filter(t => t.room === room).sort((a, b) => (G.dueIn(a) ?? -999) - (G.dueIn(b) ?? -999)), t => t.lastDone === G.today())
        const overdue = tasks.filter(G.isOverdue).length
        return (
          <Panel title={room.toUpperCase()} right={overdue ? <span class="orange">{overdue} pendente(s)</span> : <span class="green">em dia</span>}>
            {tasks.map(t => <CleanRow t={t} onDelete={() => setOptions(t)} />)}
          </Panel>
        )
      })}
      <Btn full onClick={() => setAdding(true)}>+ Nova tarefa de limpeza</Btn>

      {quick && <QuickDialog onClose={() => setQuick(false)} openTimer={p.openTimer} />}
      {adding && <NewCleanDialog onClose={() => setAdding(false)} />}
      {editing && <NewCleanDialog task={editing} onClose={() => setEditing(null)} />}
      {options && (
        <Dialog title={options.title} onClose={() => setOptions(null)}>
          <div class="col">
            <Btn full onClick={() => { setEditing(options); setOptions(null) }}>✎ Editar</Btn>
            <Btn full onClick={() => { G.duplicateCleanTask(options.id); G.notify('Tarefa duplicada.'); setOptions(null) }}>⧉ Duplicar</Btn>
            <Btn full color="var(--red)" onClick={() => { setToDelete(options); setOptions(null) }}>✕ Apagar</Btn>
          </div>
        </Dialog>
      )}
      {toDelete && <Confirm title="Apagar tarefa?" text={`${toDelete.room}: ${toDelete.title}`} okLabel="Apagar" danger onOk={() => G.deleteCleanTask(toDelete.id)} onClose={() => setToDelete(null)} />}
    </div>
  )
}

function CleanRow(p: { t: CleanTask; onDelete: () => void }) {
  const t = p.t
  const due = G.dueIn(t)
  const doneToday = t.lastDone === G.today()
  const state = doneToday ? 'feita hoje' : due === null ? 'nunca feita' : due <= 0 ? (due === 0 ? 'vence hoje' : `atrasada ${-due} dia(s)`) : `em ${due} dia(s)`
  const every = t.weekdays.length > 0 ? G.weekdaysLabel(t.weekdays) : t.everyDays === 1 ? 'todo dia' : `a cada ${t.everyDays} dias`
  return (
    <TaskRow title={t.title} done={doneToday}
      subtitle={<span>{every} · <span class={!doneToday && G.isOverdue(t) ? 'orange' : ''}>{state}</span></span>}
      badge={`+${G.cleanXp(t)} XP`} onCheck={() => G.completeClean(t.id)} onMore={p.onDelete} />
  )
}

function QuickDialog(p: { onClose: () => void; openTimer: () => void }) {
  const d = useGame()
  const [picked] = useState(() => G.quickClean(15))
  return (
    <Dialog title="⚡ Modo 15 minutos" color="var(--gold)" onClose={p.onClose}
      actions={picked.length > 0 ? <Btn solid color="var(--gold)" onClick={() => {
        G.setTimerDurations(15, d.timer.breakMin)
        G.setTimerLabel('Modo 15 minutos', 'DISCIPLINA')
        p.onClose(); p.openTimer()
      }}>⏱ Timer de 15 min</Btn> : <Btn solid onClick={p.onClose}>Fechar</Btn>}>
      {picked.length === 0 ? <p>Tudo em dia! Nenhuma tarefa atrasada.</p> : (
        <>
          <p class="small">Missão relâmpago (~{picked.reduce((a, t) => a + G.estimateMinutes(t), 0)} min):</p>
          {doneLast(picked.map(t => d.cleanTasks.find(x => x.id === t.id) ?? t), t => t.lastDone === G.today()).map(cur => {
            return <TaskRow title={`${cur.room}: ${cur.title}`} subtitle={`~${G.estimateMinutes(cur)} min`} done={cur.lastDone === G.today()} badge={`+${G.cleanXp(cur)} XP`} onCheck={() => G.completeClean(cur.id)} />
          })}
          <Hint>Começar é o mais difícil. São só 15 minutos.</Hint>
        </>
      )}
    </Dialog>
  )
}

function NewCleanDialog(p: { onClose: () => void; task?: CleanTask }) {
  const k = p.task
  const [room, setRoom] = useState(k?.room ?? 'Cozinha')
  const [custom, setCustom] = useState('')
  const [title, setTitle] = useState(k?.title ?? '')
  const [every, setEvery] = useState(k?.everyDays ?? 7)
  const [weekdays, setWeekdays] = useState<number[]>(k?.weekdays ?? [])
  const [templates, setTemplates] = useState(false)
  const r = custom.trim() || room
  if (templates) return <CleanTemplates onClose={p.onClose} />
  return (
    <Dialog title={k ? 'Editar tarefa' : 'Nova tarefa'} onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={!title.trim()} onClick={() => {
        if (k) G.editCleanTask({ ...k, room: r, title, everyDays: every, weekdays })
        else G.addCleanTask(r, title, every, weekdays)
        p.onClose()
      }}>{k ? 'Salvar' : 'Criar'}</Btn></>}>
      {!k && <Btn full color="var(--gold)" onClick={() => setTemplates(true)}>📦 Modelos prontos</Btn>}
      <Field label="Tarefa (ex.: limpar o espelho)" value={title} onInput={setTitle} />
      <div class="muted small">Cômodo</div>
      <Chips>{ROOMS.map(x => <Chip label={x} on={!custom.trim() && room === x} onClick={() => { setRoom(x); setCustom('') }} />)}</Chips>
      <Field label="Ou um cômodo novo" value={custom} onInput={setCustom} />
      <div class="muted small">Dias fixos da semana (opcional)</div>
      <Chips>{G.WEEKDAY_SHORT.map((w, i) => <Chip label={w} on={weekdays.includes(i + 1)} onClick={() => setWeekdays(weekdays.includes(i + 1) ? weekdays.filter(x => x !== i + 1) : [...weekdays, i + 1])} />)}</Chips>
      {weekdays.length === 0
        ? <Stepper label="Repetir a cada" value={every} unit="dia(s)" min={1} max={90} onChange={setEvery} />
        : <Hint>Vence em: {G.weekdaysLabel(weekdays)} (ex.: lixo na terça e sexta).</Hint>}
    </Dialog>
  )
}

// ------------------------------------------------------------------ timer

const TIMER_LABELS: [string, Stat][] = [['Limpeza', 'DISCIPLINA'], ['Estudo', 'INTELIGENCIA'], ['Canal / projeto', 'INTELIGENCIA'], ['Organização', 'DISCIPLINA']]

const fmtClock = (ms: number) => {
  const s = Math.ceil(ms / 1000)
  return `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`
}

export function TimerScreen() {
  const d = useGame()
  const t = d.timer
  const blocksToday = t.blocksDate === G.today() ? t.blocksToday : 0
  const total = (t.phase === 'PAUSA' ? t.breakMin : t.focusMin) * 60_000
  const rem = G.remainingMs(t)
  return (
    <div>
      <Panel title="[ TIMER DE FOCO ]" right={`Blocos hoje: ${blocksToday}`}>
        <div class="center small muted">{t.phase === 'FOCO' ? `FOCO · ${t.label}` : t.phase === 'PAUSA' ? 'PAUSA' : `Pronto · ${t.label}`}{t.paused ? ' (pausado)' : ''}</div>
        <div class="timer">{fmtClock(rem)}</div>
        <Bar value={t.phase === 'PARADO' ? 0 : 1 - rem / total} color={t.phase === 'PAUSA' ? 'var(--green)' : undefined} />
        <div class="gap" />
        {t.phase === 'PARADO' && <Btn full solid onClick={G.startFocus}>INICIAR BLOCO (+{G.blockXp(t)} XP)</Btn>}
        {t.phase !== 'PARADO' && (
          <div class="row">
            {t.paused ? <div class="grow"><Btn full solid onClick={G.resumeTimer}>Continuar</Btn></div>
              : t.phase === 'FOCO' ? <div class="grow"><Btn full onClick={G.pauseTimer}>Pausar</Btn></div>
                : <div class="grow"><Btn full color="var(--green)" onClick={G.stopTimer}>Pular pausa</Btn></div>}
            <Btn color="var(--red)" onClick={G.stopTimer}>Parar</Btn>
          </div>
        )}
      </Panel>

      {t.phase === 'PARADO' && (
        <Panel title="CONFIGURAR">
          <div class="muted small">Atividade</div>
          <Chips>{TIMER_LABELS.map(([l, s]) => <Chip label={l} on={t.label === l} onClick={() => G.setTimerLabel(l, s)} />)}</Chips>
          <Stepper label="Foco" value={t.focusMin} unit="min" min={5} max={120} step={5} onChange={v => G.setTimerDurations(v, t.breakMin)} />
          <Stepper label="Pausa" value={t.breakMin} unit="min" min={1} max={60} onChange={v => G.setTimerDurations(t.focusMin, v)} />
          <SwitchRow title="Modo foco rígido" subtitle="Abrir outro app durante o foco faz o bloco falhar. Bloquear a tela pode: ao voltar, o app pergunta o que aconteceu." on={t.strict} onChange={G.setStrict} />
        </Panel>
      )}

      <Panel title="REGRAS DO BLOCO">
        <p class="small">1. Sem vontade nenhuma? Combine só 1 bloco. Depois que começa, fica fácil continuar.</p>
        <p class="small">2. Durante o foco, celular longe. No iPhone o alarme só toca com o app aberto; se você sair, o bloco continua contando e é concluído quando você voltar.</p>
        <p class="small">3. A cada 3 blocos, faça uma pausa maior de 20 minutos.</p>
      </Panel>
    </div>
  )
}

/** Biblioteca de tarefas de casa prontas, por cômodo. */
function CleanTemplates(p: { onClose: () => void }) {
  const d = useGame()
  const [cat, setCat] = useState(0)
  const existing = new Set(d.cleanTasks.map(t => `${t.room}|${t.title.toLowerCase()}`))
  return (
    <Dialog title="Modelos de tarefa" color="var(--gold)" onClose={p.onClose} actions={<Btn solid onClick={p.onClose}>Pronto</Btn>}>
      <Chips>{CLEAN_TEMPLATES.map((c, i) => <Chip label={`${c.icon} ${c.name}`} on={cat === i} color="var(--gold)" onClick={() => setCat(i)} />)}</Chips>
      {CLEAN_TEMPLATES[cat].items.map(t => (
        <div class="task">
          <div class="grow"><div>{t.title}</div><div class="muted tiny">{t.everyDays === 1 ? 'todo dia' : `a cada ${t.everyDays} dias`}</div></div>
          {existing.has(`${t.room}|${t.title.toLowerCase()}`) ? <span class="green small">✓ já tem</span>
            : <Btn sm color="var(--gold)" onClick={() => { G.addCleanTask(t.room, t.title, t.everyDays); G.notify(`Tarefa adicionada: ${t.title}`) }}>+</Btn>}
        </div>
      ))}
      <Hint>A frequência é uma sugestão.</Hint>
    </Dialog>
  )
}
