import { render } from 'preact'
import '@fontsource/roboto/latin-400.css'
import '@fontsource/roboto/latin-500.css'
import '@fontsource/roboto/latin-700.css'
import './ui/styles.css'
import './ui/sfx'
import { S, tick } from './game/game'
import { flush, init } from './game/storage'
import { App } from './ui/App'
import { startLinked } from './game/linkedSave'
import { unlockAudio } from './ui/sfx'
import { registerPwa } from './ui/pwa'

init()
// Save ligado a um arquivo do Drive (Chrome/Edge no computador)
startLinked()
render(<App />, document.getElementById('app')!)
registerPwa()

// Relógio do jogo: virada de dia e fim de fase do timer.
setInterval(tick, 1000)

// O iPhone só libera o som depois de um toque.
const unlock = () => { unlockAudio() }
document.addEventListener('touchend', unlock, { passive: true })
document.addEventListener('click', unlock)

// Sair do app: salva na hora. Modo foco rígido: depois de mais de 10 s fora durante o foco, pergunta ao voltar.
// O navegador não diferencia "bloqueou a tela" de "abriu outro app", então quem responde é o Jogador.
let hiddenAt = 0
document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'hidden') {
    hiddenAt = Date.now()
    flush()
  } else {
    const t = S.data.timer
    if (hiddenAt && t.strict && t.phase === 'FOCO' && !t.paused && Date.now() - hiddenAt > 10_000) {
      // Se o foco terminou enquanto estava fora, o bloco vale normalmente.
      if (Date.now() < t.endAt) window.dispatchEvent(new CustomEvent('ll-strict-check', { detail: Date.now() - hiddenAt }))
    }
    hiddenAt = 0
    tick()
  }
})
window.addEventListener('pagehide', flush)
