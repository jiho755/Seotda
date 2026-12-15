/* 나도쏠래 서비스 워커 — 빠른 시작 / 오프라인 캐시
 *
 * 버전 관리: 아래 CACHE 이름의 숫자(V)는 "바뀌지 않는다고 가정하는 파일"(cards/*.svg)의 캐시를
 * 갈아엎고 싶을 때만 올립니다. cards/ 그림을 바꾸면 V를 올리세요.
 * index.html 등 나머지 파일은 네트워크 우선/갱신 방식이라 배포할 때마다 따로 올릴 필요가 없습니다.
 * sw.js 자체는 브라우저가 등록할 때마다(index.html이 registration.update() 호출) 바이트가 바뀌었는지
 * 확인하고, 바뀌면 새 워커가 설치되어 skipWaiting/clients.claim 으로 바로 적용됩니다.
 */
const V = 1;
const CACHE = 'ns-v' + V;
const NET_TIMEOUT = 2500;
const ROOT = new URL('./', self.location).href;
const INDEX = new URL('index.html', ROOT).href;

self.addEventListener('install', (e) => {
  e.waitUntil(
    caches.open(CACHE)
      .then((c) => fetch(INDEX, { cache: 'reload' }).then((r) => { if (r.ok) return Promise.all([c.put(INDEX, r.clone()), c.put(ROOT, r)]); }))
      .catch(() => {})
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (e) => {
  e.waitUntil(
    caches.keys()
      .then((ks) => Promise.all(ks.filter((k) => k.startsWith('ns-v') && k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

function store(key, res) {
  if (!res || !res.ok) return Promise.resolve();
  const copy = res.clone();
  return caches.open(CACHE).then((c) => c.put(key, copy)).catch(() => {});
}

function navigate(e) {
  const net = fetch(INDEX, { cache: 'no-cache' }).then((res) => { e.waitUntil(store(INDEX, res.clone()).then(() => store(ROOT, res.clone()))); return res; });
  const cached = caches.match(INDEX).then((r) => r || caches.match(ROOT));
  const timer = new Promise((ok) => setTimeout(() => ok(null), NET_TIMEOUT));
  const settled = net.catch(() => null);
  e.waitUntil(settled);
  return Promise.race([settled, timer]).then((res) => {
    if (res) return res;
    return cached.then((c) => c || net);
  }).then((res) => res || cached.then((c) => c || Response.error()));
}

function cacheFirst(req, e) {
  return caches.match(req).then((hit) => {
    if (hit) return hit;
    return fetch(req).then((res) => { e.waitUntil(store(req, res)); return res; });
  });
}

function staleWhileRevalidate(req, e) {
  return caches.match(req).then((hit) => {
    const net = fetch(req, { cache: 'no-cache' }).then((res) => { e.waitUntil(store(req, res)); return res; });
    if (hit) { e.waitUntil(net.catch(() => {})); return hit; }
    return net;
  });
}

self.addEventListener('fetch', (e) => {
  const req = e.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  if (url.origin !== self.location.origin) return;
  if (url.href === new URL('sw.js', ROOT).href) return;
  if (req.mode === 'navigate') { e.respondWith(navigate(e)); return; }
  if (url.pathname.startsWith(new URL('cards/', ROOT).pathname) && url.pathname.endsWith('.svg')) { e.respondWith(cacheFirst(req, e)); return; }
  e.respondWith(staleWhileRevalidate(req, e));
});
