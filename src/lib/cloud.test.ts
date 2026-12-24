import { describe, expect, it } from "vitest";
import { CloudError, compare, decide, drive, linked, pack, readLink, surplus, type Copy, type Link, type Version } from "./cloud";
import { createSub, type Sub } from "./subs";

const sub = (id: string) => createSub(id, { name: id, category: "sport", look: { color: "#111111" }, remind: 1, cents: 2999, every: "month", day: "2026-12-23" });
const copy = (stamp: string, ...subs: Sub[]): Copy => ({ file: "f", stamp, savedAt: "2026-12-23T10:00:00.000Z", subs });
const fresh: Link = { email: "", stamp: null, base: null, savedAt: null };
const [a, b, c] = [sub("a"), sub("b"), sub("c")];

describe("qué lado manda", () => {
  it("primera conexión", () => {
    expect(decide(null, [a], fresh)).toBe("push");
    expect(decide(copy("1", a), [], fresh)).toBe("pull");
    expect(decide(copy("1"), [a], fresh)).toBe("push");
    expect(decide(copy("1", a), [a], fresh)).toBe("same");
    expect(decide(copy("1", a), [b], fresh)).toBe("ask");
  });
  it("después, según quién haya cambiado", () => {
    const link = linked("", copy("1", a));
    expect(decide(copy("1", a), [a, b], link)).toBe("push");
    expect(decide(copy("2", a, c), [a], link)).toBe("pull");
    expect(decide(copy("2", a, c), [a, b], link)).toBe("ask");
    expect(decide(copy("2", a, b), [a, b], link)).toBe("same");
  });
  it("borrar todo aquí también se copia, y borrarlo allí también se trae", () => {
    const link = linked("", copy("1", a));
    expect(decide(copy("1", a), [], link)).toBe("push");
    expect(decide(copy("2"), [a], link)).toBe("pull");
  });
});

/** Un Drive de mentira con un solo archivo. */
function fake(start?: string) {
  const s = { body: start, good: "nuevo", log: [] as string[], fail: 0, failText: "", down: false };
  const get = (async (url: string, init: RequestInit = {}) => {
    if (s.down) throw new TypeError("red");
    s.log.push(`${init.method ?? "GET"} ${new URL(url).pathname}`);
    if ((init.headers as any).Authorization !== `Bearer ${s.good}`) return new Response("", { status: 401 });
    if (s.fail) return new Response(s.failText, { status: s.fail });
    if (url.includes("/about")) return Response.json({ user: { emailAddress: "x@example.com" } });
    if (init.method === "POST") { const m = String(init.body); expect(m).toContain('"parents":["appDataFolder"]'); if (m.includes("version-")) return Response.json({ id: "v" }); s.body = m.split("\r\n\r\n")[2]!.split("\r\n--")[0]; return Response.json({ id: "f" }); }
    if (init.method === "PATCH") { s.body = String(init.body); return Response.json({}); }
    if (url.includes("alt=media")) return new Response(s.body);
    expect(url).toContain("spaces=appDataFolder");
    return Response.json({ files: s.body === undefined ? [] : [{ id: "f" }] });
  }) as typeof fetch;
  return { s, d: drive(async (old) => (old ? "nuevo" : s.good), get), get };
}
const reason = (p: Promise<unknown>) => p.then(() => "nada", (e) => (e instanceof CloudError ? e.reason : e));

