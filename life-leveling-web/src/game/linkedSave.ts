// Save ligado a um arquivo (ex.: dentro da pasta do Google Drive para computador). O app lê o arquivo ao abrir
// e grava nele quando algo muda; o Google Drive para computador sobe o arquivo para a nuvem.
// Funciona no Chrome e no Edge do computador (File System Access API). No iPhone/Safari não existe.
// Regras iguais às do Android (LinkedSave.kt).
import { S, notify, subscribe } from './game'
import { exportJson, importJson } from './storage'

type Handle = FileSystemFileHandle & {
  queryPermission?: (o: { mode: 'readwrite' }) => Promise<PermissionState>
  requestPermission?: (o: { mode: 'readwrite' }) => Promise<PermissionState>
}
interface Meta { name: string; syncedAt: number; localAt: number; hash: string }
export interface FileInfo { text: string; savedAt: number; by: string; name: string; level: number }

const META = 'll_linked_meta'
const PREV = 'll_linked_prev'
const WRITE_DELAY = 20_000
const w = window as unknown as {
  showSaveFilePicker?: (o: unknown) => Promise<Handle>
  showOpenFilePicker?: (o: unknown) => Promise<Handle[]>
}

/** O navegador deixa ligar um arquivo? (Chrome/Edge no computador) */
export const linkSupported = () => typeof w.showSaveFilePicker === 'function' && typeof w.showOpenFilePicker === 'function' && typeof indexedDB !== 'undefined'

let handle: Handle | null = null
let timer: ReturnType<typeof setTimeout> | null = null
let suppress = false
let lastData = S.data
/** Estado para a tela: precisa de um clique para liberar o arquivo de novo? Pergunta de qual save usar? */
export const L = { needsPermission: false, choice: null as FileInfo | null, version: 0 }
const listeners = new Set<() => void>()
export const onLinkedChange = (fn: () => void) => { listeners.add(fn); return () => { listeners.delete(fn) } }
const changed = () => { L.version++; listeners.forEach(f => f()) }

export function meta(): Meta | null {
  try { const m = JSON.parse(localStorage.getItem(META) ?? 'null'); return m && typeof m.name === 'string' ? m : null } catch { return null }
}
function setMeta(m: Meta | null) {
  try { if (m) localStorage.setItem(META, JSON.stringify(m)); else localStorage.removeItem(META) } catch { /* nada */ }
  changed()
}
export const hasPrevious = () => { try { return !!localStorage.getItem(PREV) } catch { return false } }
function keepPrevious(text: string) { try { localStorage.setItem(PREV, text) } catch { /* sem espaço */ } changed() }

// --- o "atalho" para o arquivo fica guardado no IndexedDB (o localStorage não guarda isso)
function db(): Promise<IDBDatabase> {
  return new Promise((ok, fail) => {
    const r = indexedDB.open('ll_linked', 1)
    r.onupgradeneeded = () => r.result.createObjectStore('h')
    r.onsuccess = () => ok(r.result)
    r.onerror = () => fail(r.error)
  })
}
async function saveHandle(h: Handle | null) {
  const d = await db()
  await new Promise<void>((ok, fail) => {
    const t = d.transaction('h', 'readwrite')
    if (h) t.objectStore('h').put(h, 'file'); else t.objectStore('h').delete('file')
    t.oncomplete = () => ok(); t.onerror = () => fail(t.error)
  })
}
async function loadHandle(): Promise<Handle | null> {
  const d = await db()
  return new Promise(ok => {
    const r = d.transaction('h').objectStore('h').get('file')
    r.onsuccess = () => ok((r.result as Handle) ?? null)
    r.onerror = () => ok(null)
  })
}

async function hashOf(text: string) {
  const b = await crypto.subtle.digest('SHA-1', new TextEncoder().encode(text))
  return [...new Uint8Array(b)].map(x => x.toString(16).padStart(2, '0')).join('')
}

