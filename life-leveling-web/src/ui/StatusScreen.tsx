import { useMemo, useState } from 'preact/hooks'
import * as G from '../game/game'
import { MAX_HP, MAX_SHIELDS, S } from '../game/game'
import { STATS, STAT_INFO } from '../game/models'
import { ACHIEVEMENTS } from '../game/achievements'
import { addDays, parseIso, todayIso } from '../game/dates'
import { gold, maskMoney, showMoney as money } from '../game/finance'
import { expiringItems, isExpired } from '../game/diet'
import { AvatarDialog, AvatarImg } from './Avatar'
import { Bar, Btn, Confirm, MoneyEye, Panel, useGame } from './components'

export function StatusScreen(p: { goTo: (tab: string) => void; open: (m: string) => void }) {
  const d = useGame()
  const pl = d.player
  const [photo, setPhoto] = useState(false)
  const [prestige, setPrestige] = useState(false)
  const [showAch, setShowAch] = useState(false)
  const [showLog, setShowLog] = useState(false)
  const daily = d.quests.filter(q => q.daily)
  const doneDaily = daily.filter(G.isDone).length
  const penalties = d.quests.filter(q => q.penalty && q.lastDone === null)
  const expired = d.items.filter(isExpired)
  const report = useMemo(() => G.weekReport(d), [d.xpByDate, d.dailyClears, d.lastDailyClear, d.transactions, d.workouts, d.studySessions, d.weights, todayIso()])
  const titles = ACHIEVEMENTS.filter(a => a.id in d.achievements).map(a => a.title)

  return (
    <div>
      {penalties.length > 0 && (
        <Panel title="PENALIDADE ATIVA" accent="var(--red)">
          {penalties.map(q => <div class="red bold">☠ {q.title}</div>)}
          <div class="gap" />
          <Btn color="var(--red)" sm onClick={() => p.goTo('quests')}>Ver nas Quests</Btn>
        </Panel>
      )}
      {expired.length > 0 && (
        <Panel title="ALIMENTO VENCIDO" accent="var(--red)">
          <div class="red">{expired.map(i => i.name).join(', ')}</div>
          <div class="hint">Não coma: jogue fora no Inventário.</div>
          <Btn color="var(--red)" sm onClick={() => p.open('INVENTARIO')}>Abrir Inventário</Btn>
        </Panel>
      )}

      <Panel title="STATUS" right={G.prestigeStars(pl) || undefined}>
        <div class="row top">
          <div onClick={() => setPhoto(true)}><AvatarImg version={d.settings.avatarVersion} /></div>
          <div class="grow">
            <div class="bold" style={{ fontSize: '19px' }}>{pl.name}</div>
            <div class="muted small">Título: {G.displayTitle()}</div>
            <div class="row" style={{ alignItems: 'baseline', marginTop: '4px' }}>
              <span class="muted small">NÍVEL</span>
              <span class="big blue">{pl.level}</span>
            </div>
            <div class="small">Rank {G.rank(pl.level)} · Poder {G.totalPower(pl)}</div>
          </div>
        </div>
        <div class="gap" />
        <div class="row small"><span class="grow">XP</span><span class="muted">{pl.xp}/{G.xpToNext(pl.level)}</span></div>
        <Bar value={pl.level >= G.MAX_LEVEL ? 1 : pl.xp / G.xpToNext(pl.level)} />
        <div class="row small"><span class="grow red">HP</span><span class="muted">{d.hp}/{MAX_HP}</span></div>
        <Bar value={d.hp / MAX_HP} color="var(--red)" />
        <div class="row small" style={{ marginTop: '6px' }}>
          <span class="grow">💎 {d.crystals} cristais</span>
          <span>🛡 {d.streakShields}/{MAX_SHIELDS} escudo(s)</span>
        </div>
        {(() => {
          const today = d.xpByDate[G.today()] ?? 0
          return <div class={`tiny ${today >= G.FATIGUE_FULL ? 'orange' : 'muted'}`}>XP de hoje: {today} · {today < G.FATIGUE_FULL ? `XP cheio até ${G.FATIGUE_FULL}` : 'cansaço: o XP rende menos até amanhã'}</div>
        })()}
        <div class="cells">
          {STATS.map(s => (
            <div class="cell"><div class="k">{STAT_INFO[s].short}</div><div class="v">{pl.stats[s] ?? 1}</div></div>
          ))}
          <div class="cell"><div class="k row" style={{ justifyContent: 'center', gap: '2px' }}>GOLD <MoneyEye small /></div><div class="v gold small" onClick={() => p.open('FINANCAS')}>{money(gold(d))}</div></div>
        </div>
        {titles.length > 0 && (
          <div class="chips" style={{ marginTop: '8px' }}>
            <button type="button" class={`chip${d.equippedTitle === '' ? ' on' : ''}`} onClick={() => G.equipTitle('')}>{G.title(pl.level)}</button>
            {titles.map(t => <button type="button" class={`chip${d.equippedTitle === t ? ' on' : ''}`} onClick={() => G.equipTitle(t)}>{t}</button>)}
          </div>
        )}
      </Panel>

      {G.canPrestige() && (
        <Panel title="PRESTÍGIO DISPONÍVEL" accent="var(--gold)">
          <p>Você chegou ao nível máximo!</p>
          <p class="small muted">Volte ao nível 1 mantendo seus atributos, ganhe uma estrela e +10% de XP para sempre.</p>
          <Btn color="var(--gold)" full onClick={() => setPrestige(true)}>Fazer Prestígio {pl.prestige + 1}</Btn>
        </Panel>
      )}

      <Panel title="MISSÃO DIÁRIA" right={`${doneDaily}/${daily.length}`}>
        <Bar value={daily.length ? doneDaily / daily.length : 0} />
        <div class="small">{doneDaily} de {daily.length} concluídas hoje</div>
        <div class="small">🔥 Sequência: {pl.streak} dia(s) · recorde {pl.bestStreak}</div>
        <div class="gap" />
        <Btn sm onClick={() => p.goTo('quests')}>Abrir Quests</Btn>
      </Panel>

      <Panel title="ATRIBUTOS">
        {STATS.map(s => (
          <div style={{ margin: '6px 0' }}>
            <div class="row small"><span class="grow"><b>{STAT_INFO[s].label}</b> <span class="muted">· {STAT_INFO[s].description}</span></span><b>{pl.stats[s] ?? 1}</b></div>
            <Bar value={(pl.statXp[s] ?? 0) / 100} height={5} color="var(--purple)" />
            {(() => {
              const idle = G.daysWithoutXp(s, d)
              if (!d.settings.statDecay || idle === null || idle < 4) return null
              return idle < G.DECAY_GRACE_DAYS
                ? <div class="orange tiny">⚠ {idle} dias sem uso: começa a enfraquecer em {G.DECAY_GRACE_DAYS - idle} dia(s)</div>
                : <div class="red tiny">▼ Enfraquecendo: {idle} dias sem uso (-{G.DECAY_PER_DAY} XP por dia)</div>
            })()}
          </div>
        ))}
        <div class="hint">Os atributos sobem com o que você faz: cada 100 XP num atributo vira +1.{d.settings.statDecay ? ` Sem uso por ${G.DECAY_GRACE_DAYS} dias, o atributo começa a enfraquecer.` : ''}</div>
      </Panel>

      <Heatmap />

      <Panel title="RELATÓRIO DA SEMANA">
        <div class="cells">
          <div class="cell"><div class="k">XP</div><div class="v">{report.xp}</div></div>
          <div class="cell"><div class="k">MISSÃO</div><div class="v">{report.dailyDone}/7</div></div>
          <div class="cell"><div class="k">TREINOS</div><div class="v">{report.workouts}</div></div>
          <div class="cell"><div class="k">ESTUDO</div><div class="v">{report.studyMinutes}m</div></div>
          <div class="cell"><div class="k">GASTOS</div><div class="v small">{money(report.spent)}</div></div>
          <div class="cell"><div class="k">PESO</div><div class="v small">{report.weightDelta === null ? '—' : `${report.weightDelta > 0 ? '+' : ''}${report.weightDelta.toFixed(1).replace('.', ',')}`}</div></div>
        </div>
      </Panel>

      <Panel title={`CONQUISTAS ${Object.keys(d.achievements).length}/${ACHIEVEMENTS.length}`}>
        {(showAch ? ACHIEVEMENTS : ACHIEVEMENTS.filter(a => !(a.id in d.achievements)).slice(0, 3)).map(a => {
          const [cur, target] = a.progress(d)
          const done = a.id in d.achievements
          return (
            <div style={{ margin: '6px 0' }}>
              <div class="row small">
                <span class={`grow ${done ? 'gold' : ''}`}>{done ? '🏆' : '◇'} <b>{a.name}</b> <span class="muted">· {a.description}</span></span>
                <span class="muted">{Math.min(cur, target)}/{target}</span>
              </div>
              {!done && <Bar value={cur / target} height={4} color="var(--gold)" />}
            </div>
          )
        })}
        <button class="link" onClick={() => setShowAch(!showAch)}>{showAch ? '▾ Mostrar menos' : '▸ Ver todas'}</button>
      </Panel>

      <Panel title="REGISTRO DO SISTEMA">
        {d.log.slice(0, showLog ? 100 : 6).map(e => <div class="small"><span class="muted mono">{e.date}</span> {maskMoney(e.text)}</div>)}
        {d.log.length === 0 && <div class="hint">Nada ainda. Cumpra sua primeira missão.</div>}
        {d.log.length > 6 && <button class="link" onClick={() => setShowLog(!showLog)}>{showLog ? '▾ Mostrar menos' : '▸ Ver mais'}</button>}
      </Panel>

      {photo && <AvatarDialog onClose={() => setPhoto(false)} />}
      {prestige && <Confirm title={`Fazer Prestígio ${pl.prestige + 1}?`} text="Seu nível volta para 1. Atributos, quests, histórico e todo o resto continuam." onOk={G.doPrestige} onClose={() => setPrestige(false)} />}
    </div>
  )
}

