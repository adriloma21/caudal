import { describe, expect, it } from "vitest";
import { chargesIn, createSub, customEvery, editSub, expiryOf, inTrial, isEvery, isExpired, lastPaid, renewSub, perText, rateText, spanText, markCharge, settleCharge, shareOf, splitText, unmarkCharge, monthCharges, monthlyCents, nextCharge, nextDay, parseAmount, setState, stateOf, termOf, type Draft } from "./subs";
import { planReminders } from "./reminders";
import { firstYear, priceChanges, spentIn } from "./stats";
import { fitOf, monthlyOf, overWith } from "./budget";
import { parseLink, searchLink } from "./link";
import { enter, GRACE, leave, opens } from "./lock";
import { sheetsOf } from "./export";
import { serial, workbook, zip } from "./xlsx";
import { convert, fetchRates, isOld, parseRates, readRates, refreshRates, type Rates } from "./rates";
import { widgetItems } from "./widget";
import { load, save, type Box } from "./store";

const T = "2026-12-23";
const draft = (o: Partial<Draft> = {}): Draft => ({ name: "Gimnasio", category: "sport", look: { color: "#111111" }, remind: 1, cents: 3000, every: "month", day: "2026-10-05", ...o });
const days = (s: ReturnType<typeof createSub>, a: string, b: string) => chargesIn(s, a, b, T).map((c) => c.day);

describe("fechas de cobro", () => {
  it("el día 31 pasa al último día y luego vuelve al 31", () =>
    expect(days(createSub("a", draft({ day: "2027-01-31" })), "2027-01-01", "2027-05-31")).toEqual(["2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30", "2027-05-31"]));
  it("29 de febrero anual", () =>
    expect(days(createSub("a", draft({ day: "2028-02-29", every: "year" })), "2028-01-01", "2032-12-31")).toEqual(["2028-02-29", "2029-02-28", "2030-02-28", "2031-02-28", "2032-02-29"]));
  it("semanal, trimestral y semestral", () => {
    expect(days(createSub("a", draft({ day: "2026-11-30", every: "week" })), "2026-12-01", "2026-12-31")).toEqual(["2026-12-07", "2026-12-14", "2026-12-21", "2026-12-28"]);
    expect(days(createSub("a", draft({ every: "quarter" })), "2026-01-01", "2027-05-01")).toEqual(["2026-10-05", "2027-01-05", "2027-04-05"]);
    expect(days(createSub("a", draft({ every: "half" })), "2026-01-01", "2027-05-01")).toEqual(["2026-10-05", "2027-04-05"]);
  });
  it("nada antes del primer cobro", () => expect(days(createSub("a", draft()), "2026-01-01", "2026-10-04")).toEqual([]));
  it("ayer pagado, hoy pendiente", () => {
    expect(chargesIn(createSub("a", draft({ day: "2026-12-22" })), "2026-12-01", "2026-12-31", T)[0]!.status).toBe("paid");
    expect(chargesIn(createSub("a", draft({ day: T })), "2026-12-01", "2026-12-31", T)[0]!.status).toBe("due");
  });
  it("el mes sale ordenado", () =>
    expect(monthCharges([createSub("a", draft({ day: "2026-12-20" })), createSub("b", draft({ day: "2026-12-03" }))], "2026-12", T).map((c) => c.sub.id)).toEqual(["b", "a"]));
  it("próximo cobro anual o lejano", () => {
    expect(nextCharge(createSub("a", draft({ day: "2026-12-22", every: "year" })), T)!.day).toBe("2027-12-22");
    expect(nextCharge(createSub("a", draft({ day: "2029-01-01" })), T)!.day).toBe("2029-01-01");
  });
});

describe("frecuencia personalizada", () => {
  const vpn = createSub("a", draft({ day: "2025-03-10", every: "3y", cents: 10800 }));
  it("cada 3 años", () => {
    expect(days(vpn, "2025-01-01", "2032-01-01")).toEqual(["2025-03-10", "2028-03-10", "2031-03-10"]);
    expect(nextCharge(vpn, T)!.day).toBe("2028-03-10"); expect(nextDay(vpn, T)).toBe("2028-03-10");
    expect(monthlyCents(termOf(vpn))).toBe(300);
  });
  it("pagado hoy: el siguiente es dentro de 3 años", () => {
    const s = markCharge(createSub("a", draft({ day: T, every: "3y" })), T, "paid");
    expect(nextCharge(s, T)!.day).toBe("2029-12-23");
  });
  it("cada 2 semanas y cada 18 meses", () => {
    const w = createSub("a", draft({ day: "2026-11-30", every: "2w", cents: 1000 }));
    expect(days(w, "2026-12-01", "2027-01-15")).toEqual(["2026-12-14", "2026-12-28", "2027-01-11"]); expect(monthlyCents(termOf(w)) * 12).toBe(26000);
    expect(days(createSub("a", draft({ day: "2026-08-31", every: "18m" })), "2026-01-01", "2029-12-31")).toEqual(["2026-08-31", "2028-02-29", "2029-08-31"]);
  });
  it("lo equivalente a una habitual se guarda como esa", () => {
    expect([customEvery("1", "y"), customEvery("12", "m"), customEvery("3", "m"), customEvery("1", "w"), customEvery("24", "m"), customEvery("3", "y")]).toEqual(["year", "year", "quarter", "week", "24m", "3y"]);
    expect([customEvery("", "y"), customEvery("0", "y"), customEvery("100", "m"), customEvery("1.5", "y")]).toEqual([null, null, null, null]);
  });
  it("textos y validación", () => {
    expect([perText("3y"), perText("month"), rateText("18m"), rateText("week"), rateText("year")]).toEqual(["3 años", "mes", "cada 18 meses", "a la semana", "al año"]);
    expect([spanText("year"), spanText("3y")]).toEqual(["por 1 año", "por 3 años"]);
    expect(["3y", "99w", "year"].every(isEvery)).toBe(true); expect(["0y", "100y", "3d", "toString", "", 3, null].some(isEvery)).toBe(false);
  });
  it("avisa aunque falten años", () => expect(planReminders([vpn], T, new Date(2026, 11, 23, 12)).map((r) => r.at)).toEqual([new Date(2028, 2, 9, 10)]));
  it("se guarda y se lee", async () => {
    let v: string | null = null; const b: Box = { get: async () => ({ value: v }), set: async (o) => { v = o.value; } };
    await save(b, { subs: [vpn], theme: "auto", time: "10:00", budget: null, lock: false }); expect(await load(b)).toEqual({ subs: [vpn], theme: "auto", time: "10:00", budget: null, lock: false, damaged: false });
  });
});

