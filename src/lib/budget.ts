import { inTrial, isExpired, monthlyCents, stateOf, termOf, type Sub } from "./subs";

/** Lo que cuestan al mes, de media. Una prueba no cuesta nada hasta su primer cobro, salvo que se pida contarla ya. */
export const monthlyOf = (subs: Sub[], today: string, trials = false) => Math.round(subs
  .filter((s) => stateOf(s) === "active" && !isExpired(s, today) && (trials || !inTrial(s, today)))
  .reduce((n, s) => n + monthlyCents(termOf(s)), 0));

/** `over`: cuánto se pasa ya. `later`: cuánto se pasará cuando acaben las pruebas, si hoy todavía cabe. */
export interface Fit { spent: number; left: number; over: number; later: number }
export function fitOf(subs: Sub[], budget: number, today: string): Fit {
  const spent = monthlyOf(subs, today), over = Math.max(0, spent - budget);
  return { spent, left: Math.max(0, budget - spent), over, later: over ? 0 : Math.max(0, monthlyOf(subs, today, true) - budget) };
}
/** Lo que se pasaría del tope al guardar `next` en lugar de lo que haya con su mismo id. 0 si cabe o si no empeora nada. */
export function overWith(subs: Sub[], next: Sub, budget: number | null, today: string): number {
  if (budget === null) return 0;
  const now = monthlyOf(subs, today, true), then = monthlyOf([...subs.filter((s) => s.id !== next.id), next], today, true);
  return then > now ? Math.max(0, then - budget) : 0;
}
