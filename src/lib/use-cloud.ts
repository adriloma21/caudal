import { useCallback, useEffect, useRef, useState } from "react";
import { registerPlugin } from "@capacitor/core";
import { Preferences } from "@capacitor/preferences";
import { CloudError, decide, drive, linked, pack, readLink, type Copy, type Link, type Reason, type Version } from "./cloud";
import { onResume } from "./device";
import type { Sub } from "./subs";

interface Google { authorize(o: { ask: boolean; account?: string; expired?: string }): Promise<{ token: string }> }
// en el navegador solo sirve para probar la pantalla durante el desarrollo
const Google = registerPlugin<Google>("Google", import.meta.env.DEV ? { web: { authorize: async () => ({ token: "dev" }) } } : {});
const REASONS: Reason[] = ["signin", "setup", "noservices", "cancelled", "offline"];
const token = (ask: boolean, account?: string) => async (expired?: string) => {
  try { return (await Google.authorize({ ask, account, expired })).token; }
  catch (e: any) { throw new CloudError(REASONS.find((r) => r === e?.code) ?? "other", e?.message); }
};
const KEY = "cloud";
/** Sin preguntar nada, y siempre con la cuenta que se eligió. */
const quiet = (email: string) => drive(token(false, email));

export interface Cloud {
  link: Link | null; busy: boolean; problem: Reason | null;
  /** La copia de Drive, cuando no coincide con lo de aquí y hay que elegir. */
  clash: Copy | null;
  /** Ya se ha comparado con Drive, o no hay cuenta: se puede cambiar algo sin que choque con otro móvil. */
  settled: boolean;
  connect(): void; sync(): void; keep(which: "drive" | "phone"): void; disconnect(): void;
  versions(): Promise<Version[]>; open(v: Version): Promise<Sub[]>;
  /** Pone aquí y en Drive las suscripciones de una versión anterior. false si no se ha llegado a cambiar nada. */
  restore(subs: Sub[]): Promise<boolean>;
}

export function useCloud(subs: Sub[] | undefined, replace: (subs: Sub[]) => Promise<void>): Cloud {
  const [link, setLink] = useState<Link | null>(null), [busy, setBusy] = useState(false), [problem, setProblem] = useState<Reason | null>(null), [clash, setClash] = useState<Copy | null>(null), [known, setKnown] = useState(false), [done, setDone] = useState(false);
  const now = useRef({ subs, link, replace }), running = useRef(false), again = useRef(false);
  now.current.subs = subs; now.current.replace = replace;

  const remember = async (next: Link | null) => {
    now.current.link = next;
    setLink(next);
    await (next ? Preferences.set({ key: KEY, value: JSON.stringify(next) }) : Preferences.remove({ key: KEY }));
  };
  /** Un trabajo cada vez; si llega otro mientras tanto, se repite la comprobación al acabar. */
  const run = useCallback(async (job: () => Promise<void>) => {
    if (running.current) { again.current = true; return; }
    running.current = true;
    setBusy(true); setDone(false);
    try { await job(); setProblem(null); }
    catch (e) { setProblem(e instanceof CloudError ? e.reason : "other"); again.current = false; }
    running.current = false;
    setBusy(false);
    if (again.current) { again.current = false; void run(check); } else setDone(true);
  }, []);

  // primero los datos: si la app se cierra a medias, nunca parecerá que lo viejo de aquí es un cambio nuevo
  const pull = async (email: string, copy: Copy) => { await now.current.replace(copy.subs); await remember(linked(email, copy)); };
  const settle = async (start: Link) => {
    const here = now.current.subs;
    if (!here) return;
    const cloud = quiet(start.email), remote = await cloud.read();
    // si ha cambiado algo mientras se leía, se vuelve a mirar con lo nuevo
    if (now.current.subs !== here) { again.current = true; return; }
    const what = decide(remote, here, start);
    setClash(what === "ask" ? remote : null);
    if (what === "push") await remember(linked(start.email, await cloud.write(remote, here)));
    else if (what === "pull") await pull(start.email, remote!);
    else if (what === "same" && start.stamp !== remote!.stamp) await remember(linked(start.email, remote!));
  };
  const check = async () => { if (now.current.link) await settle(now.current.link); };

  useEffect(() => {
    void Preferences.get({ key: KEY }).then(({ value }) => { const l = readLink(value); now.current.link = l; setLink(l); setKnown(true); });
    const go = () => { if (now.current.link) void run(check); }, off = onResume(go);
    addEventListener("online", go);
    return () => { off(); removeEventListener("online", go); };
  }, [run]);
  const on = link !== null, ready = subs !== undefined;
  useEffect(() => { if (on && ready) void run(check); }, [on, ready, run]);
  // tras un cambio espera un poco, para no subir una copia por cada toque
  useEffect(() => {
    if (!link || !subs || pack(subs) === link.base) return;
    const t = setTimeout(() => void run(check), 2500);
    return () => clearTimeout(t);
  }, [subs, link, run]);

  return {
    link, busy, problem, clash, settled: known && (!link || (done && !clash)),
    connect: () => void run(async () => {
      const t = await token(true)();
      const old = now.current.link, email = await drive(async (expired) => { if (expired) throw new CloudError("signin"); return t; }).email();
      // otra cuenta es otra copia: lo recordado de la anterior no vale
      const start = old?.email === email ? old : { email, stamp: null, base: null, savedAt: null };
      await remember(start);
      await settle(start);
    }),
    sync: () => void run(check),
    keep: (which) => void run(async () => {
      const { link: l, subs: here } = now.current;
      if (!l || !here || !clash) return;
      const cloud = quiet(l.email), remote = await cloud.read();
      // la copia ha vuelto a cambiar mientras se decidía: se pregunta otra vez con la nueva
      if (remote && remote.stamp !== clash.stamp) { setClash(remote); return; }
      if (which === "drive" && remote) { await cloud.archive(here); await pull(l.email, remote); }
      else await remember(linked(l.email, await cloud.write(remote, here)));
      setClash(null);
    }),
    versions: () => (now.current.link ? quiet(now.current.link.email).versions() : Promise.resolve([])),
    open: async (v) => (await quiet(now.current.link!.email).open(v.file)).subs,
    restore: async (old) => {
      let ok = false;
      await run(async () => {
        const { link: l, subs: here } = now.current;
        if (!l || !here) return;
        const cloud = quiet(l.email), remote = await cloud.read();
        // lo de aquí que aún no estuviera en Drive también se aparta
        if (!remote || pack(remote.subs) !== pack(here)) await cloud.archive(here);
        await now.current.replace(old);
        ok = true;
        await remember(linked(l.email, await cloud.write(remote, old)));
        setClash(null);
      });
      return ok;
    },
    disconnect: () => { setClash(null); setProblem(null); void remember(null); },
  };
}
