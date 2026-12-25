import { useState } from 'preact/hooks'
import * as G from '../game/game'
import { decrypt, encrypt, exportJson, importJson, isEncrypted, resetStorage } from '../game/storage'
import { todayIso } from '../game/dates'
import { THEMES, THEME_KEYS } from './theme'
import { Btn, Chip, Chips, Confirm, Dialog, Field, Hint, Panel, SwitchRow, useGame } from './components'
import { play } from './sfx'
import { checkForUpdate } from './pwa'
import { ReceiveTransferDialog, SendTransferDialog } from './Transfer'
import { FONT_SCALES, defaultA11y } from '../game/models'

declare const __APP_VERSION__: string

export function SettingsScreen() {
  const d = useGame()
  const st = d.settings
  const [backup, setBackup] = useState(false)
  const [restore, setRestore] = useState<string | null>(null)
  const [reset, setReset] = useState(false)
  const [reset2, setReset2] = useState(false)
  const [send, setSend] = useState(false)
  const [receive, setReceive] = useState(false)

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
        <div>Life Leveling para iPhone e computador · versão {__APP_VERSION__}</div>
        <Hint>O app se atualiza sozinho quando abre com internet.</Hint>
        <Btn sm onClick={checkForUpdate}>Procurar atualização</Btn>
        <Hint>📱 Para usar como app: no Safari, toque em Compartilhar ⬆ → "Adicionar à Tela de Início". Abra sempre pelo ícone da tela de início: os dados ficam guardados lá.</Hint>
        <Hint>💻 No computador: abra o endereço no Chrome ou no Edge e clique no ícone de instalar na barra de endereço (ou menu ⋮ → "Instalar Life Leveling"). Ele abre numa janela própria, como um programa.</Hint>
      </Panel>

      <A11yPanel />

      <Panel title="SINCRONIZAR APARELHOS" accent="var(--blue)">
        <Hint>Leve o progresso entre celular e computador por QR code, sem internet e sem conta. Quem recebe fica com o progresso de quem enviou.</Hint>
        <Btn full solid onClick={() => setReceive(true)}>📷 Receber por QR code</Btn>
        <div class="gap" />
        <Btn full onClick={() => setSend(true)}>📲 Enviar por QR code</Btn>
        <Hint>Do Android: Configurações → "Levar para o computador ou iPhone". Também funciona pelo arquivo de backup (abaixo).</Hint>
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
        <Hint>Seus dados ficam só neste aparelho. Faça backup de vez em quando: se o app for apagado, o progresso vai junto.</Hint>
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
      {send && <SendTransferDialog onClose={() => setSend(false)} />}
      {receive && <ReceiveTransferDialog onClose={() => setReceive(false)} />}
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
        G.notify('Backup criado. Guarde o arquivo no Google Drive, no iCloud ou no app Arquivos.')
        p.onClose()
      }}>{busy ? 'Criando...' : 'Salvar arquivo'}</Btn></>}>
      <Field label="Senha (opcional, mínimo 4 caracteres)" type="password" value={pass} onInput={setPass} />
      <Hint>Com senha, o arquivo fica criptografado (AES-256). Sem a senha, ninguém abre, nem você: anote-a.</Hint>
      <div class="panel-note small">
        <b>Guardar no Google Drive</b>
        <div>📱 iPhone: no menu que abrir, toque em <b>Drive</b> (com o app Google Drive instalado) ou em <b>Salvar em Arquivos → Google Drive</b>.</div>
        <div>💻 Computador: o arquivo vai para Downloads. Arraste para <b>drive.google.com</b>.</div>
        <div class="muted">Leva tudo: progresso, foto do perfil e fotos dos pets.</div>
      </div>
    </Dialog>
  )
}

export function RestoreDialog(p: { text: string; onClose: () => void }) {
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

/** Acessibilidade: texto maior, contraste, menos animação, toque maior, daltonismo, espaçamento e avisos. */
function A11yPanel() {
  const d = useGame()
  const a = d.settings.a11y
  const set = (patch: Partial<typeof a>) => G.setA11y({ ...a, ...patch })
  const changed = JSON.stringify(a) !== JSON.stringify(defaultA11y())
  return (
    <Panel title="ACESSIBILIDADE" accent="var(--green)">
      <div class="bold">Tamanho do texto</div>
      <Chips>{FONT_SCALES.map(([v, label]) => <Chip label={`${label} (${Math.round(v * 100)}%)`} on={Math.abs(a.fontScale - v) < 0.01} color="var(--green)" onClick={() => set({ fontScale: v })} />)}</Chips>
      <div style={{ fontSize: '15px' }}>Aa  Exemplo de texto do Sistema</div>
      <SwitchRow title="Texto em negrito" subtitle="Letras mais grossas, mais fáceis de ler." on={a.bold} onChange={v => set({ bold: v })} />
      <SwitchRow title="Alto contraste" subtitle="Texto branco, contornos fortes e sem brilho atrás das letras." on={a.highContrast} onChange={v => set({ highContrast: v })} />
      <SwitchRow title="Cores para daltonismo" subtitle="Bom = azul, atenção = amarelo, ruim = laranja-avermelhado. Opções marcadas ganham ✓." on={a.colorBlind} onChange={v => set({ colorBlind: v })} />
      <SwitchRow title="Botões maiores" subtitle="Botões e opções mais altos, para tocar sem errar (tremor, dedos grandes, pressa)." on={a.largeTouch} onChange={v => set({ largeTouch: v })} />
      <SwitchRow title="Mais espaço entre letras e linhas" subtitle="Ajuda quem tem dislexia ou baixa visão." on={a.wideSpacing} onChange={v => set({ wideSpacing: v })} />
      <SwitchRow title="Reduzir animações" subtitle="Abertura quase instantânea, sem piscar nem pulsar (enjoo, epilepsia fotossensível, foco)." on={a.reduceMotion} onChange={v => set({ reduceMotion: v })} />
      <SwitchRow title="Avisos ficam mais tempo" subtitle="As mensagens do Sistema ficam 6 segundos na tela." on={a.longNotices} onChange={v => set({ longNotices: v })} />
      <Hint>Também funciona com o VoiceOver do iPhone e com o zoom do navegador (Ctrl + no computador). No computador dá para usar tudo pelo teclado (Tab e Enter).</Hint>
      {changed && <Btn full sm color="var(--muted)" onClick={() => G.setA11y(defaultA11y())}>Voltar ao padrão</Btn>}
    </Panel>
  )
}