describe("pago único", () => {
  const vpn = createSub("a", draft({ name: "NordVPN", day: "2025-03-10", every: "3y", cents: 10800, kind: "once", remind: 7 })), noon = new Date(2026, 11, 23, 12);
  it("se paga una vez y caduca", () => {
    expect(days(vpn, "2020-01-01", "2040-01-01")).toEqual(["2025-03-10"]); expect(nextCharge(vpn, T)).toBeNull();
    expect(expiryOf(vpn)).toBe("2028-03-10"); expect([isExpired(vpn, "2028-03-09"), isExpired(vpn, "2028-03-10")]).toEqual([false, true]);
    expect(expiryOf(createSub("a", draft({ day: "2026-12-01", every: "2w", kind: "once" })))).toBe("2026-12-15");
    expect(expiryOf(createSub("a", draft({ day: "2027-01-31", every: "month", kind: "once" })))).toBe("2027-02-28"); expect(expiryOf(createSub("a", draft()))).toBeNull();
  });
  it("el calendario marca el día en que caduca", () => {
    expect(monthCharges([vpn], "2028-03", T).map((c) => [c.day, c.status, c.cents])).toEqual([["2028-03-10", "ends", 0]]);
    expect(monthCharges([vpn], "2025-03", T).map((c) => c.status)).toEqual(["paid"]);
  });
  it("avisa de que caduca, no de un cobro", () => {
    const r = planReminders([vpn], T, noon);
    expect(r.map((x) => [x.at, x.title])).toEqual([[new Date(2028, 2, 3, 10), "En una semana caduca NordVPN"]]); expect(r[0]!.body).toMatch(/^Pagaste 108,00\s€ por 3 años\.$/);
    expect(planReminders([vpn], "2028-03-11", new Date(2028, 2, 11))).toEqual([]);
  });
  it("pasar una que se renovaba a pago único quita lo futuro y conserva lo cobrado", () => {
    const old = createSub("a", draft({ day: "2025-03-10", every: "3y", cents: 10800 })), s = editSub(old, draft({ day: lastPaid(old, T)!, every: "3y", cents: 10800, kind: "once" }), T);
    expect(days(s, "2020-01-01", "2040-01-01")).toEqual(["2025-03-10"]); expect(s.terms).toHaveLength(1);
    const m = createSub("a", draft()), n = editSub(m, draft({ day: "2026-12-10", every: "year", cents: 9900, kind: "once" }), T);
    expect(chargesIn(n, "2026-01-01", "2030-01-01", T).map((c) => [c.day, c.cents])).toEqual([["2026-10-05", 3000], ["2026-11-05", 3000], ["2026-12-05", 3000], ["2026-12-10", 9900]]);
  });
  it("corregirlo no duplica el pago; renovarlo sí añade otro", () => {
    const fixed = editSub(vpn, draft({ day: "2025-03-12", every: "3y", cents: 9900, kind: "once" }), T);
    expect(chargesIn(fixed, "2020-01-01", "2040-01-01", T).map((c) => [c.day, c.cents])).toEqual([["2025-03-12", 9900]]);
    const again = renewSub(vpn, draft({ day: "2028-03-01", every: "year", cents: 5000, kind: "once" }));
    expect(days(again, "2020-01-01", "2040-01-01")).toEqual(["2025-03-10", "2028-03-01"]); expect(expiryOf(again)).toBe("2029-03-01");
  });
  it("de pago único a renovarse", () => {
    const s = editSub(vpn, draft({ day: "2028-03-10", every: "year", cents: 6000 }), T);
    expect(days(s, "2020-01-01", "2029-12-31")).toEqual(["2025-03-10", "2028-03-10", "2029-03-10"]); expect(expiryOf(s)).toBeNull();
  });
});

