import { addDays, addMonths, sameDay } from "../components/curve/payment-calendar/dates";

/** Días "2026-12-23", importes en céntimos. */
export type Every = "week" | "month" | "quarter" | "half" | "year";
export const EVERY: Record<Every, { label: string; per: string; months: number }> = {
  week: { label: "Semanal", per: "semana", months: 0 },
  month: { label: "Mensual", per: "mes", months: 1 },
  quarter: { label: "Trimestral", per: "trimestre", months: 3 },
  half: { label: "Semestral", per: "semestre", months: 6 },
  year: { label: "Anual", per: "año", months: 12 },
};
export type Category = "video" | "music" | "sport" | "software" | "games" | "home" | "other";
export const CATEGORIES: Record<Category, string> = {
  video: "Series y vídeo", music: "Música", sport: "Deporte", software: "Apps y nube", games: "Juegos", home: "Casa", other: "Otros",
};

/** Condiciones de cobro que valen desde un día hasta que empiezan las siguientes. */
export interface Term { from: string; anchor: string; every: Every; cents: number }
/** Tiempo sin cobros. `to` es el primer día en que vuelve a cobrarse. */
export interface Gap { kind: "paused" | "cancelled"; from: string; to: string | null }
export interface Look { brand?: string; glyph?: string; color: string }
export interface Sub {
  id: string; name: string; category: Category; look: Look;
  /** Días de antelación del aviso, o null si no se quiere. */
  remind: number | null;
  terms: Term[]; gaps: Gap[]; marks: Record<string, "paid" | "failed">;
}
export type Status = "paid" | "due" | "failed";
export interface Charge { key: string; day: string; cents: number; status: Status; sub: Sub }
export type State = "active" | "paused" | "cancelled";

export const termOf = (sub: Sub) => sub.terms[sub.terms.length - 1]!;
export const stateOf = (sub: Sub): State => sub.gaps.find((g) => g.to === null)?.kind ?? "active";

/** Los días de cobro de unas condiciones entre dos fechas, ambas incluidas. */
export function daysOf(term: Term, from: string, to: string): string[] {
  const out: string[] = [], start = from > term.anchor ? from : term.anchor;
  if (start > to) return out;
  const { months } = EVERY[term.every];
  if (!months) {
    const gone = Math.ceil((Date.parse(start) - Date.parse(term.anchor)) / 6048e5);
    for (let day = addDays(term.anchor, gone * 7); day <= to; day = addDays(day, 7)) out.push(day);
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
export const monthCharges = (subs: Sub[], month: string, today: string) =>
  subs.flatMap((s) => chargesIn(s, `${month}-01`, addDays(`${addMonths(month, 1)}-01`, -1), today))
    .sort((a, b) => a.day.localeCompare(b.day) || a.sub.name.localeCompare(b.sub.name, "es"));

/** El próximo cobro desde hoy, aunque caiga dentro de más de un año. */
export function nextCharge(sub: Sub, today: string): Charge | null {
  if (stateOf(sub) !== "active") return null;
  const { anchor } = termOf(sub), base = anchor > today ? anchor : today;
  return chargesIn(sub, today, addDays(base, 370), today).find((c) => c.status === "due") ?? null;
}
/** Fecha que propone el formulario al editar. */
export function nextDay(sub: Sub, today: string): string {
  const term = termOf(sub), base = term.anchor > today ? term.anchor : today;
  return daysOf(term, today, addDays(base, 370))[0] ?? term.anchor;
}

export const yearlyCents = (term: Term) => term.cents * (term.every === "week" ? 52 : 12 / EVERY[term.every].months);
export const monthlyCents = (term: Term) => yearlyCents(term) / 12;

export interface Draft { name: string; category: Category; look: Look; remind: number | null; cents: number; every: Every; day: string }
export const createSub = (id: string, { cents, every, day, ...rest }: Draft): Sub =>
  ({ id, ...rest, terms: [{ from: day, anchor: day, every, cents }], gaps: [], marks: {} });

/** Los cambios de precio, frecuencia o fecha valen desde hoy: lo ya cobrado no se toca. */
export function editSub(sub: Sub, { cents, every, day, ...rest }: Draft, today: string): Sub {
  const old = termOf(sub), moved = day !== nextDay(sub, today);
  const same = old.cents === cents && old.every === every && !moved;
  if (same) return { ...sub, ...rest };
  const anchor = moved ? day : every === old.every ? old.anchor : day;
  const kept = sub.terms.filter((t) => t.from < today);
  // si todavía no se ha cobrado nada, no hay pasado que conservar
  const from = kept.length ? today : anchor;
  return { ...sub, ...rest, terms: [...kept, { from, anchor, every, cents }] };
}

export function setState(sub: Sub, state: State, today: string): Sub {
  const gaps = sub.gaps.map((g) => (g.to === null ? { ...g, to: today } : g)).filter((g) => g.to === null || g.from < g.to);
  return { ...sub, gaps: state === "active" ? gaps : [...gaps, { kind: state, from: today, to: null }] };
}
export const markCharge = (sub: Sub, day: string, mark: "paid" | "failed"): Sub => ({ ...sub, marks: { ...sub.marks, [day]: mark } });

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
