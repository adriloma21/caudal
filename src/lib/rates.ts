import { addDays } from "../components/curve/payment-calendar/dates";
import { chargesIn, stateOf, termOf, type Fx, type Split, type Sub, type Term } from "./subs";

/** El BCE y, detrás, Frankfurter, que publica lo mismo: los móviles sin actualizar no reconocen el certificado del BCE. */
export const SOURCES = ["https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml", "https://api.frankfurter.dev/v1/latest"];
/** Cuántas unidades de cada moneda vale un euro, el día `day`. `at`: cuándo se consultó. */
export interface Rates { day: string; at: number; per: Record<string, number> }
const OLD = 6 * 3_600_000;
export const isOld = (r: Rates | null, now: number) => !r || now - r.at > OLD || r.at > now;

/** Lee la respuesta de cualquiera de las dos; null si no es lo que se esperaba. */
export function parseRates(xml: string, at: number): Rates | null {
  if (xml.trimStart().startsWith("{")) {
    try {
      const { base, date, rates } = JSON.parse(xml), per = Object.fromEntries(Object.entries(rates ?? {}).filter((e): e is [string, number] => typeof e[1] === "number" && e[1] > 0));
      return base === "EUR" && /^\d{4}-\d{2}-\d{2}$/.test(date) && per.USD ? { day: date, at, per } : null;
    } catch { return null; }
  }
  const day = /time=['"](\d{4}-\d{2}-\d{2})['"]/.exec(xml)?.[1], per: Rates["per"] = {};
  for (const [, code, rate] of xml.matchAll(/currency=['"]([A-Z]{3})['"]\s+rate=['"]([\d.]+)['"]/g)) if (Number(rate) > 0) per[code!] = Number(rate);
  return day && per.USD ? { day, at, per } : null;
}
/** La primera que responda bien. */
export async function fetchRates(get: (url: string) => Promise<string>, now: () => number): Promise<Rates> {
  for (const url of SOURCES) { const r = await get(url).then((t) => parseRates(t, now()), () => null); if (r) return r; }
  throw new Error("rates");
}
export function readRates(text: string | null): Rates | null {
  try { const r = JSON.parse(text ?? ""); return typeof r?.day === "string" && typeof r.at === "number" && r.per?.USD > 0 ? r : null; } catch { return null; }
}

const euros = (cents: number, rate: number) => Math.max(1, Math.round(cents / rate));
/** De lo escrito en otra moneda a lo que guarda la app: euros, y al lado el importe original. */
export const convert = (cents: number, split: Split | undefined, code: string, rate: number, day: string): { cents: number; split?: Split; fx: Fx } =>
  ({ cents: euros(cents, rate), ...(split && { split: { ...split, total: euros(split.total, rate) } }), fx: { code, cents, ...(split && { total: split.total }), rate, day } });

/** Pone al día los euros de lo que falta por cobrar. Lo ya cobrado se queda con el cambio que tenía. Si nada cambia, devuelve la misma lista. */
export function refreshRates(subs: Sub[], rates: Rates, today: string): Sub[] {
  const next = subs.map((sub) => {
    const term = termOf(sub), { fx } = term, rate = fx && rates.per[fx.code];
    if (!fx || !rate || fx.day >= rates.day || stateOf(sub) !== "active" || (term.kind === "once" && term.anchor < today)) return sub;
    const fresh: Term = { ...term, ...convert(fx.cents, term.split && { ...term.split, total: fx.total ?? fx.cents }, fx.code, rate, rates.day) };
    const same = fresh.cents === term.cents && fresh.split?.total === term.split?.total;
    const charged = !same && chargesIn(sub, term.from, addDays(today, -1), today).length > 0;
    return { ...sub, terms: charged ? [...sub.terms, { ...fresh, from: today }] : [...sub.terms.slice(0, -1), fresh] };
  });
  return next.some((s, i) => s !== subs[i]) ? next : subs;
}
