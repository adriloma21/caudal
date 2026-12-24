import { addDays, addMonths, sameDay } from "../components/curve/payment-calendar/dates";

/** Días "2026-12-23", importes en céntimos. */
export type Preset = "week" | "month" | "quarter" | "half" | "year";
export type Unit = "w" | "m" | "y";
/** Las habituales, o una propia: "3y" es cada 3 años, "18m" cada 18 meses, "2w" cada 2 semanas. */
export type Every = Preset | `${number}${Unit}`;
export const EVERY: Record<Preset, { per: string; same: `${number}${Unit}` }> = {
  week: { per: "semana", same: "1w" }, month: { per: "mes", same: "1m" }, quarter: { per: "trimestre", same: "3m" }, half: { per: "semestre", same: "6m" }, year: { per: "año", same: "1y" },
};
export const UNITS: Record<Unit, string> = { w: "semanas", m: "meses", y: "años" };
export const isPreset = (v: unknown): v is Preset => typeof v === "string" && Object.hasOwn(EVERY, v);
export const isEvery = (v: unknown): v is Every => isPreset(v) || (typeof v === "string" && /^[1-9]\d?[wmy]$/.test(v));
const split = (every: Every): [number, Unit] => { const e = isPreset(every) ? EVERY[every].same : every; return [parseInt(e), e.slice(-1) as Unit]; };
/** Cuánto dura un periodo: en semanas o en meses, nunca las dos. */
const lengthOf = (every: Every) => { const [n, unit] = split(every); return { weeks: unit === "w" ? n : 0, months: unit === "m" ? n : unit === "y" ? n * 12 : 0 }; };
/** De lo escrito en el formulario a una frecuencia; null si el número no vale. Si equivale a una habitual, da esa. */
export function customEvery(text: string, unit: Unit): Every | null {
  const every = `${text.trim()}${unit}`;
  if (!isEvery(every)) return null;
  const { weeks, months } = lengthOf(every);
  return (Object.keys(EVERY) as Preset[]).find((k) => { const l = lengthOf(k); return l.weeks === weeks && l.months === months; }) ?? every;
}
/** "mes", "3 años" */
export const perText = (every: Every) => { if (isPreset(every)) return EVERY[every].per; const [n, unit] = split(every); return n === 1 ? EVERY[unit === "w" ? "week" : unit === "m" ? "month" : "year"].per : `${n} ${UNITS[unit]}`; };
/** "al mes", "a la semana", "cada 3 años" */
export const rateText = (every: Every) => (every === "week" ? "a la semana" : isPreset(every) ? `al ${perText(every)}` : `cada ${perText(every)}`);
/** "por 1 año", "por 3 años": lo que dura un pago único */
export const spanText = (every: Every) => `por ${isPreset(every) ? "1 " : ""}${perText(every)}`;
export const partsOf = split;
export type Category = "video" | "music" | "sport" | "software" | "games" | "home" | "other";
export const CATEGORIES: Record<Category, string> = {
  video: "Series y vídeo", music: "Música", sport: "Deporte", software: "Apps y nube", games: "Juegos", home: "Casa", other: "Otros",
};

