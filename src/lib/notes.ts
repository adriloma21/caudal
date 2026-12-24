import list from "./notes.json" with { type: "json" };

/** Lo que cambió en una versión. El orden de `KINDS` es el orden en que se enseña. */
export interface Note { version: string; day: string; title: string; added?: string[]; improved?: string[]; removed?: string[] }
export const KINDS = [["added", "Añadido"], ["improved", "Mejorado"], ["removed", "Eliminado"]] as const;
/** De la más nueva a la más antigua. La primera es la versión instalada. */
export const NOTES: Note[] = list;

export const longDate = (day: string) => new Intl.DateTimeFormat("es", { day: "numeric", month: "long", year: "numeric", timeZone: "UTC" }).format(new Date(`${day}T00:00:00Z`));
/** El texto de una release de GitHub. */
export const release = (n: Note) => KINDS.flatMap(([k, label]) => (n[k] ? [`### ${label}\n\n${n[k].map((t) => `- ${t}`).join("\n")}\n`] : [])).join("\n");
export const changelog = (notes: Note[]) => `# Notas de versión\n\n<!-- Se genera con «npm run notas» a partir de src/lib/notes.json -->\n${notes.map((n) => `\n## ${n.version}: ${n.title}\n\n${longDate(n.day)}\n\n${release(n)}`).join("")}`;
