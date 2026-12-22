const CACHE = 'uonth-shell-v1';
const SHELL = ['/offline.html', '/css/app.css', '/js/app.js', '/js/clinical.js', '/img/logo.png', '/img/icon-192.png'];

self.addEventListener('install', (e) => {
  e.waitUntil(caches.open(CACHE).then((c) => Promise.all(SHELL.map((u) =>
    fetch(u, { credentials: 'same-origin' })
      .then((r) => (r.ok && !r.redirected ? c.put(u, r) : null))
      .catch(() => null)))).then(() => self.skipWaiting()));
});

self.addEventListener('activate', (e) => {
  e.waitUntil(caches.keys().then((keys) => Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k))))
    .then(() => self.clients.claim()));
});

self.addEventListener('fetch', (e) => {
  const req = e.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  if (url.origin !== location.origin) return;
  if (req.mode === 'navigate') {
    e.respondWith(fetch(req).catch(() => caches.match('/offline.html')));
    return;
  }
  if (/^\/(css|js|img)\//.test(url.pathname) || url.pathname === '/manifest.json') {
    e.respondWith(networkFirst(req));
  }
});

async function networkFirst(req) {
  const cache = await caches.open(CACHE);
  const net = fetch(req);
  net.catch(() => {});
  try {
    const res = await Promise.race([net, new Promise((_, rej) => setTimeout(() => rej(new Error('slow')), 4000))]);
    const type = res.headers.get('content-type') || '';
    if (res.ok && !res.redirected && res.type === 'basic' && type.indexOf('text/html') < 0) cache.put(req, res.clone());
    return res;
  } catch (err) {
    const hit = await cache.match(req);
    return hit || net;
  }
}