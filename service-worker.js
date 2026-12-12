const CACHE_NAME = "gigaphone-finance-v39-pending-transactions";
const ASSETS = [
  "./",
  "./index.html",
  "./style.css",
  "./supabase-config.js?v=20261212-save-recovery",
  "./app.js?v=20261212-pending-transactions",
  "./manifest.json",
  "./icon-192.png",
  "./assets/account-logos/cash.svg",
  "./assets/account-logos/seabank.svg",
  "./assets/account-logos/bri.svg",
  "./assets/account-logos/mandiri.svg",
  "./assets/account-logos/bca.svg",
  "./assets/account-logos/default.svg"
];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(ASSETS))
  );
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys().then((keys) => Promise.all(
      keys.filter((key) => key !== CACHE_NAME).map((key) => caches.delete(key))
    ))
  );
  self.clients.claim();
});

self.addEventListener("message", (event) => {
  if (event.data?.type === "SKIP_WAITING") self.skipWaiting();
});

self.addEventListener("fetch", (event) => {
  if (event.request.method !== "GET") return;
  const requestUrl = new URL(event.request.url);
  if (requestUrl.origin === self.location.origin && requestUrl.pathname.startsWith("/api/")) return;
  event.respondWith((async () => {
    if (requestUrl.origin === self.location.origin &&
        (requestUrl.pathname.endsWith("/") ||
         requestUrl.pathname.endsWith("/index.html") ||
         requestUrl.pathname.endsWith("/app.js") ||
         requestUrl.pathname.endsWith("/style.css") ||
         requestUrl.pathname.endsWith("/supabase-config.js") ||
         requestUrl.pathname.endsWith("/manifest.json"))) {
      try {
        const response = await fetch(event.request);
        if (response.ok) {
          const copy = response.clone();
          const cache = await caches.open(CACHE_NAME);
          await cache.put(event.request, copy);
        }
        return response;
      } catch (error) {
        const cached = await caches.match(event.request);
        if (cached) return cached;
        return caches.match("./index.html");
      }
    }

    const cached = await caches.match(event.request);
    if (cached) return cached;
    return fetch(event.request);
  })());
});
