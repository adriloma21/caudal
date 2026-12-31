// Pruebas del intermediario, sin Cloudflare, sin Google y sin internet:  node --test compose/intermediario/probar.mjs
import { test } from "node:test";
import assert from "node:assert/strict";
import worker from "./worker.js";

const WEB = "https://caudal.ejemplo";
const env = { GOOGLE_CLIENT_ID: "cliente", GOOGLE_CLIENT_SECRET: "secreto" };
const DRIVE = "https://www.googleapis.com/auth/drive.appdata";

let salidas = [], contesta = () => new Response("{}");
globalThis.fetch = async (url, opc = {}) => { salidas.push({ url, ...opc }); return contesta(url, opc); };

const pide = (ruta, { cabeceras = { "X-Caudal": "1" }, metodo = "GET", con = env } = {}) =>
  worker.fetch(new Request(WEB + ruta, { method: metodo, headers: cabeceras }), con);
const galletas = (r) => r.headers.getSetCookie();
const valor = (r, nombre) => galletas(r).find((c) => c.startsWith(nombre + "="))?.split(";")[0];
const precio = (url, opc) => pide("/api/precio?url=" + encodeURIComponent(url), opc);

test("solo pide las fuentes de la lista", async () => {
  salidas = []; contesta = () => new Response('{"ok":1}');
  const bien = await precio("https://query1.finance.yahoo.com/v7/finance/spark?symbols=IWDA.AS");
  assert.equal(bien.status, 200); assert.equal(await bien.text(), '{"ok":1}'); assert.equal(salidas.length, 1);
  assert.equal((await precio("https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml")).status, 200); salidas.pop();
  for (const mala of ["https://example.com/", "https://www.ecb.europa.eu/otra", "http://query1.finance.yahoo.com/v1/finance/search", "https://query1.finance.yahoo.com/otra",
    "https://query1.finance.yahoo.com.malo.es/v1/finance/search", "https://a:b@query1.finance.yahoo.com/v1/finance/search", "https://query1.finance.yahoo.com:8443/v1/finance/search",
    "https://query1.finance.yahoo.com/v1/finance/search/../../x", "https://query1.finance.yahoo.com/v1/finance/search?q=a&otro=1", "file:///etc/passwd", "constructor", ""]) {
    assert.equal((await precio(mala)).status, 403, mala);
  }
  assert.equal(salidas.length, 1);
});

test("no sigue redirecciones ni repite cuerpos de error", async () => {
  contesta = () => new Response("", { status: 302, headers: { Location: "https://example.com" } });
  assert.equal((await precio("https://query1.finance.yahoo.com/v1/finance/search?q=a")).status, 502);
  contesta = () => new Response("lo que sea", { status: 429 });
  const r = await precio("https://query1.finance.yahoo.com/v1/finance/search?q=a");
  assert.equal(r.status, 429); assert.equal(await r.text(), "");
});

test("guarda los precios un rato y frena a quien pide demasiado", async () => {
  const guardado = new Map();
  globalThis.caches = { default: { match: async (p) => guardado.get(p.url)?.clone(), put: async (p, r) => { guardado.set(p.url, r); } } };
  try {
    const url = "https://query1.finance.yahoo.com/v1/finance/search?q=b";
    salidas = []; contesta = () => new Response('{"ok":2}');
    assert.equal(await (await precio(url)).text(), '{"ok":2}');
    const otra = await precio(url + "#otra");
    assert.equal(await otra.text(), '{"ok":2}'); assert.equal(salidas.length, 1); assert.equal(otra.headers.get("Cache-Control"), "no-store");
    contesta = () => new Response("mal", { status: 429 });
    assert.equal((await precio(url + "c")).status, 429); assert.equal(guardado.size, 1, "los fallos no se guardan");
    const claves = [];
    const lleno = { ...env, LIMITE: { limit: async ({ key }) => { claves.push(key); return { success: false }; } } };
    assert.equal((await precio(url, { cabeceras: { "X-Caudal": "1", "CF-Connecting-IP": "203.0.113.7" }, con: lleno })).status, 429);
    assert.deepEqual(claves, ["203.0.113.7"]);
  } finally { delete globalThis.caches; }
});

