// Foto pela câmera ou galeria, com os mesmos estilos da foto do Jogador (usado pelos Pets).
import { useState } from 'preact/hooks'
import { notify } from '../game/game'
import { STYLES, applyStyle, squareFromFile, type PhotoStyle } from './Avatar'
import { Btn, Dialog, Hint, SysIcon } from './components'

export function PhotoFrame(p: { photo: string | null; icon: string; color: string; size: number; onClick?: () => void; alt: string }) {
  const inner = (
    <>
      {p.photo ? <img src={p.photo} alt={p.alt} /> : <SysIcon name={p.icon} size={Math.round(p.size / 2)} color="var(--muted)" glow={p.color} />}
      {p.onClick && <span class="photo-badge" style={{ borderColor: p.color }}><SysIcon name="camera" size={15} color={p.color} /></span>}
    </>
  )
  const style = { width: `${p.size}px`, height: `${p.size}px`, borderColor: p.color }
  return p.onClick
    ? <button type="button" class="photo-frame" style={style} aria-label={`Trocar foto: ${p.alt}`} onClick={p.onClick}>{inner}</button>
    : <div class="photo-frame" style={style}>{inner}</div>
}

/** Quadro de foto com Tirar foto / Galeria / Estilo / Remover. */
export function PhotoEditor(p: { photo: string | null; original: string | null; icon: string; color: string; alt: string; onChange: (photo: string | null, original: string | null) => void }) {
  const [styling, setStyling] = useState(false)
  const [busy, setBusy] = useState(false)
  async function pick(e: Event) {
    const input = e.target as HTMLInputElement
    const f = input.files?.[0]
    input.value = ''
    if (!f) return
    setBusy(true)
    try { const sq = await squareFromFile(f); p.onChange(sq, sq); setStyling(true) } catch { notify('Não consegui carregar essa imagem.') } finally { setBusy(false) }
  }
  return (
    <div>
      <div class="row" style={{ justifyContent: 'center' }}><PhotoFrame photo={p.photo} icon={p.icon} color={p.color} size={120} alt={p.alt} /></div>
      <div class="row" style={{ gap: '8px', marginTop: '8px' }}>
        <label class="btn solid grow" style={{ textAlign: 'center', color: p.color, borderColor: p.color }}>
          {busy ? 'Abrindo...' : '📷 Tirar foto'}
          <input type="file" accept="image/*" capture="environment" style={{ display: 'none' }} onChange={pick} />
        </label>
        <label class="btn grow" style={{ textAlign: 'center', color: p.color, borderColor: p.color }}>
          🖼 Galeria
          <input type="file" accept="image/*" style={{ display: 'none' }} onChange={pick} />
        </label>
      </div>
      {p.photo && (
        <div class="row" style={{ gap: '8px', marginTop: '6px' }}>
          <div class="grow"><Btn full color="var(--purple)" onClick={() => setStyling(true)}>✨ Estilo</Btn></div>
          <div class="grow"><Btn full color="var(--red)" onClick={() => p.onChange(null, null)}>Remover</Btn></div>
        </div>
      )}
      {styling && (p.original ?? p.photo) && <StyleDialog source={(p.original ?? p.photo)!} color={p.color} onClose={() => setStyling(false)} onUse={s => p.onChange(s, p.original ?? p.photo)} />}
    </div>
  )
}

function StyleDialog(p: { source: string; color: string; onClose: () => void; onUse: (s: string) => void }) {
  const [preview, setPreview] = useState(p.source)
  const [style, setStyle] = useState<PhotoStyle>('ORIGINAL')
  const [busy, setBusy] = useState(false)
  return (
    <Dialog title="Estilo da foto" onClose={p.onClose}
      actions={<><Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn><Btn solid color={p.color} disabled={busy} onClick={() => { p.onUse(preview); p.onClose() }}>Usar</Btn></>}>
      <div class="row" style={{ justifyContent: 'center' }}><PhotoFrame photo={preview} icon="camera" color={p.color} size={200} alt="Prévia" /></div>
      <div class="chips" style={{ justifyContent: 'center', marginTop: '10px' }}>
        {STYLES.map(([k, label]) => (
          <button type="button" class={`chip${style === k ? ' on' : ''}`} onClick={async () => {
            if (busy) return
            setStyle(k); setBusy(true)
            try { setPreview(await applyStyle(p.source, k)) } catch { notify('Não consegui aplicar esse estilo.') }
            setBusy(false)
          }}>{label}</button>
        ))}
      </div>
      <Hint>{busy ? 'Aplicando...' : STYLES.find(s => s[0] === style)?.[2]}</Hint>
    </Dialog>
  )
}
