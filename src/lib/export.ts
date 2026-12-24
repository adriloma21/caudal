import { CATEGORIES, chargesIn, expiryOf, foreign, inTrial, isExpired, monthlyCents, nextCharge, rateText, spanText, stateOf, termOf, type Charge, type Sub } from "./subs";
import type { Cell, Sheet } from "./xlsx";

const STATE = { active: "Activa", paused: "En pausa", cancelled: "Cancelada" }, STATUS = { paid: "Pagado", due: "Pendiente", failed: "Falló", ends: "" };
/** Todo lo cobrado hasta hoy, y lo que ya se haya marcado como pagado por adelantado. */
const past = (sub: Sub, today: string): Charge[] => {
  const last = Object.keys(sub.marks).reduce((a, b) => (b > a ? b : a), today);
  return chargesIn(sub, sub.terms[0]!.from, last, today).filter((c) => c.day <= today || c.status === "paid");
};
const day = (d: string | null | undefined): Cell => (d ? { day: d } : null);

export function sheetsOf(subs: Sub[], today: string): Sheet[] {
  const byName = [...subs].sort((a, b) => a.name.localeCompare(b.name, "es"));
  return [
    { name: "Suscripciones", head: ["Nombre", "Categoría", "Estado", "Importe", "Precio completo", "Se cobra", "Media al mes", "Próximo cobro", "Caduca", "Cuenta", "Web para cancelar", "Notas", "Precio en su moneda"], widths: [22, 16, 14, 12, 16, 16, 14, 15, 12, 28, 34, 40, 20],
      rows: byName.map((s) => {
        const term = termOf(s), over = isExpired(s, today), trial = inTrial(s, today), counts = stateOf(s) === "active" && !over && !trial;
        return [s.name, CATEGORIES[s.category], over ? "Caducada" : trial ? "Prueba gratis" : STATE[stateOf(s)], { cents: term.cents }, { cents: term.split?.total ?? term.cents }, term.kind === "once" ? spanText(term.every) : rateText(term.every),
          counts ? { cents: Math.round(monthlyCents(term)) } : null, day(nextCharge(s, today)?.day), day(expiryOf(s)), s.account ?? null, s.link ?? null, s.note ?? null, term.fx ? foreign(term.fx.total ?? term.fx.cents, term.fx.code) : null];
      }) },
    { name: "Pagos", head: ["Fecha", "Suscripción", "Categoría", "Importe", "Estado"], widths: [12, 24, 18, 12, 12],
      rows: byName.flatMap((s) => past(s, today)).sort((a, b) => b.day.localeCompare(a.day)).map((c) => [{ day: c.day }, c.sub.name, CATEGORIES[c.sub.category], { cents: c.cents }, STATUS[c.status]]) },
  ];
}
