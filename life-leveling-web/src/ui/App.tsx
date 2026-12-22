import { useEffect, useState } from 'preact/hooks'
import * as G from '../game/game'
import { S, clearLevelUp, dismissNotice, effectiveTheme } from '../game/game'
import { applyTheme } from './theme'
import { maskMoney } from '../game/finance'
import { Btn, Panel, SysIcon, useGame } from './components'
import { PetsScreen } from './PetsScreen'
import { QuickSetupButton } from './QuickSetup'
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

type Tab = 'status' | 'quests' | 'limpeza' | 'treino' | 'mais'
type Module = 'LOJA' | 'FINANCAS' | 'DIETA' | 'ESTUDOS' | 'INVENTARIO' | 'PETS' | 'CONFIG' | 'TIMER'

const TABS: [Tab, string, string][] = [['status', 'status', 'Status'], ['quests', 'quests', 'Quests'], ['limpeza', 'limpeza', 'Limpeza'], ['treino', 'treino', 'Treino'], ['mais', 'mais', 'Mais']]
const MODULES: [Module, string, string, string][] = [
  ['LOJA', 'loja', 'Loja', 'Troque cristais por recompensas'],
  ['FINANCAS', 'financas', 'Finanças', 'Gold, contas, pagamentos, extrato'],
  ['DIETA', 'dieta', 'Dieta', 'Calorias, refeições, jejum, peso'],
  ['ESTUDOS', 'estudos', 'Estudos', 'Sessões, matérias e provas'],
  ['INVENTARIO', 'inventario', 'Inventário', 'Seus itens e alimentos com validade'],
  ['PETS', 'pata', 'Pets', 'Companheiros: ficha, foto, vacinas, plano de saúde e cuidados'],
  ['CONFIG', 'config', 'Configurações', 'Tema, sons, backup, versão']
]
const MODULE_TITLE: Record<Module, string> = { LOJA: 'LOJA', FINANCAS: 'FINANÇAS', DIETA: 'DIETA', ESTUDOS: 'ESTUDOS', INVENTARIO: 'INVENTÁRIO', PETS: 'PETS', CONFIG: 'CONFIGURAÇÕES', TIMER: 'TIMER' }

export function App() {
  const d = useGame()
  useA11y(d.settings.a11y)
  const [splash, setSplash] = useState(true)
  const [tab, setTab] = useState<Tab>('status')
  const [module, setModule] = useState<Module | null>(null)
  const [update, setUpdate] = useState<string | null>(null)

  const theme = effectiveTheme()
  useEffect(() => applyTheme(theme), [theme])
  useEffect(() => onUpdateAvailable(setUpdate), [])
  useEffect(() => { window.scrollTo(0, 0) }, [tab, module])

  if (splash) return <Splash onDone={() => { setSplash(false); play('boot', 0.7) }} />
  if (!d.settings.onboarded) return <><Onboarding /><Notices /></>

  const go = (t: Tab) => { play('click', 0.4); setModule(null); setTab(t) }
  const open = (m: Module) => { play('click', 0.4); setModule(m) }

  let content
  if (module) {
    content = (
      <>
        <div class="topbar">
          <button class="back" onClick={() => setModule(null)}>‹ Voltar</button>
          <h1>{MODULE_TITLE[module]}</h1>
        </div>
        {module === 'LOJA' && <ShopScreen />}
        {module === 'FINANCAS' && <><QuickSetupButton section="FINANCAS" /><FinanceScreen /></>}
        {module === 'DIETA' && <><QuickSetupButton section="DIETA" /><DietScreen /></>}
        {module === 'ESTUDOS' && <><QuickSetupButton section="ESTUDOS" /><StudyScreen /></>}
        {module === 'INVENTARIO' && <><QuickSetupButton section="INVENTARIO" /><InventoryScreen /></>}
        {module === 'PETS' && <PetsScreen />}
        {module === 'CONFIG' && <SettingsScreen />}
        {module === 'TIMER' && <TimerScreen />}
      </>
    )
  } else {
    content = (
      <>
        <div class="topbar"><h1>{TABS.find(t => t[0] === tab)![2].toUpperCase()}</h1><span class="small muted"><SysIcon name="cristal" size={14} glow="var(--purple)" /> {d.crystals} · Nv {d.player.level}</span></div>
        {tab === 'status' && <StatusScreen goTo={t => go(t as Tab)} open={m => open(m as Module)} />}
        {tab === 'quests' && <><QuickSetupButton section="QUESTS" /><QuestsScreen /></>}
        {tab === 'limpeza' && <><QuickSetupButton section="LIMPEZA" /><CleaningScreen openTimer={() => open('TIMER')} /></>}
        {tab === 'treino' && <><QuickSetupButton section="TREINO" /><TrainingScreen /></>}
        {tab === 'mais' && (
          <div>
            {MODULES.map(([m, icon, label, desc]) => (
              <div class="panel row" style={{ cursor: 'pointer' }} onClick={() => open(m)}>
                <SysIcon name={icon} size={30} />
                <div class="grow"><div class="bold">{label}</div><div class="muted small">{desc}</div></div>
                <span class="blue">›</span>
              </div>
            ))}
          </div>
        )}
      </>
    )
  }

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
        <TimerBanner onOpen={() => open('TIMER')} hidden={module === 'TIMER'} />
        {content}
      </main>
      <nav class="tabs">
        {TABS.map(([t, icon, label]) => (
          <button class={`tab${!module && tab === t ? ' on' : ''}`} onClick={() => go(t)} aria-label={label}>
            <span class="ico"><SysIcon name={icon} size={24} glow={!module && tab === t ? 'var(--blue)' : 'transparent'} color={!module && tab === t ? 'var(--blue)' : 'var(--muted)'} /></span>{label}
          </button>
        ))}
      </nav>
      <UndoBar />
      <LevelUp />
      <Notices />
    </>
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
