import { addDays } from "../components/curve/payment-calendar/dates";
import { chargesIn, daysOf, type Category, type Every, type Sub, type Term } from "./subs";

/** Lo pagado en un año: por mes (12 importes) y, para el año o uno de sus meses, por suscripción y por categoría. */
export interface Spent { total: number; months: number[]; subs: { sub: Sub; cents: number }[]; categories: { category: Category; cents: number }[] }
/** Solo cuenta lo ya cobrado: ni lo pendiente ni lo fallido. `month` va de 0 a 11. */
export function spentIn(subs: Sub[], year: number, month: number | null, today: string): Spent {
  const months = Array<number>(12).fill(0), bySub: Spent["subs"] = [], byCategory = new Map<Category, number>();
  for (const sub of subs) {
    let cents = 0;
    for (const c of chargesIn(sub, `${year}-01-01`, `${year}-12-31`, today)) {
      if (c.status !== "paid") continue;
      const m = Number(c.day.slice(5, 7)) - 1;
      months[m]! += c.cents;
      if (month === null || month === m) cents += c.cents;
    }
    if (!cents) continue;
    bySub.push({ sub, cents });
    byCategory.set(sub.category, (byCategory.get(sub.category) ?? 0) + cents);
  }
  const most = (a: { cents: number }, b: { cents: number }) => b.cents - a.cents;
  return { total: bySub.reduce((n, s) => n + s.cents, 0), months, subs: bySub.sort(most), categories: [...byCategory].map(([category, cents]) => ({ category, cents })).sort(most) };
}
/** El primer año con algo apuntado. */
export const firstYear = (subs: Sub[], today: string) => subs.reduce((y, s) => Math.min(y, Number(s.terms[0]!.from.slice(0, 4))), Number(today.slice(0, 4)));

export interface PriceChange { sub: Sub; day: string; from: number; to: number; /** la moneda, si no son euros */ code?: string; every: Every }
const full = ({ cents, split, fx }: Term) => (fx ? fx.total ?? fx.cents : split?.total ?? cents);
/** Cambios del precio completo con la misma frecuencia, del más reciente al más antiguo. Repartirla de otra forma no es un cambio de precio. */
export function priceChanges(subs: Sub[]): PriceChange[] {
  return subs.flatMap((sub) => {
    // unas condiciones que se corrigieron antes de cobrar nada no fueron nunca un precio
    const real = sub.terms.filter((t, i) => { const next = sub.terms[i + 1]; return !next || daysOf(t, t.from, addDays(next.from, -1)).length > 0; });
    return real.slice(1).flatMap((t, i) => {
      const old = real[i]!, from = full(old), to = full(t), code = t.fx?.code;
      return from !== to && old.fx?.code === code && old.every === t.every ? [{ sub, day: t.from, from, to, ...(code && { code }), every: t.every }] : [];
    });
  }).sort((a, b) => b.day.localeCompare(a.day));
}