test("otra web no puede usarlo", async () => {
  const url = "https://query1.finance.yahoo.com/v1/finance/search?q=a";
  assert.equal((await precio(url, { cabeceras: {} })).status, 403);
  assert.equal((await precio(url, { cabeceras: { "X-Caudal": "1", Origin: "https://otra.es" } })).status, 403);
  assert.equal((await pide("/api/google/permiso", { metodo: "POST", cabeceras: {} })).status, 403);
});

test("sin los secretos de Google solo hay precios", async () => {
  assert.deepEqual(await (await pide("/api/config", { con: {} })).json(), { google: false });
  assert.deepEqual(await (await pide("/api/config")).json(), { google: true });
  assert.equal((await pide("/api/google/entrar", { con: {} })).status, 404);
});

async function entrar(consulta = "") {
  const r = await pide("/api/google/entrar" + consulta, { cabeceras: {} });
  const a = new URL(r.headers.get("Location"));
  return { r, a, ida: valor(r, "__Host-caudal-ida"), estado: a.searchParams.get("state") };
}
const vuelta = (q, ida) => pide("/api/google/vuelta?" + q, { cabeceras: ida ? { Cookie: ida } : {} });
const canje = (mas = {}) => () => Response.json({ access_token: "una-hora", expires_in: 3599, refresh_token: "dura", scope: DRIVE, ...mas });

test("conecta, da permisos y desconecta", async () => {
  const { a, ida, estado, r } = await entrar("?cuenta=ana%40ejemplo.es");
  assert.equal(a.origin, "https://accounts.google.com");
  assert.equal(a.searchParams.get("redirect_uri"), WEB + "/api/google/vuelta");
  assert.equal(a.searchParams.get("scope"), DRIVE);
  assert.equal(a.searchParams.get("access_type"), "offline");
  assert.equal(a.searchParams.get("login_hint"), "ana@ejemplo.es");
  assert.match(galletas(r)[0], /Secure; HttpOnly; SameSite=Lax/);

  salidas = []; contesta = canje();
  const v = await vuelta(`code=abc&state=${estado}`, ida);
  assert.equal(v.headers.get("Location"), WEB + "/demo/?google=si");
  const llave = valor(v, "__Host-caudal-google");
  assert.ok(llave && !llave.includes("dura"), "la llave va cifrada");
  assert.equal(new URLSearchParams(salidas[0].body).get("code"), "abc");

  salidas = []; contesta = canje({ refresh_token: undefined });
  const p = await pide("/api/google/permiso", { metodo: "POST", cabeceras: { "X-Caudal": "1", Origin: WEB, Cookie: "otra=1; " + llave } });
  assert.deepEqual(await p.json(), { permiso: "una-hora", segundos: 3599 });
  assert.equal(new URLSearchParams(salidas[0].body).get("refresh_token"), "dura");

  const fuera = await pide("/api/google/salir", { metodo: "POST" });
  assert.match(galletas(fuera)[0], /^__Host-caudal-google=; .*Max-Age=0/);
});

test("vuelve a la versión de prueba si salió de ella", async () => {
  const { ida, estado } = await entrar("?prueba");
  contesta = canje();
  const v = await vuelta(`code=abc&state=${estado}`, ida);
  assert.equal(v.headers.get("Location"), WEB + "/demo/?prueba&google=si");
  // con su propia llave: ni sirve para la de verdad ni la borra al desconectar
  assert.equal(valor(v, "__Host-caudal-google"), undefined);
  const cookie = valor(v, "__Host-caudal-google-prueba"); assert.ok(cookie);
  const permiso = (q) => pide("/api/google/permiso" + q, { metodo: "POST", cabeceras: { "X-Caudal": "1", Cookie: cookie } });
  assert.equal((await permiso("?prueba")).status, 200); assert.equal((await permiso("")).status, 401);
  assert.match(galletas(await pide("/api/google/salir?prueba", { metodo: "POST" }))[0], /^__Host-caudal-google-prueba=; .*Max-Age=0/);
});