/** Calendário de constância: últimos 4 meses. */
function Heatmap() {
  const d = S.data
  const t = todayIso()
  const clears = new Set([...d.dailyClears, d.lastDailyClear])
  const shields = new Set(d.shieldDays)
  const n = parseIso(t)!
  const weekday = (new Date((n + 0.5) * 86_400_000).getUTCDay() + 6) % 7
  const days = 17 * 7
  const start = addDays(t, -(days - 1 - (6 - weekday)))
  const cells = []
  for (let i = 0; i < days; i++) {
    const day = addDays(start, i)
    if (day > t) { cells.push(<i class="e" />); continue }
    const cls = clears.has(day) ? 'g' : shields.has(day) ? 's' : (d.xpByDate[day] ?? 0) > 0 ? 'x' : ''
    cells.push(<i class={cls} title={day} />)
  }
  return (
    <Panel title="CONSTÂNCIA">
      <div class="heat">{cells}</div>
      <div class="row tiny muted" style={{ marginTop: '6px', gap: '12px' }}>
        <span><span class="green">■</span> Missão cumprida</span>
        <span><span class="blue">■</span> Escudo</span>
        <span><span style={{ color: 'var(--blue-dim)' }}>■</span> Teve XP</span>
      </div>
    </Panel>
  )
}
