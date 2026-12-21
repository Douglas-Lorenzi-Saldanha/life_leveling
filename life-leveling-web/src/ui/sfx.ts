// Sons do Sistema (os mesmos do Android, em AAC para o iPhone), tocados pelo Web Audio.
// O iPhone só libera o som depois do primeiro toque na tela.
import { S, hooks } from '../game/game'

type Name = 'boot' | 'check' | 'click' | 'complete' | 'levelup' | 'notice' | 'penalty' | 'timer' | 'uncheck'
const NAMES: Name[] = ['boot', 'check', 'click', 'complete', 'levelup', 'notice', 'penalty', 'timer', 'uncheck']

let ctx: AudioContext | null = null
const buffers = new Map<Name, AudioBuffer>()
let loading: Promise<void> | null = null

function context(): AudioContext | null {
  if (ctx) return ctx
  const AC = window.AudioContext ?? (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext
  if (!AC) return null
  ctx = new AC()
  return ctx
}

function load() {
  if (loading) return loading
  const c = context()
  if (!c) return Promise.resolve()
  loading = Promise.all(NAMES.map(async n => {
    try {
      const r = await fetch(`./sons/${n}.m4a`)
      const buf = await c.decodeAudioData(await r.arrayBuffer())
      buffers.set(n, buf)
    } catch { /* som opcional */ }
  })).then(() => undefined)
  return loading
}

/** Chamado no primeiro toque: destrava o áudio do iPhone. */
export function unlockAudio() {
  const c = context()
  if (!c) return
  if (c.state === 'suspended') c.resume().catch(() => {})
  load()
}

export function play(name: Name, vol = 1) {
  const st = S.data.settings
  if (!st.soundEnabled || st.sfxVolume <= 0) return
  const c = ctx
  const buf = buffers.get(name)
  if (!c || !buf || c.state !== 'running') return
  const src = c.createBufferSource()
  src.buffer = buf
  const g = c.createGain()
  g.gain.value = Math.min(1, st.sfxVolume * vol)
  src.connect(g).connect(c.destination)
  src.start()
}

export function vibrate(ms: number | number[]) {
  try { navigator.vibrate?.(ms) } catch { /* iPhone não vibra pela web */ }
}

hooks.play = (s, v) => play(s, v ?? 1)
hooks.phaseEnd = () => { play('timer'); vibrate([300, 150, 300]) }
hooks.levelUpFx = () => { play('levelup'); vibrate([60, 60, 120]) }
