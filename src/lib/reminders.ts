import { addDays } from "../components/curve/payment-calendar/dates";
import { chargesIn, expiryOf, inTrial, money, nextCharge, perText, rateText, stateOf, termOf, type Charge, type Sub } from "./subs";

export interface Reminder { id: number; at: Date; title: string; body: string }
export const REMIND: [number | null, string][] = [[null, "Sin aviso"], [0, "El mismo día"], [1, "1 día antes"], [2, "2 días antes"], [3, "3 días antes"], [7, "1 semana antes"], [14, "2 semanas antes"], [30, "1 mes antes"]];
const HOUR = 10, DAYS = 400, MOST = 200; // Android admite 500 alarmas por app
const when = (n: number) => (n === 0 ? "Hoy" : n === 1 ? "Mañana" : n === 7 ? "En una semana" : n === 14 ? "En dos semanas" : `En ${n} días`);

/** Los cobros de los próximos meses o, si no hay ninguno, el siguiente aunque falten años. */
function upcoming(sub: Sub, today: string): Charge[] {
  const soon = chargesIn(sub, today, addDays(today, DAYS), today).filter((c) => c.status === "due"), next = soon.length ? null : nextCharge(sub, today);
  return next ? [next] : soon;
}
interface Note { day: string; title: string; body: string }
function notes(sub: Sub, today: string): Note[] {
  const term = termOf(sub), end = expiryOf(sub), soon = when(sub.remind!), trial = inTrial(sub, today);
  const list = upcoming(sub, today).map((c) => trial && c.day === term.anchor
    ? { day: c.day, title: `${soon} acaba la prueba de ${sub.name}`, body: `Si no la cancelas, pagarás ${money(c.cents)} ${rateText(term.every)}.` }
    : { day: c.day, title: `${soon} se cobra ${sub.name}`, body: money(c.cents) });
  if (end && end >= today && stateOf(sub) === "active") list.push({ day: end, title: `${soon} caduca ${sub.name}`, body: `Pagaste ${money(term.cents)} por ${perText(term.every)}.` });
  return list;
}
/** Los próximos avisos, del más cercano al más lejano. */
export function planReminders(subs: Sub[], today: string, now: Date): Reminder[] {
  return subs
    .flatMap((sub) => (sub.remind === null ? [] : notes(sub, today).map(({ day, title, body }) => {
      const [y, m, d] = addDays(day, -sub.remind!).split("-").map(Number) as [number, number, number];
      return { at: new Date(y, m - 1, d, HOUR), title, body };
    })))
    .filter((r) => r.at > now)
    .sort((a, b) => a.at.getTime() - b.at.getTime())
    .slice(0, MOST)
    .map((r, i) => ({ id: i + 1, ...r }));
}
