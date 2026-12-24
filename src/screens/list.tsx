import { show } from "@/components/curve/payment-calendar/dates";
import { CATEGORIES, EVERY, money, monthlyCents, nextCharge, stateOf, termOf, yearlyCents, type Category, type Sub } from "@/lib/subs";
import { Tile } from "@/ui/tile";

export function List({ subs, today, onOpen }: { subs: Sub[]; today: string; onOpen: (sub: Sub) => void }) {
  const active = subs.filter((s) => stateOf(s) === "active").map((sub) => ({ sub, next: nextCharge(sub, today)?.day ?? "9999" })).sort((a, b) => a.next.localeCompare(b.next)).map((x) => x.sub);
  const resting = subs.filter((s) => stateOf(s) !== "active");
  const month = active.reduce((n, s) => n + monthlyCents(termOf(s)), 0), year = active.reduce((n, s) => n + yearlyCents(termOf(s)), 0);
  const parts = (Object.keys(CATEGORIES) as Category[]).map((c) => ({ c, cents: active.filter((s) => s.category === c).reduce((n, s) => n + monthlyCents(termOf(s)), 0) })).filter((p) => p.cents > 0).sort((a, b) => b.cents - a.cents);
  const row = (sub: Sub) => {
    const term = termOf(sub), next = nextCharge(sub, today), state = stateOf(sub);
    return (
      <li key={sub.id}><button type="button" className="row" data-rest={state !== "active" || undefined} onClick={() => onOpen(sub)}>
        <span className="tile"><Tile look={sub.look} name={sub.name} /></span>
        <span className="grow"><b>{sub.name}</b><small>{state === "paused" ? "En pausa" : state === "cancelled" ? "Cancelada" : next ? `${next.day === today ? "Hoy" : show(next.day, "es-ES", { day: "numeric", month: "short", ...(next.day.slice(0, 4) !== today.slice(0, 4) && { year: "numeric" }) })}` : ""}</small></span>
        <span className="cost"><b>{money(term.cents)}</b><small>{term.every === "week" ? "a la semana" : `al ${EVERY[term.every].per}`}</small></span>
      </button></li>
    );
  };
  return (
    <>
      <h1>Suscripciones</h1>
      {subs.length === 0 && <p className="empty">Todavía no hay ninguna. Pulsa + para añadir la primera.</p>}
      {active.length > 0 && <>
        <dl className="totals"><div><dt>Al mes, de media</dt><dd>{money(month)}</dd></div><div><dt>Al año</dt><dd>{money(year)}</dd></div></dl>
        <section className="split"><h2>En qué se va cada mes</h2>
          <ul>{parts.map((p) => <li key={p.c}><span>{CATEGORIES[p.c]}</span><b>{money(p.cents)}</b><i style={{ width: `${(p.cents / parts[0]!.cents) * 100}%` }} /></li>)}</ul>
        </section>
        <section><h2>Activas</h2><ul className="rows">{active.map(row)}</ul></section>
      </>}
      {resting.length > 0 && <section><h2>En pausa o canceladas</h2><ul className="rows">{resting.map(row)}</ul></section>}
    </>
  );
}
