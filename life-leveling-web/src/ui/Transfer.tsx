// Levar o progresso entre aparelhos por QR code (celular ↔ computador), sem internet.
import { useEffect, useMemo, useRef, useState } from 'preact/hooks'
import qrcode from 'qrcode-generator'
import jsQR from 'jsqr'
import * as G from '../game/game'
import { exportJson, importJson, smallAvatar } from '../game/storage'
import { cleanCode, decodeTransfer, encodeTransfer, parseFrame, type Frame } from '../game/transfer'
import { Bar, Btn, Confirm, Dialog, Field, Hint } from './components'
import { play } from './sfx'

export const WEB_APP_URL = 'douglas-lorenzi-saldanha.github.io/life_leveling'

/** Desenha um QR code como SVG (preto no branco, com margem). */
function Qr(p: { text: string }) {
  const path = useMemo(() => {
    const q = qrcode(0, 'L')
    q.addData(p.text, 'Byte')
    q.make()
    const n = q.getModuleCount()
    let d = ''
    for (let r = 0; r < n; r++) for (let c = 0; c < n; c++) if (q.isDark(r, c)) d += `M${c + 2} ${r + 2}h1v1h-1z`
    return { d, size: n + 4 }
  }, [p.text])
  return (
    <svg viewBox={`0 0 ${path.size} ${path.size}`} shape-rendering="crispEdges" role="img" aria-label="QR code"
      style={{ width: '100%', maxWidth: '420px', display: 'block', margin: '0 auto', background: '#fff' }}>
      <path d={path.d} fill="#000" />
    </svg>
  )
}

/** Enviar: mostra os QR codes passando em sequência e o código de 6 letras. */
export function SendTransferDialog(p: { onClose: () => void }) {
  const [session, setSession] = useState<{ code: string; frames: string[] } | null>(null)
  const [i, setI] = useState(0)
  const [slow, setSlow] = useState(false)
  useEffect(() => { smallAvatar().then(a => encodeTransfer(exportJson(a, false))).then(setSession) }, [])
  useEffect(() => {
    if (!session) return
    const t = setInterval(() => setI(x => (x + 1) % session.frames.length), slow ? 900 : 450)
    return () => clearInterval(t)
  }, [session, slow])
  // tela acesa enquanto mostra os QR codes (quando o navegador permite)
  useEffect(() => {
    let lock: { release: () => Promise<void> } | null = null
    const nav = navigator as unknown as { wakeLock?: { request: (t: string) => Promise<{ release: () => Promise<void> }> } }
    nav.wakeLock?.request('screen').then(l => { lock = l }).catch(() => {})
    return () => { lock?.release().catch(() => {}) }
  }, [])
  return (
    <Dialog title="Enviar progresso por QR code" onClose={p.onClose} actions={<Btn color="var(--muted)" onClick={p.onClose}>Fechar</Btn>}>
      {!session ? <div class="muted">Preparando os QR codes...</div> : <>
        <div class="small">1. No outro aparelho, abra <b class="gold">{WEB_APP_URL}</b></div>
        <div class="small">2. Lá, vá em Mais → Configurações → <b>Receber por QR code</b> e aponte a câmera para esta tela.</div>
        <div class="gap" />
        <Qr text={session.frames[i]} />
        <div class="tiny muted center">QR {i + 1} de {session.frames.length} · passam sozinhos</div>
        <div class="small" style={{ marginTop: '8px' }}>3. Digite este código no outro aparelho:</div>
        <div class="gold center mono" style={{ fontSize: '36px', fontWeight: 900, letterSpacing: '6px' }}>{session.code.substring(0, 3)} {session.code.substring(3)}</div>
        <Btn full sm color="var(--muted)" onClick={() => setSlow(!slow)}>{slow ? 'Passar mais rápido' : 'A câmera não está lendo? Passar mais devagar'}</Btn>
        <Hint>Os dados vão criptografados dentro dos QR codes e só abrem com o código acima. Nada passa pela internet. No outro aparelho, o progresso de lá é substituído por este.</Hint>
      </>}
    </Dialog>
  )
}

