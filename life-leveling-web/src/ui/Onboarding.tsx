// Abertura animada e boas-vindas ("Bem-vindo, Jogador"), iguais às do Android.
import { useEffect, useState } from 'preact/hooks'
import { S, completeOnboarding, effectiveTheme, markSplash, prestigeStars, rank, today } from '../game/game'
import * as G from '../game/game'
import { importJson, isEncrypted } from '../game/storage'
import { ReceiveTransferDialog } from './Transfer'
import { RestoreDialog } from './SettingsScreen'
import type { ActivityLevel, DietGoal, Sex } from '../game/models'
import { ACTIVITY_INFO, GOAL_INFO } from '../game/models'
import { defaultDietProfile } from '../game/defaults'
import { THEMES, THEME_KEYS, applyTheme } from './theme'
import { AvatarDialog, AvatarImg } from './Avatar'
import { BIRTH_MIN, BIRTH_RANGE_MSG, Btn, Chip, Chips, DateField, Field, Hint, Panel, parseHeight, useGame } from './components'
import { play, unlockAudio } from './sfx'

export const Logo = (p: { size?: number }) => (
  <svg class="logo" viewBox="0 0 108 108" width={p.size ?? 120} height={p.size ?? 120} aria-hidden="true">
    <path d="M54,26 L82,54 L54,82 L26,54 Z" fill="none" stroke="var(--blue)" stroke-width="3" />
    <path d="M54,38 L67,53 L59,53 L59,68 L49,68 L49,53 L41,53 Z" fill="var(--blue)" />
  </svg>
)

export function Splash(p: { onDone: () => void }) {
  const d = S.data
  const short = d.settings.lastSplashDate === today()
  const [pct, setPct] = useState(0)
  useEffect(() => {
    const total = short ? 900 : 2600
    const start = Date.now()
    const iv = setInterval(() => {
      const v = Math.min(1, (Date.now() - start) / total)
      setPct(v)
      if (v >= 1) { clearInterval(iv); finish() }
    }, 50)
    return () => clearInterval(iv)
  }, [])
  function finish() {
    if (d.settings.onboarded) markSplash()
    p.onDone()
  }
  const p0 = d.player
  return (
    <div class="splash" onClick={() => { unlockAudio(); finish() }}>
      <div>
        <Logo />
        <div class="t">[ SISTEMA ]</div>
        <div class="s">{d.settings.onboarded ? `Bem-vindo de volta, ${p0.name}.` : 'Um novo Jogador foi detectado.'}</div>
        {d.settings.onboarded && <div class="s">{prestigeStars(p0)} Nível {p0.level} · Rank {rank(p0.level)}</div>}
        <div style={{ width: '200px', margin: '18px auto 0' }}>
          <div class="bar"><i style={{ width: `${pct * 100}%` }} /></div>
          <div class="s" style={{ opacity: 1, animation: 'none' }}>Sincronizando status... {Math.round(pct * 100)}%</div>
        </div>
        <div class="s tiny">Toque para pular</div>
      </div>
    </div>
  )
}

