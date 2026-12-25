// Salvamento no aparelho (localStorage) e backup.
// O backup tem o MESMO formato do Android, inclusive o com senha (AES-256-GCM + PBKDF2),
// então dá para levar o progresso de um aparelho para o outro.
import type { Archive, GameData } from './models'
import { S, hooks, migrate, mergeArchive, notify, splitForArchive, tick, update, withArchive } from './game'
import { normalize, newGameData } from './defaults'
import { todayIso } from './dates'
import { mealD, txD } from './defaults'

const KEY = 'll_game_data'
const ARCHIVE = 'll_arquivo'

let saveTimer: ReturnType<typeof setTimeout> | null = null
let pending: GameData | null = null

function write(d: GameData) {
  try {
    localStorage.setItem(KEY, JSON.stringify(d))
  } catch {
    notify('⚠ Não foi possível salvar: o armazenamento do aparelho está cheio. Faça um backup.')
  }
}

/** Grava agora (ao sair do app). */
export function flush() {
  if (saveTimer) { clearTimeout(saveTimer); saveTimer = null }
  if (pending) { write(pending); pending = null }
}

function scheduleSave(d: GameData) {
  pending = d
  if (saveTimer) clearTimeout(saveTimer)
  saveTimer = setTimeout(flush, 300)
}

export function readArchive(): Archive {
  try {
    const raw = localStorage.getItem(ARCHIVE)
    if (!raw) return { transactions: [], meals: [] }
    const a = JSON.parse(raw)
    return {
      transactions: Array.isArray(a.transactions) ? a.transactions.map((t: object) => ({ ...txD, ...t })) : [],
      meals: Array.isArray(a.meals) ? a.meals.map((m: object) => ({ ...mealD, ...m })) : []
    }
  } catch {
    return { transactions: [], meals: [] }
  }
}

/** Move os registros antigos para o arquivo histórico (grava o arquivo antes de tirar do principal). */
function archiveOld(d: GameData): GameData {
  const [kept, old] = splitForArchive(d, todayIso())
  if (old.transactions.length === 0 && old.meals.length === 0) return d
  const merged = mergeArchive(readArchive(), old)
  try {
    localStorage.setItem(ARCHIVE, JSON.stringify(merged))
  } catch {
    return d
  }
  return { ...kept, archivedTx: merged.transactions.length, archivedMeals: merged.meals.length }
}

export function init() {
  if (S.initialized) return
  // Pede ao navegador para não apagar os dados sozinho quando o espaço estiver acabando.
  try { navigator.storage?.persist?.().catch(() => {}) } catch { /* navegador antigo */ }
  let raw: string | null = null
  try { raw = localStorage.getItem(KEY) } catch { /* modo privado */ }
  let decoded: GameData | null = null
  if (raw) {
    try { decoded = normalize(JSON.parse(raw)) } catch { decoded = null }
    if (!decoded) {
      // Nunca apagar o progresso: guarda o texto original antes de começar do zero.
      try { localStorage.setItem(`backup_ilegivel_${Date.now()}`, raw) } catch { /* sem espaço */ }
    }
  }
  S.data = archiveOld(migrate(decoded ?? newGameData()))
  write(S.data)
  S.initialized = true
  hooks.save = scheduleSave
  // Pede ao iPhone para não apagar os dados do app por falta de espaço.
  try { navigator.storage?.persist?.() } catch { /* opcional */ }
  tick()
}

// ------------------------------------------------------------------ backup

const MARK = 'lifeLevelingBackup'
const ITERATIONS = 120_000

/** Backup com a foto de perfil junto (campo "avatar", data URL — o mesmo formato do Android). null = sem foto. */
export function exportJson(avatar: string | null = getAvatar(), withPetPhotos = true): string {
  const obj: Record<string, unknown> = { ...withArchive(S.data, readArchive()) }
  if (avatar) obj.avatar = avatar
  // fotos dos pets (no backup completo; no QR code ficam de fora)
  if (withPetPhotos) {
    const photos: Record<string, string> = {}
    for (const p of S.data.pets) { try { const u = localStorage.getItem(`ll_pet_${p.id}`); if (u) photos[p.id] = u } catch { /* nada */ } }
    if (Object.keys(photos).length) obj.petPhotos = photos
  }
  return JSON.stringify(obj)
}

