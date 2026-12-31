// Sin nada: escribe CHANGELOG.md. Con una versión («1.16»): enseña el texto de su release. Las notas están en los assets de la app.
import { readFileSync, writeFileSync } from 'node:fs'

const notas = JSON.parse(readFileSync(new URL('../compose/app/src/main/assets/notas.json', import.meta.url), 'utf8'))
const APARTADOS = { added: 'Añadido', improved: 'Mejorado', removed: 'Eliminado' }
const dia = new Intl.DateTimeFormat('es', { dateStyle: 'long', timeZone: 'UTC' })
const texto = (n) => Object.entries(APARTADOS).filter(([k]) => n[k]).map(([k, t]) => `### ${t}\n\n${n[k].map((x) => `- ${x}`).join('\n')}\n`).join('\n')

const version = process.argv[2]
if (version) {
  const nota = notas.find((n) => n.version === version)
  if (!nota) throw new Error(`No hay notas de la ${version}`)
  process.stdout.write(texto(nota))
} else writeFileSync(new URL('../CHANGELOG.md', import.meta.url), `# Notas de versión

<!-- Se genera con «node scripts/notas.mjs» a partir de compose/app/src/main/assets/notas.json -->
${notas.map((n) => `\n## ${n.version}: ${n.title}\n\n${dia.format(new Date(n.day))}\n\n${texto(n)}`).join('')}`)
