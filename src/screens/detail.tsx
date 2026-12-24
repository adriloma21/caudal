import { useState } from "react";
import { CirclePause, CirclePlay, CircleX, Pencil, Trash2 } from "lucide-react";
import { addDays, show } from "@/components/curve/payment-calendar/dates";
import { chargesIn, money, nextCharge, perText, stateOf, termOf, type Charge, type State, type Sub } from "@/lib/subs";
import { Tile } from "@/ui/tile";

export const longDay = (day: string, today: string) => show(day, "es-ES", { day: "numeric", month: "long", ...(day.slice(0, 4) !== today.slice(0, 4) && { year: "numeric" }) });
const STATUS = { paid: "Pagado", due: "Pendiente", failed: "Falló" };

export function Detail({ sub, day, today, onEdit, onState, onMark, onDelete }: { sub: Sub; day?: string; today: string; onEdit: () => void; onState: (s: State) => void; onMark: (day: string, mark: "paid" | "failed") => void; onDelete: () => void }) {
  const [sure, setSure] = useState(false);
  const term = termOf(sub), state = stateOf(sub), next = nextCharge(sub, today);
  const past = chargesIn(sub, sub.terms[0]!.from, today, today).reverse();
  const chosen = day ? chargesIn(sub, day, day, today)[0] : undefined, list = past.filter((c) => c.key !== chosen?.key).slice(0, 12);
  const row = (c: Charge) => (
    <li key={c.key}>
      <span className="grow"><b>{longDay(c.day, today)}</b><small data-status={c.status}>{STATUS[c.status]} · {money(c.cents)}</small></span>
      {c.day <= today && c.status !== "failed" && <button type="button" className="small" onClick={() => onMark(c.day, "failed")}>Marcar fallido</button>}
      {c.day <= today && c.status !== "paid" && <button type="button" className="small" onClick={() => onMark(c.day, "paid")}>Marcar pagado</button>}
    </li>
  );
  return (
    <>
      <div className="hero">
        <span className="tile huge"><Tile look={sub.look} name={sub.name} /></span>
        <p className="price">{money(term.cents)} <span>/ {perText(term.every)}</span></p>
        <p className="soft">{state === "paused" ? "En pausa" : state === "cancelled" ? "Cancelada" : next ? next.day === today ? "Se cobra hoy" : next.day === addDays(today, 1) ? "Se cobra mañana" : `Próximo cobro: ${longDay(next.day, today)}` : ""}</p>
      </div>
      {chosen && <section><h3>Este cobro</h3><ul className="history">{row(chosen)}</ul></section>}
      <div className="actions">
        {state !== "cancelled" && <button type="button" onClick={onEdit}><Pencil />Editar</button>}
        {state === "active" ? <button type="button" onClick={() => onState("paused")}><CirclePause />Pausar</button> : <button type="button" onClick={() => onState("active")}><CirclePlay />Reactivar</button>}
        {state !== "cancelled" && <button type="button" onClick={() => onState("cancelled")}><CircleX />Dar de baja</button>}
      </div>
      <p className="note">Aquí solo llevas la cuenta: para darte de baja de verdad, hazlo también en su web o con la empresa.</p>
      {list.length > 0 && <section><h3>{chosen ? "Otros cobros" : "Últimos cobros"}</h3><ul className="history">{list.map(row)}</ul></section>}
      {sure ? <div className="sure" role="alert"><p>Se borrará {sub.name} con todo su historial. No se puede deshacer.</p><div><button type="button" className="small" onClick={() => setSure(false)}>Conservar</button><button type="button" className="small danger" onClick={onDelete}>Eliminar</button></div></div>
        : <button type="button" className="quiet" onClick={() => setSure(true)}><Trash2 />Eliminar</button>}
    </>
  );
}
