// Saca de la app web lo que la app nativa debe compartir con ella (se ejecuta con «node compose/herramientas.mjs»):
// - Marcas.kt: nombre, colores y logo de cada servicio.
// - Iconos.kt: los dibujos de línea.
// - casos.json: miles de cobros calculados por la app web, para comprobar que Kotlin da exactamente lo mismo.
import { createHash } from "node:crypto";
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { createServer } from "vite";

// el formulario se prueba en cualquier estado, no solo recién abierto: aquí su memoria se puede escribir y sus cambios se apuntan
const form = { preset: {}, sets: {}, submit: null, choose: null };
globalThis.__form = form;
const opened = { name: "formulario-abierto", enforce: "pre", transform(code, id) {
  if (!id.replace(/\?.*/, "").endsWith("/screens/form.tsx")) return;
  const [picker, rest] = code.split("export function Form("), out = rest.replace(/\[(\w+), set\w+\] = useState(<[^(]*>)?\(/g, (_, k) => `[${k}, ${"set" + k[0].toUpperCase() + k.slice(1)}] = (globalThis as any).__memory("${k}", `).replace("  return (\n    <form", "  Object.assign((globalThis as any).__form, { submit, choose });\n  return (\n    <form");
  if ((out.match(/__memory/g) ?? []).length !== 19 || !out.includes("{ submit, choose }")) throw new Error("el formulario web ha cambiado: revisa esta prueba");
  return picker + "export function Form(" + out;
} };
globalThis.__memory = (k, start) => [k in form.preset ? form.preset[k] : start, (v) => { form.sets[k] = v; }];

// las estadísticas y el tope, igual: en cualquier año, mes o importe
const remembered = { name: "pantallas-abiertas", enforce: "pre", transform(code, id) {
  if (!/\/screens\/(stats|budget)\.tsx$/.test(id.replace(/\?.*/, ""))) return;
  const out = code.replace(/\[(\w+), set\w+\] = useState(<[^(]*>)?\(/g, (m, k) => m.replace(/useState.*$/, `(globalThis as any).__memory("${k}", `));
  if ((out.match(/__memory/g) ?? []).length !== 2) throw new Error("las estadísticas o el tope de la web han cambiado: revisa esta prueba");
  return out;
} };

const vite = await createServer({ server: { middlewareMode: true }, appType: "custom", logLevel: "error", plugins: [opened, remembered] });
const { BRANDS, COMMON, COLORS, plain: simple } = await vite.ssrLoadModule("/src/lib/services.ts");
const lib = (name) => vite.ssrLoadModule(`/src/lib/${name}.ts`);
const S = await lib("subs"), { monthCharges, money } = S, B = await lib("budget"), E = await lib("stats"), A = await lib("reminders"), W = await lib("widget"), R = await lib("rates"), L = await lib("link"), N = await lib("cloud");
const { addDays, addMonths, weeksOf } = await vite.ssrLoadModule("/src/components/curve/payment-calendar/dates.ts");
const { Stats } = await vite.ssrLoadModule("/src/screens/stats.tsx"), { Budget } = await vite.ssrLoadModule("/src/screens/budget.tsx");
const { List } = await vite.ssrLoadModule("/src/screens/list.tsx"), { Detail } = await vite.ssrLoadModule("/src/screens/detail.tsx"), { GLYPHS } = await vite.ssrLoadModule("/src/ui/tile.tsx"), { Form } = await vite.ssrLoadModule("/src/screens/form.tsx");
const X = await lib("export"), Z = await lib("xlsx"), V = await lib("notes"), K = await vite.ssrLoadModule("/src/screens/backup.tsx");
await vite.close();
const here = new URL("./app/src/", import.meta.url), argb = (hex) => { const h = hex.slice(1); return `0xFF${(h.length === 3 ? [...h].map((c) => c + c).join("") : h).toUpperCase()}`; };

const kind = (c) => `Categoria.${{ video: "VIDEO", music: "MUSICA", sport: "DEPORTE", software: "APPS", games: "JUEGOS", home: "CASA", other: "OTROS" }[c]}`;
writeFileSync(new URL("main/java/com/suscripciones/calendario/ui/Marcas.kt", here), `package com.suscripciones.calendario.ui

import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Inicio

// Generado por herramientas.mjs a partir de src/lib/services.ts. Los logos pertenecen a sus marcas.
class Marca(val nombre: String, val categoria: Categoria, val fondo: Long, val tinta: Long, val trazo: String? = null)

val MARCAS: Map<String, Marca> = mapOf(
${Object.entries(BRANDS).map(([id, b]) => `    ${JSON.stringify(id)} to Marca(${JSON.stringify(b.name)}, ${kind(b.category)}, ${argb(b.bg)}, ${argb(b.fg)}${b.path ? `, ${JSON.stringify(b.path)}` : ""}),`).join("\n")}
)
/** Lo que no es una marca: aparece al principio del buscador. */
val COMUNES = listOf(
${COMMON.map((c) => `    Inicio(${JSON.stringify(c.name)}, ${kind(c.category)}, Aspecto(dibujo = ${JSON.stringify(c.look.glyph)}, color = ${JSON.stringify(c.look.color)})),`).join("\n")}
)
val COLORES = listOf(${COLORS.map((c) => JSON.stringify(c)).join(", ")})
/** Los dibujos que se pueden elegir y cómo se llaman. */
val DIBUJOS = listOf(${Object.entries(GLYPHS).map(([k, g]) => `${JSON.stringify(k)} to ${JSON.stringify(g[1])}`).join(", ")})
`);

// los dibujos de las suscripciones llevan el nombre con el que se guardan; los de las pantallas, el suyo en español
const FILES = { dumbbell: "dumbbell", tv: "tv", music: "music", cloud: "cloud", game: "gamepad-2", wifi: "wifi", phone: "smartphone", bolt: "zap", home: "house", shield: "shield-check", car: "car", book: "book-open", health: "heart-pulse", news: "newspaper", study: "graduation-cap", pet: "paw-print", card: "credit-card",
  calendario: "calendar-days", lista: "list", ajustes: "sliders-horizontal", mas: "plus", cerrar: "x", editar: "pencil", renovar: "rotate-cw", pausar: "circle-pause", reactivar: "circle-play", baja: "circle-x", fuera: "external-link", borrar: "trash-2", barras: "chart-column", seguir: "chevron-right",
  buscar: "search", desplegar: "chevron-down", volver: "chevron-left", antes: "chevrons-left", despues: "chevrons-right", elegido: "check", candado: "lock-keyhole",
  anadido: "circle-plus", mejorado: "circle-arrow-up", eliminado: "circle-minus" };
const missing = Object.keys(GLYPHS).filter((k) => !FILES[k]);
if (missing.length) throw new Error(`faltan dibujos: ${missing}`);
const arc = (x, y, rx, ry) => `M${x - rx} ${y}a${rx} ${ry} 0 1 0 ${2 * rx} 0a${rx} ${ry} 0 1 0 ${-2 * rx} 0z`;
const toPath = ([tag, a]) => { const n = (k) => Number(a[k] ?? 0);
  if (tag === "path") return a.d;
  if (tag === "circle") return arc(n("cx"), n("cy"), n("r"), n("r"));
  if (tag === "ellipse") return arc(n("cx"), n("cy"), n("rx"), n("ry"));
  if (tag === "line") return `M${a.x1} ${a.y1}L${a.x2} ${a.y2}`;
  if (tag === "polyline" || tag === "polygon") return `M${a.points}${tag === "polygon" ? "z" : ""}`;
  if (tag === "rect") { const r = n("rx") || n("ry"), w = n("width"), h = n("height"), c = (x, y) => (r ? `a${r} ${r} 0 0 1 ${x * r} ${y * r}` : ""); return `M${n("x") + r} ${n("y")}h${w - 2 * r}${c(1, 1)}v${h - 2 * r}${c(-1, 1)}h${2 * r - w}${c(-1, -1)}v${2 * r - h}${c(1, -1)}z`; }
  throw new Error(`no sé dibujar ${tag}`); };
// algunos archivos son solo otro nombre de un icono
const drawing = async (f) => { const url = new URL(`../node_modules/lucide-react/dist/esm/icons/${f}.mjs`, import.meta.url), own = (await import(url)).__iconData; return own ?? drawing(/from '\.\/([\w-]+)\.mjs'/.exec(readFileSync(url, "utf8"))[1]); };
const icons = await Promise.all(Object.entries(FILES).map(async ([k, f]) => [k, (await drawing(f)).node.map(toPath).join("|")]));
writeFileSync(new URL("main/java/com/suscripciones/calendario/ui/Iconos.kt", here), `package com.suscripciones.calendario.ui

// Generado por herramientas.mjs a partir de los iconos de Lucide (licencia ISC). Cada trazo va separado por una barra.
val ICONOS: Map<String, String> = mapOf(
${icons.map(([k, d]) => `    ${JSON.stringify(k)} to ${JSON.stringify(d)},`).join("\n")}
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

// Todo lo demás, con suscripciones completas: compartidas, en otra moneda, con notas, pausadas, a prueba…
const opt = (n, v) => (rnd(n) ? {} : v()), DAY = () => addDays("2024-06-01", rnd(1000)), CODES = Object.keys(S.CURRENCIES);
const terms = () => { const people = 2 + rnd(4), total = 100 + rnd(20000), rate = 0.5 + rnd(4000) / 1000, cents = 1 + rnd(9999), split = rnd(3) ? undefined : { total, ...(rnd(3) && { people }) }; return { every: pick(EVERY), cents, ...(split && { split }), ...(rnd(4) === 0 && R.convert(cents, split, pick(CODES), rate, pick(["2026-12-20", "2026-12-23"]))) }; };
const LOOKS = [{ brand: "netflix", color: "#0d0d0d" }, { glyph: "dumbbell", color: "#b3372b" }, { color: "#2a2826" }];
// como el formulario: la cuenta, la web y las notas van siempre, aunque sea vacías
const draft = () => ({ account: undefined, link: undefined, note: undefined, name: pick(NAMES), category: pick(Object.keys(S.CATEGORIES)), look: pick(LOOKS), remind: pick([null, 0, 1, 2, 3, 7, 14, 30]), day: DAY(), kind: pick(["renew", "renew", "renew", "once", "trial"]), ...terms(), ...opt(3, () => ({ account: "ana@ejemplo.es" })), ...opt(3, () => ({ link: "https://ejemplo.es/baja" })), ...opt(3, () => ({ note: 'Línea 1\n"dos" ñ 🎬 \\ /' })) });
const plainDay = (d) => { const p = (n) => String(n).padStart(2, "0"); return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`; };
const rates = { day: "2026-12-23", at: 1, per: Object.fromEntries(CODES.filter((c) => c !== "TRY").map((c, i) => [c, 0.7 + i * 1.137])) };
// lo que se lee en una pantalla, trozo a trozo
const plain = (s) => s.replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&#x27;/g, "'").replace(/&amp;/g, "&");
const words = (screen, props) => renderToStaticMarkup(createElement(screen, { today, ...props })).replace(/<svg[\s\S]*?<\/svg>/g, "").split(/<[^>]*>/).map((t) => plain(t).replace(/^ +| +$/g, "")).filter(Boolean);
const groups = Array.from({ length: 150 }, (_, g) => {
  const subs = Array.from({ length: 1 + rnd(5) }, (_, n) => {
    let s = S.createSub(`g${g}s${n}`, draft());
    if (!rnd(2)) { const d = draft(); s = S.editSub(s, d, addDays("2025-10-01", rnd(400))); }
    if (!rnd(4)) s = S.setState(s, pick(["paused", "cancelled"]), addDays("2026-06-01", rnd(200)));
    if (!rnd(6)) s = S.setState(s, "active", "2026-12-20");
    for (const c of S.chargesIn(s, "2026-10-01", "2027-01-31", today)) if (!rnd(4)) s = S.markCharge(s, c.day, pick(["paid", "failed"]));
    return s;
  });
  const d = draft(), one = subs[0], near = S.nextDay(one, today), same = { ...d, day: near }, budget = 500 + rnd(9000), year = 2024 + rnd(3), m = rnd(12), time = pick(["10:00", "00:05", "21:30"]), ids = (l) => l.map((x) => [x.sub.id, x.cents]);
  const each = subs.map((s) => { const t = S.termOf(s); return { state: S.stateOf(s), next: S.nextCharge(s, today)?.key ?? null, nextDay: S.nextDay(s, today), last: S.lastPaid(s, today), expiry: S.expiryOf(s), expired: S.isExpired(s, today), trial: S.inTrial(s, today), monthly: S.monthlyCents(t), texts: [S.priceText(t), S.costText(t), S.perText(t.every), S.rateText(t.every), S.spanText(t.every), t.split ? S.splitText(t.split, t.fx) : ""] }; });
  const spent = (month) => { const x = E.spentIn(subs, year, month, today); return { total: x.total, months: x.months, subs: ids(x.subs), categories: x.categories.map((c) => [c.category, c.cents]) }; };
  const day = S.chargesIn(one, "2026-11-20", "2027-02-10", today)[rnd(3)]?.day ?? null;
  return { subs, day, list: words(List, { subs, budget: g % 3 ? budget : null }), details: subs.map((sub, i) => words(Detail, { sub, day: i ? undefined : day ?? undefined })), draft: d, near, budget, year, month: m + 1, time, each,
    edits: { edit: S.editSub(one, d, today), editSame: S.editSub(one, same, today), untouched: S.editSub(one, { ...d, ...S.termOf(one), kind: S.kindOf(one), split: S.termOf(one).split, fx: S.termOf(one).fx, day: near }, today), renew: S.renewSub(one, d), paused: S.setState(one, "paused", today), cancelled: S.setState(one, "cancelled", today), active: S.setState(one, "active", today), paid: S.markCharge(one, near, "paid"), unmarked: S.unmarkCharge(one, Object.keys(one.marks)[0] ?? near), settled: S.settleCharge(one, near, today) },
    monthly: [B.monthlyOf(subs, today), B.monthlyOf(subs, today, true)], fit: B.fitOf(subs, budget, today), over: [B.overWith(subs, S.createSub("nueva", d), budget, today), B.overWith(subs, S.editSub(one, d, today), budget, today)],
    spent: spent(null), spentMonth: spent(m), first: E.firstYear(subs, today), prices: E.priceChanges(subs).map((p) => [p.sub.id, p.day, p.from, p.to, p.code ?? null, p.every]),
    reminders: A.planReminders(subs, today, new Date(2026, 11, 24, 9, 0), time).map((r) => [r.id, plainDay(r.at), r.title, r.body, r.sub, r.day, r.pay]), widget: W.widgetItems(subs, today).map((i) => [i.sub, i.day, i.name, i.cents, i.kind]), refreshed: R.refreshRates(subs, rates, today) };
});
const amounts = ["12,99", "12.99", "1.234,50", "12 €", "0", "0,00", "1.234", "12.345.678", "1,234", "", "a", "-3", "12,", ",5", "999999", "1000000", "12\u00a0€", "0,01", "1.5"], links = ["ejemplo.es", "https://Ejemplo.ES/Baja?x=1#y", "http://a.b:80/", "a.b:8080/x", "https://a.b:443", "javascript:alert(1)", "mailto:a@b.es", "ftp://a.b", "hola", "a b.es", "https://u:p@a.b/", "españa.es/año?q=ñ", "", "  a.es  ", "https://a..b", "file:///etc/passwd", "netflix.com/youraccount", "https://a.b/x y", "a.b/%C3%B1"];
const xml = `<Cube time='2026-12-23'><Cube currency='USD' rate='1.1398'/><Cube currency='GBP' rate='0.86'/><Cube currency='SEK' rate='11'/></Cube>`, json = '{"amount":1.0,"base":"EUR","date":"2026-12-23","rates":{"USD":1.1398,"GBP":0.86,"X":-1}}';
const answers = [xml, json, "{}", "", "<html>", json.replace("EUR", "USD"), xml.replaceAll("USD", "JPY")];
const versions = Array.from({ length: 80 }, (_, i) => ({ file: `f${i}`, savedAt: new Date(Date.UTC(2026, 11, 24) - i * i * 9e5 - (i % 7 ? 0 : 1)).toISOString(), count: i })); versions.splice(5, 0, { ...versions[4], file: "doble" });
writeFileSync(new URL("test/resources/completo.json", here), JSON.stringify({ today, rates, groups, amounts: amounts.map((a) => [a, S.parseAmount(a)]), links: links.map((l) => [l, L.parseLink(l)]), searches: ["Netflix", "HBO Max & más", "Ñ/ü"].map((n) => [n, L.searchLink(n)]), answers: answers.map((a) => [a, R.parseRates(a, 5)]), customs: [["3", "y"], ["12", "m"], ["1", "w"], ["6", "m"], ["0", "m"], ["100", "w"], [" 2 ", "w"], ["1.5", "y"]].map(([n, u]) => [n, u, S.customEvery(n, u)]), versions, surplus: N.surplus(versions).map((v) => v.file) }));

// El formulario, relleno de cualquier manera: lo que se lee, lo que se elige y lo que se guarda.
const look = (html) => html.replace(/<svg[\s\S]*?<\/svg>/g, "")
  .replace(/<select[^>]*>([\s\S]*?)<\/select>/g, (_, o) => `<i>[${/<option[^>]*selected=""[^>]*>([^<]*)/.exec(o)?.[1] ?? "?"}]</i>`)
  .replace(/<textarea[^>]*>([\s\S]*?)<\/textarea>/g, (_, t) => `<i>=${t.replace(/^\n/, "")}</i>`)
  .replace(/<input([^>]*)>/g, (_, a) => (a.includes('type="radio"') ? (/ checked=""/.test(a) ? `<i>*${/aria-label="([^"]*)"/.exec(a)?.[1] ?? ""}</i>` : "") : `<i>=${/ value="([^"]*)"/.exec(a)?.[1] ?? ""}</i>`))
  .split(/<[^>]*>/).map(plain).filter((t) => t.trim());
const some = (n, k, f) => (rnd(n) ? {} : { [k]: f() }), AMOUNT = () => pick(["12,99", "9.5", "1.234,50", "30", "", "abc", "0", "0,01", "100"]);
const forms = Array.from({ length: 1500 }, (_, i) => {
  const group = rnd(groups.length), { subs, budget } = groups[group], sub = rnd(3) ? pick(subs) : undefined, again = !!sub && S.kindOf(sub) === "once" && !rnd(2);
  const start = sub ?? pick([...COMMON, { name: "", category: "other", look: { glyph: "card", color: COLORS[0] } }, { name: "Netflix", category: "video", look: { brand: "netflix", color: "#0d0d0d" } }]);
  const known = rnd(4) ? { ...rates, day: pick(["2026-12-23", "2025-12-30"]) } : null, failed = !known && !rnd(2);
  const preset = i % 5 === 0 ? {} : { ...some(2, "name", () => pick(["", "  ", " Mi gimnasio ", "Ñu & <Co>"])), ...some(2, "category", () => pick(Object.keys(S.CATEGORIES))), ...some(2, "amount", AMOUNT), ...some(2, "share", () => pick([null, 2, 3, 4, 5, 6, "own", "own"])), ...some(2, "mine", AMOUNT),
    ...some(3, "code", () => pick(["EUR", ...CODES])), ...some(2, "choice", () => pick(["week", "month", "quarter", "half", "year", "own", "own"])), ...some(2, "count", () => pick(["1", "3", "12", "0", "", "99", "04"])), ...some(2, "unit", () => pick(["w", "m", "y"])),
    ...some(2, "kind", () => pick(["renew", "once", "trial"])), ...some(2, "day", () => pick([addDays("2026-12-01", rnd(60)), addDays("2024-01-01", rnd(1500)), today])), ...some(2, "touched", () => !rnd(2)), ...some(2, "warned", () => !rnd(2)), ...some(2, "remind", () => pick([null, 0, 7, 30])),
    ...some(2, "account", () => pick(["", " yo@a.es "])), ...some(2, "web", () => pick(["", " ", "hola", "ejemplo.es/baja", "javascript:alert(1)"])), ...some(2, "note", () => pick(["", " línea 1\nlínea 2 "])), tried: !rnd(2) };
  if (preset.amount === undefined && !sub && rnd(3)) preset.amount = "7,50";
  let saved = null;
  Object.assign(form, { preset, sets: {} });
  const props = { sub, again, start, today, subs, budget: rnd(3) ? budget : null, exchange: { rates: known, busy: false, failed, load() {} }, onSave: (d) => { saved = d; } };
  const text = look(renderToStaticMarkup(createElement(Form, props)));
  form.submit({ preventDefault() {} });
  form.sets = {}; const to = pick(["renew", "once", "trial"]); form.choose(to);
  return { group, sub: sub ? subs.indexOf(sub) : null, again, start: { name: start.name, category: start.category, look: start.look }, budget: props.budget, rates: known, failed, preset, text, saved, choose: { to, ...form.sets } };
});
const finds = ["", "a", "MOVIL", "móvil", " net", "zzz", "+"].map((q) => [q, [...COMMON, ...Object.entries(BRANDS).map(([brand, b]) => ({ name: b.name, category: b.category, look: { brand, color: b.bg } }))].filter((s) => simple(s.name).includes(simple(q)))]);
writeFileSync(new URL("test/resources/formularios.json", here), JSON.stringify({ today, forms, finds, remind: A.REMIND, categories: Object.entries(S.CATEGORIES), currencies: Object.entries(S.CURRENCIES) }));
const stats = groups.flatMap(({ subs }, group) => Array.from({ length: 6 }, (_, i) => {
  const first = E.firstYear(subs, today), year = i ? first + rnd(Number(today.slice(0, 4)) - first + 1) : Number(today.slice(0, 4)), month = i % 2 ? rnd(12) : null;
  form.preset = { year, month };
  const html = renderToStaticMarkup(createElement(Stats, { subs, today, onOpen() {} })), section = /<div class="bars"[\s\S]*?<\/div>/.exec(html)?.[0] ?? "";
  const bars = [...section.matchAll(/<button([^>]*)>[\s\S]*?height:([\d.e-]+)%"([^>]*)>/g)].map(([, a, h, n]) => [/aria-label="([^"]*)"/.exec(a)[1], Number(h), !a.includes("disabled"), a.includes('aria-pressed="true"'), a.includes("data-dim"), n.includes("data-none")]);
  const arrows = ["anterior", "siguiente"].map((w) => !new RegExp(`<button[^>]*Año ${w}"[^>]*disabled`).test(html));
  form.preset = { year, month };
  return { group, year, month: month === null ? null : month + 1, bars, arrows, hidden: html.includes("visibility:hidden"), text: words(Stats, { subs, onOpen() {} }) };
}));
const budgets = Array.from({ length: 200 }, () => {
  const budget = rnd(3) ? 1 + rnd(30000) : null, spent = rnd(40000);
  form.preset = {}; const start = /<input[^>]* value="([^"]*)"/.exec(renderToStaticMarkup(createElement(Budget, { budget, spent, onSave() {} })))[1];
  form.preset = { tried: !rnd(2), ...(rnd(2) && { amount: AMOUNT() }) };
  return { budget, spent, start, ...form.preset, text: words(Budget, { budget, spent, onSave() {} }) };
});
form.preset = {};
writeFileSync(new URL("test/resources/estadisticas.json", here), JSON.stringify({ stats, budgets }));
// lo que va dentro del Excel: el ZIP de la web no comprime, así que se lee tal cual
const inside = (zip) => { const v = new DataView(zip.buffer), out = {}; for (let p = 0; v.getUint32(p, true) === 0x04034b50;) { const size = v.getUint32(p + 18, true), n = v.getUint16(p + 26, true), at = p + 30 + n; out[new TextDecoder().decode(zip.subarray(p + 30, at))] = createHash("sha256").update(zip.subarray(at, at + size)).digest("hex"); p = at + size; } return out; };
const odd = { ...groups[0].subs[0], id: "raro", name: 'Ñandú & <Cía> "1" 😀', account: "=1+1", note: "uno\ndos\u0001 tres\tcuatro" };
writeFileSync(new URL("test/resources/excel.json", here), JSON.stringify([...groups.map((g) => g.subs), [odd], []].map((subs, i) => ({ ...(i < groups.length ? { group: i } : { subs }), files: inside(Z.workbook(X.sheetsOf(subs, today))) }))));
// las notas de versión: primero las alphas, que están en ALPHAS.md, y detrás las de la app web
const alphas = readFileSync(new URL("./ALPHAS.md", import.meta.url), "utf8").replace(/\r/g, "").split(/^## /m).slice(1).map((t) => {
  const [head, ...parts] = t.split(/^### /m), [version, title] = head.trim().split(": ");
  return { version, title, ...Object.fromEntries(parts.map((p) => { const [name, ...lines] = p.trim().split("\n").filter(Boolean); return [V.KINDS.find(([, label]) => label === name)[0], lines.map((l) => l.replace(/^- /, ""))]; })) };
});
mkdirSync(new URL("main/assets/", here), { recursive: true });
writeFileSync(new URL("main/assets/notas.json", here), JSON.stringify([...alphas, ...V.NOTES], null, 1));
const moments = ["2026-12-24T09:05:00.000Z", "2026-01-01T00:00:00.000Z", "2026-07-31T22:30:59.999Z"];
writeFileSync(new URL("test/resources/notas.json", here), JSON.stringify({ moments: moments.map((t) => [t, K.when(t)]), days: V.NOTES.map((n) => [n.day, V.longDate(n.day)]) }));
console.log(stats.length, "estadísticas,", stats.filter((s) => s.bars.length).length, "con barras");
console.log(forms.length, "formularios,", forms.filter((f) => f.saved).length, "se guardan");
console.log(groups.flatMap((g) => g.subs).length, "suscripciones completas,", groups.flatMap((g) => g.reminders).length, "avisos");
console.log(Object.keys(BRANDS).length, "marcas,", cases.reduce((n, c) => n + Object.values(c.months).flat().length, 0), "cobros");
