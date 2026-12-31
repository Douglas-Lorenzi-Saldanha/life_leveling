import { useEffect, useState } from 'preact/hooks'
import * as G from '../game/game'
import { S, clearLevelUp, dismissNotice, effectiveTheme } from '../game/game'
import { applyTheme } from './theme'
import { maskMoney } from '../game/finance'
import { Btn, Dialog, Hint, Panel, SysIcon, useGame } from './components'
import { PetsScreen } from './PetsScreen'
import { AgendaScreen } from './AgendaScreen'
import { QuickSetupButton } from './QuickSetup'
import { GoalsPanel } from './Goals'
import { STAT_INFO } from '../game/models'
import type { GameData } from '../game/models'
import { Onboarding, Splash } from './Onboarding'
import { StatusScreen } from './StatusScreen'
import { QuestsScreen } from './QuestsScreen'
import { CleaningScreen, TimerScreen } from './CleaningScreen'
import { TrainingScreen } from './TrainingScreen'
import { FinanceScreen } from './FinanceScreen'
import { DietScreen } from './DietScreen'
import { InventoryScreen, ShopScreen, StudyScreen } from './OtherScreens'
import { SettingsScreen } from './SettingsScreen'
import { applyUpdate, onUpdateAvailable } from './pwa'
import { play } from './sfx'

/** Tudo o que dá para abrir. STATUS e MAIS ficam sempre na barra; as outras podem ser fixadas (até 3). */
type Dest = 'STATUS' | 'MAIS' | 'QUESTS' | 'AGENDA' | 'LIMPEZA' | 'TREINO' | 'FINANCAS' | 'DIETA' | 'ESTUDOS' | 'INVENTARIO' | 'PETS' | 'LOJA' | 'CONFIG' | 'TIMER'

const SECTIONS: [Dest, string, string, string][] = [
  ['QUESTS', 'quests', 'Quests', 'Missões do dia, agendadas e objetivos'],
  ['AGENDA', 'agenda', 'Agenda', 'Rotina do dia, compromissos, horários das quests e Modo Raid'],
  ['LIMPEZA', 'limpeza', 'Limpeza', 'Tarefas da casa e masmorra'],
  ['TREINO', 'treino', 'Treino', 'Treinos, atividades e mapa muscular'],
  ['FINANCAS', 'financas', 'Finanças', 'Gold, contas, pagamentos, extrato'],
  ['DIETA', 'dieta', 'Dieta', 'Calorias, refeições, jejum, peso'],
  ['ESTUDOS', 'estudos', 'Estudos', 'Sessões, matérias e provas'],
  ['INVENTARIO', 'inventario', 'Inventário', 'Seus itens e alimentos com validade'],
  ['PETS', 'pata', 'Pets', 'Companheiros: ficha, foto, vacinas, plano de saúde e cuidados'],
  ['LOJA', 'loja', 'Loja', 'Troque cristais por recompensas'],
  ['CONFIG', 'config', 'Configurações', 'Tema, sons, backup, versão']
]
const INFO: Record<string, [string, string]> = Object.fromEntries([
  ['STATUS', ['status', 'Status']], ['MAIS', ['mais', 'Mais']], ['TIMER', ['timer', 'Timer']],
  ...SECTIONS.map(([k, icon, label]) => [k, [icon, label]])
])

