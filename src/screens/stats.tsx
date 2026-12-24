import { useState } from "react";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { show } from "@/components/curve/payment-calendar/dates";
import { firstYear, priceChanges, spentIn } from "@/lib/stats";
import { CATEGORIES, foreign, money, rateText, type Sub } from "@/lib/subs";
import { Tile } from "@/ui/tile";
import { longDay } from "./detail";

const MONTHS = Array.from({ length: 12 }, (_, m) => show(`2026-${String(m + 1).padStart(2, "0")}-01`, "es-ES", { month: "long" }));
const percent = new Intl.NumberFormat("es-ES", { style: "percent", maximumFractionDigits: 0, signDisplay: "exceptZero" });

export function Stats({ subs, today, onOpen }: { subs: Sub[]; today: string; onOpen: (sub: Sub) => void }) {
  const now = Number(today.slice(0, 4)), first = firstYear(subs, today);
  const [year, setYear] = useState(now), [month, setMonth] = useState<number | null>(null);
  const spent = spentIn(subs, year, month, today), most = Math.max(...spent.months), changes = priceChanges(subs);
  const last = year === now ? Number(today.slice(5, 7)) - 1 : 11;
  const go = (n: number) => { setYear(year + n); setMonth(null); };
  return (
    <>
      <section>
        <div className="year">
          <button type="button" className="round" aria-label="Año anterior" disabled={year <= first} onClick={() => go(-1)}><ChevronLeft /></button>
          <h3>{year}</h3>
          <button type="button" className="round" aria-label="Año siguiente" disabled={year >= now} onClick={() => go(1)}><ChevronRight /></button>
        </div>
        <div className="spent" aria-live="polite"><b>{money(spent.total)}</b><span>{month === null ? `Pagado en ${year}` : `Pagado en ${MONTHS[month]}`}{year === now && (month === null || month === last) ? ", hasta hoy" : ""}</span></div>
        {most > 0 && <div className="bars" role="group" aria-label={`Pagado cada mes de ${year}`}>
          <span className="top" aria-hidden="true">{money(most)}</span>
          {spent.months.map((cents, m) => (
            <button key={m} type="button" disabled={m > last} aria-pressed={month === m} aria-label={`${MONTHS[m]}: ${money(cents)}`} data-dim={(month !== null && month !== m) || undefined} onClick={() => setMonth(month === m ? null : m)}>
              <span><i style={{ height: `${(cents / most) * 100}%` }} data-none={!cents || undefined} /></span><small>{MONTHS[m]![0]!.toUpperCase()}</small>
            </button>
          ))}
        </div>}
        {most > 0 && <button type="button" className="unlink" style={{ visibility: month === null ? "hidden" : undefined }} onClick={() => setMonth(null)}>Ver todo el año</button>}
      </section>
      {spent.total === 0 ? <p className="empty">{month === null ? "Este año no hay nada pagado." : "Ese mes no pagaste nada."}</p> : <>
        <section className="split"><h3>Por categoría</h3>
          <ul>{spent.categories.map((p) => <li key={p.category}><span>{CATEGORIES[p.category]}</span><b>{money(p.cents)}</b><i style={{ width: `${(p.cents / spent.categories[0]!.cents) * 100}%` }} /></li>)}</ul>
        </section>
        <section><h3>Por suscripción</h3>
          <ul className="rows">{spent.subs.map(({ sub, cents }) => <li key={sub.id}><button type="button" className="row" onClick={() => onOpen(sub)}><span className="tile"><Tile look={sub.look} name={sub.name} /></span><span className="grow"><b>{sub.name}</b></span><span className="cost"><b>{money(cents)}</b></span></button></li>)}</ul>
        </section>
      </>}
      <section><h3>Cambios de precio</h3>
        {changes.length === 0 ? <p className="note">Ninguna ha cambiado de precio. Cuando una suba, edita su importe y quedará apuntado aquí.</p>
          : <ul className="rows">{changes.map((c) => <li key={`${c.sub.id}-${c.day}`}><button type="button" className="row" onClick={() => onOpen(c.sub)}>
            <span className="tile"><Tile look={c.sub.look} name={c.sub.name} /></span>
            <span className="grow"><b>{c.sub.name}</b><small>De {c.code ? foreign(c.from, c.code) : money(c.from)} a {c.code ? foreign(c.to, c.code) : money(c.to)} {rateText(c.every)}</small><small>Desde el {longDay(c.day, today)}</small></span>
            <span className="cost"><b>{c.to > c.from ? "Sube" : "Baja"}</b><small>{percent.format(c.to / c.from - 1)}</small></span>
          </button></li>)}</ul>}
      </section>
    </>
  );
}