describe("prueba gratis", () => {
  const p = createSub("a", draft({ name: "Dazn", day: "2027-01-05", cents: 1999, kind: "trial", remind: 2 }));
  it("no cobra hasta que acaba y luego se renueva", () => {
    expect(days(p, "2026-12-01", "2027-02-28")).toEqual(["2027-01-05", "2027-02-05"]); expect([inTrial(p, T), inTrial(p, "2027-01-05")]).toEqual([true, false]);
  });
  it("avisa de que acaba y después de los cobros normales", () => {
    const r = planReminders([p], T, new Date(2026, 11, 23, 12));
    expect(r[0]).toMatchObject({ at: new Date(2027, 0, 3, 10), title: "En 2 días acaba la prueba de Dazn" }); expect(r[0]!.body).toMatch(/pagarás 19,99\s€ al mes/); expect(r[1]!.title).toBe("En 2 días se cobra Dazn");
  });
  it("cancelada a tiempo no cobra ni avisa", () => { const c = setState(p, "cancelled", T); expect(days(c, "2026-12-01", "2027-12-31")).toEqual([]); expect(planReminders([c], T, new Date(2026, 11, 23))).toEqual([]); });
  it("se guarda y se lee; un tipo desconocido no", async () => {
    let v: string | null = null; const b: Box = { get: async () => ({ value: v }), set: async (o) => { if (o.key === "data") v = o.value; } };
    await save(b, { subs: [p], theme: "auto", time: "10:00", budget: null, lock: false }); expect((await load(b)).subs).toEqual([p]);
    v = v!.replace('"trial"', '"raro"'); expect((await load(b)).damaged).toBe(true);
  });
});

describe("compartida", () => {
  const half = { cents: 650, split: { total: 1299, people: 2 } }, s = createSub("a", draft({ name: "Netflix", day: "2026-12-28", ...half }));
  it("reparte al céntimo", () => expect([shareOf(1299, 2), shareOf(1000, 3), shareOf(1, 6)]).toEqual([650, 333, 1]));
  it("solo cuenta tu parte", () => {
    expect(monthCharges([s], "2026-12", T).map((c) => c.cents)).toEqual([650]); expect(monthlyCents(termOf(s))).toBe(650); expect(widgetItems([s], T)[0]!.cents).toBe(650);
  });
  it("el aviso dice tu parte y el total", () => expect(planReminders([s], T, new Date(2026, 11, 23, 12))[0]!.body).toMatch(/^6,50\s€, tu parte de 12,99\s€, entre 2$/));
  it("a partes desiguales no dice entre cuántos", () => expect(splitText({ total: 1299 })).toMatch(/^tu parte de 12,99\s€$/));
  it("empezar o dejar de compartir no toca lo ya cobrado", () => {
    const a = createSub("a", draft({ cents: 1299 })), b = editSub(a, draft({ ...half, day: nextDay(a, T) }), T), c = editSub(b, draft({ cents: 1299, day: nextDay(b, "2027-02-10") }), "2027-02-10");
    expect(chargesIn(c, "2026-12-01", "2027-03-31", T).map((x) => x.cents)).toEqual([1299, 650, 650, 1299]); expect(termOf(c).split).toBeUndefined();
  });
  it("ser uno más con la misma parte también se guarda", () => expect(termOf(editSub(s, draft({ name: "Netflix", day: "2026-12-28", cents: 650, split: { total: 1950, people: 3 } }), T)).split).toEqual({ total: 1950, people: 3 }));
  it("se conserva en pagos únicos y renovaciones", () => {
    const o = createSub("a", draft({ day: "2026-01-10", every: "year", kind: "once", ...half })), r = renewSub(o, draft({ day: "2027-01-10", every: "year", kind: "once", ...half }));
    expect(r.terms.map((t) => t.split?.people)).toEqual([2, 2]);
  });
  it("se guarda y se lee; un reparto imposible no", async () => {
    let v: string | null = null; const b: Box = { get: async () => ({ value: v }), set: async (o) => { if (o.key === "data") v = o.value; } };
    await save(b, { subs: [s], theme: "auto", time: "10:00", budget: null, lock: false }); expect((await load(b)).subs).toEqual([s]);
    v = v!.replace('"people":2', '"people":0'); expect((await load(b)).damaged).toBe(true);
  });
});

