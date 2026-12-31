// Junta lo que se sube a Cloudflare Pages en `publicar/`: la web de presentación (sitio/) y la app en /demo.
//   node compose/sitio/montar.mjs develop   y después, desde la raíz:  npx wrangler pages deploy publicar --project-name caudal --branch develop
// Con `develop`, la imagen que sale al compartir el enlace se pide a develop y no a producción, donde aún puede no estar.
import { execFileSync } from 'node:child_process'
import { cpSync, existsSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import path from 'node:path'

const app = path.dirname(fileURLToPath(import.meta.url)), compose = path.dirname(app), raiz = path.dirname(compose)
const windows = process.platform === 'win32', tarea = ['-p', 'sitio', '-q', 'jsBrowserDistribution']
execFileSync(windows ? 'gradlew.bat' : 'sh', windows ? tarea : ['gradlew', ...tarea], { cwd: compose, stdio: 'inherit', shell: windows })

const publicar = path.join(raiz, 'publicar'), hecha = path.join(app, 'build/dist/js/productionExecutable')
if (!existsSync(path.join(hecha, 'caudal.js'))) throw new Error('Falta la app compilada en ' + hecha)
rmSync(publicar, { recursive: true, force: true })
cpSync(path.join(raiz, 'sitio'), publicar, { recursive: true })
cpSync(hecha, path.join(publicar, 'demo'), { recursive: true, filter: (f) => !f.endsWith('.map') })
if (process.argv[2] === 'develop') for (const f of readdirSync(publicar).filter((f) => f.endsWith('.html'))) {
  const html = path.join(publicar, f)
  writeFileSync(html, readFileSync(html, 'utf8').replace('og:image" content="https://caudal.adriloma.com/', 'og:image" content="https://develop.caudal-6vi.pages.dev/'))
}
console.log('Listo en', publicar)
