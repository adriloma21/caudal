import { useState, type FormEvent } from "react";
import { longDay } from "./detail";
import { ChevronRight, Plus, Search } from "lucide-react";
import { BRANDS, COLORS, COMMON, plain } from "@/lib/services";
import { REMIND } from "@/lib/reminders";
import { CATEGORIES, createSub, customEvery, EVERY, isPreset, nextDay, parseAmount, partsOf, termOf, UNITS, type Category, type Draft, type Look, type Preset, type Sub, type Unit } from "@/lib/subs";
import { GLYPHS, Tile } from "@/ui/tile";

export type Start = Pick<Draft, "name" | "category" | "look">;
const ALL: Start[] = [...COMMON, ...Object.entries(BRANDS).map(([brand, b]) => ({ name: b.name, category: b.category, look: { brand, color: b.bg } }))];

export function Picker({ onPick }: { onPick: (start: Start) => void }) {
  const [text, setText] = useState("");
  const found = ALL.filter((s) => plain(s.name).includes(plain(text)));
  return (
    <>
      <label className="search"><Search aria-hidden="true" /><input type="search" placeholder="Busca un servicio" aria-label="Busca un servicio" value={text} onChange={(e) => setText(e.target.value)} /></label>
      <button type="button" className="row own" onClick={() => onPick({ name: text.trim(), category: "other", look: { glyph: "card", color: COLORS[0]! } })}>
        <span className="tile plus"><Plus /></span><span className="grow">{text.trim() ? `Crear «${text.trim()}»` : "Crear una propia"}</span><ChevronRight className="soft" />
      </button>
      <div className="services">
        {found.map((s) => <button key={s.name} type="button" onClick={() => onPick(s)}><span className="tile big"><Tile look={s.look} name={s.name} /></span><span>{s.name}</span></button>)}
      </div>
    </>
  );
}

export function Form({ sub, start, today, onSave }: { sub?: Sub; start: Start; today: string; onSave: (draft: Draft) => void }) {
  const term = sub && termOf(sub);
  const [name, setName] = useState(start.name), [category, setCategory] = useState<Category>(start.category), [look, setLook] = useState<Look>(start.look);
  const [amount, setAmount] = useState(term ? (term.cents / 100).toFixed(2).replace(".", ",") : "");
  const [choice, setChoice] = useState<Preset | "own">(!term ? "month" : isPreset(term.every) ? term.every : "own"), [day, setDay] = useState(sub ? nextDay(sub, today) : today);
  const [remind, setRemind] = useState<number | null>(sub ? sub.remind : 1);
  const own = term && !isPreset(term.every) ? partsOf(term.every) : null;
  const [count, setCount] = useState(own ? String(own[0]) : "2"), [unit, setUnit] = useState<Unit>(own?.[1] ?? "y");
  const every = choice === "own" ? customEvery(count, unit) : choice;
  const [tried, setTried] = useState(false);
  const cents = parseAmount(amount), noName = !name.trim(), noDay = !/^\d{4}-\d{2}-\d{2}$/.test(day);
  // al apuntar algo ya pagado, enseña cuándo toca otra vez
  const draft = !noDay && every && { name, category, look, remind, cents: cents ?? 0, every, day }, again = !sub && draft && day < today ? nextDay(createSub("", draft), today) : null;

  const submit = (e: FormEvent) => {
    e.preventDefault();
    setTried(true);
    if (noName || cents === null || noDay || !every) return;
    onSave({ name: name.trim(), category, look, remind, cents, every, day });
  };
  return (
    <form onSubmit={submit} noValidate>
      <div className="hero">
        <span className="tile huge"><Tile look={look} name={name} /></span>
        <label className="amount" data-bad={(tried && cents === null) || undefined}>
          <input inputMode="decimal" autoComplete="off" placeholder="0,00" aria-label="Importe en euros" aria-invalid={tried && cents === null} value={amount} onChange={(e) => setAmount(e.target.value)} style={{ width: `${Math.max(4, amount.length) - 0.35}ch` }} /><span>€</span>
        </label>
        {tried && cents === null && <p className="error" role="alert">Escribe un importe, por ejemplo 12,99</p>}
      </div>

      <fieldset><legend>Se cobra cada</legend>
        <div className="chips">{(Object.keys(EVERY) as Preset[]).map((k) => <label key={k} className="chip"><input type="radio" name="every" checked={choice === k} onChange={() => setChoice(k)} />{EVERY[k].per.replace(/^./, (c) => c.toUpperCase())}</label>)}
          <label className="chip"><input type="radio" name="every" checked={choice === "own"} onChange={() => setChoice("own")} />Personalizado</label></div>
        {choice === "own" && <div className="custom">
          <span>Cada</span>
          <input inputMode="numeric" autoComplete="off" maxLength={2} aria-label="Cantidad" aria-invalid={!every} value={count} onFocus={(e) => e.target.select()} onChange={(e) => setCount(e.target.value.replace(/\D/g, ""))} />
          <select aria-label="Unidad" value={unit} onChange={(e) => setUnit(e.target.value as Unit)}>{Object.entries(UNITS).map(([k, t]) => <option key={k} value={k}>{t}</option>)}</select>
        </div>}
        {tried && !every && <p className="error" role="alert">Escribe un número del 1 al 99</p>}
      </fieldset>

      <div className="fields">
        <label className="field"><span>Nombre</span><input value={name} maxLength={40} autoComplete="off" placeholder="Mi gimnasio" aria-invalid={tried && noName} onChange={(e) => setName(e.target.value)} /></label>
        {tried && noName && <p className="error" role="alert">Ponle un nombre</p>}
        <label className="field"><span>{sub ? "Próximo cobro" : "Fecha de pago"}</span><input type="date" value={day} min="2000-01-01" max="2100-12-31" aria-invalid={tried && noDay} onChange={(e) => setDay(e.target.value)} /></label>
        {tried && noDay && <p className="error" role="alert">Elige una fecha</p>}
        {!sub && !noDay && <p className="hint">{again ? `El siguiente será el ${longDay(again, today)}.` : "Si ya lo pagaste, pon el día en que lo compraste."}</p>}
        <label className="field"><span>Aviso</span><select value={String(remind)} onChange={(e) => setRemind(e.target.value === "null" ? null : Number(e.target.value))}>{REMIND.map(([v, t]) => <option key={t} value={String(v)}>{t}</option>)}</select></label>
        <label className="field"><span>Categoría</span><select value={category} onChange={(e) => setCategory(e.target.value as Category)}>{Object.entries(CATEGORIES).map(([k, t]) => <option key={k} value={k}>{t}</option>)}</select></label>
      </div>

      {!look.brand && <>
        <fieldset><legend>Icono</legend><div className="picks">{Object.entries(GLYPHS).map(([k, [Icon, label]]) => <label key={k} className="pick"><input type="radio" name="glyph" aria-label={label} checked={look.glyph === k} onChange={() => setLook({ ...look, glyph: k })} /><Icon /></label>)}</div></fieldset>
        <fieldset><legend>Color</legend><div className="picks">{COLORS.map((c, i) => <label key={c} className="pick color" style={{ color: c }}><input type="radio" name="color" aria-label={`Color ${i + 1}`} checked={look.color === c} onChange={() => setLook({ ...look, color: c })} /><i /></label>)}</div></fieldset>
      </>}
      {sub && <p className="note">Si cambias el precio, la frecuencia o la fecha, los cobros anteriores se quedan como estaban.</p>}
      <button className="main">{sub ? "Guardar cambios" : "Añadir suscripción"}</button>
    </form>
  );
}