describe("estadísticas", () => {
  const a = createSub("a", draft({ day: "2026-10-05" })), b = createSub("b", draft({ day: "2026-11-20", cents: 1000, category: "video" }));
  it("suma lo pagado por mes, suscripción y categoría; ni lo pendiente ni lo fallido", () => {
    const s = spentIn([markCharge(a, "2026-12-05", "failed"), b, createSub("c", draft({ day: "2026-12-28" }))], 2026, null, T);
    expect(s.months.slice(9)).toEqual([3000, 4000, 1000]); expect(s.total).toBe(8000);
    expect(s.subs.map((x) => [x.sub.id, x.cents])).toEqual([["a", 6000], ["b", 2000]]); expect(s.categories).toEqual([{ category: "sport", cents: 6000 }, { category: "video", cents: 2000 }]);
  });
  it("un mes solo cambia el desglose, no las barras", () => { const s = spentIn([a, b], 2026, 9, T); expect(s.total).toBe(3000); expect(s.months[10]).toBe(4000); expect(s.subs).toHaveLength(1); });
  it("lo cancelado sigue en el historial y lo pausado no suma", () => {
    expect(spentIn([setState(a, "cancelled", "2026-11-20")], 2026, null, T).total).toBe(6000);
    expect(spentIn([setState(setState(a, "paused", "2026-10-20"), "active", "2026-12-01")], 2026, null, T).total).toBe(6000);
  });
  it("de cada compartida, tu parte de entonces", () => expect(spentIn([editSub(a, draft({ cents: 1500, split: { total: 3000, people: 2 }, day: nextDay(a, "2026-11-10") }), "2026-11-10")], 2026, null, T).months.slice(9)).toEqual([3000, 3000, 1500]));
  it("primer año", () => expect([firstYear([a, createSub("n", draft({ day: "2025-03-10" }))], T), firstYear([], T)]).toEqual([2025, 2026]));
  it("cambios de precio, sin confundir reparto, frecuencia ni correcciones", () => {
    const up = editSub(a, draft({ cents: 3500, day: nextDay(a, "2026-11-10") }), "2026-11-10");
    expect(priceChanges([up]).map((c) => [c.day, c.from, c.to])).toEqual([["2026-11-10", 3000, 3500]]);
    expect(priceChanges([editSub(a, draft({ cents: 1500, split: { total: 3000, people: 2 }, day: nextDay(a, T) }), T), editSub(a, draft({ cents: 30000, every: "year", day: nextDay(a, T) }), T)])).toEqual([]);
    const typo = editSub(a, draft({ cents: 1, day: nextDay(a, "2026-11-10") }), "2026-11-10");
    expect(priceChanges([editSub(typo, draft({ cents: 3000, day: nextDay(typo, "2026-11-12") }), "2026-11-12")])).toEqual([]);
  });
});

describe("tope", () => {
  const gym = createSub("a", draft()), vpn = createSub("b", draft({ day: "2025-03-10", every: "3y", cents: 10800, kind: "once" })), trial = createSub("c", draft({ day: "2027-01-05", cents: 2000, kind: "trial" }));
  it("reparte los pagos largos y no cuenta lo que no cuesta", () => {
    expect(monthlyOf([gym, vpn], T)).toBe(3300); expect(monthlyOf([gym, vpn], "2028-03-10")).toBe(3000);
    expect(monthlyOf([gym, trial], T)).toBe(3000); expect(monthlyOf([gym, trial], "2027-01-05")).toBe(5000); expect(monthlyOf([setState(gym, "paused", T)], T)).toBe(0);
  });
  it("cabe, justo, se pasa y se pasará", () => {
    expect(fitOf([gym], 4000, T)).toEqual({ spent: 3000, left: 1000, over: 0, later: 0 }); expect(fitOf([gym], 3000, T)).toMatchObject({ left: 0, over: 0 });
    expect(fitOf([gym], 2500, T)).toMatchObject({ left: 0, over: 500, later: 0 }); expect(fitOf([gym, trial], 4000, T)).toMatchObject({ left: 1000, over: 0, later: 1000 });
  });
  it("avisa al añadir o encarecer, no al abaratar ni sin tope", () => {
    const add = createSub("", draft({ cents: 2000 }));
    expect([overWith([gym], add, 4000, T), overWith([gym], add, 5000, T), overWith([gym], add, null, T)]).toEqual([1000, 0, 0]);
    expect(overWith([gym], createSub("a", draft({ cents: 4500 })), 4000, T)).toBe(500); expect(overWith([gym], createSub("a", draft({ cents: 2900 })), 1000, T)).toBe(0);
  });
  it("se guarda; uno imposible se ignora", async () => {
    let v: string | null = null; const b: Box = { get: async () => ({ value: v }), set: async (o) => { v = o.value; } };
    await save(b, { subs: [], theme: "auto", time: "10:00", budget: 5000, lock: false }); expect((await load(b)).budget).toBe(5000);
    v = v!.replace("5000", "-1"); expect(await load(b)).toMatchObject({ budget: null, damaged: false });
  });
});

describe("datos para cancelar", () => {
  it.each([["netflix.com/cancelplan", "https://netflix.com/cancelplan"], [" https://www.spotify.com/es/account ", "https://www.spotify.com/es/account"], ["http://gym.es", "http://gym.es/"], ["gym.es:8080/baja", "https://gym.es:8080/baja"],
    ["javascript:alert(1)", null], ["intent://x#Intent;end", null], ["file:///data", null], ["https://netflix.com@malo.es", null], ["llamar al gimnasio", null], ["netflix", null], ["", null]])("%s", (t, r) => expect(parseLink(t)).toBe(r));
  it("busca por el nombre, bien codificado", () => expect(new URL(searchLink("Gym & Co")).searchParams.get("q")).toBe("cómo cancelar la suscripción a Gym & Co"));
  const info = { account: "yo@correo.es", link: "https://netflix.com/cancelplan", note: "Socio 12\nSin permanencia" };
  it("se añaden, se cambian y se quitan sin tocar los cobros", () => {
    const s = createSub("a", draft(info)), day = nextDay(s, T), e = editSub(s, draft({ ...info, note: "Otra", day }), T), q = editSub(e, draft({ account: undefined, link: undefined, note: undefined, day }), T);
    expect(s).toMatchObject(info); expect(e.note).toBe("Otra"); expect(e.terms).toEqual(s.terms); expect(JSON.parse(JSON.stringify(q))).toEqual(createSub("a", draft()));
  });
  it("se guardan y se leen", async () => {
    let v: string | null = null; const b: Box = { get: async () => ({ value: v }), set: async (o) => { v = o.value; } }, s = createSub("a", draft(info));
    await save(b, { subs: [s], theme: "auto", time: "10:00", budget: null, lock: false }); expect(await load(b)).toMatchObject({ subs: [s], damaged: false });
  });
});

