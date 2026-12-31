// Un Google Drive de mentira para probar la copia en el móvil virtual, sin cuenta ni internet:
//   node compose/drive-falso.mjs   y   gradlew assembleRelease -Pdrive=http://10.0.2.2:8799
// /_version?ultima=9.0&minima=4.8&motivo=… cambia lo que la app lee para avisar de una versión nueva.
// /_ver enseña los archivos, /_falla?n=503 hace fallar todo (n=0 lo arregla) y /_otro cambia la copia como si fuera otro móvil.
import { createServer } from "node:http";

const files = new Map(); let n = 0, fail = 0, turn = 0, version = { ultima: "0", minima: "0", motivo: "" };
const add = (name, body) => { files.set(`f${++n}`, { name, body, at: ++turn }); return `f${n}`; };
createServer(async (q, r) => {
  let sent = ""; for await (const part of q.setEncoding("utf8")) sent += part;
  const { pathname, searchParams } = new URL(q.url, "http://x"), id = pathname.split("/").at(-1);
  // para probar también la versión web, que pregunta desde un navegador
  r.setHeader("Access-Control-Allow-Origin", "*"); r.setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type"); r.setHeader("Access-Control-Allow-Methods", "GET, POST, PATCH, DELETE");
  if (q.method === "OPTIONS") return r.writeHead(204).end();
  const json = (x) => r.setHeader("Content-Type", "application/json").end(JSON.stringify(x));
  if (pathname === "/_ver") return json([...files].map(([k, f]) => ({ id: k, name: f.name, subs: JSON.parse(f.body).subs?.map((s) => s.name), cifrado: JSON.parse(f.body).kdf ? f.body : undefined })));
  if (pathname === "/_version") return json(version = { ...version, ...Object.fromEntries(searchParams) });
  if (pathname === "/version.json") return json(version);
  if (pathname === "/_falla") { fail = Number(searchParams.get("n")); return json({ fail }); }
  if (pathname === "/_otro") {
    const f = [...files.values()].find((x) => x.name.endsWith("suscripciones.json")), c = JSON.parse(f.body);
    if (c.kdf) return json({ error: "está cifrada" });
    c.subs = c.subs.slice(1); c.stamp = `otro${++n}`; c.savedAt = new Date().toISOString(); f.body = JSON.stringify(c); return json({ subs: c.subs.length });
  }
  console.log(q.method, decodeURIComponent(q.url).slice(0, 140));
  if (fail) return r.writeHead(fail).end("{}");
  if (!/^Bearer ./.test(q.headers.authorization ?? "")) return r.writeHead(401).end();
  if (pathname.endsWith("/about")) return json({ user: { emailAddress: "ana@ejemplo.es" } });
  if (q.method === "POST") { const [, meta, body] = sent.split("\r\n\r\n"); return json({ id: add(JSON.parse(meta.split("\r\n--")[0]).name, body.split("\r\n--")[0]) }); }
  if (q.method === "PATCH") { Object.assign(files.get(id), { body: sent, at: ++turn }); return json({}); }
  if (q.method === "DELETE") { files.delete(id); return r.writeHead(204).end(); }
  if (searchParams.get("alt")) return files.has(id) ? r.end(files.get(id).body) : r.writeHead(404).end();
  const [, not, name] = /name (!?)= '(.+?)'/.exec(searchParams.get("q"));
  json({ files: [...files].filter(([, f]) => (f.name === name) !== !!not).sort(([, a], [, b]) => not ? 0 : b.at - a.at).map(([k, f]) => ({ id: k, name: f.name })) });
}).listen(8799, () => console.log("Drive de mentira en el 8799"));
