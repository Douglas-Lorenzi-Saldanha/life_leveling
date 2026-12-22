import { SysIcon } from './components'
// Foto do jogador: tirar ou escolher, com filtros de estilo (tudo no próprio aparelho).
import { useState } from 'preact/hooks'
import { avatarChanged, notify } from '../game/game'
import { getAvatar, getAvatarOriginal, setAvatar } from '../game/storage'
import { Btn, Dialog, Hint } from './components'

export type PhotoStyle = 'ORIGINAL' | 'ANIME' | 'SISTEMA' | 'MONARCA' | 'MANGA'
export const STYLES: [PhotoStyle, string, string][] = [
  ['ORIGINAL', 'Original', 'Sem filtro'],
  ['ANIME', 'Anime', 'Cores chapadas e contorno'],
  ['SISTEMA', 'Sistema', 'Azul brilhante do Sistema'],
  ['MONARCA', 'Monarca', 'Sombras roxas'],
  ['MANGA', 'Mangá', 'Preto e branco com retícula']
]

const SIZE = 512

function loadImage(src: string): Promise<HTMLImageElement> {
  return new Promise((res, rej) => { const i = new Image(); i.onload = () => res(i); i.onerror = rej; i.src = src })
}

/** Recorta em quadrado (centro) e reduz para 512 px. */
export async function squareFromFile(file: File): Promise<string> {
  const url = URL.createObjectURL(file)
  try {
    const img = await loadImage(url)
    const s = Math.min(img.naturalWidth, img.naturalHeight)
    const c = document.createElement('canvas')
    c.width = c.height = SIZE
    c.getContext('2d')!.drawImage(img, (img.naturalWidth - s) / 2, (img.naturalHeight - s) / 2, s, s, 0, 0, SIZE, SIZE)
    return c.toDataURL('image/jpeg', 0.88)
  } finally {
    URL.revokeObjectURL(url)
  }
}

export async function applyStyle(src: string, style: PhotoStyle): Promise<string> {
  if (style === 'ORIGINAL') return src
  const img = await loadImage(src)
  const c = document.createElement('canvas')
  c.width = c.height = SIZE
  const g = c.getContext('2d')!
  g.drawImage(img, 0, 0, SIZE, SIZE)
  const im = g.getImageData(0, 0, SIZE, SIZE)
  const p = im.data
  const n = SIZE * SIZE
  const lum = new Float32Array(n)
  for (let i = 0; i < n; i++) lum[i] = 0.299 * p[i * 4] + 0.587 * p[i * 4 + 1] + 0.114 * p[i * 4 + 2]
  // contornos (Sobel) num desfoque leve
  const blur = new Float32Array(n)
  for (let y = 1; y < SIZE - 1; y++) for (let x = 1; x < SIZE - 1; x++) {
    let s = 0
    for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) s += lum[(y + dy) * SIZE + x + dx]
    blur[y * SIZE + x] = s / 9
  }
  const edge = new Float32Array(n)
  for (let y = 1; y < SIZE - 1; y++) for (let x = 1; x < SIZE - 1; x++) {
    const i = y * SIZE + x
    const gx = -blur[i - SIZE - 1] - 2 * blur[i - 1] - blur[i + SIZE - 1] + blur[i - SIZE + 1] + 2 * blur[i + 1] + blur[i + SIZE + 1]
    const gy = -blur[i - SIZE - 1] - 2 * blur[i - SIZE] - blur[i - SIZE + 1] + blur[i + SIZE - 1] + 2 * blur[i + SIZE] + blur[i + SIZE + 1]
    edge[i] = Math.sqrt(gx * gx + gy * gy)
  }
  const duo = (dark: number[], light: number[], i: number, t: number) => {
    p[i * 4] = dark[0] + (light[0] - dark[0]) * t
    p[i * 4 + 1] = dark[1] + (light[1] - dark[1]) * t
    p[i * 4 + 2] = dark[2] + (light[2] - dark[2]) * t
  }
  for (let i = 0; i < n; i++) {
    const e = edge[i]
    const L = lum[i] / 255
    if (style === 'ANIME') {
      const q = (v: number) => Math.round(v / 255 * 5) / 5 * 255
      const avg = (p[i * 4] + p[i * 4 + 1] + p[i * 4 + 2]) / 3
      for (let k = 0; k < 3; k++) p[i * 4 + k] = Math.min(255, Math.max(0, q(avg + (p[i * 4 + k] - avg) * 1.35)))
      if (e > 70) for (let k = 0; k < 3; k++) p[i * 4 + k] *= 0.18
    } else if (style === 'SISTEMA') {
      duo([4, 10, 28], [120, 220, 255], i, Math.pow(L, 0.9))
      if (e > 60) { p[i * 4] = 180; p[i * 4 + 1] = 240; p[i * 4 + 2] = 255 }
    } else if (style === 'MONARCA') {
      duo([6, 2, 12], [190, 140, 255], i, Math.pow(L, 1.15))
      if (e > 80) for (let k = 0; k < 3; k++) p[i * 4 + k] *= 0.3
    } else if (style === 'MANGA') {
      const x = i % SIZE, y = (i / SIZE) | 0
      const cell = 6
      const cx = (x % cell) - cell / 2 + 0.5, cy = (y % cell) - cell / 2 + 0.5
      const r = Math.sqrt(cx * cx + cy * cy) / (cell * 0.72)
      let v = L > 0.72 ? 255 : L < 0.25 ? 0 : (r < (1 - L) ? 0 : 255)
      if (e > 65) v = 0
      p[i * 4] = p[i * 4 + 1] = p[i * 4 + 2] = v
    }
  }
  g.putImageData(im, 0, 0)
  return c.toDataURL('image/jpeg', 0.88)
}