describe("Drive", () => {
  it("crea, actualiza el mismo archivo y lee", async () => {
    const { s, d } = fake();
    expect(await d.read()).toBeNull();
    const one = await d.write(null, [a]);
    expect((await d.read())!.subs).toEqual([a]);
    const two = await d.write(one, [a, b]);
    expect(two.stamp).not.toBe(one.stamp);
    expect(pack((await d.read())!.subs)).toBe(pack([a, b]));
    expect(s.log.filter((l) => l.startsWith("POST"))).toHaveLength(2);
    expect(await d.email()).toBe("x@example.com");
  });
  it("renueva un permiso caducado una sola vez", async () => {
    const { get, s } = fake();
    expect(await drive(async (old) => (old ? "nuevo" : "viejo"), get).read()).toBeNull();
    expect(await reason(drive(async () => "viejo", get).read())).toBe("signin");
    expect(s.log).toHaveLength(4);
  });
  it.each(["{roto", "{}", '{"format":2,"stamp":"1","savedAt":"x","subs":[]}', '{"format":1,"stamp":"1","savedAt":"x","subs":[{"id":1}]}'])("copia ilegible: %s", async (t) => expect(await reason(fake(t).d.read())).toBe("unreadable"));
  it("distingue los fallos", async () => {
    const f = fake();
    f.s.fail = 403; f.s.failText = '{"reason":"accessNotConfigured"}'; expect(await reason(f.d.read())).toBe("setup");
    f.s.failText = ""; expect(await reason(f.d.read())).toBe("refused");
    f.s.fail = 503; expect(await reason(f.d.read())).toBe("offline");
    f.s.down = true; expect(await reason(f.d.read())).toBe("offline");
  });
});
/** Un Drive de mentira con varios archivos. */
function shelf() {
  const files = new Map<string, { name: string; body: string }>(), s = { stuck: "" };
  let n = 0;
  const get = (async (url: string, init: RequestInit = {}) => {
    const { pathname, searchParams } = new URL(url), id = pathname.split("/").at(-1)!, how = init.method ?? "GET";
    if (s.stuck === how) return new Response("", { status: 503 });
    if (how === "POST") { const [, meta, body] = String(init.body).split("\r\n\r\n"); files.set(`f${++n}`, { name: JSON.parse(meta!.split("\r\n--")[0]!).name, body: body!.split("\r\n--")[0]! }); return Response.json({ id: `f${n}` }); }
    if (how === "PATCH") { files.get(id)!.body = String(init.body); return Response.json({}); }
    if (how === "DELETE") { files.delete(id); return new Response(null, { status: 204 }); }
    if (searchParams.get("alt")) return new Response(files.get(id)!.body);
    const q = searchParams.get("q")!, exact = /name = '(.+?)'/.exec(q)?.[1], start = /name contains '(.+?)'/.exec(q)?.[1];
    return Response.json({ files: [...files].filter(([, f]) => (exact ? f.name === exact : f.name.startsWith(start!))).map(([k, f]) => ({ id: k, name: f.name })) });
  }) as typeof fetch;
  return { s, files, d: drive(async () => "t", get) };
}
describe("versiones anteriores", () => {
  it("al sustituir la copia, la anterior se aparta entera", async () => {
    const { d } = shelf(), one = await d.write(null, [a, b]);
    expect(await d.versions()).toEqual([]);
    await d.write(one, [a]);
    const [v] = await d.versions();
    expect(v).toMatchObject({ savedAt: one.savedAt, count: 2 }); expect((await d.open(v!.file)).subs).toEqual([a, b]); expect((await d.read())!.subs).toEqual([a]);
  });
  it("no aparta una copia igual ni una vacía", async () => { const { d } = shelf(), one = await d.write(null, []), two = await d.write(one, [a]); await d.write(two, [a]); expect(await d.versions()).toEqual([]); });
  it("si no se puede apartar, no se pisa la copia", async () => { const { d, s } = shelf(), one = await d.write(null, [a]); s.stuck = "POST"; expect(await reason(d.write(one, [b]))).toBe("offline"); expect((await d.read())!.subs).toEqual([a]); });
  it("si falla la limpieza, la copia se guarda igual", async () => {
    const { d, s } = shelf(); let last = await d.write(null, [a]); s.stuck = "DELETE";
    for (let i = 0; i < 14; i++) { await new Promise((r) => setTimeout(r, 2)); last = await d.write(last, i % 2 ? [a] : [b]); }
    expect(await d.versions()).toHaveLength(14); s.stuck = ""; await new Promise((r) => setTimeout(r, 2)); await d.write(last, [c]);
    expect((await d.versions()).length).toBeLessThanOrEqual(11); expect((await d.read())!.subs).toEqual([c]);
  });
  const at = (savedAt: string): Version => ({ file: savedAt, savedAt, count: 1 }), day = (i: number) => new Date(Date.UTC(2026, 11, 23, 10) - i * 864e5).toISOString();
  it("quedan las 10 últimas y una por día", () => {
    const today = Array.from({ length: 15 }, (_, i) => at(`2026-12-23T10:${59 - i}:00.000Z`)), before = Array.from({ length: 40 }, (_, i) => at(day(i + 1))), out = surplus([...today, ...before]);
    expect(out).toEqual([...today.slice(10), ...before.slice(29)]);
  });
  it("una repetida sobra", () => expect(surplus([at(day(0)), { ...at(day(0)), file: "z" }]).map((v) => v.file)).toEqual(["z"]));
  it("dice qué cambiaría", () => { const a2 = { ...a, name: "otra" }, r = compare([a2, b], [a, c]); expect([r.back, r.gone, r.changed]).toEqual([[c], [b], [a]]); expect(compare([a], [a])).toEqual({ back: [], gone: [], changed: [] }); });
});
it("enlace guardado", () => {
  const link = linked("x@example.com", copy("1", a));
  expect(readLink(JSON.stringify(link))).toEqual(link);
  for (const bad of [null, "", "{", "{}", '{"email":1}']) expect(readLink(bad)).toBeNull();
});
