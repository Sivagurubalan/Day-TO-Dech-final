/* Day-2-Dech Service Worker — Offline-First Web App Caching */
const CACHE_VERSION = "v5.3.0";
const STATIC_CACHE = `daytodech-static-${CACHE_VERSION}`;
const RUNTIME_CACHE = `daytodech-runtime-${CACHE_VERSION}`;

const PRECACHE_ASSETS = [
  "/",
  "/index.html",
  "/styles.css",
  "/app.js",
  "/store.js",
  "/gmail-ui.js",
  "/gold-bg.js",
  "/india-locations.js",
  "/stories-ui.js",
  "/offline.html",
  "/manifest.json",
  "/icons/icon-192.png",
  "/icons/icon-512.png",
  "/icons/icon-maskable-192.png",
  "/icons/icon-maskable-512.png",
  "/icons/apple-touch-icon.png",
  "/icons/brand-logo-white.png",
];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches
      .open(STATIC_CACHE)
      .then((cache) => cache.addAll(PRECACHE_ASSETS))
      .then(() => self.skipWaiting()),
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) =>
        Promise.all(
          keys
            .filter((key) => key !== STATIC_CACHE && key !== RUNTIME_CACHE)
            .map((key) => caches.delete(key)),
        ),
      )
      .then(() => self.clients.claim()),
  );
});

self.addEventListener("fetch", (event) => {
  const { request } = event;

  if (request.method !== "GET") return;

  let url;
  try {
    url = new URL(request.url);
  } catch {
    return;
  }

  // Only cache same-origin requests; never intercept OAuth, Firebase, or external APIs
  if (url.origin !== self.location.origin) return;
  if (url.pathname.startsWith("/__/")) return;
  if (url.pathname.startsWith("/.well-known/")) return;
  if (url.pathname === "/service-worker.js" || url.pathname === "/manifest.json") return;

  // Navigation requests: network-first with cached app-shell and offline.html fallback
  if (request.mode === "navigate") {
    event.respondWith(
      fetch(request)
        .then((response) => {
          if (response && response.status === 200) {
            const copy = response.clone();
            caches.open(RUNTIME_CACHE).then((cache) => cache.put("/index.html", copy));
          }
          return response;
        })
        .catch(async () => {
          const cached =
            (await caches.match(request, { ignoreSearch: true })) ||
            (await caches.match("/index.html"));
          if (cached) return cached;
          const offlinePage = await caches.match("/offline.html");
          return offlinePage || Response.error();
        }),
    );
    return;
  }

  // Static assets: stale-while-revalidate for fast loads and fresh background updates
  event.respondWith(
    caches.match(request).then((cached) => {
      const networkFetch = fetch(request)
        .then((response) => {
          if (response && response.status === 200 && response.type === "basic") {
            const copy = response.clone();
            caches.open(RUNTIME_CACHE).then((cache) => cache.put(request, copy));
          }
          return response;
        })
        .catch(() => cached);

      return cached || networkFetch;
    }),
  );
});

self.addEventListener("message", (event) => {
  if (!event.data || typeof event.data !== "object") return;
  if (event.data.type === "SKIP_WAITING") {
    self.skipWaiting();
  } else if (event.data.type === "CLEAR_CACHE") {
    event.waitUntil(
      caches.keys().then((keys) => Promise.all(keys.map((key) => caches.delete(key)))),
    );
  }
});

self.addEventListener("push", (event) => {
  if (!event.data) return;
  let payload = { title: "Day-2-Dech", body: "You have a new update.", url: "/" };
  try {
    const parsed = event.data.json();
    payload = {
      title: typeof parsed.title === "string" ? parsed.title : payload.title,
      body: typeof parsed.body === "string" ? parsed.body : payload.body,
      url: typeof parsed.url === "string" && parsed.url.startsWith("/") ? parsed.url : "/",
    };
  } catch {
    payload.body = event.data.text() || payload.body;
  }

  event.waitUntil(
    self.registration.showNotification(payload.title, {
      body: payload.body,
      icon: "/icons/icon-192.png",
      badge: "/icons/icon-maskable-192.png",
      data: { url: payload.url },
    }),
  );
});

self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  const targetUrl =
    event.notification.data && typeof event.notification.data.url === "string"
      ? event.notification.data.url
      : "/";

  event.waitUntil(
    self.clients.matchAll({ type: "window", includeUncontrolled: true }).then((clients) => {
      for (const client of clients) {
        if ("focus" in client) {
          client.navigate(targetUrl).catch(() => undefined);
          return client.focus();
        }
      }
      if (self.clients.openWindow) {
        return self.clients.openWindow(targetUrl);
      }
      return undefined;
    }),
  );
});
