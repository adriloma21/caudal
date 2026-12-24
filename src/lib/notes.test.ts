import { expect, it } from "vitest";
import gradle from "../../compose/app/build.gradle.kts?raw";
import asset from "../../compose/app/src/main/assets/notas.json";
import file from "../../CHANGELOG.md?raw";
import { changelog, KINDS, NOTES, release } from "./notes";

it("la versión que se genera tiene sus notas, y son las primeras", () => expect(NOTES[0]!.version).toBe(/versionName = "(.+?)"/.exec(gradle)![1]));
it("CHANGELOG.md está al día (npm run notas)", () => expect(file.replace(/\r\n/g, "\n")).toBe(changelog(NOTES)));
it("la app lleva las mismas (npm run notas)", () => expect(asset).toEqual(NOTES));
it("van de la más nueva a la más antigua, sin repetir y con algo que contar", () => {
  const parts = (v: string) => v.split(".").map(Number), rank = (v: string) => { const [a = 0, b = 0, c = 0] = parts(v); return a * 1e6 + b * 1e3 + c; };
  NOTES.forEach((n, i) => {
    if (i) { expect(rank(n.version)).toBeLessThan(rank(NOTES[i - 1]!.version)); expect(n.day <= NOTES[i - 1]!.day).toBe(true); }
    expect(KINDS.some(([k]) => n[k]?.length)).toBe(true); expect(n.day).toMatch(/^\d{4}-\d{2}-\d{2}$/);
  });
});
it("texto de una release", () => expect(release({ version: "1", day: "2026-12-24", title: "x", added: ["a", "b"], removed: ["c"] })).toBe("### Añadido\n\n- a\n- b\n\n### Eliminado\n\n- c\n"));
