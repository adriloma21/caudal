import { isTime, TIME } from "./reminders";
import { CATEGORIES, isEvery, type Sub } from "./subs";

export type Theme = "auto" | "light" | "dark";
export interface Data { subs: Sub[]; theme: Theme; /** hora de los avisos, "HH:MM" */ time: string; /** tope al mes en céntimos */ budget: number | null; /** pedir huella o PIN al abrir */ lock: boolean }
/** Lo mínimo que hace falta de Preferences, para poder probarlo. */
export interface Box { get(o: { key: string }): Promise<{ value: string | null }>; set(o: { key: string; value: string }): Promise<void> }
const KEY = "data";
const empty = (): Data => ({ subs: [], theme: "auto", time: TIME, budget: null, lock: false });

const isDay = (v: unknown) => typeof v === "string" && /^\d{4}-\d{2}-\d{2}$/.test(v) && !Number.isNaN(Date.parse(v));
const isSplit = (v: any) => v === undefined || (Number.isInteger(v?.total) && (v.people === undefined || (Number.isInteger(v.people) && v.people > 1)));
const isFx = (v: any) => v === undefined || (/^[A-Z]{3}$/.test(v?.code) && Number.isInteger(v.cents) && (v.total === undefined || Number.isInteger(v.total)) && v.rate > 0 && isDay(v.day));
export function isSub(v: any): v is Sub {
  return !!v && typeof v.id === "string" && typeof v.name === "string" && v.category in CATEGORIES && typeof v.look?.color === "string"
    && [v.account, v.link, v.note].every((t) => t === undefined || typeof t === "string")
    && (v.remind === null || Number.isInteger(v.remind))
    && Array.isArray(v.terms) && v.terms.length > 0 && v.terms.every((t: any) => isDay(t?.from) && isDay(t?.anchor) && isEvery(t.every) && Number.isInteger(t.cents) && [undefined, "once", "trial"].includes(t.kind) && isSplit(t.split) && isFx(t.fx))
    && Array.isArray(v.gaps) && v.gaps.every((g: any) => isDay(g?.from) && (g.to === null || isDay(g.to))) && !!v.marks && typeof v.marks === "object";
}

/** Si algo guardado no se entiende, lo deja aparte antes de seguir, para no perderlo al guardar. */
export async function load(box: Box): Promise<Data & { damaged: boolean }> {
  const { value } = await box.get({ key: KEY });
  if (!value) return { ...empty(), damaged: false };
  let raw: any = null;
  try { raw = JSON.parse(value); } catch { /* se trata abajo */ }
  const list: unknown[] = Array.isArray(raw?.subs) ? raw.subs : [], subs = list.filter(isSub);
  const damaged = !Array.isArray(raw?.subs) || subs.length !== list.length;
  if (damaged) await box.set({ key: `${KEY}-damaged-${Date.now()}`, value });
  return { subs, theme: ["light", "dark"].includes(raw?.theme) ? raw.theme : "auto", time: isTime(raw?.time) ? raw.time : TIME, budget: Number.isInteger(raw?.budget) && raw.budget > 0 ? raw.budget : null, lock: raw?.lock === true, damaged };
}
export const save = (box: Box, { subs, theme, time, budget, lock }: Data) => box.set({ key: KEY, value: JSON.stringify({ subs, theme, time, budget, lock }) });