export function AvatarImg(p: { version: number; size?: number }) {
  const src = getAvatar()
  const st = p.size ? { width: `${p.size}px`, height: `${p.size}px` } : undefined
  return <div class="avatar" style={st} data-v={p.version}>{src ? <img src={src} alt="Foto do jogador" /> : <SysIcon name="status" size={56} color="var(--muted)" glow="var(--blue)" />}</div>
}

/** Menu da foto: tirar/escolher, estilo, remover. */
export function AvatarDialog(p: { onClose: () => void }) {
  const [busy, setBusy] = useState(false)
  const [styling, setStyling] = useState(false)
  const has = !!getAvatar()

  async function pick(e: Event) {
    const f = (e.target as HTMLInputElement).files?.[0]
    if (!f) return
    setBusy(true)
    try {
      const sq = await squareFromFile(f)
      setAvatar(sq, sq)
      avatarChanged()
      notify('Foto atualizada.')
      setStyling(true)
    } catch {
      notify('Não consegui abrir essa imagem.')
    } finally {
      setBusy(false)
    }
  }

  if (styling) return <StyleDialog onClose={p.onClose} />
  return (
    <Dialog title="Foto do Jogador" onClose={p.onClose}>
      <label class="btn full" style={{ display: 'block', textAlign: 'center', marginBottom: '8px' }}>
        {busy ? 'Processando...' : '📷 Tirar ou escolher foto'}
        <input type="file" accept="image/*" style={{ display: 'none' }} onChange={pick} />
      </label>
      {has && <Btn full color="var(--purple)" onClick={() => setStyling(true)}>✨ Aplicar estilo</Btn>}
      {has && <div class="gap" />}
      {has && <Btn full color="var(--red)" onClick={() => { setAvatar(null, null); avatarChanged(); p.onClose() }}>Remover foto</Btn>}
      <Hint>A foto fica só neste aparelho. Ela não entra no backup.</Hint>
    </Dialog>
  )
}

function StyleDialog(p: { onClose: () => void }) {
  const original = getAvatarOriginal() ?? getAvatar()
  const [preview, setPreview] = useState<string | null>(getAvatar())
  const [style, setStyle] = useState<PhotoStyle>('ORIGINAL')
  const [busy, setBusy] = useState(false)
  if (!original) return null
  return (
    <Dialog title="Estilo da foto" onClose={p.onClose}
      actions={<>
        <Btn color="var(--muted)" onClick={p.onClose}>Cancelar</Btn>
        <Btn solid disabled={busy || !preview} onClick={() => { setAvatar(preview!); avatarChanged(); p.onClose() }}>Usar</Btn>
      </>}>
      <div class="row" style={{ justifyContent: 'center' }}>
        <div class="avatar" style={{ width: '180px', height: '180px' }}>{preview && <img src={preview} alt="Prévia" />}</div>
      </div>
      <div class="chips" style={{ justifyContent: 'center', marginTop: '10px' }}>
        {STYLES.map(([k, label]) => (
          <button type="button" class={`chip${style === k ? ' on' : ''}`} onClick={async () => {
            setStyle(k); setBusy(true)
            setPreview(await applyStyle(original, k)); setBusy(false)
          }}>{label}</button>
        ))}
      </div>
      <Hint>{busy ? 'Aplicando...' : STYLES.find(s => s[0] === style)?.[2]}</Hint>
    </Dialog>
  )
}