test("no acepta una vuelta que no salió de aquí", async () => {
  const { ida, estado } = await entrar();
  salidas = []; contesta = canje();
  for (const r of [await vuelta("code=abc&state=inventado", ida), await vuelta(`code=abc&state=${estado}`, null)]) {
    assert.equal(r.headers.get("Location"), WEB + "/demo/?google=fallo");
    assert.equal(valor(r, "__Host-caudal-google"), undefined);
  }
  assert.equal(salidas.length, 0);
});

test("sin acceso a Drive o cancelando no queda conectado", async () => {
  const { ida, estado } = await entrar();
  assert.equal((await vuelta(`error=access_denied&state=${estado}`, ida)).headers.get("Location"), WEB + "/demo/?google=no");
  contesta = canje({ scope: "openid" });
  const r = await vuelta(`code=abc&state=${estado}`, ida);
  assert.equal(r.headers.get("Location"), WEB + "/demo/?google=no"); assert.equal(valor(r, "__Host-caudal-google"), undefined);
});

test("solo olvida la llave si Google dice que ya no vale", async () => {
  const { ida, estado } = await entrar();
  contesta = canje();
  const llave = valor(await vuelta(`code=abc&state=${estado}`, ida), "__Host-caudal-google");
  const permiso = (cookie) => pide("/api/google/permiso", { metodo: "POST", cabeceras: { "X-Caudal": "1", Cookie: cookie } });
  contesta = () => Response.json({ error: "temporarily_unavailable" }, { status: 503 });
  let r = await permiso(llave); assert.equal(r.status, 502); assert.equal(galletas(r).length, 0);
  contesta = () => Response.json({ error: "invalid_grant" }, { status: 400 });
  r = await permiso(llave); assert.equal(r.status, 401); assert.match(galletas(r)[0], /Max-Age=0/);
  assert.equal((await permiso("__Host-caudal-google=roto.roto")).status, 401);
  assert.equal((await permiso("")).status, 401);
});

test("el tráiler se sirve a trozos", async () => {
  const { onRequestGet } = await import("../../functions/trailer-1.mp4.js");
  const ASSETS = { fetch: async () => new Response("0123456789", { headers: { ETag: '"a"', "Content-Type": "video/mp4", "Content-Length": "10" } }) };
  const trozo = async (headers = {}) => {
    const r = await onRequestGet({ request: new Request(WEB + "/trailer-1.mp4", { headers }), env: { ASSETS } });
    return [r.status, r.headers.get("Content-Range"), await r.text()];
  };
  assert.deepEqual(await trozo(), [200, null, "0123456789"]);
  assert.deepEqual(await trozo({ Range: "bytes=0-1" }), [206, "bytes 0-1/10", "01"]);
  assert.deepEqual(await trozo({ Range: "bytes=7-" }), [206, "bytes 7-9/10", "789"]);
  assert.deepEqual(await trozo({ Range: "bytes=7-99" }), [206, "bytes 7-9/10", "789"]);
  assert.deepEqual(await trozo({ Range: "bytes=-3" }), [206, "bytes 7-9/10", "789"]);
  assert.deepEqual(await trozo({ Range: "bytes=10-" }), [416, "bytes */10", ""]);
  assert.deepEqual(await trozo({ Range: "bytes=raro" }), [200, null, "0123456789"]);
  assert.deepEqual(await trozo({ Range: "bytes=0-1", "If-Range": '"b"' }), [200, null, "0123456789"]);
  assert.deepEqual(await trozo({ Range: "bytes=0-1", "If-Range": '"a"' }), [206, "bytes 0-1/10", "01"]);
});
