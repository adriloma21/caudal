import { upcoming } from "./reminders";
import { chargesIn, expiryOf, inTrial, stateOf, termOf, type Sub } from "./subs";

/** `failed`: un cobro de este mes que falló y sigue sin pagarse. */
export interface WidgetItem { sub: string; day: string; name: string; cents: number; kind: "due" | "trial" | "ends" | "failed" }
const MOST = 300;
/** Lo que enseña el widget. Lleva meses de sobra: él mismo va descartando los días que pasan sin que se abra la app. */
export function widgetItems(subs: Sub[], today: string): WidgetItem[] {
  return subs.flatMap((sub): WidgetItem[] => {
    const base = { sub: sub.id, name: sub.name }, end = expiryOf(sub), trial = inTrial(sub, today) ? termOf(sub).anchor : null;
    const month = `${today.slice(0, 7)}`, failed = chargesIn(sub, `${month}-01`, `${month}-31`, today).filter((c) => c.status === "failed");
    return [
      ...failed.map((c) => ({ ...base, day: c.day, cents: c.cents, kind: "failed" as const })),
      ...upcoming(sub, today).map((c) => ({ ...base, day: c.day, cents: c.cents, kind: c.day === trial ? "trial" as const : "due" as const })),
      ...(end && end >= today && stateOf(sub) === "active" ? [{ ...base, day: end, cents: 0, kind: "ends" as const }] : []),
    ];
  }).sort((a, b) => a.day.localeCompare(b.day)).slice(0, MOST);
}
