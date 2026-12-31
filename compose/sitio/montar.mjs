// Junta lo que se sube a Cloudflare Pages en `publicar/`: la web de presentación (sitio/) y la app en /demo.
//   node compose/sitio/montar.mjs   y después, desde la raíz:  npx wrangler pages deploy publicar --project-name caudal --branch develop
import { execFileSync } from 'node:child_process'
import { cpSync, existsSync, rmSync } from 'node:fs'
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
console.log('Listo en', publicar)
