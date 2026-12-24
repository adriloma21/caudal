import { isSub } from "./store";
import type { Sub } from "./subs";

/** La copia que hay en Drive. `stamp` cambia cada vez que se guarda. */
export interface Copy { file: string; stamp: string; savedAt: string; subs: Sub[] }
/** Lo que este móvil recuerda de la última copia: sirve para saber quién ha cambiado desde entonces. */
export interface Link { email: string; stamp: string | null; base: string | null; savedAt: string | null }
export type Reason = "signin" | "setup" | "noservices" | "cancelled" | "offline" | "unreadable" | "refused" | "other";
export class CloudError extends Error { constructor(readonly reason: Reason, detail = "") { super(`${reason} ${detail}`); } }

/** Una copia anterior, que se apartó justo antes de sustituirla. */
export interface Version { file: string; savedAt: string; count: number }
const LAST = 10, DAYS = 30;
/** Las que ya no hacen falta: se quedan las 10 últimas y la última de cada día, hasta 30 días. `list` va de la más nueva a la más antigua. */
export function surplus(list: Version[]): Version[] {
  const seen = new Set<string>(), days = new Set<string>();
  return list.filter((v) => {
    if (seen.has(v.savedAt)) return true;
    seen.add(v.savedAt);
    const day = v.savedAt.slice(0, 10), first = !days.has(day) && days.size < DAYS;
    if (first) days.add(day);
    return seen.size > LAST && !first;
  });
}
/** Qué pasaría al cambiar `now` por `then`. */
export function compare(now: Sub[], then: Sub[]): { back: Sub[]; gone: Sub[]; changed: Sub[] } {
  const here = new Map(now.map((s) => [s.id, JSON.stringify(s)])), there = new Set(then.map((s) => s.id));
  return { back: then.filter((s) => !here.has(s.id)), gone: now.filter((s) => !there.has(s.id)), changed: then.filter((s) => here.has(s.id) && here.get(s.id) !== JSON.stringify(s)) };
}

const NAME = "suscripciones.json", FORMAT = 1, OLD = "version-";
const nameOf = (savedAt: string, count: number) => `${OLD}${savedAt}_${count}.json`;
const API = "https://www.googleapis.com/drive/v3", UPLOAD = "https://www.googleapis.com/upload/drive/v3/files";
export const pack = (subs: Sub[]) => JSON.stringify(subs);

/** Qué hacer con lo que hay a cada lado. "ask": los dos han cambiado y solo puede decidir la persona. */
export function decide(remote: Copy | null, subs: Sub[], link: Link): "same" | "push" | "pull" | "ask" {
  if (!remote) return "push";
  const here = pack(subs), there = pack(remote.subs);
  if (here === there) return "same";
  if (link.stamp === null || link.base === null) return !subs.length ? "pull" : !remote.subs.length ? "push" : "ask";
  if (remote.stamp === link.stamp) return "push";
  return here === link.base ? "pull" : "ask";
}

