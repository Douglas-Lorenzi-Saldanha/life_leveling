// Objetivos de longo prazo. Podem ser manuais ou ligados a outras telas (dinheiro guardado, peso,
// treinos, horas de estudo, vezes que fez uma quest...): esses se atualizam sozinhos.
import { useState } from 'preact/hooks'
import * as G from '../game/game'
import type { Goal, GoalLink, Stat } from '../game/models'
import { GOAL_LINKS, GOAL_LINK_INFO, STATS, STAT_INFO } from '../game/models'
import { GOAL_TEMPLATES } from '../game/templates'
import { daysBetween, shortDateBr, todayIso } from '../game/dates'
import { money, showMoney } from '../game/finance'
import { Bar, Btn, Chip, Chips, Confirm, DateField, Dialog, Field, Hint, Panel, Select, SysIcon, useGame } from './components'

const fmtNum = (v: number) => (v % 1 === 0 ? v.toLocaleString('pt-BR') : v.toLocaleString('pt-BR', { maximumFractionDigits: 1 }))
const editNum = (v: number) => (v % 1 === 0 ? String(v) : String(v).replace('.', ','))
const parseNum = (s: string) => { const v = Number(s.replace(/\./g, '').replace(',', '.')); return s.trim() && isFinite(v) ? v : null }
const kg = (v: number) => `${v.toLocaleString('pt-BR', { minimumFractionDigits: 1, maximumFractionDigits: 1 })} kg`
const SECTION_LABEL: Record<string, string> = { QUESTS: 'Quests', FINANCAS: 'Finanças', DIETA: 'Dieta', TREINO: 'Treino', ESTUDOS: 'Estudos' }

/** Texto do progresso: "R$ 1.200,00 de R$ 5.000,00", "perdeu 3,2 de 7 kg (82,0 → 75,0 kg)"... */
function progressText(g: Goal): string {
  if (g.link === 'SALDO' || g.link === 'CONTA' || g.unit === 'R$') return `${showMoney(g.current)} de ${showMoney(g.target)}`
  const dest = G.goalWeightTarget(g)
  if (dest !== null) return `${g.link === 'PESO_PERDER' ? 'perdeu' : 'ganhou'} ${fmtNum(g.current)} de ${fmtNum(g.target)} kg · ${kg(g.base)} → ${kg(dest)}`
  return `${fmtNum(g.current)} / ${fmtNum(g.target)} ${g.unit}`
}

function linkDetail(g: Goal): string {
  const d = G.S.data
  if (g.link === 'CONTA') return `Saldo de ${d.wallets.find(w => w.id === g.linkId)?.name ?? 'conta apagada'}`
  if (g.link === 'QUEST') return `Quest: ${d.quests.find(q => q.id === g.linkId)?.title ?? 'apagada'}`
  return GOAL_LINK_INFO[g.link].label
}

/**
 * Painel de objetivos. [only] mostra só os ligados a essas fontes (ex.: em Finanças, só os de dinheiro);
 * [preset] é o tipo já escolhido ao criar um objetivo dali.
 */
