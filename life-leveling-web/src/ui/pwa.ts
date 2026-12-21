// App instalável: funciona offline (service worker) e avisa quando sai versão nova.
import { notify } from '../game/game'

declare const __APP_VERSION__: string
let listeners: ((v: string) => void)[] = []

export function onUpdateAvailable(fn: (v: string) => void) { listeners.push(fn) }

export function registerPwa() {
  if ('serviceWorker' in navigator && location.protocol === 'https:') {
    navigator.serviceWorker.register('./sw.js').catch(() => {})
  }
  setTimeout(() => checkForUpdate(true), 4000)
  document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') checkForUpdate(true) })
}

let lastCheck = 0
export async function checkForUpdate(silent = false) {
  if (silent && Date.now() - lastCheck < 10 * 60_000) return
  lastCheck = Date.now()
  try {
    const r = await fetch(`./version.json?t=${Date.now()}`, { cache: 'no-store' })
    const j = await r.json()
    if (j.version && j.version !== __APP_VERSION__) listeners.forEach(l => l(j.version))
    else if (!silent) notify('Você já está na versão mais nova.')
  } catch {
    if (!silent) notify('Sem internet para procurar atualização.')
  }
}

export async function applyUpdate() {
  try {
    const regs = await navigator.serviceWorker?.getRegistrations?.()
    await Promise.all((regs ?? []).map(r => r.update()))
    const keys = await caches?.keys?.()
    await Promise.all((keys ?? []).map(k => caches.delete(k)))
  } catch { /* segue */ }
  location.reload()
}