/** `token(old)` da un permiso vigente; si recibe uno caducado, lo descarta antes. */
export function drive(token: (old?: string) => Promise<string>, get: typeof fetch = (...a) => fetch(...a)) {
  const call = async (url: string, init: RequestInit = {}): Promise<Response> => {
    const send = async (t: string) => {
      try { return await get(url, { ...init, signal: AbortSignal.timeout(20_000), headers: { ...init.headers, Authorization: `Bearer ${t}` } }); }
      catch { throw new CloudError("offline"); }
    };
    const first = await token();
    let r = await send(first);
    if (r.status === 401) r = await send(await token(first));
    if (r.ok) return r;
    const text = await r.text().catch(() => "");
    if (r.status === 401) throw new CloudError("signin", text);
    if (/accessNotConfigured|SERVICE_DISABLED/.test(text)) throw new CloudError("setup", text);
    throw new CloudError(r.status === 403 ? "refused" : r.status >= 500 || r.status === 429 ? "offline" : "other", `${r.status} ${text}`);
  };
  const find = async (q: string, orderBy: string, pageSize: number): Promise<{ id: string; name: string }[]> =>
    (await (await call(`${API}/files?${new URLSearchParams({ spaces: "appDataFolder", q: `${q} and trashed = false`, orderBy, pageSize: String(pageSize), fields: "files(id,name)" })}`)).json()).files ?? [];
  const open = async (file: string): Promise<Copy> => {
    let raw: any;
    try { raw = JSON.parse(await (await call(`${API}/files/${file}?alt=media`)).text()); }
    catch (e) { if (e instanceof CloudError) throw e; throw new CloudError("unreadable"); }
    // si no se entiende entera, mejor parar que guardar encima
    if (raw?.format !== FORMAT || typeof raw.stamp !== "string" || typeof raw.savedAt !== "string" || !Array.isArray(raw.subs) || !raw.subs.every(isSub)) throw new CloudError("unreadable");
    return { file, stamp: raw.stamp, savedAt: raw.savedAt, subs: raw.subs };
  };
  const create = async (name: string, stamp: string, body: string): Promise<string> => {
    const edge = `suscripciones-${stamp}`, part = (json: string) => `--${edge}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${json}\r\n`;
    const r = await call(`${UPLOAD}?uploadType=multipart&fields=id`, { method: "POST", headers: { "Content-Type": `multipart/related; boundary=${edge}` }, body: `${part(JSON.stringify({ name, parents: ["appDataFolder"] }))}${part(body)}--${edge}--` });
    return (await r.json()).id;
  };
  const versions = async (): Promise<Version[]> => (await find(`name contains '${OLD}'`, "name desc", 100)).flatMap(({ id, name }) => {
    const m = /^version-(.+)_(\d+)\.json$/.exec(name);
    return m && !Number.isNaN(Date.parse(m[1]!)) ? [{ file: id, savedAt: m[1]!, count: Number(m[2]) }] : [];
  }).sort((a, b) => b.savedAt.localeCompare(a.savedAt));
  /** Aparta unas suscripciones como versión anterior y quita las que sobran. Una lista vacía no merece guardarse. */
  const archive = async (subs: Sub[], savedAt = new Date().toISOString()): Promise<void> => {
    if (!subs.length) return;
    const stamp = crypto.randomUUID();
    await create(nameOf(savedAt, subs.length), stamp, JSON.stringify({ format: FORMAT, stamp, savedAt, subs }));
    // si la limpieza falla no pasa nada: se repite la próxima vez
    try { for (const v of surplus(await versions())) await call(`${API}/files/${v.file}`, { method: "DELETE" }); } catch { /* ver arriba */ }
  };
  return {
    versions, open, archive,
    email: async (): Promise<string> => (await (await call(`${API}/about?fields=user(emailAddress)`)).json()).user?.emailAddress ?? "",
    async read(): Promise<Copy | null> {
      const [file] = await find(`name = '${NAME}'`, "modifiedTime desc", 1);
      return file ? open(file.id) : null;
    },
    /** Sustituye la copia `old`, que antes se aparta como versión anterior. */
    async write(old: Copy | null, subs: Sub[]): Promise<Copy> {
      const stamp = crypto.randomUUID(), savedAt = new Date().toISOString(), body = JSON.stringify({ format: FORMAT, stamp, savedAt, subs });
      if (old && pack(old.subs) !== pack(subs)) await archive(old.subs, old.savedAt);
      if (old) await call(`${UPLOAD}/${old.file}?uploadType=media`, { method: "PATCH", headers: { "Content-Type": "application/json" }, body });
      return { file: old?.file ?? await create(NAME, stamp, body), stamp, savedAt, subs };
    },
  };
}
export type Drive = ReturnType<typeof drive>;
export const linked = (email: string, c: Copy): Link => ({ email, stamp: c.stamp, base: pack(c.subs), savedAt: c.savedAt });

export function readLink(value: string | null): Link | null {
  try {
    const v = JSON.parse(value ?? "null"), text = (x: unknown) => x === null || typeof x === "string";
    return v && typeof v.email === "string" && text(v.stamp) && text(v.base) && text(v.savedAt) ? v : null;
  } catch { return null; }
}
