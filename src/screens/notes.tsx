import { CircleArrowUp, CircleMinus, CirclePlus } from "lucide-react";
import { KINDS, longDate, NOTES } from "@/lib/notes";

const ICONS = { added: CirclePlus, improved: CircleArrowUp, removed: CircleMinus };
export function Notes() {
  return (
    <ol className="releases">{NOTES.map((n, i) => (
      <li key={n.version}>
        <h3>{n.version}{i === 0 && <span className="mine">Tu versión</span>}</h3>
        <p className="note">{n.title} · {longDate(n.day)}</p>
        {KINDS.map(([k, label]) => { const Icon = ICONS[k]; return n[k] && <div key={k} className={`change ${k}`}><h4><Icon aria-hidden="true" />{label}</h4><ul>{n[k].map((t) => <li key={t}>{t}</li>)}</ul></div>; })}
      </li>))}
    </ol>
  );
}
