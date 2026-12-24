import { useState } from "react";
import { copyText } from "@/lib/device";
import { parseLink, searchLink } from "@/lib/link";
import { CirclePause, CirclePlay, CircleX, ExternalLink, Pencil, RotateCw, Trash2 } from "lucide-react";
import { addDays, show } from "@/components/curve/payment-calendar/dates";
import { chargesIn, expiryOf, inTrial, costText, money, nextCharge, perText, priceText, spanText, splitText, stateOf, termOf, type Charge, type State, type Sub } from "@/lib/subs";
import { Tile } from "@/ui/tile";

export const longDay = (day: string, today: string) => show(day, "es-ES", { day: "numeric", month: "long", ...(day.slice(0, 4) !== today.slice(0, 4) && { year: "numeric" }) });
const STATUS = { paid: "Pagado", due: "Pendiente", failed: "Falló", ends: "Caduca" };

export function Detail({ sub, day, today, onEdit, onRenew, onState, onMark, onUnmark, onDelete }: { sub: Sub; day?: string; today: string; onEdit: () => void; onRenew: () => void; onState: (s: State) => void; onMark: (day: string, mark: "paid" | "failed") => void; onUnmark: (day: string) => void; onDelete: () => void }) {
  const [sure, setSure] = useState(false), [copied, setCopied] = useState("");
  const link = sub.link ? parseLink(sub.link) : null;
  const copy = () => void copyText(sub.account!).then(() => setCopied("Copiado"), () => setCopied("No se ha podido"));
  const term = termOf(sub), state = stateOf(sub), next = nextCharge(sub, today), end = expiryOf(sub), trial = inTrial(sub, today);
  const past = chargesIn(sub, sub.terms[0]!.from, today, today).reverse();
  const chosen = day ? chargesIn(sub, day, day, today)[0] : undefined, list = past.filter((c) => c.key !== chosen?.key).slice(0, 12);
  const row = (c: Charge) => (
    <li key={c.key}>
      <span className="grow"><b>{longDay(c.day, today)}</b><small data-status={c.status}>{STATUS[c.status]} · {money(c.cents)}</small></span>
      {c.day <= today && c.status !== "failed" && <button type="button" className="small" onClick={() => onMark(c.day, "failed")}>Marcar fallido</button>}
      {c.day <= today && c.status !== "paid" && <button type="button" className="small" onClick={() => onMark(c.day, "paid")}>Marcar pagado</button>}
      {c.day > today && c.status === "paid" && <button type="button" className="small" onClick={() => onUnmark(c.day)}>Deshacer</button>}
    </li>
  );
  return (
    <>
      <div className="hero">
        <span className="tile huge"><Tile look={sub.look} name={sub.name} /></span>
        <p className="price">{priceText(term)} <span>{end ? spanText(term.every) : `/ ${perText(term.every)}`}</span></p>
        {term.fx && <p className="soft">Unos {money(term.cents)}, al cambio del {longDay(term.fx.day, today)}</p>}
        {term.split && <p className="soft">{splitText(term.split, term.fx).replace(/^t/, "T")}</p>}
        <p className="soft">{state === "paused" ? "En pausa" : state === "cancelled" ? "Cancelada" : trial ? `Prueba gratis hasta el ${longDay(term.anchor, today)}` : end && !next ? end < today ? `Caducó el ${longDay(end, today)}` : end === today ? "Caduca hoy" : `Caduca el ${longDay(end, today)}` : next ? next.day === today ? "Se cobra hoy" : next.day === addDays(today, 1) ? "Se cobra mañana" : `Próximo cobro: ${longDay(next.day, today)}` : ""}</p>
      </div>
      {chosen && <section><h3>Este cobro</h3><ul className="history">{row(chosen)}</ul></section>}
      <div className="actions">
        {state !== "cancelled" && <button type="button" onClick={onEdit}><Pencil />Editar</button>}
        {state === "active" && end ? <button type="button" onClick={onRenew}><RotateCw />Renovar</button> : state === "active" ? <button type="button" onClick={() => onState("paused")}><CirclePause />Pausar</button> : <button type="button" onClick={() => onState("active")}><CirclePlay />Reactivar</button>}
        {state !== "cancelled" && !end && <button type="button" onClick={() => onState("cancelled")}><CircleX />Dar de baja</button>}
      </div>
      {!end && <p className="note">{trial && `Si no la cancelas antes, ese día se cobrarán ${costText(term)}. `}Aquí solo llevas la cuenta: para darte de baja de verdad, hazlo también en su web o con la empresa.</p>}
      {(link || (!end && state !== "cancelled")) && <a className="out" href={link ?? searchLink(sub.name)} target="_blank" rel="noreferrer"><span>{link ? "Abrir la web para cancelar" : "Buscar cómo cancelarla"}</span><ExternalLink aria-hidden="true" /></a>}
      {(sub.account || sub.note) && <section><h3>Tus datos</h3>
        {sub.account && <div className="about"><span className="grow"><small>Cuenta</small><b>{sub.account}</b></span><button type="button" className="small" onClick={copy} aria-live="polite">{copied || "Copiar"}</button></div>}
        {sub.note && <div className="about"><span className="grow"><small>Notas</small><p>{sub.note}</p></span></div>}
      </section>}
      {list.length > 0 && <section><h3>{chosen ? "Otros cobros" : "Últimos cobros"}</h3><ul className="history">{list.map(row)}</ul></section>}
      {sure ? <div className="sure" role="alert"><p>Se borrará {sub.name} con todo su historial. No se puede deshacer.</p><div><button type="button" className="small" onClick={() => setSure(false)}>Conservar</button><button type="button" className="small danger" onClick={onDelete}>Eliminar</button></div></div>
        : <button type="button" className="quiet" onClick={() => setSure(true)}><Trash2 />Eliminar</button>}
    </>
  );
}
