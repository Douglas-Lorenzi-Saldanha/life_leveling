// Transferência do progresso por QR code, sem internet e sem servidor. Mesmo formato do Android (Transfer.kt):
// backup → deflate (raw) → AES-256-GCM com chave PBKDF2(código de 6 letras) → sal(16)+iv(12)+dados → base64
// dividido em vários QR codes: LLT1:<sessão>:<parte>:<total>:<pedaço>
export const PREFIX = 'LLT1'
export const CHUNK = 380
const ITERATIONS = 120_000
const ALPHABET = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'

export interface Frame { sid: string; index: number; total: number; data: string }

export function newCode(): string {
  const r = crypto.getRandomValues(new Uint8Array(6))
  return [...r].map(v => ALPHABET[v % ALPHABET.length]).join('')
}

/** Normaliza o que a pessoa digitou: sem espaços, maiúsculas. */
export const cleanCode = (s: string) => s.toUpperCase().replace(/[^A-Z0-9]/g, '').substring(0, 6)

export function parseFrame(text: string): Frame | null {
  const p = text.split(':')
  if (p.length < 5 || p[0] !== PREFIX) return null
  const index = Number(p[2]), total = Number(p[3])
  if (!Number.isInteger(index) || !Number.isInteger(total) || index < 1 || index > total || total > 2000) return null
  return { sid: p[1], index, total, data: p.slice(4).join(':') }
}

async function pipe(bytes: Uint8Array, stream: CompressionStream | DecompressionStream): Promise<Uint8Array> {
  const out = new Blob([bytes as BlobPart]).stream().pipeThrough(stream)
  return new Uint8Array(await new Response(out).arrayBuffer())
}

async function key(code: string, salt: Uint8Array): Promise<CryptoKey> {
  const base = await crypto.subtle.importKey('raw', new TextEncoder().encode(code.toUpperCase()), 'PBKDF2', false, ['deriveKey'])
  return crypto.subtle.deriveKey({ name: 'PBKDF2', salt: salt as BufferSource, iterations: ITERATIONS, hash: 'SHA-256' },
    base, { name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt'])
}

const toB64 = (b: Uint8Array) => { let s = ''; for (let i = 0; i < b.length; i += 0x8000) s += String.fromCharCode(...b.subarray(i, i + 0x8000)); return btoa(s) }
const fromB64 = (s: string) => Uint8Array.from(atob(s), c => c.charCodeAt(0))

export async function encodeTransfer(json: string, code = newCode()): Promise<{ code: string; frames: string[] }> {
  const salt = crypto.getRandomValues(new Uint8Array(16))
  const iv = crypto.getRandomValues(new Uint8Array(12))
  const packed = await pipe(new TextEncoder().encode(json), new CompressionStream('deflate-raw'))
  const enc = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv: iv as BufferSource }, await key(code, salt), packed as BufferSource))
  const all = new Uint8Array(28 + enc.length)
  all.set(salt, 0); all.set(iv, 16); all.set(enc, 28)
  const b64 = toB64(all)
  const parts: string[] = []
  for (let i = 0; i < b64.length; i += CHUNK) parts.push(b64.substring(i, i + CHUNK))
  const sid = [...crypto.getRandomValues(new Uint8Array(2))].map(v => v.toString(16).padStart(2, '0')).join('')
  return { code, frames: parts.map((p, i) => `${PREFIX}:${sid}:${i + 1}:${parts.length}:${p}`) }
}

/** Junta as partes e abre com o código. null = falta parte ou código errado. */
export async function decodeTransfer(frames: Frame[], code: string): Promise<string | null> {
  try {
    if (frames.length === 0) return null
    const { sid, total } = frames[0]
    const map = new Map(frames.filter(f => f.sid === sid).map(f => [f.index, f.data]))
    for (let i = 1; i <= total; i++) if (!map.has(i)) return null
    const all = fromB64(Array.from({ length: total }, (_, i) => map.get(i + 1)).join(''))
    const plain = await crypto.subtle.decrypt({ name: 'AES-GCM', iv: all.subarray(16, 28) as BufferSource }, await key(code, all.subarray(0, 16)), all.subarray(28) as BufferSource)
    return new TextDecoder().decode(await pipe(new Uint8Array(plain), new DecompressionStream('deflate-raw')))
  } catch {
    return null
  }
}