/** Boas-vindas em 6 passos: chamado, foto, registro, avaliação física, interface, conclusão. */
export function Onboarding() {
  const d = useGame()
  const [step, setStep] = useState(0)
  const [name, setName] = useState('')
  const [sex, setSex] = useState<Sex>('MASCULINO')
  const [birth, setBirth] = useState<string | null>(null)
  const [birthOk, setBirthOk] = useState(true)
  const [height, setHeight] = useState('')
  const [weight, setWeight] = useState('')
  const [goal, setGoal] = useState<DietGoal>('EMAGRECER')
  const [activity, setActivity] = useState<ActivityLevel>('SEDENTARIO')
  const [career, setCareer] = useState(true)
  const [theme, setTheme] = useState('SISTEMA')
  const [photo, setPhoto] = useState(false)
  const [qr, setQr] = useState(false)
  const [veteran, setVeteran] = useState(false)
  const [restore, setRestore] = useState<string | null>(null)

  async function pickFile(e: Event) {
    const f = (e.target as HTMLInputElement).files?.[0]
    ;(e.target as HTMLInputElement).value = ''
    if (!f) return
    const text = await f.text()
    if (isEncrypted(text)) setRestore(text)
    else if (!importJson(text)) G.notify('Esse arquivo não é um backup do Life Leveling.')
  }
  const [refused, setRefused] = useState(false)

  useEffect(() => { applyTheme(career ? 'RANK_E' : theme) }, [career, theme])
  useEffect(() => () => applyTheme(effectiveTheme()), [])

  const next = () => { play('notice'); setStep(s => s + 1); window.scrollTo(0, 0) }
  const back = () => setStep(s => Math.max(0, s - 1))

  const finish = () => {
    const profile = { ...defaultDietProfile(), sex, birthDate: birth ?? '', heightCm: parseHeight(height) ?? 0, goal, activity }
    const kg = Number(weight.replace(',', '.'))
    completeOnboarding(name, profile, kg > 0 ? kg : null, career, theme)
    play('levelup')
  }

  return (
    <div class="screen onb" style={{ paddingBottom: 'calc(var(--safe-bottom) + 30px)' }}>
      {step === 0 && (
        <div style={{ marginTop: '2vh' }}>
          <SystemCall refused={refused} onRefuse={() => { play('penalty', 0.7); setRefused(true) }} onAccept={() => { unlockAudio(); next() }} />
          {!veteran ? (
            <button class="link veteran-link" onClick={() => { play('click', 0.4); setVeteran(true) }}>Você já é Jogador?</button>
          ) : (
            <Panel title="JÁ É JOGADOR?" accent="var(--gold)">
              <div class="small">Continue de onde parou: traga o progresso do seu celular (Android ou iPhone) ou do computador. A foto de perfil vem junto.</div>
              <div class="gap" />
              <Btn full solid color="var(--gold)" onClick={() => setQr(true)}>Receber por QR code</Btn>
              <div class="gap" />
              <label class="btn full" style={{ display: 'block', textAlign: 'center', '--c': 'var(--gold)' } as Record<string, string>}>
                Restaurar arquivo de backup
                <input type="file" accept=".json,application/json,text/plain" style={{ display: 'none' }} onChange={pickFile} />
              </label>
              <Hint>No celular com o app: Configurações → "Levar para o computador ou iPhone" mostra os QR codes. Ou mande o arquivo de backup para você mesmo (WhatsApp, e-mail, Google Drive) e abra aqui.</Hint>
              <button class="link" onClick={() => setVeteran(false)}>Fechar</button>
            </Panel>
          )}
          <div class="a11y-quick">
            <span class="muted small">Aa Tamanho do texto</span>
            <Chips>{([[1, 'Normal'], [1.3, 'Grande'], [1.5, 'Muito grande'], [2, 'Máximo']] as [number, string][]).map(([v, l]) =>
              <Chip label={l} on={Math.abs(G.S.data.settings.a11y.fontScale - v) < 0.01} color="var(--green)" onClick={() => G.setA11y({ ...G.S.data.settings.a11y, fontScale: v })} />)}</Chips>
          </div>
          {qr && <ReceiveTransferDialog fresh onClose={() => setQr(false)} />}
          {restore && <RestoreDialog text={restore} onClose={() => setRestore(null)} />}
        </div>
      )}

      {step === 1 && (
        <Panel title="APARÊNCIA DO JOGADOR">
          <p>Registre sua aparência.</p>
          <Hint>Ela aparece na sua janela de Status.</Hint>
          <div class="row" style={{ justifyContent: 'center', margin: '12px 0' }} onClick={() => setPhoto(true)}>
            <AvatarImg version={d.settings.avatarVersion} size={150} />
          </div>
          <Btn full onClick={() => setPhoto(true)}>📷 Tirar ou escolher foto</Btn>
          <div class="gap" />
          <div class="row">
            <Btn color="var(--muted)" onClick={back}>Voltar</Btn>
            <div class="grow"><Btn full color="var(--muted)" onClick={next}>{d.settings.avatarVersion ? 'Próximo' : 'Pular por agora'}</Btn></div>
          </div>
          {photo && <AvatarDialog onClose={() => setPhoto(false)} />}
        </Panel>
      )}

      {step === 2 && (
        <Panel title="REGISTRO DO JOGADOR">
          <p>Identifique-se, Jogador.</p>
          <Field label="Nome do Jogador" value={name} onInput={setName} maxLength={30} />
          <div class="muted small">Sexo biológico (usado no cálculo de calorias)</div>
          <Chips>
            <Chip label="Masculino" on={sex === 'MASCULINO'} onClick={() => setSex('MASCULINO')} />
            <Chip label="Feminino" on={sex === 'FEMININO'} onClick={() => setSex('FEMININO')} />
          </Chips>
          <DateField label="Data de nascimento" iso={birth} min={BIRTH_MIN} max={G.today()} onChange={(iso, ok) => { setBirth(iso); setBirthOk(ok) }} />
          {!birthOk ? <div class="red small">{BIRTH_RANGE_MSG}</div> : <Hint>Digite só os números: as barras aparecem sozinhas</Hint>}
          <Hint>O nome é obrigatório. O resto pode ser preenchido depois.</Hint>
          <div class="row">
            <Btn color="var(--muted)" onClick={back}>Voltar</Btn>
            <div class="grow"><Btn full solid disabled={!name.trim() || !birthOk} onClick={next}>Próximo</Btn></div>
          </div>
        </Panel>
      )}

      {step === 3 && (
        <Panel title="AVALIAÇÃO FÍSICA">
          <p>O Sistema precisa conhecer seu corpo para calcular suas missões.</p>
          <div class="row">
            <div class="grow"><Field label="Altura (cm)" value={height} inputMode="numeric" onInput={v => setHeight(v.replace(/\D/g, '').substring(0, 3))} />
              {height !== '' && parseHeight(height) === null && <div class="red small">54 a 280 cm</div>}</div>
            <div class="grow"><Field label="Peso (kg)" value={weight} inputMode="decimal" onInput={v => setWeight(v.replace(/[^\d,.]/g, '').substring(0, 6))} /></div>
          </div>
          <div class="muted small">Objetivo</div>
          <Chips>
            {(Object.keys(GOAL_INFO) as DietGoal[]).map(g => <Chip label={GOAL_INFO[g].label} on={goal === g} onClick={() => setGoal(g)} />)}
          </Chips>
          <div class="muted small" style={{ marginTop: '8px' }}>Nível de atividade hoje</div>
          <div class="col">
            {(Object.keys(ACTIVITY_INFO) as ActivityLevel[]).map(a => <Chip label={ACTIVITY_INFO[a].label} on={activity === a} onClick={() => setActivity(a)} />)}
          </div>
          <Hint>Seja honesto: o Sistema usa isso para a meta de calorias. Dá para mudar depois em Mais → Dieta.</Hint>
          <div class="row">
            <Btn color="var(--muted)" onClick={back}>Voltar</Btn>
            <div class="grow"><Btn full solid disabled={height !== '' && parseHeight(height) === null} onClick={next}>Próximo</Btn></div>
          </div>
        </Panel>
      )}

      {step === 4 && (
        <Panel title="INTERFACE DO SISTEMA">
          <p>Como o Sistema deve aparecer para você?</p>
          <div class="col">
            <Chip label="Tema por carreira (recomendado)" on={career} onClick={() => setCareer(true)} />
            <Hint>Começa no Rank E e o visual evolui conforme você sobe de nível, até o dourado do Rank S.</Hint>
            <Chip label="Escolher um tema fixo" on={!career} onClick={() => setCareer(false)} />
          </div>
          {!career && (
            <>
              <Chips>{THEME_KEYS.map(k => <Chip label={THEMES[k].label} on={theme === k} onClick={() => setTheme(k)} />)}</Chips>
              <Hint>Você escolhe agora e muda quando quiser nas Configurações.</Hint>
            </>
          )}
          <div class="row">
            <Btn color="var(--muted)" onClick={back}>Voltar</Btn>
            <div class="grow"><Btn full solid onClick={next}>Próximo</Btn></div>
          </div>
        </Panel>
      )}

      {step === 5 && (
        <Panel title="[ SISTEMA ]">
          <p class="bold">Registro concluído.</p>
          <p>Bem-vindo, Jogador {name.trim()}.</p>
          <div class="panel-title" style={{ marginTop: '12px' }}>PRIMEIRAS MISSÕES</div>
          <p class="small">1. Conclua a Missão Diária de hoje (aba Quests).<br />2. Entre na Dungeon Resgate (aba Limpeza).<br />3. Cadastre suas contas e o seu Gold (Mais → Finanças).</p>
          <Hint>Você começa no nível 1. Cada ponto de XP daqui pra frente vem do que você fizer.</Hint>
          <Hint>📱 No iPhone: toque em Compartilhar ⬆ e depois em "Adicionar à Tela de Início" para usar como app.</Hint>
          <div class="row">
            <Btn color="var(--muted)" onClick={back}>Voltar</Btn>
            <div class="grow"><Btn full solid onClick={finish}>Entrar no Sistema</Btn></div>
          </div>
        </Panel>
      )}
    </div>
  )
}