/** Foto reduzida (para caber em poucos QR codes). */
export async function smallAvatar(maxSide = 160): Promise<string | null> {
  const src = getAvatar()
  if (!src) return null
  try {
    const img = new Image()
    img.src = src
    await img.decode()
    const k = Math.min(1, maxSide / Math.max(img.width, img.height))
    const c = document.createElement('canvas')
    c.width = Math.round(img.width * k); c.height = Math.round(img.height * k)
    c.getContext('2d')!.drawImage(img, 0, 0, c.width, c.height)
    return c.toDataURL('image/jpeg', 0.7)
  } catch {
    return null
  }
}

const b64 = (bytes: Uint8Array) => btoa(String.fromCharCode(...bytes))
const unb64 = (s: string) => Uint8Array.from(atob(s), c => c.charCodeAt(0))

async function deriveKey(password: string, salt: Uint8Array): Promise<CryptoKey> {
  const base = await crypto.subtle.importKey('raw', new TextEncoder().encode(password), 'PBKDF2', false, ['deriveKey'])
  return crypto.subtle.deriveKey(
    { name: 'PBKDF2', salt: salt as BufferSource, iterations: ITERATIONS, hash: 'SHA-256' },
    base, { name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']
  )
}

export async function encrypt(plain: string, password: string): Promise<string> {
  const salt = crypto.getRandomValues(new Uint8Array(16))
  const iv = crypto.getRandomValues(new Uint8Array(12))
  const key = await deriveKey(password, salt)
  const data = new Uint8Array(await crypto.subtle.encrypt({ name: 'AES-GCM', iv: iv as BufferSource }, key, new TextEncoder().encode(plain)))
  return JSON.stringify({ [MARK]: 2, salt: b64(salt), iv: b64(iv), data: b64(data) })
}

/** Devolve o texto original, ou null se a senha estiver errada. */
export async function decrypt(text: string, password: string): Promise<string | null> {
  try {
    const o = JSON.parse(text)
    const key = await deriveKey(password, unb64(o.salt))
    const plain = await crypto.subtle.decrypt({ name: 'AES-GCM', iv: unb64(o.iv) as BufferSource }, key, unb64(o.data) as BufferSource)
    return new TextDecoder().decode(plain)
  } catch {
    return null
  }
}

export function isEncrypted(text: string): boolean {
  try { return MARK in JSON.parse(text) } catch { return false }
}

export function importJson(raw: string, silent = false): boolean {
  let parsed: GameData
  try {
    const j = JSON.parse(raw.trim())
    if (typeof j !== 'object' || j === null || !('player' in j)) return false
    parsed = normalize(j)
    // foto de perfil que veio no backup (do Android, iPhone ou computador)
    if (typeof j.avatar === 'string' && j.avatar.startsWith('data:image')) setAvatar(j.avatar, null)
    if (typeof j.petPhotos === 'object' && j.petPhotos !== null) {
      for (const [id, url] of Object.entries(j.petPhotos as Record<string, unknown>)) {
        if (typeof url === 'string' && url.startsWith('data:image')) { try { localStorage.setItem(`ll_pet_${id}`, url) } catch { /* sem espaço */ } }
      }
    }
  } catch {
    return false
  }
  try { localStorage.removeItem(ARCHIVE) } catch { /* nada */ }
  update(() => archiveOld(migrate({ ...parsed, settings: { ...parsed.settings, onboarded: true }, archivedTx: 0, archivedMeals: 0, timer: { ...parsed.timer, phase: 'PARADO', endAt: 0, paused: false } })))
  if (!silent) notify('Backup restaurado.')
  return true
}

export function resetStorage() {
  try { localStorage.removeItem(ARCHIVE) } catch { /* nada */ }
}

export const archivedTransactions = () => readArchive().transactions

// ---- foto de perfil (fica só no aparelho)

const AVATAR = 'll_avatar'
const AVATAR_ORIG = 'll_avatar_original'
export const getAvatar = () => { try { return localStorage.getItem(AVATAR) } catch { return null } }
export const getAvatarOriginal = () => { try { return localStorage.getItem(AVATAR_ORIG) } catch { return null } }
export function setAvatar(dataUrl: string | null, original?: string | null) {
  try {
    if (dataUrl) localStorage.setItem(AVATAR, dataUrl); else localStorage.removeItem(AVATAR)
    if (original !== undefined) { if (original) localStorage.setItem(AVATAR_ORIG, original); else localStorage.removeItem(AVATAR_ORIG) }
  } catch {
    notify('⚠ Não coube a foto no armazenamento do aparelho.')
  }
}
