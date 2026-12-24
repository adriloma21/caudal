import { isSub } from "./store";
import type { Sub } from "./subs";

/** La copia que hay en Drive. `stamp` cambia cada vez que se guarda. */
export interface Copy { file: string; stamp: string; savedAt: string; subs: Sub[] }
/** Lo que este móvil recuerda de la última copia: sirve para saber quién ha cambiado desde entonces. */
export interface Link { email: string; stamp: string | null; base: string | null; savedAt: string | null }
export type Reason = "signin" | "setup" | "noservices" | "cancelled" | "offline" | "unreadable" | "refused" | "other";
export class CloudError extends Error { constructor(readonly reason: Reason, detail = "") { super(`${reason} ${detail}`); } }

const NAME = "suscripciones.json", FORMAT = 1;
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
  return {
    email: async (): Promise<string> => (await (await call(`${API}/about?fields=user(emailAddress)`)).json()).user?.emailAddress ?? "",
    async read(): Promise<Copy | null> {
      const q = new URLSearchParams({ spaces: "appDataFolder", q: `name = '${NAME}' and trashed = false`, orderBy: "modifiedTime desc", pageSize: "1", fields: "files(id)" });
      const file: string | undefined = (await (await call(`${API}/files?${q}`)).json()).files?.[0]?.id;
      if (!file) return null;
      let raw: any;
      try { raw = JSON.parse(await (await call(`${API}/files/${file}?alt=media`)).text()); }
      catch (e) { if (e instanceof CloudError) throw e; throw new CloudError("unreadable"); }
      // si no se entiende entera, mejor parar que guardar encima
      if (raw?.format !== FORMAT || typeof raw.stamp !== "string" || typeof raw.savedAt !== "string" || !Array.isArray(raw.subs) || !raw.subs.every(isSub)) throw new CloudError("unreadable");
      return { file, stamp: raw.stamp, savedAt: raw.savedAt, subs: raw.subs };
    },
    async write(file: string | null, subs: Sub[]): Promise<Copy> {
      const stamp = crypto.randomUUID(), savedAt = new Date().toISOString(), body = JSON.stringify({ format: FORMAT, stamp, savedAt, subs });
      if (file) await call(`${UPLOAD}/${file}?uploadType=media`, { method: "PATCH", headers: { "Content-Type": "application/json" }, body });
      else {
        const edge = `suscripciones-${stamp}`, part = (json: string) => `--${edge}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n${json}\r\n`;
        const r = await call(`${UPLOAD}?uploadType=multipart&fields=id`, { method: "POST", headers: { "Content-Type": `multipart/related; boundary=${edge}` }, body: `${part(JSON.stringify({ name: NAME, parents: ["appDataFolder"] }))}${part(body)}--${edge}--` });
        file = (await r.json()).id as string;
      }
      return { file, stamp, savedAt, subs };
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
