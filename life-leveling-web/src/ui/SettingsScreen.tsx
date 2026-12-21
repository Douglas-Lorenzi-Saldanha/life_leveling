import { useState } from 'preact/hooks'
import * as G from '../game/game'
import { decrypt, encrypt, exportJson, importJson, isEncrypted, resetStorage } from '../game/storage'
import { todayIso } from '../game/dates'
import { THEMES, THEME_KEYS } from './theme'
import { Btn, Chip, Chips, Confirm, Dialog, Field, Hint, Panel, SwitchRow, useGame } from './components'
import { play } from './sfx'
import { checkForUpdate } from './pwa'

declare const __APP_VERSION__: string

export function SettingsScreen() {
  const d = useGame()
  const st = d.settings
  const [backup, setBackup] = useState(false)
  const [restore, setRestore] = useState<string | null>(null)
  const [reset, setReset] = useState(false)
  const [reset2, setReset2] = useState(false)

  async function pickFile(e: Event) {
    const f = (e.target as HTMLInputElement).files?.[0]
    ;(e.target as HTMLInputElement).value = ''
    if (!f) return
    const text = await f.text()
    if (isEncrypted(text)) setRestore(text)
    else if (!importJson(text)) G.notify('Esse arquivo não é um backup do Life Leveling.')
  }

  return (
    <div>
      <Panel title="VERSÃO">
        <div>Life Leveling para iPhone · versão {__APP_VERSION__}</div>
        <Hint>O app se atualiza sozinho quando abre com internet.</Hint>
        <Btn sm onClick={checkForUpdate}>Procurar atualização</Btn>
        <Hint>📱 Para usar como app: no Safari, toque em Compartilhar ⬆ → "Adicionar à Tela de Início". Abra sempre pelo ícone da tela de início: os dados ficam guardados lá.</Hint>
      </Panel>

      <Panel title="TEMA">
        <SwitchRow title="Tema por carreira" subtitle="O visual evolui conforme o nível" on={st.careerTheme} onChange={G.setCareerTheme} />
        {st.careerTheme ? (
          <div class="small">
            {G.CAREER_STEPS.map(([lv, key]) => (
              <div class={`row ${G.careerTheme() === key ? 'blue bold' : 'muted'}`} style={{ margin: '3px 0' }}>
                <span style={{ width: '70px' }}>Nível {lv}+</span><span class="grow">{THEMES[key].label}</span>{G.careerTheme() === key && <span>◀ atual</span>}
              </div>
            ))}
            <div class="muted">Depois do Prestígio: Rank S.</div>
          </div>
        ) : (
          <>
            <Chips>{THEME_KEYS.map(k => <Chip label={THEMES[k].label} on={st.theme === k} onClick={() => G.setTheme(k)} />)}</Chips>
            <Hint>{THEMES[st.theme]?.description}</Hint>
          </>
        )}
      </Panel>

      <Panel title="REGRAS DO JOGO">
        <SwitchRow title="Atributos enfraquecem sem uso" subtitle={`Depois de ${G.DECAY_GRACE_DAYS} dias sem ganhar XP num atributo, ele perde ${G.DECAY_PER_DAY} XP por dia (nunca abaixo de 1). Parou de treinar, enfraquece.`} on={st.statDecay} onChange={G.setStatDecay} />
      </Panel>

      <Panel title="SONS">
        <SwitchRow title="Efeitos sonoros" on={st.soundEnabled} onChange={G.setSound} />
        <div class="row small"><span class="grow">Volume</span><span>{Math.round(st.sfxVolume * 100)}%</span></div>
        <input type="range" min={0} max={100} value={Math.round(st.sfxVolume * 100)} aria-label="Volume"
          onInput={e => G.setVolume(Number((e.target as HTMLInputElement).value) / 100)}
          onChange={() => play('complete')} />
        <Hint>No iPhone, o som segue o volume de mídia. Com a chave de silencioso ligada, o iPhone pode silenciar o app.</Hint>
      </Panel>

      <Panel title="BACKUP" accent="var(--gold)">
        <Hint>Seus dados ficam só neste iPhone. Faça backup de vez em quando: se o app for apagado, o progresso vai junto.</Hint>
        <Btn full color="var(--gold)" onClick={() => setBackup(true)}>💾 Fazer backup</Btn>
        <div class="gap" />
        <label class="btn full" style={{ display: 'block', textAlign: 'center' }}>
          📂 Restaurar backup
          <input type="file" accept=".json,application/json,text/plain" style={{ display: 'none' }} onChange={pickFile} />
        </label>
        <Hint>O backup é o mesmo do app Android: dá para levar o progresso de um aparelho para o outro.</Hint>
      </Panel>

      <Panel title="SÓ NO ANDROID">
        <Hint>Estas funções dependem do sistema Android e não existem no iPhone pela web:</Hint>
        <div class="small muted">• Lembrete diário e aviso do timer com o app fechado<br />• Gastos detectados nas notificações do Nubank<br />• Passos e calorias do relógio (Health Connect)<br />• Widget na tela inicial<br />• Backup automático numa pasta</div>
      </Panel>

      <Panel title="ZONA DE PERIGO" accent="var(--red)">
        <Btn full color="var(--red)" onClick={() => setReset(true)}>Zerar todo o progresso</Btn>
      </Panel>

      {backup && <BackupDialog onClose={() => setBackup(false)} />}
      {restore && <RestoreDialog text={restore} onClose={() => setRestore(null)} />}
      {reset && <Confirm title="Zerar tudo?" text="Nível, quests, finanças, dieta: tudo volta ao começo. Faça um backup antes." danger okLabel="Continuar" onOk={() => setReset2(true)} onClose={() => setReset(false)} />}
      {reset2 && <Confirm title="Tem certeza mesmo?" text="Não dá para desfazer." danger okLabel="Zerar" onOk={() => { resetStorage(); G.resetAll() }} onClose={() => setReset2(false)} />}
    </div>
  )
}

