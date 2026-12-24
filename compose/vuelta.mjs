// Comprueba que la app web entiende lo que escribe la nativa y calcula lo mismo: «node compose/vuelta.mjs», después de los tests de Kotlin.
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { createServer } from "vite";

const vite = await createServer({ server: { middlewareMode: true }, appType: "custom", logLevel: "error" }), read = (p) => JSON.parse(readFileSync(new URL(p, import.meta.url), "utf8"));
const { isSub } = await vite.ssrLoadModule("/src/lib/store.ts"), back = read("./app/build/vuelta.json").subs, sent = read("./app/src/test/resources/completo.json").groups.flatMap((g) => g.subs);
await vite.close();
assert.ok(back.every(isSub));
assert.deepEqual(back, sent);
console.log(back.length, "suscripciones, idénticas a la vuelta");