describe("bloqueo", () => {
  it("vuelve abierta antes de un minuto y cerrada después", () => {
    const out = leave("open", 1000); expect(out).toBe(1000);
    expect([enter(out, 1000), enter(out, 999 + GRACE), enter(out, 1000 + GRACE)]).toEqual(["open", "open", "locked"]);
  });
  it("atrasar el reloj no la abre", () => expect(enter(leave("open", 5000), 4999)).toBe("locked"));
  it("salir y volver no abre una cerrada, ni alarga el minuto", () => { expect(enter(leave("locked", 0), 1)).toBe("locked"); expect(leave(1000, 50_000)).toBe(1000); });
  it("solo abre si se confirma, o si el móvil ya no tiene bloqueo", () => expect([opens({ ok: true, secure: true }), opens({ ok: false, secure: true }), opens({ ok: false, secure: false })]).toEqual([true, false, true]));
  it("se guarda; por defecto, sin bloqueo", async () => {
    let v: string | null = null; const b: Box = { get: async () => ({ value: v }), set: async (o) => { v = o.value; } };
    expect((await load(b)).lock).toBe(false); await save(b, { subs: [], theme: "auto", time: "10:00", budget: null, lock: true }); expect((await load(b)).lock).toBe(true);
    v = '{"subs":[]}'; expect((await load(b)).lock).toBe(false);
  });
});

describe("exportar", () => {
  const vpn = createSub("b", draft({ name: "NordVPN", day: "2025-03-10", every: "3y", cents: 10800, kind: "once" }));
  const gym = markCharge(createSub("a", draft({ cents: 1000, split: { total: 3000, people: 3 }, account: "yo@x.es", note: "=1+1 <&>\u0001" })), "2026-11-05", "failed");
  const [list, pays] = sheetsOf([vpn, gym], T);
  it("una fila por suscripción, por nombre", () => {
    expect(list!.rows.map((r) => r[0])).toEqual(["Gimnasio", "NordVPN"]);
    expect(list!.rows[0]!.slice(2, 10)).toEqual(["Activa", { cents: 1000 }, { cents: 3000 }, "al mes", { cents: 1000 }, { day: "2027-01-05" }, null, "yo@x.es"]);
    expect(list!.rows[1]!.slice(2, 9)).toEqual(["Activa", { cents: 10800 }, { cents: 10800 }, "por 3 años", { cents: 300 }, null, { day: "2028-03-10" }]);
  });
  it("todos los pagos, del último al primero, con su estado", () => expect(pays!.rows.map((r) => [(r[0] as any).day, r[1], (r[3] as any).cents, r[4]])).toEqual([["2026-12-05", "Gimnasio", 1000, "Pagado"], ["2026-11-05", "Gimnasio", 1000, "Falló"], ["2026-10-05", "Gimnasio", 1000, "Pagado"], ["2025-03-10", "NordVPN", 10800, "Pagado"]]));
  it("lo pagado por adelantado entra; lo que falta por cobrar no", () => { const s = markCharge(createSub("a", draft()), "2027-01-05", "paid"); expect(sheetsOf([s], T)[1]!.rows.map((r) => (r[0] as any).day)).toEqual(["2027-01-05", "2026-12-05", "2026-11-05", "2026-10-05"]); });
  it("en pausa, cancelada, caducada y en prueba no suman al mes", () => {
    const all = [setState(createSub("1", draft({ name: "a" })), "paused", T), setState(createSub("2", draft({ name: "b" })), "cancelled", T), createSub("3", draft({ name: "c", day: "2025-01-01", every: "year", kind: "once" })), createSub("4", draft({ name: "d", day: "2027-01-09", kind: "trial" }))];
    expect(sheetsOf(all, T)[0]!.rows.map((r) => [r[2], r[6]])).toEqual([["En pausa", null], ["Cancelada", null], ["Caducada", null], ["Prueba gratis", null]]);
  });
  it("fechas de Excel", () => expect([serial("1900-03-01"), serial("2026-12-23")]).toEqual([61, 46379]));
  it("el texto nunca es fórmula ni rompe el XML", () => { const x = new TextDecoder().decode(workbook([list!, pays!])); expect(x).toContain(">=1+1 &lt;&amp;&gt;</t>"); expect(x).not.toContain("<f>"); expect(x).not.toContain("\u0001<"); });
  it("ZIP con la suma de control correcta", () => { const z = zip([["a", "123456789"]]), v = new DataView(z.buffer); expect(v.getUint32(0, true)).toBe(0x04034b50); expect(v.getUint32(14, true)).toBe(0xcbf43926); });
});

