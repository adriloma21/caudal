import { addDays } from "../components/curve/payment-calendar/dates";
import { chargesIn, costText, expiryOf, inTrial, money, nextCharge, rateText, spanText, splitText, stateOf, termOf, type Charge, type Sub } from "./subs";

/** `pay`: avisa de un cobro normal, que se puede dar por pagado desde el propio aviso. */
export interface Reminder { id: number; at: Date; title: string; body: string; sub: string; day: string; pay: boolean }
export const REMIND: [number | null, string][] = [[null, "Sin aviso"], [0, "El mismo día"], [1, "1 día antes"], [2, "2 días antes"], [3, "3 días antes"], [7, "1 semana antes"], [14, "2 semanas antes"], [30, "1 mes antes"]];
export const TIME = "10:00";
export const isTime = (v: unknown): v is string => typeof v === "string" && /^([01]\d|2[0-3]):[0-5]\d$/.test(v);
const DAYS = 400, MOST = 200; // Android admite 500 alarmas por app
const when = (n: number) => (n === 0 ? "Hoy" : n === 1 ? "Mañana" : n === 7 ? "En una semana" : n === 14 ? "En dos semanas" : `En ${n} días`);

/** Los cobros de los próximos meses o, si no hay ninguno, el siguiente aunque falten años. */
export function upcoming(sub: Sub, today: string): Charge[] {
  const soon = chargesIn(sub, today, addDays(today, DAYS), today).filter((c) => c.status === "due"), next = soon.length ? null : nextCharge(sub, today);
  return next ? [next] : soon;
}
/** Siempre el mismo número para el mismo aviso: si se reutilizara, el botón de uno que sigue en pantalla dejaría de funcionar. */
function idOf(key: string, used: Set<number>): number {
  let h = 2166136261;
  for (const c of key) h = Math.imul(h ^ c.codePointAt(0)!, 16777619);
  let id = (h >>> 2) + 1000; // positivo y lejos del límite de 32 bits
  while (used.has(id)) id++;
  used.add(id);
  return id;
}
interface Note { day: string; title: string; body: string; pay?: boolean }
function notes(sub: Sub, today: string): Note[] {
  const term = termOf(sub), end = expiryOf(sub), soon = when(sub.remind!), trial = inTrial(sub, today);
  const list = upcoming(sub, today).map((c) => trial && c.day === term.anchor
    ? { day: c.day, title: `${soon} acaba la prueba de ${sub.name}`, body: `Si no la cancelas, pagarás ${costText({ ...term, cents: c.cents })} ${rateText(term.every)}.` }
    : { day: c.day, title: `${soon} se cobra ${sub.name}`, body: c.cents !== term.cents ? money(c.cents) : term.split ? `${costText(term)}, ${splitText(term.split, term.fx)}` : costText(term), pay: true });
  if (end && end >= today && stateOf(sub) === "active") list.push({ day: end, title: `${soon} caduca ${sub.name}`, body: `Pagaste ${costText(term)} ${spanText(term.every)}.` });
  return list;
}
/** Los próximos avisos, del más cercano al más lejano. */
export function planReminders(subs: Sub[], today: string, now: Date, time = TIME): Reminder[] {
  const [hour, minute] = time.split(":").map(Number) as [number, number], used = new Set<number>();
  return subs
    .flatMap((sub) => (sub.remind === null ? [] : notes(sub, today).map(({ day, title, body, pay = false }) => {
      const [y, m, d] = addDays(day, -sub.remind!).split("-").map(Number) as [number, number, number];
      return { at: new Date(y, m - 1, d, hour, minute), title, body, sub: sub.id, day, pay };
    })))
    .filter((r) => r.at > now)
    .sort((a, b) => a.at.getTime() - b.at.getTime())
    .slice(0, MOST)
    .map((r) => ({ id: idOf(`${r.sub}|${r.day}|${r.pay}`, used), ...r }));
}