/** Condiciones de cobro que valen desde un día hasta que empiezan las siguientes. */
export interface Term {
  from: string; anchor: string; every: Every; cents: number;
  /** "once": un solo pago en `anchor` que dura `every` y caduca. "trial": gratis hasta `anchor`, que es el primer cobro. Sin nada: se renueva. */
  kind?: "once" | "trial";
  /** Si se comparte: `cents` es tu parte y esto, el precio completo. Sin `people`, el reparto no es a partes iguales. */
  split?: Split;
  /** Si se cobra en otra moneda. `cents` y `split` van siempre en euros; esto es lo que dice el recibo y el cambio usado. */
  fx?: Fx;
}
export interface Fx { code: string; /** tu parte */ cents: number; /** precio completo, si se comparte */ total?: number; /** unidades por euro */ rate: number; /** día de ese cambio */ day: string }
export interface Split { total: number; people?: number }
export type Kind = "renew" | "once" | "trial";
/** Tiempo sin cobros. `to` es el primer día en que vuelve a cobrarse. */
export interface Gap { kind: "paused" | "cancelled"; from: string; to: string | null }
export interface Look { brand?: string; glyph?: string; color: string }
export interface Sub {
  id: string; name: string; category: Category; look: Look;
  /** Días de antelación del aviso, o null si no se quiere. */
  remind: number | null;
  /** Con qué correo o usuario se contrató, la web para cancelarla y lo que se quiera recordar. */
  account?: string; link?: string; note?: string;
  terms: Term[]; gaps: Gap[]; marks: Record<string, "paid" | "failed">;
}
/** "ends" no es un cobro: marca el día en que caduca un pago único. */
export type Status = "paid" | "due" | "failed" | "ends";
export interface Charge { key: string; day: string; cents: number; status: Status; sub: Sub }
export type State = "active" | "paused" | "cancelled";

export const termOf = (sub: Sub) => sub.terms[sub.terms.length - 1]!;
export const stateOf = (sub: Sub): State => sub.gaps.find((g) => g.to === null)?.kind ?? "active";

/** Los días de cobro de unas condiciones entre dos fechas, ambas incluidas. */
export function daysOf(term: Term, from: string, to: string): string[] {
  const out: string[] = [], start = from > term.anchor ? from : term.anchor;
  if (start > to) return out;
  if (term.kind === "once") return from <= term.anchor ? [term.anchor] : out;
  const { months, weeks } = lengthOf(term.every);
  if (!months) {
    const gone = Math.ceil((Date.parse(start) - Date.parse(term.anchor)) / (6048e5 * weeks));
    for (let day = addDays(term.anchor, gone * 7 * weeks); day <= to; day = addDays(day, 7 * weeks)) out.push(day);
    return out;
  }
  // siempre desde la fecha original, para que un día 31 vuelva al 31 después de febrero
  for (let month = term.anchor.slice(0, 7); month <= to.slice(0, 7); month = addMonths(month, months)) {
    const day = sameDay(term.anchor, month);
    if (day >= start && day <= to) out.push(day);
  }
  return out;
}

export function chargesIn(sub: Sub, from: string, to: string, today: string): Charge[] {
  return sub.terms.flatMap((term, i) => {
    const next = sub.terms[i + 1], end = next ? addDays(next.from, -1) : to;
    return daysOf(term, from > term.from ? from : term.from, end < to ? end : to)
      .filter((day) => sub.marks[day] || !sub.gaps.some((g) => day >= g.from && (g.to === null || day < g.to)))
      .map((day) => ({ key: `${sub.id}-${day}`, day, cents: term.cents, status: sub.marks[day] ?? (day < today ? "paid" as const : "due" as const), sub }));
  });
}
export const kindOf = (sub: Sub): Kind => termOf(sub).kind ?? "renew";
/** El día en que un pago único deja de valer; null si se renueva. */
export function expiryOf(sub: Sub): string | null {
  const term = termOf(sub);
  if (term.kind !== "once") return null;
  const { weeks, months } = lengthOf(term.every);
  return weeks ? addDays(term.anchor, weeks * 7) : sameDay(term.anchor, addMonths(term.anchor.slice(0, 7), months));
}
export const isExpired = (sub: Sub, today: string) => { const end = expiryOf(sub); return end !== null && end <= today; };
/** Prueba gratis que todavía no ha llegado a su primer cobro. */
export const inTrial = (sub: Sub, today: string) => kindOf(sub) === "trial" && stateOf(sub) === "active" && termOf(sub).anchor > today;
/** El último día ya cobrado, si hay alguno. */
export const lastPaid = (sub: Sub, today: string) => chargesIn(sub, sub.terms[0]!.from, today, today).at(-1)?.day ?? null;

