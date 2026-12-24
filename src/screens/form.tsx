import { useState, type FormEvent } from "react";
import { addDays } from "@/components/curve/payment-calendar/dates";
import { longDay } from "./detail";
import { convert } from "@/lib/rates";
import type { Exchange } from "@/lib/use-rates";
import { ChevronDown, ChevronRight, Plus, Search } from "lucide-react";
import { BRANDS, COLORS, COMMON, plain } from "@/lib/services";
import { overWith } from "@/lib/budget";
import { parseLink } from "@/lib/link";
import { REMIND } from "@/lib/reminders";
import { CATEGORIES, CURRENCIES, createSub, foreign, customEvery, EVERY, expiryOf, inTrial, isPreset, kindOf, lastPaid, money, nextDay, parseAmount, partsOf, shareOf, termOf, UNITS, type Category, type Draft, type Kind, type Look, type Preset, type Sub, type Unit } from "@/lib/subs";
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

const SHARES: [number | "own" | null, string][] = [[null, "No"], [2, "Entre 2"], [3, "Entre 3"], [4, "Entre 4"], [5, "Entre 5"], [6, "Entre 6"], ["own", "Otra parte"]];
const plainAmount = (cents: number) => (cents / 100).toFixed(2).replace(".", ",");
const KINDS: [Kind, string][] = [["renew", "Se renueva"], ["once", "Pago único"], ["trial", "Prueba gratis"]];
const PERIOD: Record<Kind, string> = { renew: "Se cobra cada", once: "Dura", trial: "Después se cobra cada" };

