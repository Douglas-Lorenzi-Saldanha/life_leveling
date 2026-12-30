import { useMemo, useState } from 'preact/hooks'
import * as G from '../game/game'
import { MAX_HP, MAX_SHIELDS, S } from '../game/game'
import { STATS, STAT_INFO } from '../game/models'
import { ACHIEVEMENTS } from '../game/achievements'
import { addDays, parseIso, todayIso } from '../game/dates'
import { gold, maskMoney, showMoney as money } from '../game/finance'
import { age as ageOf, calorieTarget, currentWeight, expiringItems, isExpired } from '../game/diet'
import { GOAL_INFO } from '../game/models'
import { AvatarDialog, AvatarImg } from './Avatar'
import { Bar, Btn, Confirm, Hint, MoneyEye, Panel, SysIcon, useGame } from './components'

const STAT_ICON: Record<string, string> = { FORCA: 'forca', AGILIDADE: 'agilidade', VITALIDADE: 'vitalidade', INTELIGENCIA: 'inteligencia', DISCIPLINA: 'disciplina' }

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
          {penalties.map(q => <div class="red bold"><SysIcon name="caveira" color="var(--red)" size={18} /> {q.title}</div>)}
          <Hint>Até cumprir, todo XP que você ganha cai pela metade.</Hint>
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
        <div class="row top" style={{ gap: '14px' }}>
          <div onClick={() => setPhoto(true)}><AvatarImg version={d.settings.avatarVersion} /></div>
          <div class="grow">
            <div style={{ fontSize: '21px', fontWeight: 700 }}>{pl.name}</div>
            <div class="purple" style={{ fontSize: '13px' }}>Título: {G.displayTitle()}</div>
            <div class="row" style={{ alignItems: 'baseline', gap: '4px', marginTop: '4px' }}>
              <span class="muted" style={{ fontSize: '11px', letterSpacing: '2px' }}>NÍVEL</span>
              <span class="blue" style={{ fontSize: '34px', fontWeight: 900, lineHeight: 1 }}>{pl.level}</span>
            </div>
            <div class="gold bold" style={{ fontSize: '13px' }}>Rank {G.rank(pl.level)} · Poder {G.totalPower(pl)}</div>
            {pl.prestige > 0 && <div class="gold" style={{ fontSize: '12px' }}>{G.prestigeStars(pl)}  Prestígio {pl.prestige} (+{pl.prestige * 10}% XP)</div>}
          </div>
        </div>
        {/* Barras de HP e XP no estilo da janela de status do anime */}
        {(() => {
          const today = d.xpByDate[G.today()] ?? 0
          const need = G.xpToNext(pl.level)
          return (
            <div class="bars-box">
              <StatusBar icon="hp" label="HP" value={d.hp / MAX_HP} text={`${d.hp}/${MAX_HP}`} color={d.hp > 30 ? 'var(--red)' : 'var(--orange)'} />
              <StatusBar icon="xp" label="XP" value={pl.level >= G.MAX_LEVEL ? 1 : pl.xp / need} text={`${pl.xp}/${need}`} color="var(--blue)" />
              <div class="row" style={{ marginTop: '6px' }}>
                <span class="grow muted mono" style={{ fontSize: '11px' }}>total {pl.totalXp}</span>
                <SysIcon name="cansaco" size={18} />
                <span class="bold" style={{ fontSize: '11px', marginLeft: '4px' }}>CANSAÇO:</span>
                <span class={`glow-num ${today >= G.FATIGUE_FULL ? 'orange' : ''}`}>{Math.min(100, Math.floor(today * 100 / G.FATIGUE_HALF))}%</span>
              </div>
            </div>
          )
        })()}
        <div class="row" style={{ marginTop: '6px' }}>
          <span class="grow purple bold" style={{ fontSize: '13px' }}><SysIcon name="cristal" size={16} glow="var(--purple)" /> {d.crystals} cristais</span>
          <span class="blue bold" style={{ fontSize: '13px' }}><SysIcon name="escudo" size={16} /> {d.streakShields} escudo(s)</span>
        </div>

        {(() => {
          // Ficha do Jogador, como na janela de status do anime
          const prof = d.dietProfile
          const age = ageOf(prof)
          const w = currentWeight(d)
          const hm = prof.heightCm / 100
          const imc = w !== null && prof.heightCm > 0 ? w / (hm * hm) : null
          const target = calorieTarget(d)
          const cell = (k: string, v: string) => <div class="sheet-cell"><div class="k">{k}</div><div class="v">{v}</div></div>
          return <>
            <div class="sheet">
              {cell('IDADE', age !== null ? `${age} anos` : '—')}
              {cell('ALTURA', prof.heightCm > 0 ? `${hm.toFixed(2).replace('.', ',')} m` : '—')}
              {cell('PESO', w !== null ? G.fmtKg(w) : '—')}
              {cell('OBJETIVO', GOAL_INFO[prof.goal].label)}
              {cell('META', target !== null ? `${target} kcal` : '—')}
              {cell('IMC', imc !== null ? imc.toFixed(1).replace('.', ',') : '—')}
            </div>
            <div class="gold-box" onClick={() => p.open('FINANCAS')}>
              <SysIcon name="gold" size={26} glow="var(--gold)" />
              <div class="grow">
                <div class="gold bold" style={{ fontSize: '11px', letterSpacing: '2px' }}>GOLD</div>
                <div class="muted" style={{ fontSize: '11px' }}>{d.wallets.length === 0 ? 'Cadastre suas contas em Mais → Finanças' : `${d.wallets.length} conta(s) e caixinha(s)`}</div>
              </div>
              <span onClick={e => e.stopPropagation()}><MoneyEye /></span>
              <span class="gold" style={{ fontSize: '20px', fontWeight: 900 }}>{money(gold(d))}</span>
            </div>
            {(age === null || prof.heightCm === 0 || w === null) && <div class="hint">Dados incompletos: preencha em Mais → Dieta (perfil e peso).</div>}
          </>
        })()}
        <div class="hint">Toque na foto para trocar.</div>
        {titles.length > 0 && (
          <div class="chips" style={{ marginTop: '8px' }}>
            <button type="button" class={`chip${d.equippedTitle === '' ? ' on' : ''}`} onClick={() => G.equipTitle('')}>{G.title(pl.level)}</button>
            {titles.map(t => <button type="button" class={`chip${d.equippedTitle === t ? ' on' : ''}`} onClick={() => G.equipTitle(t)}>{t}</button>)}
          </div>
        )}
      </Panel>

      {G.canPrestige() && (
        <Panel title="PRESTÍGIO DISPONÍVEL" accent="var(--gold)">
          <div class="gold bold">Você chegou ao nível máximo!</div>
          <div class="hint">Ao fazer o Prestígio você volta ao nível 1, mantém todos os atributos, ganha uma estrela, e +10% de XP permanente.</div>
          <Btn color="var(--gold)" full solid onClick={() => setPrestige(true)}>★ Fazer Prestígio</Btn>
        </Panel>
      )}

      <Panel title="MISSÃO DIÁRIA" accent={daily.length > 0 && doneDaily === daily.length ? 'var(--green)' : undefined}>
        <div>{doneDaily} de {daily.length} concluídas hoje</div>
        <div style={{ marginTop: '6px' }}><Bar value={daily.length ? doneDaily / daily.length : 0} color="var(--green)" /></div>
        <div class="orange" style={{ marginTop: '8px' }}><SysIcon name="fogo" size={17} glow="var(--orange)" /> Sequência: {pl.streak} dia(s)  ·  recorde {pl.bestStreak}</div>
      </Panel>

      <Panel title="ATRIBUTOS">
        <div class="hint">Atributos só sobem com atividades reais: cada 100 XP ganho num atributo = +1 ponto.{d.settings.statDecay ? ` Sem uso por ${G.DECAY_GRACE_DAYS} dias, o atributo começa a enfraquecer.` : ''}</div>
        {STATS.map(s => {
          const idle = G.daysWithoutXp(s, d)
          return (
            <div class="row" style={{ margin: '5px 0', gap: 0 }}>
              <span class="bold mono row" style={{ width: '70px', flex: 'none', gap: '6px' }}><SysIcon name={STAT_ICON[s]} size={20} /><span class="blue">{STAT_INFO[s].short}</span></span>
              <div class="grow">
                <div class="row"><span class="grow">{STAT_INFO[s].label}</span><b>{pl.stats[s] ?? 1}</b></div>
                <Bar value={(pl.statXp[s] ?? 0) / G.statXpToNext(pl.stats[s] ?? 1)} height={5} color="var(--purple)" />
                {!d.settings.statDecay || idle === null || idle < 4
                  ? <div class="muted" style={{ fontSize: '11px' }}>{STAT_INFO[s].description}</div>
                  : idle < G.DECAY_GRACE_DAYS
                    ? <div class="orange" style={{ fontSize: '11px' }}>⚠ {idle} dias sem uso: começa a enfraquecer em {G.DECAY_GRACE_DAYS - idle} dia(s)</div>
                    : <div class="red" style={{ fontSize: '11px' }}>▼ Enfraquecendo: {idle} dias sem uso (-{G.DECAY_PER_DAY} XP por dia)</div>}
              </div>
              <span class="muted mono" style={{ fontSize: '11px', marginLeft: '10px' }}>{pl.statXp[s] ?? 0}/{G.statXpToNext(pl.stats[s] ?? 1)}</span>
            </div>
          )
        })}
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
                <span class={`grow ${done ? 'gold' : ''}`}>{done ? <SysIcon name="trofeu" size={16} glow="var(--gold)" /> : '◇'} <b>{a.name}</b> <span class="muted">· {a.description}</span></span>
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

/** Barra de HP/XP: ícone e sigla à esquerda, cápsula com brilho e o valor embaixo à direita. */
function StatusBar(p: { icon: string; label: string; value: number; text: string; color: string }) {
  return (
    <div class="row" style={{ gap: '10px', margin: '4px 0' }}>
      <div class="col center" style={{ width: '36px', gap: '0', alignItems: 'center' }}>
        <SysIcon name={p.icon} size={20} glow={p.color} />
        <span class="glow-label" style={{ '--glow': p.color } as Record<string, string>}>{p.label}</span>
      </div>
      <div class="grow">
        <div class="sys-bar" style={{ '--c': p.color } as Record<string, string>}><i style={{ width: `${Math.max(0, Math.min(1, p.value)) * 100}%` }} /></div>
        <div class="mono" style={{ fontSize: '10px', textAlign: 'right', marginTop: '2px' }}>{p.text}</div>
      </div>
    </div>
  )
}