async function shareOrDownload(name: string, text: string) {
  const file = new File([text], name, { type: 'application/json' })
  const nav = navigator as Navigator & { canShare?: (d: { files: File[] }) => boolean }
  if (nav.share && nav.canShare?.({ files: [file] })) {
    try { await nav.share({ files: [file], title: 'Backup Life Leveling' }); return } catch (e) { if ((e as Error).name === 'AbortError') return }
  }
  const a = document.createElement('a')
  a.href = URL.createObjectURL(file)
  a.download = name
  document.body.appendChild(a)
  a.click()
  setTimeout(() => { URL.revokeObjectURL(a.href); a.remove() }, 2000)
}

function BackupDialog(p: { onClose: () => void }) {
  const [pass, setPass] = useState('')
  const [busy, setBusy] = useState(false)
  return (
    <Dialog title="Fazer backup" color="var(--gold)" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid color="var(--gold)" disabled={busy || (pass.length > 0 && pass.length < 4)} onClick={async () => {
        setBusy(true)
        const json = exportJson()
        const text = pass ? await encrypt(json, pass) : json
        await shareOrDownload(`life-leveling-${todayIso()}.json`, text)
        G.notify('Backup criado. Guarde o arquivo (ex.: no app Arquivos ou no iCloud Drive).')
        p.onClose()
      }}>{busy ? 'Criando...' : 'Salvar arquivo'}</Btn></>}>
      <Field label="Senha (opcional, mínimo 4 caracteres)" type="password" value={pass} onInput={setPass} />
      <Hint>Com senha, o arquivo fica criptografado (AES-256). Sem a senha, ninguém abre, nem você: anote-a.</Hint>
    </Dialog>
  )
}

function RestoreDialog(p: { text: string; onClose: () => void }) {
  const [pass, setPass] = useState('')
  const [err, setErr] = useState(false)
  const [busy, setBusy] = useState(false)
  return (
    <Dialog title="Backup com senha" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid disabled={!pass || busy} onClick={async () => {
        setBusy(true)
        const plain = await decrypt(p.text, pass)
        setBusy(false)
        if (!plain) { setErr(true); return }
        if (!importJson(plain)) G.notify('O arquivo não tem dados válidos.')
        p.onClose()
      }}>{busy ? 'Abrindo...' : 'Restaurar'}</Btn></>}>
      <Field label="Senha do backup" type="password" value={pass} onInput={v => { setPass(v); setErr(false) }} error={err} />
      {err && <div class="red small">Senha errada.</div>}
      <Hint>Restaurar substitui tudo o que está neste aparelho.</Hint>
    </Dialog>
  )
}