export function App() {
  const d = useGame()
  useA11y(d.settings.a11y)
  const [splash, setSplash] = useState(true)
  const [dest, setDest] = useState<Dest>('STATUS')
  const [back, setBack] = useState<Dest | null>(null)
  const [update, setUpdate] = useState<string | null>(null)

  const theme = effectiveTheme()
  useEffect(() => applyTheme(theme), [theme])
  useEffect(() => onUpdateAvailable(setUpdate), [])
  useEffect(() => { window.scrollTo(0, 0) }, [dest])

  if (splash) return <Splash onDone={() => { setSplash(false); play('boot', 0.7) }} />
  if (!d.settings.onboarded) return <><Onboarding /><Notices /></>

  const bar: Dest[] = ['STATUS', ...(d.settings.navBar as Dest[]), 'MAIS']
  const inBar = bar.includes(dest)
  /** Abre uma seção. Fora da barra, mostra "Voltar" para a tela de onde veio. */
  const go = (t: string) => {
    const target = t.toUpperCase() as Dest
    if (target === dest) return
    play('click', 0.4)
    setBack(bar.includes(target) ? null : dest)
    setDest(target)
  }
  const tap = (t: Dest) => { play('click', 0.4); setBack(null); setDest(t) }

  const screen = (
    <>
      {dest === 'STATUS' && <StatusScreen goTo={go} open={go} />}
      {dest === 'QUESTS' && <><QuickSetupButton section="QUESTS" /><QuestsScreen open={go} /></>}
      {dest === 'LIMPEZA' && <><QuickSetupButton section="LIMPEZA" /><CleaningScreen openTimer={() => go('TIMER')} /></>}
      {dest === 'TREINO' && <><QuickSetupButton section="TREINO" /><GoalsPanel open={go} here="TREINO" only={['TREINOS']} preset="TREINOS" title="METAS DE TREINO" emptyHint="Ex.: treinar 100 vezes. Conta sozinho cada treino registrado aqui." /><TrainingScreen /></>}
      {dest === 'LOJA' && <ShopScreen />}
      {dest === 'FINANCAS' && <><QuickSetupButton section="FINANCAS" /><GoalsPanel open={go} here="FINANCAS" only={['SALDO', 'CONTA']} preset="SALDO" title="METAS DE DINHEIRO" emptyHint="Ex.: juntar R$ 5.000 para a reserva. O progresso segue o saldo das suas contas e caixinhas, sem precisar atualizar." /><FinanceScreen /></>}
      {dest === 'DIETA' && <><QuickSetupButton section="DIETA" /><GoalsPanel open={go} here="DIETA" only={['PESO_PERDER', 'PESO_GANHAR']} preset="PESO_PERDER" title="METAS DE PESO" emptyHint="Ex.: perder 8 kg. O progresso segue as pesagens que você registra aqui." /><DietScreen /></>}
      {dest === 'ESTUDOS' && <><QuickSetupButton section="ESTUDOS" /><GoalsPanel open={go} here="ESTUDOS" only={['ESTUDO']} preset="ESTUDO" title="METAS DE ESTUDO" emptyHint="Ex.: estudar 100 horas. Soma sozinho as sessões de estudo registradas." /><StudyScreen /></>}
      {dest === 'INVENTARIO' && <><QuickSetupButton section="INVENTARIO" /><InventoryScreen /></>}
      {dest === 'PETS' && <PetsScreen />}
      {dest === 'AGENDA' && <AgendaScreen />}
      {dest === 'CONFIG' && <SettingsScreen />}
      {dest === 'TIMER' && <TimerScreen />}
      {dest === 'MAIS' && <MoreScreen open={go} />}
    </>
  )
  const title = INFO[dest][1].toUpperCase()
  const content = (
    <>
      <div class="topbar">
        {!inBar && <button class="back" onClick={() => { const b = back ?? 'MAIS'; setBack(null); setDest(b) }}>‹ {INFO[back ?? 'MAIS'][1]}</button>}
        <h1>{title}</h1>
        {inBar && <span class="small muted"><SysIcon name="cristal" size={14} glow="var(--purple)" /> {d.crystals} · Nv {d.player.level}</span>}
        {!inBar && dest !== 'TIMER' && <PinButton section={dest} />}
      </div>
      {screen}
    </>
  )
  const active = inBar ? dest : 'MAIS'
  return (
    <>
      <main class="screen">
        {update && (
          <Panel title="NOVA VERSÃO DO SISTEMA" accent="var(--gold)">
            <div class="small">Versão {update} disponível. Seu progresso continua salvo.</div>
            <div class="gap" />
            <Btn full solid color="var(--gold)" onClick={applyUpdate}>Atualizar agora</Btn>
          </Panel>
        )}
        <TimerBanner onOpen={() => go('TIMER')} hidden={dest === 'TIMER'} />
        {content}
      </main>
      <nav class="tabs">
        {bar.map(t => {
          const on = active === t
          const [icon, label] = INFO[t]
          return (
            <button class={`tab${on ? ' on' : ''}`} onClick={() => tap(t)} aria-label={label}>
              <span class="ico"><SysIcon name={icon} size={24} glow={on ? 'var(--blue)' : 'transparent'} color={on ? 'var(--blue)' : 'var(--muted)'} /></span>{label}
            </button>
          )
        })}
      </nav>
      <StrictCheck />
      <UndoBar />
      <LevelUp />
      <Notices />
    </>
  )
}