describe("otras monedas", () => {
  const R = (day: string, USD: number): Rates => ({ day, at: 0, per: { USD } });
  const usd = (o: Partial<Draft> = {}, rate = 1.25) => createSub("a", draft({ ...o, ...convert(1000, undefined, "USD", rate, "2026-12-01") }));
  it("lee el archivo del BCE y rechaza lo demás", () => {
    expect(parseRates("<Cube time='2026-12-23'><Cube currency='USD' rate='1.0678'/><Cube currency='GBP' rate='0.83670'/>", 5)).toEqual({ day: "2026-12-23", at: 5, per: { USD: 1.0678, GBP: 0.8367 } });
    expect(parseRates("<html>Error</html>", 5)).toBeNull(); expect(readRates("{")).toBeNull(); expect(readRates(null)).toBeNull();
    expect([isOld(null, 0), isOld(R("x", 1), 6 * 3_600_000), isOld(R("x", 1), 6 * 3_600_000 + 1)]).toEqual([true, false, true]);
  });
  it("si el BCE falla o da algo raro, pregunta a la otra", async () => {
    const other = '{"amount":1.0,"base":"EUR","date":"2026-12-23","rates":{"USD":1.0678}}', asked: string[] = [], from = (first: () => Promise<string>) => (u: string) => { asked.push(u); return u.includes("ecb") ? first() : Promise.resolve(other); };
    const good = { day: "2026-12-23", at: 7, per: { USD: 1.0678 } };
    expect(await fetchRates(from(async () => { throw new Error("ssl"); }), () => 7)).toEqual(good); expect(await fetchRates(from(async () => "<html>"), () => 7)).toEqual(good); expect(asked).toHaveLength(4);
    await expect(fetchRates(async () => { throw new Error("offline"); }, () => 7)).rejects.toThrow(); expect(parseRates('{"base":"USD","date":"2026-12-23","rates":{"USD":1}}', 1)).toBeNull();
  });
  it("convierte tu parte y el precio completo", () => expect(convert(500, { total: 1000, people: 2 }, "USD", 1.25, "d")).toEqual({ cents: 400, split: { total: 800, people: 2 }, fx: { code: "USD", cents: 500, total: 1000, rate: 1.25, day: "d" } }));
  it("lo ya cobrado conserva su cambio y hoy usa el nuevo", () => {
    const [s] = refreshRates([usd({ day: "2026-10-23" })], R("2026-12-22", 1), T);
    expect(chargesIn(s!, "2026-10-01", "2027-01-31", T).map((c) => [c.day, c.cents])).toEqual([["2026-10-23", 800], ["2026-11-23", 800], [T, 1000], ["2027-01-23", 1000]]);
    const [z] = refreshRates([s!], R(T, 2), T); expect(z!.terms).toHaveLength(2); expect(termOf(z!).cents).toBe(500);
  });
  it("sin nada nuevo devuelve la misma lista", () => { const l = [usd(), createSub("b", draft())]; expect(refreshRates(l, R("2026-12-01", 2), T)).toBe(l); expect(refreshRates(l, { ...R(T, 2), per: { GBP: 1 } }, T)).toBe(l); });
  it("un pago único ya hecho o una cancelada no se tocan; uno futuro sí", () => {
    const l = [usd({ day: "2026-10-05", every: "year", kind: "once" }), setState(usd(), "cancelled", T)]; expect(refreshRates(l, R(T, 2), T)).toBe(l);
    const [f] = refreshRates([usd({ day: "2027-01-05", every: "year", kind: "once" })], R(T, 2), T); expect(f!.terms).toHaveLength(1); expect(termOf(f!).cents).toBe(500);
  });
  it("la prueba gratis sigue siéndolo tras actualizar", () => { const [s] = refreshRates([usd({ day: "2027-01-05", kind: "trial" })], R(T, 2), T); expect(inTrial(s!, T)).toBe(true); expect(s!.terms).toHaveLength(1); });
  it("que se mueva el cambio no es una subida; que suba el recibo sí", () => {
    const [s] = refreshRates([usd({ day: "2026-10-05" })], R("2026-12-22", 1), T); expect(s!.terms).toHaveLength(2); expect(priceChanges([s!])).toEqual([]);
    const up = editSub(usd({ day: "2026-10-05" }), draft({ day: "2027-01-05", ...convert(1200, undefined, "USD", 1.25, T) }), T); expect(priceChanges([up])).toMatchObject([{ from: 1000, to: 1200, code: "USD" }]);
  });
  it("editar otra cosa con otro cambio no toca el precio", () => { const s = usd({ day: "2026-10-05" }); expect(editSub(s, draft({ name: "Z", day: "2027-01-05", ...convert(1000, undefined, "USD", 2, T) }), T).terms).toEqual(s.terms); });
  it("de dólares a euros se quita la moneda", () => expect(termOf(editSub(usd(), draft({ day: "2027-01-05", cents: 800 }), T)).fx).toBeUndefined());
  it("se guarda y se lee", async () => {
    let v: string | null = null; const b: Box = { get: async () => ({ value: v }), set: async (o) => { v = o.value; } }, s = usd();
    await save(b, { subs: [s], theme: "auto", time: "10:00", budget: null, lock: false }); expect(await load(b)).toMatchObject({ subs: [s], damaged: false });
  });
  it("el aviso dice las dos", () => expect(planReminders([usd({ day: "2027-01-05" })], T, new Date(2026, 11, 23))[0]!.body).toBe("10,00\u00a0$ (unos 8,00\u00a0€)"));
});

