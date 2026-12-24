import { describe, expect, it } from "vitest";
import { CloudError, decide, drive, linked, pack, readLink, type Copy, type Link } from "./cloud";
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
    if (init.method === "POST") { const m = String(init.body); expect(m).toContain('"parents":["appDataFolder"]'); s.body = m.split("\r\n\r\n")[2]!.split("\r\n--")[0]; return Response.json({ id: "f" }); }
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
    const two = await d.write(one.file, [a, b]);
    expect(two.stamp).not.toBe(one.stamp);
    expect(pack((await d.read())!.subs)).toBe(pack([a, b]));
    expect(s.log.filter((l) => l.startsWith("POST"))).toHaveLength(1);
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
it("enlace guardado", () => {
  const link = linked("x@example.com", copy("1", a));
  expect(readLink(JSON.stringify(link))).toEqual(link);
  for (const bad of [null, "", "{", "{}", '{"email":1}']) expect(readLink(bad)).toBeNull();
});