/** Botão de fixar/desafixar a seção atual na barra de baixo. */
function PinButton(p: { section: string }) {
  const d = useGame()
  const pinned = d.settings.navBar.includes(p.section)
  return (
    <button class="pin" aria-label={pinned ? 'Tirar da barra de baixo' : 'Fixar na barra de baixo'} aria-pressed={pinned}
      onClick={() => G.togglePin(p.section, INFO[p.section][1])}>
      <SysIcon name="fixar" size={18} color={pinned ? 'var(--gold)' : 'var(--muted)'} glow={pinned ? 'var(--gold)' : 'transparent'} />
      <span>{pinned ? 'Na barra' : 'Fixar'}</span>
    </button>
  )
}

/** Mais: todas as seções, com o atalho para fixar na barra de baixo. */
function MoreScreen(p: { open: (d: string) => void }) {
  const d = useGame()
  const bar = d.settings.navBar
  return (
    <div>
      <Panel title="BARRA DE ATALHOS" accent="var(--gold)">
        <Hint>Toque no alfinete para fixar até 3 seções na barra de baixo (entre Status e Mais). Use o que importa para você: quem não treina pode trocar Treino por Finanças, por exemplo.</Hint>
        <div class="chips" style={{ marginTop: '6px' }}>
          {bar.length === 0 ? <span class="muted small">Nenhuma seção fixada.</span> : bar.map(k => <span class="chip on">{INFO[k]?.[1] ?? k}</span>)}
        </div>
      </Panel>
      {SECTIONS.map(([m, icon, label, desc]) => {
        const pinned = bar.includes(m)
        return (
          <div class="panel row">
            <button type="button" class="row grow more-open" onClick={() => p.open(m)}>
              <SysIcon name={icon} size={30} />
              <span class="grow" style={{ textAlign: 'left' }}><span class="bold" style={{ display: 'block' }}>{label}</span><span class="muted small">{desc}</span></span>
            </button>
            <button type="button" class={`pin-round${pinned ? ' on' : ''}`} aria-label={pinned ? `Tirar ${label} da barra` : `Fixar ${label} na barra`} aria-pressed={pinned}
              onClick={() => G.togglePin(m, label)}>
              <SysIcon name="fixar" size={20} color={pinned ? 'var(--gold)' : 'var(--muted)'} glow={pinned ? 'var(--gold)' : 'transparent'} />
            </button>
          </div>
        )
      })}
    </div>
  )
}

/** Modo foco rígido na web: pergunta, ao voltar, se a pessoa saiu do app ou só bloqueou a tela. */
function StrictCheck() {
  const [away, setAway] = useState<number | null>(null)
  useEffect(() => {
    const on = (e: Event) => setAway((e as CustomEvent<number>).detail)
    window.addEventListener('ll-strict-check', on)
    return () => window.removeEventListener('ll-strict-check', on)
  }, [])
  if (away === null) return null
  const min = Math.max(1, Math.round(away / 60000))
  return (
    <Dialog title="Modo foco rígido" color="var(--orange)" onClose={() => setAway(null)}
      actions={<><Btn color="var(--red)" onClick={() => { G.failFocus(); setAway(null) }}>Saí para outro app</Btn><Btn solid color="var(--green)" onClick={() => setAway(null)}>Só bloqueei a tela</Btn></>}>
      <div>Você ficou uns {min} min fora da tela do app.</div>
      <Hint>Bloquear ou apagar a tela pode. Abrir outro app durante o foco faz o bloco falhar. Seja honesto com o Sistema: o bloco continua contando se você só bloqueou.</Hint>
    </Dialog>
  )
}

function TimerBanner(p: { onOpen: () => void; hidden: boolean }) {
  const d = useGame()
  const t = d.timer
  if (p.hidden || t.phase === 'PARADO') return null
  const ms = G.remainingMs(t)
  const s = Math.ceil(ms / 1000)
  return (
    <div class="panel row" onClick={p.onOpen} style={{ padding: '8px 12px' }}>
      <span>⏱</span>
      <span class="grow small">{t.phase === 'FOCO' ? `Foco · ${t.label}` : 'Pausa'}{t.paused ? ' (pausado)' : ''}</span>
      <b class="blue mono">{String(Math.floor(s / 60)).padStart(2, '0')}:{String(s % 60).padStart(2, '0')}</b>
    </div>
  )
}