/** Receber: lê os QR codes com a câmera (do celular ou a webcam do computador). */
export function ReceiveTransferDialog(p: { onClose: () => void; fresh?: boolean }) {
  const video = useRef<HTMLVideoElement>(null)
  const [frames, setFrames] = useState<Map<number, Frame>>(new Map())
  const [total, setTotal] = useState(0)
  const [error, setError] = useState('')
  const [code, setCode] = useState('')
  const [busy, setBusy] = useState(false)
  const [ready, setReady] = useState<string | null>(null)
  const got = useRef<{ sid: string; map: Map<number, Frame> }>({ sid: '', map: new Map() })
  const done = total > 0 && frames.size === total

  useEffect(() => {
    if (done) return
    let stream: MediaStream | null = null
    let raf = 0
    let stop = false
    const canvas = document.createElement('canvas')
    const ctx = canvas.getContext('2d', { willReadFrequently: true })!
    navigator.mediaDevices?.getUserMedia({ video: { facingMode: 'environment', width: { ideal: 1280 }, height: { ideal: 720 } }, audio: false })
      .then(s => {
        if (stop) { s.getTracks().forEach(t => t.stop()); return }
        stream = s
        const v = video.current!
        v.srcObject = s
        v.play().catch(() => {})
        const scan = () => {
          if (stop) return
          if (v.readyState >= 2 && v.videoWidth) {
            const w = Math.min(800, v.videoWidth), h = Math.round(v.videoHeight * w / v.videoWidth)
            canvas.width = w; canvas.height = h
            ctx.drawImage(v, 0, 0, w, h)
            const r = jsQR(ctx.getImageData(0, 0, w, h).data, w, h, { inversionAttempts: 'dontInvert' })
            const f = r ? parseFrame(r.data) : null
            if (f) {
              const g = got.current
              if (g.sid !== f.sid) { g.sid = f.sid; g.map = new Map() }
              if (!g.map.has(f.index)) {
                g.map.set(f.index, f)
                play('check', 0.3)
                setFrames(new Map(g.map))
                setTotal(f.total)
              }
            }
          }
          raf = requestAnimationFrame(scan)
        }
        scan()
      })
      .catch(() => setError('Não consegui abrir a câmera. Permita o acesso à câmera para este site e tente de novo.'))
    if (!navigator.mediaDevices) setError('Este navegador não deixa usar a câmera aqui. Use o arquivo de backup.')
    return () => { stop = true; cancelAnimationFrame(raf); stream?.getTracks().forEach(t => t.stop()) }
  }, [done])

  async function open() {
    setBusy(true)
    const text = await decodeTransfer([...frames.values()], cleanCode(code))
    setBusy(false)
    if (!text) { G.notify('Código errado. Confira as 6 letras e números na tela do outro aparelho.'); return }
    // aparelho novo (boas-vindas): não há o que perder, recebe direto
    if (p.fresh) { if (importJson(text)) G.notify('Bem-vindo de volta, Jogador! Progresso recebido.'); else G.notify('Os dados recebidos não são um backup válido.'); return }
    setReady(text)
  }

  return (
    <Dialog title="Receber progresso por QR code" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn>{done && <Btn solid disabled={busy || cleanCode(code).length < 6} onClick={open}>{busy ? 'Abrindo...' : 'Receber'}</Btn>}</>}>
      {!done && <>
        <div class="small">No outro aparelho: Configurações → <b>Levar para o computador (QR code)</b>. Aponte a câmera para os QR codes que vão passando.</div>
        <div class="gap" />
        <video ref={video} playsInline muted style={{ width: '100%', borderRadius: '6px', background: '#000', aspectRatio: '4 / 3', objectFit: 'cover' }} />
        {error && <div class="red small">{error}</div>}
      </>}
      <div class="small" style={{ marginTop: '6px' }}>{total ? `Lidos ${frames.size} de ${total}` : 'Procurando o primeiro QR code...'}</div>
      <Bar value={total ? frames.size / total : 0} color={done ? 'var(--green)' : 'var(--blue)'} />
      {done && <>
        <div class="green small bold">Todos os QR codes lidos ✓</div>
        <Field label="Código de 6 letras/números (aparece no outro aparelho)" value={code} onInput={v => setCode(cleanCode(v))} />
      </>}
      <Hint>Os dados chegam criptografados e só abrem com o código. Receber substitui o progresso deste aparelho.</Hint>
      {ready && <Confirm title="Substituir o progresso deste aparelho?" text="Tudo o que está aqui será trocado pelo progresso recebido. Se quiser guardar o daqui, faça um backup antes."
        okLabel="Substituir" danger onClose={() => setReady(null)}
        onOk={() => { if (importJson(ready)) { G.notify('Progresso recebido! O Sistema foi sincronizado.'); p.onClose() } else G.notify('Os dados recebidos não são um backup válido.'); setReady(null) }} />}
    </Dialog>
  )
}
