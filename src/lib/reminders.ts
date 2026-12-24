import { addDays } from "../components/curve/payment-calendar/dates";
import { chargesIn, money, nextCharge, type Charge, type Sub } from "./subs";

export interface Reminder { id: number; at: Date; title: string; body: string }
export const REMIND: [number | null, string][] = [[null, "Sin aviso"], [0, "El mismo día"], [1, "1 día antes"], [2, "2 días antes"], [3, "3 días antes"], [7, "1 semana antes"]];
const HOUR = 10, DAYS = 400, MOST = 200; // Android admite 500 alarmas por app
const when = (n: number) => (n === 0 ? "Hoy" : n === 1 ? "Mañana" : n === 7 ? "En una semana" : `En ${n} días`);

/** Los cobros de los próximos meses o, si no hay ninguno, el siguiente aunque falten años. */
function upcoming(sub: Sub, today: string): Charge[] {
  const soon = chargesIn(sub, today, addDays(today, DAYS), today).filter((c) => c.status === "due"), next = soon.length ? null : nextCharge(sub, today);
  return next ? [next] : soon;
}
/** Los próximos avisos, del más cercano al más lejano. */
export function planReminders(subs: Sub[], today: string, now: Date): Reminder[] {
  return subs
    .flatMap((sub) => (sub.remind === null ? [] : upcoming(sub, today).map((c) => {
      const [y, m, d] = addDays(c.day, -sub.remind!).split("-").map(Number) as [number, number, number];
      return { at: new Date(y, m - 1, d, HOUR), title: `${when(sub.remind!)} se cobra ${sub.name}`, body: money(c.cents) };
    })))
    .filter((r) => r.at > now)
    .sort((a, b) => a.at.getTime() - b.at.getTime())
    .slice(0, MOST)
    .map((r, i) => ({ id: i + 1, ...r }));
}
