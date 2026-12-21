// Temas inspirados nas cores de Solo Leveling (os mesmos do Android).
export interface Theme {
  label: string; description: string
  bg: string; panel: string; panelDark: string; accent: string; accentDim: string
  text: string; muted: string; highlight: string; secondary: string
}

export const THEMES: Record<string, Theme> = {
  SISTEMA: { label: 'Sistema', description: 'A janela azul clássica do Sistema (anime)', bg: '#05070F', panel: '#0B1324', panelDark: '#070C18', accent: '#3DA9FC', accentDim: '#1C4E7A', text: '#E6F1FF', muted: '#7C8BA1', highlight: '#FFD166', secondary: '#A78BFA' },
  MONARCA: { label: 'Monarca das Sombras', description: 'Preto profundo e roxo sombrio', bg: '#050308', panel: '#120B1F', panelDark: '#0A0612', accent: '#9D6BFF', accentDim: '#3E2470', text: '#EDE4FF', muted: '#8A7CA8', highlight: '#C9A7FF', secondary: '#5BC0EB' },
  PORTAL_VERMELHO: { label: 'Portal Vermelho', description: 'Alerta de dungeon instável: vermelho e brasa', bg: '#0A0405', panel: '#1C0A0C', panelDark: '#120607', accent: '#FF4D5E', accentDim: '#6E1B24', text: '#FFE8EA', muted: '#A88088', highlight: '#FFB347', secondary: '#FF7AA2' },
  MANHWA: { label: 'Manhwa', description: 'Tons frios de ciano, como as páginas coloridas do webtoon', bg: '#03090C', panel: '#0A1B22', panelDark: '#061217', accent: '#4FE3E8', accentDim: '#145A63', text: '#E3FBFF', muted: '#75A2AA', highlight: '#FFE36E', secondary: '#8AB4FF' },
  RANK_S: { label: 'Rank S', description: 'Dourado sobre preto: o topo dos caçadores', bg: '#070604', panel: '#171209', panelDark: '#0E0B05', accent: '#F5C542', accentDim: '#6B5418', text: '#FFF6DE', muted: '#A89A78', highlight: '#FFFFFF', secondary: '#FF9F43' },
  RANK_E: { label: 'Rank E', description: 'Cinza e minimalista: o começo da jornada', bg: '#0B0C0E', panel: '#16181C', panelDark: '#101114', accent: '#B8C1CC', accentDim: '#454B55', text: '#F1F3F5', muted: '#7D848F', highlight: '#E2C275', secondary: '#9FA8DA' }
}
export const THEME_KEYS = Object.keys(THEMES)
export const themeOf = (name: string) => THEMES[name] ?? THEMES.SISTEMA

export function applyTheme(name: string) {
  const t = themeOf(name)
  const r = document.documentElement.style
  r.setProperty('--bg', t.bg)
  r.setProperty('--panel', t.panel)
  r.setProperty('--panel-dark', t.panelDark)
  r.setProperty('--blue', t.accent)
  r.setProperty('--blue-dim', t.accentDim)
  r.setProperty('--text', t.text)
  r.setProperty('--muted', t.muted)
  r.setProperty('--gold', t.highlight)
  r.setProperty('--purple', t.secondary)
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', t.bg)
}