const endingIn = (sub: Sub, month: string): Charge[] => {
  const day = expiryOf(sub);
  return day?.slice(0, 7) === month && stateOf(sub) === "active" ? [{ key: `${sub.id}-ends`, day, cents: 0, status: "ends", sub }] : [];
};
/** Lo que enseña el calendario en un mes: los cobros y lo que caduca. */
export const monthCharges = (subs: Sub[], month: string, today: string) =>
  subs.flatMap((s) => [...chargesIn(s, `${month}-01`, addDays(`${addMonths(month, 1)}-01`, -1), today), ...endingIn(s, month)])
    .sort((a, b) => a.day.localeCompare(b.day) || a.sub.name.localeCompare(b.sub.name, "es"));

/** Días que seguro que contienen el siguiente cobro. */
const reach = (term: Term) => { const { weeks, months } = lengthOf(term.every); return weeks * 7 + months * 31 + 7; };
/** El próximo cobro desde hoy, por lejos que caiga. */
export function nextCharge(sub: Sub, today: string): Charge | null {
  if (stateOf(sub) !== "active") return null;
  const term = termOf(sub), base = term.anchor > today ? term.anchor : today;
  return chargesIn(sub, today, addDays(base, reach(term)), today).find((c) => c.status === "due") ?? null;
}
/** Fecha que propone el formulario al editar. */
export function nextDay(sub: Sub, today: string): string {
  const term = termOf(sub), base = term.anchor > today ? term.anchor : today;
  return daysOf(term, today, addDays(base, reach(term)))[0] ?? term.anchor;
}

export const yearlyCents = (term: Term) => { const { weeks, months } = lengthOf(term.every); return term.cents * (weeks ? 52 / weeks : 12 / months); };
export const monthlyCents = (term: Term) => yearlyCents(term) / 12;

export interface Draft { name: string; category: Category; look: Look; remind: number | null; cents: number; every: Every; day: string; kind?: Kind; split?: Split; fx?: Fx; account?: string; link?: string; note?: string }
const termFrom = (from: string, anchor: string, { every, cents, kind, split, fx }: Pick<Draft, "every" | "cents" | "kind" | "split" | "fx">): Term => ({ from, anchor, every, cents, ...(kind && kind !== "renew" && { kind }), ...(split && { split }), ...(fx && { fx }) });
/** Tu parte a partes iguales, redondeada al céntimo. */
export const shareOf = (total: number, people: number) => Math.max(1, Math.round(total / people));
export const splitText = ({ total, people }: Split, fx?: Fx) => `tu parte de ${fx ? foreign(fx.total ?? fx.cents, fx.code) : money(total)}${people ? `, entre ${people}` : ""}`;
export const createSub = (id: string, { cents, every, day, kind, split, fx, ...rest }: Draft): Sub =>
  ({ id, ...rest, terms: [termFrom(day, day, { every, cents, kind, split, fx })], gaps: [], marks: {} });

/** Los cambios de precio, frecuencia o fecha valen desde hoy: lo ya cobrado no se toca. */
export function editSub(sub: Sub, { cents, every, day, kind = "renew", split, fx, ...rest }: Draft, today: string): Sub {
  const old = termOf(sub), moved = day !== nextDay(sub, today);
  // en otra moneda manda lo que dice el recibo: que se mueva el cambio no es un cambio de precio
  const price = old.fx || fx ? old.fx?.code === fx?.code && old.fx?.cents === fx?.cents && old.fx?.total === fx?.total : old.cents === cents && old.split?.total === split?.total;
  const same = price && old.every === every && !moved && kindOf(sub) === kind && old.split?.people === split?.people;
  if (same) return { ...sub, ...rest };
  if (kind === "once") {
    // de un pago único se corrige el propio pago; si antes se renovaba, se conserva lo cobrado antes de ese día
    const from = day < today ? day : today, before = (old.kind === "once" ? sub.terms.slice(0, -1) : sub.terms).filter((t) => t.from < from);
    return { ...sub, ...rest, terms: [...before, termFrom(before.length ? from : day, day, { every, cents, kind, split, fx })] };
  }
  const anchor = moved ? day : every === old.every ? old.anchor : day;
  const kept = sub.terms.filter((t) => t.from < today);
  // si todavía no se ha cobrado nada, no hay pasado que conservar
  const from = kept.length ? today : anchor;
  return { ...sub, ...rest, terms: [...kept, termFrom(from, anchor, { every, cents, kind, split, fx })] };
}
/** Otro pago único después del anterior, que se queda en el historial. */
export const renewSub = (sub: Sub, { cents, every, day, kind, split, fx, ...rest }: Draft): Sub =>
  ({ ...sub, ...rest, terms: [...sub.terms.filter((t) => t.from < day), termFrom(day, day, { every, cents, kind, split, fx })] });