const CALL_MESSAGE = 'Você cumpriu as condições para se tornar um Jogador.\n\n' +
  'A partir de agora, o Sistema vai registrar suas missões, seus hábitos e sua evolução. ' +
  'Cada tarefa cumprida te deixa mais forte. Cada missão ignorada tem consequências.\n\n' +
  'Deseja aceitar?'

/** Chamado do Sistema: o texto aparece letra por letra, como no app Android. */
function SystemCall(p: { refused: boolean; onRefuse: () => void; onAccept: () => void }) {
  const [shown, setShown] = useState(0)
  useEffect(() => {
    if (shown >= CALL_MESSAGE.length) return
    const t = setTimeout(() => setShown(n => n + 1), shown === 0 ? 400 : CALL_MESSAGE[shown - 1] === '\n' ? 180 : 22)
    return () => clearTimeout(t)
  }, [shown])
  useEffect(() => { const t = setTimeout(() => play('notice'), 400); return () => clearTimeout(t) }, [])
  const done = shown >= CALL_MESSAGE.length
  return (
    <div>
      <div class="sys-call" onClick={() => setShown(CALL_MESSAGE.length)}>
        <div class="row" style={{ gap: '10px' }}>
          <span class="sys-call-bang">!</span>
          <span class="blue bold mono" style={{ letterSpacing: '3px' }}>NOTIFICAÇÃO</span>
        </div>
        <div class="sys-call-text">{CALL_MESSAGE.substring(0, shown)}</div>
      </div>
      {done ? <>
        {p.refused && <div class="red bold center" style={{ margin: '0 0 10px' }}>Recusar não é uma opção. O Sistema já escolheu você.</div>}
        <div class="row" style={{ gap: '10px' }}>
          <div class="grow"><Btn full solid onClick={p.onAccept}>Aceitar</Btn></div>
          <div class="grow"><Btn full color="var(--red)" disabled={p.refused} onClick={p.onRefuse}>Recusar</Btn></div>
        </div>
      </> : <button class="link center" style={{ width: '100%', textAlign: 'center', fontSize: '12px' }} onClick={() => setShown(CALL_MESSAGE.length)}>Toque para pular</button>}
    </div>
  )
}
