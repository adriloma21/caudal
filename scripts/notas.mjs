// Sin nada: escribe CHANGELOG.md. Con una versión («1.16»): enseña el texto de su release.
import { writeFileSync } from "node:fs";
import { changelog, NOTES, release } from "../src/lib/notes.ts";

const version = process.argv[2];
if (!version) writeFileSync(new URL("../CHANGELOG.md", import.meta.url), changelog(NOTES));
else {
  const note = NOTES.find((n) => n.version === version);
  if (!note) throw new Error(`No hay notas de la ${version}`);
  process.stdout.write(release(note));
}