export function setState(sub: Sub, state: State, today: string): Sub {
  const gaps = sub.gaps.map((g) => (g.to === null ? { ...g, to: today } : g)).filter((g) => g.to === null || g.from < g.to);
  return { ...sub, gaps: state === "active" ? gaps : [...gaps, { kind: state, from: today, to: null }] };
}
export const markCharge = (sub: Sub, day: string, mark: "paid" | "failed"): Sub => ({ ...sub, marks: { ...sub.marks, [day]: mark } });
/** Quita la marca: el cobro vuelve a contar como diga su fecha. */
export const unmarkCharge = (sub: Sub, day: string): Sub => { const { [day]: _, ...marks } = sub.marks; return { ...sub, marks }; };
/** «Pagado» desde un aviso: solo si ese cobro sigue pendiente, porque el aviso puede haberse quedado antiguo. */
export const settleCharge = (sub: Sub, day: string, today: string): Sub =>
  chargesIn(sub, day, day, today)[0] && !sub.marks[day] ? markCharge(sub, day, "paid") : sub;

/** "12,99", "12.99", "1.234,50" o "12 €" en céntimos; null si no es un importe válido. */
export function parseAmount(text: string): number | null {
  let t = text.replace(/[\s€]/g, "");
  if (/^\d{1,3}(\.\d{3})+(,\d{1,2})?$/.test(t)) t = t.replace(/\./g, "");
  if (!/^\d{1,6}([.,]\d{1,2})?$/.test(t)) return null;
  const cents = Math.round(Number(t.replace(",", ".")) * 100);
  return cents > 0 ? cents : null;
}
const euro = new Intl.NumberFormat("es-ES", { style: "currency", currency: "EUR" });
export const money = (cents: number) => euro.format(cents / 100);

/** Las monedas que se pueden elegir, además del euro. */
export const CURRENCIES: Record<string, [name: string, sign: string]> = {
  USD: ["Dólares", "$"], GBP: ["Libras", "£"], CHF: ["Francos suizos", "CHF"], CAD: ["Dólares canadienses", "CA$"], AUD: ["Dólares australianos", "AU$"], MXN: ["Pesos mexicanos", "MX$"],
  BRL: ["Reales brasileños", "R$"], PLN: ["Eslotis", "zł"], SEK: ["Coronas suecas", "SEK"], NOK: ["Coronas noruegas", "NOK"], DKK: ["Coronas danesas", "DKK"], TRY: ["Liras turcas", "₺"],
};
const plain = new Intl.NumberFormat("es-ES", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
export const foreign = (cents: number, code: string) => `${plain.format(cents / 100)}\u00a0${CURRENCIES[code]?.[1] ?? code}`;
/** El precio como lo dice el recibo. */
export const priceText = ({ cents, fx }: Term) => (fx ? foreign(fx.cents, fx.code) : money(cents));
/** Y con los euros al lado, si no es en euros. */
export const costText = (term: Term) => (term.fx ? `${priceText(term)} (unos ${money(term.cents)})` : money(term.cents));
