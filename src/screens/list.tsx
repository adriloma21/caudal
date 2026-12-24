import { show } from "@/components/curve/payment-calendar/dates";
import { fitOf, monthlyOf } from "@/lib/budget";
import { CATEGORIES, expiryOf, inTrial, isExpired, money, priceText, spanText, monthlyCents, nextCharge, rateText, stateOf, termOf, yearlyCents, type Category, type Sub } from "@/lib/subs";
import { Tile } from "@/ui/tile";
import { ChartColumn, ChevronRight } from "lucide-react";

export function List({ subs, today, budget, onOpen, onStats, onBudget }: { subs: Sub[]; today: string; budget: number | null; onStats: () => void; onBudget: () => void; onOpen: (sub: Sub) => void }) {
  const active = subs.filter((s) => stateOf(s) === "active" && !isExpired(s, today)).map((sub) => ({ sub, next: nextCharge(sub, today)?.day ?? expiryOf(sub) ?? "9999" })).sort((a, b) => a.next.localeCompare(b.next)).map((x) => x.sub);
  const resting = subs.filter((s) => stateOf(s) !== "active"), expired = subs.filter((s) => stateOf(s) === "active" && isExpired(s, today));
  // una prueba no cuesta nada hasta su primer cobro
  const paying = active.filter((s) => !inTrial(s, today)), short = (day: string) => show(day, "es-ES", { day: "numeric", month: "short", ...(day.slice(0, 4) !== today.slice(0, 4) && { year: "numeric" }) });
  const month = monthlyOf(subs, today), year = paying.reduce((n, s) => n + yearlyCents(termOf(s)), 0);
  const parts = (Object.keys(CATEGORIES) as Category[]).map((c) => ({ c, cents: paying.filter((s) => s.category === c).reduce((n, s) => n + monthlyCents(termOf(s)), 0) })).filter((p) => p.cents > 0).sort((a, b) => b.cents - a.cents);
  const row = (sub: Sub) => {
    const term = termOf(sub), next = nextCharge(sub, today), state = stateOf(sub), end = expiryOf(sub);
    return (
      <li key={sub.id}><button type="button" className="row" data-rest={state !== "active" || isExpired(sub, today) || undefined} onClick={() => onOpen(sub)}>
        <span className="tile"><Tile look={sub.look} name={sub.name} /></span>
        <span className="grow"><b>{sub.name}</b><small>{state === "paused" ? "En pausa" : state === "cancelled" ? "Cancelada" : inTrial(sub, today) ? `Prueba gratis hasta el ${short(termOf(sub).anchor)}` : next ? next.day === today ? "Hoy" : short(next.day) : end ? `${end > today ? "Caduca el" : "Caducó el"} ${short(end)}` : ""}</small></span>
        <span className="cost"><b>{money(term.cents)}</b><small>{term.fx && `${priceText(term)} `}{end ? spanText(term.every) : rateText(term.every)}</small></span>
      </button></li>
    );
  };
  const fit = budget === null ? null : fitOf(subs, budget, today);
  const limit = !fit ? <button type="button" className="unlink" onClick={onBudget}>Poner un tope al mes</button> : (
    <button type="button" className="limit" data-over={fit.over > 0 || undefined} onClick={onBudget}>
      <span className="ends"><b>{fit.over ? `Te pasas ${money(fit.over)}` : fit.left ? `Te quedan ${money(fit.left)}` : "Estás justo en el tope"}</b><small>Tope: {money(budget!)} al mes</small></span>
      <span className="gauge"><i style={{ width: `${Math.min(100, (fit.spent / budget!) * 100)}%` }} /></span>
      {fit.later > 0 && <small>Cuando acaben tus pruebas gratis te pasarás {money(fit.later)}.</small>}
    </button>
  );
  const stats = <button type="button" className="row stats" onClick={onStats}><ChartColumn aria-hidden="true" /><span className="grow"><b>Estadísticas</b><small>Lo que has pagado cada mes</small></span><ChevronRight aria-hidden="true" className="soft" /></button>;
  return (
    <>
      <h1>Suscripciones</h1>
      {subs.length === 0 && <p className="empty">Todavía no hay ninguna. Pulsa + para añadir la primera.</p>}
      {active.length > 0 && <>
        <dl className="totals"><div><dt>Al mes, de media</dt><dd>{money(month)}</dd></div><div><dt>Al año</dt><dd>{money(year)}</dd></div></dl>
        {limit}
        {stats}
        {parts.length > 0 && <section className="split"><h2>En qué se va cada mes</h2>
          <ul>{parts.map((p) => <li key={p.c}><span>{CATEGORIES[p.c]}</span><b>{money(p.cents)}</b><i style={{ width: `${(p.cents / parts[0]!.cents) * 100}%` }} /></li>)}</ul>
        </section>}
        <section><h2>Activas</h2><ul className="rows">{active.map(row)}</ul></section>
      </>}
      {subs.length > 0 && active.length === 0 && stats}
      {expired.length > 0 && <section><h2>Caducadas</h2><ul className="rows">{expired.map(row)}</ul></section>}
      {resting.length > 0 && <section><h2>En pausa o canceladas</h2><ul className="rows">{resting.map(row)}</ul></section>}
    </>
  );
}
