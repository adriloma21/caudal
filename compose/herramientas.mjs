// Saca de la app web lo que la app nativa debe compartir con ella (se ejecuta con «node compose/herramientas.mjs»):
// - Marcas.kt: nombre, colores y logo de cada servicio.
// - casos.json: miles de cobros calculados por la app web, para comprobar que Kotlin da exactamente lo mismo.
import { writeFileSync } from "node:fs";
import { createServer } from "vite";

const vite = await createServer({ server: { middlewareMode: true }, appType: "custom", logLevel: "error" });
const { BRANDS } = await vite.ssrLoadModule("/src/lib/services.ts");
const { monthCharges, money } = await vite.ssrLoadModule("/src/lib/subs.ts");
const { addDays, addMonths, weeksOf } = await vite.ssrLoadModule("/src/components/curve/payment-calendar/dates.ts");
await vite.close();
const here = new URL("./app/src/", import.meta.url), argb = (hex) => { const h = hex.slice(1); return `0xFF${(h.length === 3 ? [...h].map((c) => c + c).join("") : h).toUpperCase()}`; };

writeFileSync(new URL("main/java/com/suscripciones/calendario/ui/Marcas.kt", here), `package com.suscripciones.calendario.ui

// Generado por herramientas.mjs a partir de src/lib/services.ts. Los logos pertenecen a sus marcas.
class Marca(val nombre: String, val fondo: Long, val tinta: Long, val trazo: String? = null)

val MARCAS: Map<String, Marca> = mapOf(
${Object.entries(BRANDS).map(([id, b]) => `    ${JSON.stringify(id)} to Marca(${JSON.stringify(b.name)}, ${argb(b.bg)}, ${argb(b.fg)}${b.path ? `, ${JSON.stringify(b.path)}` : ""}),`).join("\n")}
)
`);

let seed = 7;
const rnd = (n) => { seed = (seed * 1103515245 + 12345) % 2147483648; return Math.floor((seed / 2147483648) * n); }, pick = (a) => a[rnd(a.length)];
const EVERY = ["week", "month", "quarter", "half", "year", "3y", "18m", "2w", "5w", "10m"], NAMES = ["Ágora", "Netflix", "agua", "Zeta", "Ñandú", "Nube", "Oso", "Éter", "iCloud+", "Disney+"];
const today = "2026-12-24", cases = [];
for (let i = 0; i < 400; i++) {
  const subs = Array.from({ length: 1 + rnd(4) }, (_, n) => {
    const anchor = pick([addDays("2023-01-01", rnd(1500)), "2024-01-31", "2024-02-29", "2026-08-31"]), terms = [{ from: anchor, anchor, every: pick(EVERY), cents: 1 + rnd(9999), ...(rnd(4) === 0 && { kind: pick(["once", "trial"]) }) }];
    if (rnd(3) === 0) { const from = addDays(anchor, 1 + rnd(700)); terms.push({ from, anchor: pick([from, addDays(from, rnd(40)), anchor]), every: pick(EVERY), cents: 1 + rnd(9999), ...(rnd(5) === 0 && { kind: "once" }) }); }
    const gaps = rnd(3) ? [] : [{ kind: "paused", from: addDays("2026-01-01", rnd(400)), to: null }];
    if (gaps[0] && rnd(2)) gaps[0].to = addDays(gaps[0].from, 1 + rnd(120));
    const sub = { id: `s${n}`, name: pick(NAMES) + n, category: "other", look: { color: "#000" }, remind: null, terms, gaps, marks: {} };
    for (const c of monthCharges([sub], pick(["2026-11", "2026-12", "2027-01"]), today)) if (c.status !== "ends" && !rnd(3)) sub.marks[c.day] = pick(["paid", "failed"]);
    return sub;
  });
  const months = Array.from({ length: 14 }, (_, m) => addMonths("2026-01", m));
  cases.push({ subs: subs.map(({ id, name, terms, gaps, marks }) => ({ id, name, terms, gaps, marks })), months: Object.fromEntries(months.map((m) => [m, monthCharges(subs, m, today).map((c) => `${c.key} ${c.cents} ${c.status}`)])) });
}
const cents = [0, 1, 99, 100, 1299, 99999, 100000, 123456, 999999, 1000000, 1234567, 123456789];
writeFileSync(new URL("test/resources/casos.json", here), JSON.stringify({ today, cases, money: cents.map((c) => [c, money(c)]), weeks: Array.from({ length: 40 }, (_, i) => addMonths("2025-01", i)).map((m) => [m, weeksOf(m, 1).map((w) => w[0])]) }));
console.log(Object.keys(BRANDS).length, "marcas,", cases.reduce((n, c) => n + Object.values(c.months).flat().length, 0), "cobros");