const fmt = (ms: number) => ms <= 0 ? 'nunca' : new Date(ms).toLocaleString('pt-BR', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' })
export const fmtSync = fmt

async function permitted(h: Handle, ask: boolean): Promise<boolean> {
  if (!h.queryPermission) return true
  if ((await h.queryPermission({ mode: 'readwrite' })) === 'granted') return true
  if (!ask || !h.requestPermission) return false
  return (await h.requestPermission({ mode: 'readwrite' })) === 'granted'
}

async function readFile(h: Handle): Promise<FileInfo | null> {
  try {
    const text = await (await h.getFile()).text()
    if (!text.trim()) return { text: '', savedAt: 0, by: '', name: '', level: 0 }
    const j = JSON.parse(text)
    return { text, savedAt: Number(j.savedAt) || 0, by: String(j.savedBy ?? 'backup'), name: String(j.player?.name ?? ''), level: Number(j.player?.level) || 0 }
  } catch { return null }
}

async function writeNow(force = false): Promise<boolean> {
  const m = meta()
  if (!handle || !m) return false
  try {
    if (!(await permitted(handle, false))) { L.needsPermission = true; changed(); return false }
    const body = exportJson()
    const hash = await hashOf(body)
    if (!force && hash === m.hash) return true
    const now = Date.now()
    const text = `{"savedAt":${now},"savedBy":"Computador",` + body.trim().slice(1)
    const out = await handle.createWritable()
    await out.write(text)
    await out.close()
    setMeta({ ...m, syncedAt: now, localAt: now, hash })
    return true
  } catch { return false }
}

function onLocalChange() {
  if (S.data === lastData) return
  lastData = S.data
  const m = meta()
  if (suppress || !m) return
  setMeta({ ...m, localAt: Date.now() })
  if (timer) clearTimeout(timer)
  timer = setTimeout(() => { timer = null; void writeNow() }, WRITE_DELAY)
}

/** Ao sair da aba: grava o que estiver pendente. */
export function flushLinked() {
  if (!timer) return
  clearTimeout(timer); timer = null
  void writeNow()
}

async function applyFile(info: FileInfo, conflict = false) {
  keepPrevious(exportJson())
  suppress = true
  let ok = false
  try { ok = importJson(info.text, true) } finally { suppress = false; lastData = S.data }
  if (!ok) { notify('O arquivo de save está com problema. Nada foi trocado.'); return }
  const m = meta()
  if (m) setMeta({ ...m, syncedAt: info.savedAt, localAt: info.savedAt, hash: await hashOf(exportJson()) })
  notify(`${conflict ? 'Os dois saves mudaram; ficou o mais novo. ' : ''}Save carregado do arquivo (${info.by}, ${fmt(info.savedAt)}).`)
}

/** Ao abrir a aba ou voltar para ela: puxa a versão mais nova do arquivo. */
export async function syncLinked(ask = false) {
  const m = meta()
  if (!m) return
  if (!handle) handle = await loadHandle()
  if (!handle) { setMeta(null); return }
  if (!(await permitted(handle, ask))) { L.needsPermission = true; changed(); return }
  L.needsPermission = false; changed()
  const info = await readFile(handle)
  if (!info) return
  if (info.savedAt > m.syncedAt && m.localAt > m.syncedAt && m.localAt > info.savedAt) {
    keepPrevious(info.text)
    await writeNow(true)
    notify('O save do arquivo e o deste computador mudaram. Ficou o deste computador (mais novo); o outro está em "cópia anterior".')
  } else if (info.savedAt > m.syncedAt) {
    await applyFile(info, m.localAt > m.syncedAt)
  } else if (m.localAt > m.syncedAt) {
    await writeNow()
  }
}

/** Cria um arquivo novo (ex.: na pasta do Google Drive) e grava o save daqui nele. */
export async function createLinked() {
  if (!w.showSaveFilePicker) return
  let h: Handle
  try {
    h = await w.showSaveFilePicker({ suggestedName: 'life-leveling-save.json', types: [{ description: 'Save do Life Leveling', accept: { 'application/json': ['.json'] } }] })
  } catch { return }
  handle = h
  try { await saveHandle(h) } catch { /* sem IndexedDB: vale só nesta aba */ }
  setMeta({ name: h.name, syncedAt: 0, localAt: 0, hash: '' })
  notify(await writeNow(true) ? `Save ligado: ${h.name}. Agora ele se atualiza sozinho.` : 'Não consegui gravar nesse arquivo.')
}

/** Liga a um save que já existe: pergunta qual usar. */
export async function openLinked() {
  if (!w.showOpenFilePicker) return
  let h: Handle
  try {
    [h] = await w.showOpenFilePicker({ types: [{ description: 'Save do Life Leveling', accept: { 'application/json': ['.json'] } }] })
  } catch { return }
  if (!(await permitted(h, true))) { notify('Sem permissão para editar esse arquivo.'); return }
  const info = await readFile(h)
  if (!info) { notify('Não consegui ler esse arquivo.'); return }
  handle = h
  try { await saveHandle(h) } catch { /* sem IndexedDB: vale só nesta aba */ }
  setMeta({ name: h.name, syncedAt: 0, localAt: 0, hash: '' })
  if (!info.text) { await writeNow(true); notify(`Save ligado: ${h.name}.`); return }
  L.choice = info
  changed()
}

export async function resolveChoice(useFile: boolean) {
  const info = L.choice
  L.choice = null
  changed()
  if (!info) return
  if (useFile) await applyFile(info)
  else { await writeNow(true); notify('Arquivo atualizado com o save deste computador.') }
}

export async function unlink() {
  if (timer) { clearTimeout(timer); timer = null }
  handle = null
  L.needsPermission = false
  try { await saveHandle(null) } catch { /* nada */ }
  setMeta(null)
}

export async function restorePrevious() {
  let text: string | null = null
  try { text = localStorage.getItem(PREV) } catch { /* nada */ }
  if (!text) return
  const now = exportJson()
  suppress = true
  let ok = false
  try { ok = importJson(text, true) } finally { suppress = false }
  if (!ok) { notify('A cópia anterior está com problema.'); return }
  keepPrevious(now)
  onLocalChange()
  notify('Voltou para a cópia anterior. O arquivo será atualizado.')
}

/** Liga a escuta de mudanças e a sincronização ao abrir/voltar para a aba. */
export function startLinked() {
  if (!linkSupported()) return
  lastData = S.data
  subscribe(onLocalChange)
  void syncLinked()
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'hidden') flushLinked()
    else void syncLinked()
  })
  window.addEventListener('pagehide', flushLinked)
}