export function GoalsPanel(p: { open?: (section: string) => void; here: string; only?: GoalLink[]; preset?: GoalLink; title?: string; emptyHint?: string }) {
  const d = useGame()
  const [creating, setCreating] = useState(false)
  const [editing, setEditing] = useState<Goal | null>(null)
  const [valueOf, setValueOf] = useState<Goal | null>(null)
  const [showDone, setShowDone] = useState(false)
  const mine = p.only ? d.goals.filter(g => p.only!.includes(g.link)) : d.goals
  const active = mine.filter(g => g.doneOn === null)
  const done = mine.filter(g => g.doneOn !== null)
  return (
    <Panel title={p.title ?? 'OBJETIVOS'} accent="var(--gold)">
      {active.length === 0 && <Hint>{p.emptyHint ?? `Metas grandes, com número: juntar R$ 5.000, perder 8 kg, treinar 100 vezes. As ligadas a outras telas se atualizam sozinhas. Cada 25% dá +${G.GOAL_MILESTONE_XP} XP; concluir dá +${G.GOAL_XP} XP e +50 💎.`}</Hint>}
      {active.map(g => {
        const frac = Math.min(1, g.current / g.target)
        const days = g.deadline ? daysBetween(todayIso(), g.deadline) : null
        const section = GOAL_LINK_INFO[g.link].section
        return (
          <div class="goal" style={{ margin: '8px 0' }}>
            <div class="row"><b class="grow">{g.title}</b><button class="icon-btn" onClick={() => setEditing(g)} aria-label="Mais opções">⋯</button></div>
            {g.link && <div class="small gold row" style={{ gap: '4px' }}><SysIcon name="ligado" size={14} glow="var(--gold)" /> Automático · {linkDetail(g)}</div>}
            <Bar value={frac} color="var(--gold)" />
            <div class="row">
              <div class="grow">
                <div class="muted small">{progressText(g)} · {Math.floor(frac * 100)}% · {STAT_INFO[g.stat].short}</div>
                {days !== null && <div class={`small ${days < 0 ? 'red' : days <= 14 ? 'orange' : 'muted'}`}>
                  {days < 0 ? `Prazo passou há ${-days} dia(s)` : days === 0 ? 'Prazo: hoje' : `Faltam ${days} dia(s) · até ${shortDateBr(g.deadline!)}`}
                </div>}
              </div>
              {!g.link && <>
                <Btn sm color="var(--muted)" onClick={() => G.setGoalProgress(g.id, g.current - 1)}>−</Btn>
                <Btn sm color="var(--gold)" onClick={() => G.setGoalProgress(g.id, g.current + 1)}>+1</Btn>
                <Btn sm onClick={() => setValueOf(g)}>Valor</Btn>
              </>}
              {g.link && p.open && section !== p.here && <Btn sm color="var(--gold)" onClick={() => p.open!(section)}>Abrir {SECTION_LABEL[section]} ›</Btn>}
            </div>
            {g.link && (g.link === 'PESO_PERDER' || g.link === 'PESO_GANHAR') && g.base <= 0 && <Hint>Registre seu peso na Dieta para começar a contar.</Hint>}
          </div>
        )
      })}
      {done.length > 0 && <button class="link" onClick={() => setShowDone(!showDone)}>{showDone ? '▾' : '▸'} Conquistados ({done.length})</button>}
      {showDone && done.map(g => (
        <div class="row small"><span class="grow green"><SysIcon name="trofeu" size={15} glow="var(--gold)" /> {g.title}</span><span class="muted">{shortDateBr(g.doneOn!)}</span><button class="icon-btn" onClick={() => G.deleteGoal(g.id)} aria-label="Apagar">✕</button></div>
      ))}
      <div class="gap" />
      <Btn full color="var(--gold)" onClick={() => setCreating(true)}>{p.preset ? `+ Nova meta (${GOAL_LINK_INFO[p.preset].label.split(' (')[0].toLowerCase()})` : '+ Novo objetivo'}</Btn>
      {creating && <GoalDialog goal={null} preset={p.preset} onClose={() => setCreating(false)} />}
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

const TARGET_LABEL: Record<GoalLink, string> = {
  '': 'Meta', SALDO: 'Quanto quer juntar (R$)', CONTA: 'Quanto quer ter na conta (R$)', PESO_PERDER: 'Quantos kg quer perder', PESO_GANHAR: 'Quantos kg quer ganhar',
  TREINOS: 'Quantos treinos', ESTUDO: 'Quantas horas', QUEST: 'Quantas vezes', MISSAO: 'Quantas missões diárias', SEQUENCIA: 'Quantos dias seguidos'
}

/** Nome sugerido para não precisar digitar. */
export function autoTitle(link: GoalLink, target: number, linkId: number | null): string {
  const d = G.S.data
  const n = fmtNum(target)
  switch (link) {
    case 'SALDO': return `Juntar ${money(target)}`
    case 'CONTA': return `Juntar ${money(target)} em ${d.wallets.find(w => w.id === linkId)?.name ?? 'uma conta'}`
    case 'PESO_PERDER': return `Perder ${n} kg`
    case 'PESO_GANHAR': return `Ganhar ${n} kg`
    case 'TREINOS': return `Treinar ${n} vezes`
    case 'ESTUDO': return `Estudar ${n} horas`
    case 'QUEST': return `${d.quests.find(q => q.id === linkId)?.title ?? 'Quest'}: ${n} vezes`
    case 'MISSAO': return `Completar ${n} missões diárias`
    case 'SEQUENCIA': return `${n} dias seguidos`
    default: return ''
  }
}

function GoalDialog(p: { goal: Goal | null; preset?: GoalLink; onClose: () => void }) {
  const g = p.goal
  const d = useGame()
  const [link, setLink] = useState<GoalLink>(g?.link ?? p.preset ?? '')
  const [linkId, setLinkId] = useState<number | null>(g?.linkId ?? null)
  const [title, setTitle] = useState(g?.title ?? '')
  const [stat, setStat] = useState<Stat>(g?.stat ?? (p.preset ? statFor(p.preset) : 'DISCIPLINA'))
  const [target, setTarget] = useState(g ? editNum(g.target) : '')
  const [unit, setUnit] = useState(g?.unit ?? '')
  const [deadline, setDeadline] = useState<string | null>(g?.deadline ?? null)
  const [deadlineOk, setDeadlineOk] = useState(true)
  const [templates, setTemplates] = useState(false)
  const [del, setDel] = useState(false)
  const t = parseNum(target)
  const weight = d.weights[d.weights.length - 1]?.kg ?? null
  const needsWeight = (link === 'PESO_PERDER' || link === 'PESO_GANHAR') && weight === null && !g
  const needsId = (link === 'CONTA' || link === 'QUEST') && linkId === null
  const finalTitle = title.trim() || (link && t ? autoTitle(link, t, linkId) : '')
  const valid = !!finalTitle && t !== null && t > 0 && deadlineOk && !needsWeight && !needsId
  if (templates) return <GoalTemplates onClose={p.onClose} />
  const pickLink = (l: GoalLink) => { setLink(l); setLinkId(null); setStat(statFor(l)) }
  return (
    <Dialog title={g ? 'Editar objetivo' : 'Novo objetivo'} color="var(--gold)" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={!valid} onClick={() => {
        if (g) G.editGoal({ ...g, title: finalTitle, stat, target: t!, unit: link ? g.unit : unit, deadline })
        else G.addGoal(finalTitle, stat, t!, link ? GOAL_LINK_INFO[link].unit : unit, deadline, link, linkId)
        p.onClose()
      }}>{g ? 'Salvar' : 'Criar'}</Btn></>}>
      {!g && !p.preset && <Btn full color="var(--gold)" onClick={() => setTemplates(true)}>📦 Modelos prontos</Btn>}
      {!g ? (
        <>
          <div class="muted small" style={{ marginTop: '8px' }}>Acompanhar automaticamente</div>
          <Chips>{GOAL_LINKS.map(l => <Chip label={GOAL_LINK_INFO[l].label} on={link === l} color="var(--gold)" onClick={() => pickLink(l)} />)}</Chips>
        </>
      ) : g.link && <div class="small gold"><SysIcon name="ligado" size={14} glow="var(--gold)" /> Automático · {linkDetail(g)}</div>}
      {!g && link === 'CONTA' && (d.wallets.length === 0
        ? <Hint>Crie uma conta ou caixinha em Finanças primeiro.</Hint>
        : <><div class="muted small">Qual conta ou caixinha?</div><Chips>{d.wallets.filter(w => w.kind !== 'CREDITO').map(w => <Chip label={w.name} on={linkId === w.id} color="var(--gold)" onClick={() => setLinkId(w.id)} />)}</Chips></>)}
      {!g && link === 'QUEST' && (d.quests.length === 0
        ? <Hint>Crie a quest primeiro.</Hint>
        : <Select label="Qual quest?" value={linkId === null ? '' : String(linkId)} options={[['', 'Escolha...'] as [string, string], ...d.quests.map(q => [String(q.id), q.title] as [string, string])]}
            onChange={v => setLinkId(v ? Number(v) : null)} />)}
      {!g && needsWeight && <Hint>Registre seu peso na Dieta primeiro: é dele que o app mede o progresso.</Hint>}
      <Field label={TARGET_LABEL[link]} value={target} inputMode="decimal" onInput={v => setTarget(v.replace(/[^\d,.]/g, ''))} />
      {!g && weight !== null && t !== null && (link === 'PESO_PERDER' || link === 'PESO_GANHAR') &&
        <Hint>Você está com {kg(weight)}: a meta é chegar a {kg(link === 'PESO_PERDER' ? weight - t : weight + t)}. Confira com um profissional de saúde se a meta é segura para você.</Hint>}
      {!g && link === 'SALDO' && <Hint>Conta o saldo de todas as contas e caixinhas em Finanças. Hoje: {showMoney(d.wallets.filter(w => w.kind !== 'CREDITO').reduce((a, w) => a + w.balance, 0))}. Cartão de crédito não conta.</Hint>}
      {!g && (link === 'TREINOS' || link === 'ESTUDO' || link === 'MISSAO' || link === 'QUEST') && <Hint>Começa a contar de hoje.</Hint>}
      <Field label={link ? `Nome (opcional) — ${finalTitle || 'sugestão automática'}` : 'Objetivo'} value={title} onInput={setTitle} />
      {!link && <Field label="Unidade" value={unit} maxLength={12} onInput={setUnit} />}
      <DateField label="Prazo (opcional) dd/mm/aaaa" iso={deadline} onChange={(iso, ok) => { setDeadline(iso); setDeadlineOk(ok) }} />
      <div class="muted small">Atributo que ganha o XP</div>
      <Chips>{STATS.map(s => <Chip label={STAT_INFO[s].label} on={stat === s} onClick={() => setStat(s)} />)}</Chips>
      {g && <><div class="gap" /><Btn full onClick={() => { G.duplicateGoal(g.id); G.notify('Objetivo duplicado.'); p.onClose() }}>⧉ Duplicar objetivo</Btn><div class="gap" /><Btn full color="var(--red)" onClick={() => setDel(true)}>✕ Apagar objetivo</Btn></>}
      {del && g && <Confirm title="Apagar objetivo?" text={g.title} okLabel="Apagar" danger onOk={() => { G.deleteGoal(g.id); p.onClose() }} onClose={() => setDel(false)} />}
    </Dialog>
  )
}

function statFor(l: GoalLink): Stat {
  return l === 'PESO_PERDER' || l === 'PESO_GANHAR' ? 'VITALIDADE' : l === 'TREINOS' ? 'FORCA' : l === 'ESTUDO' ? 'INTELIGENCIA' : 'DISCIPLINA'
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
          <div class="grow"><div>{t.title}</div><div class="muted tiny">{fmtNum(t.target)} {t.unit} · {STAT_INFO[t.stat].short}{t.link ? ' · automático' : ''}</div></div>
          {existing.has(t.title) ? <span class="green small">✓ já tem</span>
            : <Btn sm color="var(--gold)" onClick={() => { G.addGoal(t.title, t.stat, t.target, t.unit, null, t.link ?? ''); G.notify(`Objetivo adicionado: ${t.title}`) }}>+</Btn>}
        </div>
      ))}
      <Hint>Os marcados como automático se atualizam sozinhos pelas outras telas. Depois toque em ⋯ para ajustar a meta ou colocar prazo.</Hint>
    </Dialog>
  )
}