describe("cambios", () => {
  const sub = createSub("a", draft());
  it("subir el precio no reescribe el pasado", () => {
    const s = editSub(sub, draft({ cents: 3500, day: nextDay(sub, T) }), T);
    expect(chargesIn(s, "2026-11-01", "2027-01-31", T).map((c) => [c.day, c.cents])).toEqual([["2026-11-05", 3000], ["2026-12-05", 3000], ["2027-01-05", 3500]]);
  });
  it("cambiar solo el precio conserva el día 31", () => {
    const a = createSub("a", draft({ day: "2027-01-31" })), s = editSub(a, draft({ cents: 1, day: nextDay(a, "2027-02-10") }), "2027-02-10");
    expect(days(s, "2027-01-01", "2027-03-31")).toEqual(["2027-01-31", "2027-02-28", "2027-03-31"]);
  });
  it("dos ediciones el mismo día dejan una sola", () => {
    const one = editSub(sub, draft({ cents: 1, day: nextDay(sub, T) }), T);
    expect(editSub(one, draft({ cents: 2, day: nextDay(one, T) }), T).terms).toHaveLength(2);
  });
  it("corregir algo aún no cobrado lo sustituye", () => {
    const a = createSub("a", draft({ day: "2027-01-10" })), s = editSub(a, draft({ day: "2026-12-28" }), T);
    expect(days(s, "2026-01-01", "2027-01-31")).toEqual(["2026-12-28", "2027-01-28"]);
  });
  it("cambiar solo el nombre no toca los cobros", () => expect(editSub(sub, draft({ name: "Gym", day: nextDay(sub, T) }), T).terms).toEqual(sub.terms));
  it("pausar y reanudar salta los cobros de en medio", () => {
    const p = setState(sub, "paused", "2026-11-01"), r = setState(p, "active", "2026-12-20");
    expect(stateOf(p)).toBe("paused"); expect(nextCharge(p, T)).toBeNull(); expect(stateOf(r)).toBe("active");
    expect(days(r, "2026-10-01", "2027-01-31")).toEqual(["2026-10-05", "2027-01-05"]);
  });
  it("cancelar conserva el historial", () => expect(days(setState(sub, "cancelled", T), "2026-10-01", "2027-03-01")).toEqual(["2026-10-05", "2026-11-05", "2026-12-05"]));
  it("de pausada a cancelada", () => expect(stateOf(setState(setState(sub, "paused", T), "cancelled", T))).toBe("cancelled"));
  it("un cobro fallido se puede arreglar", () => {
    const f = markCharge(sub, "2026-12-05", "failed");
    expect(chargesIn(f, "2026-12-01", "2026-12-31", T)[0]!.status).toBe("failed");
    expect(chargesIn(markCharge(f, "2026-12-05", "paid"), "2026-12-01", "2026-12-31", T)[0]!.status).toBe("paid");
  });
});

describe("importes", () => {
  it.each([["12,99", 1299], ["12.99", 1299], ["1.234,50", 123450], ["1.234", 123400], ["9,9 €", 990], ["30", 3000], ["0", null], ["", null], ["-5", null], ["abc", null], ["1,2,3", null]])("%s", (t, c) => expect(parseAmount(t)).toBe(c));
  it("al mes", () => {
    expect(monthlyCents(termOf(createSub("a", draft({ every: "quarter", cents: 9000 }))))).toBe(3000);
    expect(monthlyCents(termOf(createSub("a", draft({ every: "week", cents: 1200 }))))).toBe(5200);
  });
});

