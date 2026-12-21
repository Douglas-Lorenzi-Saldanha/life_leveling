// Service worker: guarda o app para abrir sem internet.
// Página e version.json: busca na rede primeiro. Arquivos com hash: usa o guardado.
const CACHE = 'life-leveling-v1'

self.addEventListener('install', () => self.skipWaiting())
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()))

self.addEventListener('fetch', e => {
  const req = e.request
  if (req.method !== 'GET') return
  const url = new URL(req.url)
  if (url.origin !== location.origin) return
  const fresh = req.mode === 'navigate' || url.pathname.endsWith('version.json') || url.pathname.endsWith('/') || url.pathname.endsWith('index.html')
  if (fresh) {
    e.respondWith(fetch(req).then(r => {
      if (r.ok && !url.pathname.endsWith('version.json')) { const c = r.clone(); caches.open(CACHE).then(k => k.put(req, c)) }
      return r
    }).catch(() => caches.match(req).then(r => r || caches.match('./'))))
    return
  }
  e.respondWith(caches.match(req).then(hit => hit || fetch(req).then(r => {
    if (r.ok) { const c = r.clone(); caches.open(CACHE).then(k => k.put(req, c)) }
    return r
  })))
})