/** `again`: es la renovación de un pago único, no una corrección. */
export function Form({ sub, again: renewing, start, today, subs, budget, exchange, onSave }: { sub?: Sub; again?: boolean; subs: Sub[]; budget: number | null; exchange: Exchange; start: Start; today: string; onSave: (draft: Draft) => void }) {
  const term = sub && termOf(sub);
  const [name, setName] = useState(start.name), [category, setCategory] = useState<Category>(start.category), [look, setLook] = useState<Look>(start.look);
  const [amount, setAmount] = useState(term ? plainAmount(term.fx ? term.fx.total ?? term.fx.cents : term.split?.total ?? term.cents) : "");
  const [share, setShare] = useState<number | "own" | null>(term?.split ? term.split.people ?? "own" : null), [mine, setMine] = useState(term?.split && !term.split.people ? plainAmount(term.fx?.cents ?? term.cents) : "");
  const [code, setCode] = useState(term?.fx?.code ?? "EUR"), sign = CURRENCIES[code]?.[1] ?? (code === "EUR" ? "€" : code);
  const { rates } = exchange, latest = rates?.per[code], rate = code === "EUR" ? null : latest ? { rate: latest, day: rates!.day } : term?.fx?.code === code ? term.fx : undefined;
  const [choice, setChoice] = useState<Preset | "own">(!term ? "month" : isPreset(term.every) ? term.every : "own"), [day, setDay] = useState(sub && !renewing ? nextDay(sub, today) : today);
  const [kind, setKind] = useState<Kind>(!sub ? "renew" : kindOf(sub) !== "trial" || inTrial(sub, today) ? kindOf(sub) : "renew"), [touched, setTouched] = useState(false);
  const [warned, setWarned] = useState(false);
  // cada tipo pregunta por una fecha distinta: propone la suya mientras no se haya tocado
  const choose = (k: Kind) => {
    setKind(k);
    if (!touched) setDay(k === "trial" ? addDays(today, 14) : !sub || renewing ? today : k === kindOf(sub) ? nextDay(sub, today) : k === "once" ? lastPaid(sub, today) ?? nextDay(sub, today) : expiryOf(sub) ?? nextDay(sub, today));
    if (!sub && !warned) setRemind(k === "once" ? 7 : k === "trial" ? 2 : 1);
  };
  const [remind, setRemind] = useState<number | null>(sub ? sub.remind : 1);
  const own = term && !isPreset(term.every) ? partsOf(term.every) : null;
  const [count, setCount] = useState(own ? String(own[0]) : "2"), [unit, setUnit] = useState<Unit>(own?.[1] ?? "y");
  const every = choice === "own" ? customEvery(count, unit) : choice;
  const [account, setAccount] = useState(sub?.account ?? ""), [web, setWeb] = useState(sub?.link ?? ""), [note, setNote] = useState(sub?.note ?? "");
  const link = parseLink(web), badLink = web.trim() !== "" && link === null;
  const [tried, setTried] = useState(false);
  // el importe grande es siempre el precio completo; `cents`, lo que pagas tú
  const total = parseAmount(amount), part = parseAmount(mine), badPart = share === "own" && (part === null || (total !== null && part > total));
  // en la moneda elegida; a euros se pasa justo después
  const typed = total === null || badPart ? null : share === null ? total : share === "own" ? part : shareOf(total, share);
  const parts = total === null || share === null || typed === total ? undefined : { total, ...(share !== "own" && { people: share }) };
  const paid = typed === null || rate === undefined ? null : rate ? convert(typed, parts, code, rate.rate, rate.day) : { cents: typed, split: parts, fx: undefined }, cents = paid?.cents ?? null, split = paid?.split, fx = paid?.fx;
  const noName = !name.trim(), noDay = !/^\d{4}-\d{2}-\d{2}$/.test(day);
  // al apuntar algo ya pagado, enseña cuándo toca otra vez
  const draft = !noDay && every && { name, category, look, remind, cents: cents ?? 0, every, day, kind, split, fx }, preview = draft && createSub("", draft), again = !sub && kind === "renew" && draft && day < today ? nextDay(createSub("", draft), today) : null, end = preview && expiryOf(preview), late = kind === "trial" && !noDay && day < today;

  const over = draft && cents !== null && !late ? overWith(subs, sub ? { ...createSub(sub.id, draft), gaps: sub.gaps } : createSub("", draft), budget, today) : 0;

  const submit = (e: FormEvent) => {
    e.preventDefault();
    setTried(true);
    if (noName || cents === null || noDay || !every || late || badLink) return;
    onSave({ name: name.trim(), category, look, remind, cents, every, day, kind, split, fx, account: account.trim() || undefined, link: link ?? undefined, note: note.trim() || undefined });
  };
  return (
    <form onSubmit={submit} noValidate>
      <div className="hero">
        <span className="tile huge"><Tile look={look} name={name} /></span>
        <label className="amount" data-bad={(tried && total === null) || undefined}>
          <input inputMode="decimal" autoComplete="off" placeholder="0,00" aria-label={share === null ? "Importe" : "Precio completo"} aria-invalid={tried && total === null} value={amount} onChange={(e) => setAmount(e.target.value)} style={{ width: `${Math.max(4, amount.length) - 0.35}ch` }} />
          <span className="coin">{sign}<ChevronDown aria-hidden="true" /><select aria-label="Moneda" value={code} onChange={(e) => { setCode(e.target.value); if (e.target.value !== "EUR") exchange.load(); }}><option value="EUR">Euros (€)</option>{Object.entries(CURRENCIES).map(([k, [t, s]]) => <option key={k} value={k}>{t} ({s})</option>)}{code !== "EUR" && !CURRENCIES[code] && <option value={code}>{code}</option>}</select></span>
        </label>
        {share !== null && <p className="soft">Precio completo</p>}
        {rate ? cents !== null && <p className="soft">{split ? "Tu parte: unos" : "Unos"} {money(cents)}, al cambio del {longDay(rate.day, today)}</p>
          : rate === undefined && (exchange.failed ? <><p className="error" role="alert">No se ha podido consultar el cambio. Revisa la conexión.</p><button type="button" className="small" onClick={exchange.load}>Reintentar</button></> : <p className="soft" role="status">Buscando el cambio…</p>)}
        {tried && total === null && <p className="error" role="alert">Escribe un importe, por ejemplo 12,99</p>}
      </div>

      <fieldset><legend>Tipo</legend>
        <div className="chips">{KINDS.map(([k, t]) => <label key={k} className="chip"><input type="radio" name="kind" checked={kind === k} onChange={() => choose(k)} />{t}</label>)}</div>
      </fieldset>
      <fieldset><legend>{PERIOD[kind]}</legend>
        <div className="chips">{(Object.keys(EVERY) as Preset[]).map((k) => <label key={k} className="chip"><input type="radio" name="every" checked={choice === k} onChange={() => setChoice(k)} />{EVERY[k].per.replace(/^./, (c) => c.toUpperCase())}</label>)}
          <label className="chip"><input type="radio" name="every" checked={choice === "own"} onChange={() => setChoice("own")} />Personalizado</label></div>
        {choice === "own" && <div className="custom">
          <span>{kind === "once" ? "Durante" : "Cada"}</span>
          <input inputMode="numeric" autoComplete="off" maxLength={2} aria-label="Cantidad" aria-invalid={!every} value={count} onFocus={(e) => e.target.select()} onChange={(e) => setCount(e.target.value.replace(/\D/g, ""))} />
          <select aria-label="Unidad" value={unit} onChange={(e) => setUnit(e.target.value as Unit)}>{Object.entries(UNITS).map(([k, t]) => <option key={k} value={k}>{t}</option>)}</select>
        </div>}
        {tried && !every && <p className="error" role="alert">Escribe un número del 1 al 99</p>}
      </fieldset>

      <fieldset><legend>¿La compartes?</legend>
        <div className="chips">{SHARES.map(([k, t]) => <label key={t} className="chip"><input type="radio" name="share" checked={share === k} onChange={() => setShare(k)} />{t}</label>)}</div>
        {share === "own" && <div className="custom part"><span>Yo pago</span><input inputMode="decimal" autoComplete="off" placeholder="0,00" aria-label="Tu parte" aria-invalid={tried && badPart} value={mine} onChange={(e) => setMine(e.target.value)} /><span>{sign}</span></div>}
        {tried && badPart && <p className="error" role="alert">{part === null ? "Escribe cuánto pagas tú" : "Tu parte no puede ser mayor que el precio"}</p>}
        {share !== null && share !== "own" && typed !== null && <p className="hint">Tu parte: {code === "EUR" ? money(typed) : foreign(typed, code)}. Es lo que cuenta en la app.</p>}
      </fieldset>

      <div className="fields">
        <label className="field"><span>Nombre</span><input value={name} maxLength={40} autoComplete="off" placeholder="Mi gimnasio" aria-invalid={tried && noName} onChange={(e) => setName(e.target.value)} /></label>
        {tried && noName && <p className="error" role="alert">Ponle un nombre</p>}
        <label className="field"><span>{kind === "trial" ? "La prueba acaba el" : kind === "once" || !sub ? "Fecha de pago" : "Próximo cobro"}</span><input type="date" value={day} min="2000-01-01" max="2100-12-31" aria-invalid={tried && (noDay || late)} onChange={(e) => { setTouched(true); setDay(e.target.value); }} /></label>
        {tried && noDay && <p className="error" role="alert">Elige una fecha</p>}
        {tried && late && <p className="error" role="alert">Elige una fecha que no haya pasado</p>}
        {kind === "trial" ? <p className="hint">Ese día será el primer cobro si no la cancelas antes.</p> : kind === "once" ? end && <p className="hint">{end > today ? "Caduca" : "Caducó"} el {longDay(end, today)}.</p>
        : !sub && !noDay && <p className="hint">{again ? `El siguiente será el ${longDay(again, today)}.` : "Si ya lo pagaste, pon el día en que lo compraste."}</p>}
        <label className="field"><span>Aviso</span><select value={String(remind)} onChange={(e) => { setWarned(true); setRemind(e.target.value === "null" ? null : Number(e.target.value)); }}>{REMIND.map(([v, t]) => <option key={t} value={String(v)}>{t}</option>)}</select></label>
        <label className="field"><span>Categoría</span><select value={category} onChange={(e) => setCategory(e.target.value as Category)}>{Object.entries(CATEGORIES).map(([k, t]) => <option key={k} value={k}>{t}</option>)}</select></label>
      </div>

      <div className="fields">
        <label className="field"><span>Cuenta</span><input value={account} maxLength={80} inputMode="email" autoCapitalize="none" autoComplete="off" spellCheck={false} placeholder="Correo o usuario" onChange={(e) => setAccount(e.target.value)} /></label>
        <label className="field"><span>Web para cancelar</span><input value={web} maxLength={500} inputMode="url" autoCapitalize="none" autoComplete="off" spellCheck={false} placeholder="Opcional" aria-invalid={tried && badLink} onChange={(e) => setWeb(e.target.value)} /></label>
        {tried && badLink && <p className="error" role="alert">Escribe una web, por ejemplo netflix.com, o déjalo vacío</p>}
        <label className="field notes"><span>Notas</span><textarea value={note} maxLength={500} rows={2} placeholder="Permanencia, número de socio…" onChange={(e) => setNote(e.target.value)} /></label>
        <p className="hint">No guardes aquí contraseñas ni datos de tarjetas.</p>
      </div>

      {!look.brand && <>
        <fieldset><legend>Icono</legend><div className="picks">{Object.entries(GLYPHS).map(([k, [Icon, label]]) => <label key={k} className="pick"><input type="radio" name="glyph" aria-label={label} checked={look.glyph === k} onChange={() => setLook({ ...look, glyph: k })} /><Icon /></label>)}</div></fieldset>
        <fieldset><legend>Color</legend><div className="picks">{COLORS.map((c, i) => <label key={c} className="pick color" style={{ color: c }}><input type="radio" name="color" aria-label={`Color ${i + 1}`} checked={look.color === c} onChange={() => setLook({ ...look, color: c })} /><i /></label>)}</div></fieldset>
      </>}
      {sub && !renewing && kind === "renew" && <p className="note">Si cambias el precio, la frecuencia o la fecha, los cobros anteriores se quedan como estaban.</p>}
      {over > 0 && <p className="problem" role="status">Con esto te pasarás {money(over)} al mes de tu tope de {money(budget!)}.</p>}
      <button className="main">{renewing ? "Guardar renovación" : sub ? "Guardar cambios" : "Añadir suscripción"}</button>
    </form>
  );
}
