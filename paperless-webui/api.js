// relative path: nginx forwards /api/ to the REST server (see nginx.conf)
const API_BASE = "/api";
const NETWORK_ERROR = "Server not reachable. Please try again later.";

// installable web app (PWA): every page that loads this file gets the manifest, the theme colour
// and the service worker (service workers only work on https or localhost)
(function setupPwa() {
  const manifest = document.createElement("link");
  manifest.rel = "manifest";
  manifest.href = "manifest.webmanifest";
  document.head.appendChild(manifest);
  const theme = document.createElement("meta");
  theme.name = "theme-color";
  theme.content = "#0b2a4a";
  document.head.appendChild(theme);
  if ("serviceWorker" in navigator) {
    navigator.serviceWorker.register("sw.js").catch(() => {});
  }
})();

function getToken() {
  return localStorage.getItem("token");
}

function setToken(token) {
  localStorage.setItem("token", token);
}

function clearToken() {
  localStorage.removeItem("token");
}

function isLoggedIn() {
  return !!getToken();
}

async function apiFetch(path, options = {}) {
  const headers = options.headers || {};
  const token = getToken();
  if (token) {
    headers["Authorization"] = "Bearer " + token;
  }
  const res = await fetch(API_BASE + path, { ...options, headers });
  if (res.status === 401) {
    clearToken();
    window.location.href = "index.html";
    throw new Error("Not authenticated");
  }
  return res;
}

// the REST server answers errors as problem details: use its "detail" text
async function errorText(res, fallback) {
  try {
    const body = await res.json();
    return body.detail || fallback;
  } catch (err) {
    return fallback;
  }
}

function setLoading(btn, loading) {
  btn.disabled = loading;
  btn.classList.toggle("loading", loading);
}

function showError(message) {
  let box = document.getElementById("errorBox");
  if (!box) {
    box = document.createElement("p");
    box.id = "errorBox";
    box.setAttribute("role", "alert");
    box.style.cssText = "color:#b3261e;background:#fbe3e1;padding:8px 12px;border-radius:6px;margin:8px 0";
    const main = document.querySelector("main");
    main.insertBefore(box, main.children[1] || null);
  }
  box.textContent = message;
  box.hidden = false;
}

function clearError() {
  const box = document.getElementById("errorBox");
  if (box) box.hidden = true;
}