describe("avisos", () => {
  const now = new Date(2026, 11, 23, 12);
  it("a las 10:00 del día anterior", () => {
    const [r] = planReminders([createSub("a", draft({ day: "2026-12-28" }))], T, now);
    expect(r!.at).toEqual(new Date(2026, 11, 27, 10)); expect(r!.title).toBe("Mañana se cobra Gimnasio"); expect(r!.body).toMatch(/30,00\s€/);
  });
  it("no avisa del pasado, ni pausadas, ni sin aviso", () => {
    expect(planReminders([createSub("a", draft({ day: "2026-12-24", every: "year" }))], T, now).map((r) => r.at)).toEqual([new Date(2027, 11, 23, 10)]);
    expect(planReminders([setState(createSub("a", draft()), "paused", T), createSub("b", draft({ remind: null }))], T, now)).toEqual([]);
  });
  it("a la hora elegida", () => {
    const s = [createSub("a", draft({ day: "2026-12-24" }))];
    expect(planReminders(s, T, now, "20:30")[0]!.at).toEqual(new Date(2026, 11, 23, 20, 30)); expect(planReminders(s, T, now, "09:00")[0]!.at).toEqual(new Date(2027, 0, 23, 9));
  });
  it("el número de un aviso no cambia aunque cambien los demás o pase el tiempo", () => {
    const a = createSub("a", draft({ day: "2026-12-28" })), b = createSub("b", draft({ day: "2026-12-26" })), id = (l: typeof a[], n: Date) => planReminders(l, T, n).find((r) => r.sub === "a" && r.day === "2027-01-28")!.id;
    expect(id([b, a], now)).toBe(id([a], new Date(2026, 11, 30))); expect(id([a], now)).toBeLessThan(2 ** 31 - 1);
  });
  it("«Pagado» solo en cobros normales", () => {
    const pay = (o: Partial<Draft>) => planReminders([createSub("a", draft(o))], T, now)[0]!.pay;
    expect([pay({}), pay({ kind: "once", day: "2026-12-10" }), pay({ kind: "trial", day: "2027-01-05" })]).toEqual([true, false, false]);
  });
  it("darlo por pagado quita ese cobro de lo pendiente, y se puede deshacer", () => {
    const s = createSub("a", draft({ day: "2026-12-28" })), p = settleCharge(s, "2026-12-28", T);
    expect(nextCharge(p, T)!.day).toBe("2027-01-28"); expect(planReminders([p], T, now)[0]!.day).toBe("2027-01-28"); expect(unmarkCharge(p, "2026-12-28")).toEqual(s);
  });
  it("un aviso antiguo no pisa nada", () => {
    const s = createSub("a", draft()), f = markCharge(s, "2026-12-05", "failed"), c = setState(s, "cancelled", T);
    expect(settleCharge(f, "2026-12-05", T)).toBe(f); expect(settleCharge(s, "2026-12-06", T)).toBe(s); expect(settleCharge(c, "2027-01-05", T)).toBe(c);
  });
  it("como mucho 200, los más cercanos, con id propio", () => {
    const r = planReminders(Array.from({ length: 10 }, (_, i) => createSub(`${i}`, draft({ every: "week" }))), T, now);
    expect(r).toHaveLength(200); expect(new Set(r.map((x) => x.id)).size).toBe(200);
  });
});

describe("widget", () => {
  const list = (s: ReturnType<typeof createSub>[]) => widgetItems(s, T).map((i) => [i.sub, i.day, i.kind, i.cents]);
  it("mezcla cobros, caducidades y fin de prueba por fecha", () => {
    const r = list([createSub("a", draft({ day: "2026-12-28", every: "year" })), createSub("b", draft({ day: "2025-12-26", every: "year", kind: "once" })), createSub("c", draft({ day: "2026-12-30", every: "year", kind: "trial" }))]);
    expect(r.slice(0, 3)).toEqual([["b", "2026-12-26", "ends", 0], ["a", "2026-12-28", "due", 3000], ["c", "2026-12-30", "trial", 3000]]);
    expect(r.slice(3).map((i) => i[2])).toEqual(["due", "due"]);
  });
  it("lo fallido de este mes sigue pendiente; lo de otro mes no", () => {
    const s = markCharge(markCharge(createSub("a", draft()), "2026-12-05", "failed"), "2026-11-05", "failed");
    expect(list([s])[0]).toEqual(["a", "2026-12-05", "failed", 3000]); expect(list([s]).filter((i) => i[2] === "failed")).toHaveLength(1);
  });
  it("suma lo mismo que el calendario en el mes", () => {
    const s = [markCharge(createSub("a", draft()), "2026-12-05", "failed"), createSub("b", draft({ day: "2026-12-02", every: "week", cents: 500 })), createSub("c", draft({ day: "2026-12-23" }))];
    const cal = monthCharges(s, "2026-12", T).filter((c) => c.status === "due" || c.status === "failed").reduce((n, c) => n + c.cents, 0);
    expect(widgetItems(s, T).filter((i) => i.day.startsWith("2026-12")).reduce((n, i) => n + i.cents, 0)).toBe(cal);
  });
  it("ni pausadas, ni canceladas, ni ya pagadas", () => {
    expect(list([setState(createSub("a", draft()), "paused", T), setState(createSub("b", draft()), "cancelled", T)])).toEqual([]);
    expect(list([settleCharge(createSub("a", draft({ day: "2026-12-28" })), "2026-12-28", T)])[0]![1]).toBe("2027-01-28");
  });
});

describe("guardado", () => {
  const box = (start?: string) => { const m = new Map<string, string>(start === undefined ? [] : [["data", start]]); const b: Box = { get: async ({ key }) => ({ value: m.get(key) ?? null }), set: async ({ key, value }) => void m.set(key, value) }; return { m, b }; };
  it("ida y vuelta", async () => { const { b } = box(), s = createSub("a", draft()); await save(b, { subs: [s], theme: "dark", time: "20:30", budget: null, lock: false }); expect(await load(b)).toEqual({ subs: [s], theme: "dark", time: "20:30", budget: null, lock: false, damaged: false }); });
  it("sin hora o con una imposible, las 10:00", async () => { for (const t of ["", ',"time":"25:00"']) expect(await load(box(`{"subs":[],"theme":"dark"${t}}`).b)).toMatchObject({ time: "10:00", budget: null, lock: false, damaged: false }); });
  it("vacío", async () => expect(await load(box().b)).toEqual({ subs: [], theme: "auto", time: "10:00", budget: null, lock: false, damaged: false }));
  it.each(["{roto", "null", '{"subs":[{"id":1}]}'])("dañado se aparta: %s", async (t) => { const { m, b } = box(t); expect((await load(b)).damaged).toBe(true); expect([...m.keys()].some((k) => k.startsWith("data-damaged"))).toBe(true); });
});
