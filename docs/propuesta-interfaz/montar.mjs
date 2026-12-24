// Mete los logos de la app en plantilla.html: node docs/propuesta-interfaz/montar.mjs → index.html
import { readFileSync, writeFileSync } from "node:fs";
const lee = (f) => readFileSync(new URL(f, import.meta.url), "utf8");
const kt = lee("../../compose/app/src/main/java/com/suscripciones/calendario/ui/Marcas.kt");
const viveza = (h) => { const c = [0, 2, 4].map((i) => parseInt(h.substr(i, 2), 16)); return Math.max(...c) - Math.min(...c); };
const M = {};
for (const [, id, n, fondo, tinta, d] of kt.matchAll(/"(\w+)" to Marca\("([^"]+)", [^,]+, 0xFF(\w{6}), 0xFF(\w{6})(?:, "([^"]+)")?/g))
  if ("synergym netflix spotify disney youtube icloud playstation chatgpt audible movistar nordvpn twitch duolingo crunchyroll applemusic dropbox discord strava filmin nintendo".includes(id))
    M[id] = { n, c: `#${viveza(tinta) > viveza(fondo) ? tinta : fondo}`, ...(d && { d }) };
M.synergym = { n: "Synergym", c: "#1FB5A8", img: `data:image/png;base64,${readFileSync(new URL("../../src/assets/synergym.png", import.meta.url)).toString("base64")}` };
writeFileSync(new URL("index.html", import.meta.url), lee("plantilla.html").replace("/*MARCAS*/{}", () => JSON.stringify(M)));
console.log(Object.keys(M).length, "marcas");