/** Faixa discreta "ATRIBUTO AUMENTOU" (~3 s, uma por vez; espera o LEVEL UP fechar). */
function StatUpBanner() {
  const d = useGame()
  const cur = G.S.statUps[0]
  const blocked = G.S.levelUp !== null
  const [shown, setShown] = useState(false)
  useEffect(() => {
    if (!cur || blocked) return
    const long = d.settings.a11y.longNotices
    const t1 = setTimeout(() => { play('notice', 0.45); setShown(true) }, 250)
    const t2 = setTimeout(() => setShown(false), 250 + (long ? 5000 : 2800))
    const t3 = setTimeout(() => G.shiftStatUp(cur.id), 250 + (long ? 5000 : 2800) + 350)
    return () => { clearTimeout(t1); clearTimeout(t2); clearTimeout(t3) }
  }, [cur?.id, blocked])
  if (!cur) return null
  return (
    <div class={`statup${shown ? ' on' : ''}`} role="status" aria-live="polite">
      <SysIcon name={STAT_ICON[cur.stat]} size={26} color="var(--purple)" glow="var(--purple)" />
      <div class="grow">
        <div class="statup-k">[ ATRIBUTO AUMENTOU ]</div>
        <div><b>{STAT_INFO[cur.stat].label.toUpperCase()}</b> <span class="muted">{cur.from} →</span> <b class="blue statup-v">{cur.to}</b></div>
      </div>
      <b class="gold">+{cur.to - cur.from}</b>
    </div>
  )
}
const STAT_ICON: Record<string, string> = { FORCA: 'forca', AGILIDADE: 'agilidade', VITALIDADE: 'vitalidade', INTELIGENCIA: 'inteligencia', DISCIPLINA: 'disciplina' }

function Notices() {
  useGame()
  const list = S.notices.slice(0, 2)
  useEffect(() => {
    if (list.length === 0) return
    const first = list[0]
    const long = S.data.settings.a11y.longNotices
    const t = setTimeout(() => dismissNotice(first.id), long ? 6000 : list.length > 1 ? 1800 : 3000)
    return () => clearTimeout(t)
  }, [list.map(n => n.id).join(',')])
  return (
    <div class="notices" aria-live="polite">
      <StatUpBanner />
      {list.map(n => <div class="notice" key={n.id}>{maskMoney(n.text)}</div>)}
    </div>
  )
}

function UndoBar() {
  useGame()
  const [, tick] = useState(0)
  useEffect(() => { const iv = setInterval(() => tick(x => x + 1), 1000); return () => clearInterval(iv) }, [])
  if (!S.undoLabel || Date.now() > S.undoUntil) return null
  return (
    <div class="undo">
      <span class="grow small">Ação registrada: {S.undoLabel}</span>
      <Btn sm onClick={G.undo} silent>Desfazer</Btn>
    </div>
  )
}

function LevelUp() {
  useGame()
  if (S.levelUp === null) return null
  return (
    <div class="levelup" onClick={clearLevelUp}>
      <div class="box">
        <div class="small muted" style={{ letterSpacing: '4px' }}>[ SISTEMA ]</div>
        <div class="bold" style={{ letterSpacing: '6px', margin: '8px 0' }}>LEVEL UP!</div>
        <div class="lv">{S.levelUp}</div>
        <div class="small muted" style={{ marginTop: '8px' }}>Rank {G.rank(S.levelUp)} · {G.title(S.levelUp)}</div>
        <div class="tiny muted" style={{ marginTop: '14px' }}>Toque para continuar</div>
      </div>
    </div>
  )
}

/** Aplica as opções de acessibilidade na página inteira (classes no <html> e zoom do texto). */
function useA11y(a: GameData['settings']['a11y']) {
  useEffect(() => {
    const el = document.documentElement
    el.style.setProperty('--zoom', String(a.fontScale))
    const flags: [string, boolean][] = [['a11y-bold', a.bold], ['a11y-hc', a.highContrast], ['a11y-rm', a.reduceMotion],
      ['a11y-touch', a.largeTouch], ['a11y-cb', a.colorBlind], ['a11y-space', a.wideSpacing], ['a11y-zoom', a.fontScale !== 1]]
    for (const [c, on] of flags) el.classList.toggle(c, on)
  }, [a.fontScale, a.bold, a.highContrast, a.reduceMotion, a.largeTouch, a.colorBlind, a.wideSpacing])
}
