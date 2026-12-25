// La web y su intermediario en este ordenador, para probarlos sin publicar nada:
//   cd compose && ./gradlew -p sitio jsBrowserDistribution && node intermediario/local.mjs
// Abre http://localhost:8123/?prueba (datos inventados). Sin los secretos de Google no hay copia en Drive.
import { createServer } from "node:http";
import { readFileSync } from "node:fs";
import { extname, join, normalize, sep } from "node:path";
import { fileURLToPath } from "node:url";
import worker from "./worker.js";

const PUERTO = Number(process.env.PUERTO || 8123);
const WEB = fileURLToPath(new URL("../sitio/build/dist/js/productionExecutable", import.meta.url));
const TIPOS = { ".html": "text/html; charset=utf-8", ".js": "text/javascript", ".css": "text/css", ".json": "application/json", ".txt": "text/plain; charset=utf-8",
  ".svg": "image/svg+xml", ".png": "image/png", ".ttf": "font/ttf", ".webmanifest": "application/manifest+json" };
const NORMAS = readFileSync(join(WEB, "_headers"), "utf8").match(/Content-Security-Policy: (.*)/)[1].trim();

const ASSETS = {
  async fetch(pedido) {
    let ruta = normalize(join(WEB, decodeURIComponent(new URL(pedido.url).pathname)));
    if (ruta.endsWith(sep)) ruta += "index.html";
    if (!ruta.startsWith(WEB + sep)) return new Response(null, { status: 404 });
    try { return new Response(readFileSync(ruta), { headers: { "Content-Type": TIPOS[extname(ruta)] || "application/octet-stream", "Content-Security-Policy": NORMAS, "Cache-Control": "no-store" } }); }
    catch { return new Response(null, { status: 404 }); }
  },
};

createServer(async (q, r) => {
  try {
    const cabeceras = new Headers(Object.entries(q.headers).map(([k, v]) => [k, String(v)]));
    const x = await worker.fetch(new Request(`http://localhost:${PUERTO}${q.url}`, { method: q.method, headers: cabeceras }),
      { ASSETS, GOOGLE_CLIENT_ID: process.env.GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET: process.env.GOOGLE_CLIENT_SECRET });
    const salida = Object.fromEntries(x.headers); const galletas = x.headers.getSetCookie(); if (galletas.length) salida["set-cookie"] = galletas;
    r.writeHead(x.status, salida); r.end(Buffer.from(await x.arrayBuffer()));
  } catch (e) { console.error(e); r.writeHead(500); r.end(); }
}).listen(PUERTO, "localhost", () => console.log(`Caudal en http://localhost:${PUERTO}/?prueba`));
