// Las pruebas del móvil, ejecutadas como las ejecutaría un navegador:  cd compose && node web/probar.mjs
// No vale la tarea de Gradle: el dibujo de Compose no carga en Node y ella lo toma por un fallo, así que se arrancan aquí.
import { execFileSync, spawnSync } from 'node:child_process'
import { fileURLToPath } from 'node:url'
import path from 'node:path'

const web = path.dirname(fileURLToPath(import.meta.url))
const compose = path.dirname(web)
const windows = process.platform === 'win32'
const tarea = ['-p', 'web', '-q', 'wasmJsTestTestDevelopmentExecutableCompileSync']
execFileSync(windows ? 'gradlew.bat' : 'sh', windows ? tarea : ['gradlew', ...tarea], { cwd: compose, stdio: 'inherit', shell: windows })

const paquete = path.join(web, 'build/wasm/packages/caudal-test/kotlin')
const r = spawnSync(process.execPath, ['--input-type=module', '-e', `process.on("unhandledRejection", () => {}); process.on("uncaughtException", e => { if (!String(e).includes("Aborted(")) { console.error(e); process.exit(1) } }); const m = await import(${JSON.stringify(new URL('file://' + path.join(paquete, 'caudal-test.mjs').replaceAll('\\', '/')).href)}); m.startUnitTests()`], {
  cwd: paquete, env: { ...process.env, TZ: 'Europe/Madrid', CAUDAL_APP: path.join(compose, 'app') }, encoding: 'utf8', maxBuffer: 256 * 1024 * 1024, timeout: 600_000,
})
const sin = (t) => t.replace(/\|n/g, ' ').replace(/\|(.)/g, '$1')
let hechas = 0, saltadas = 0
const fallos = []
for (const l of r.stdout.split('\n')) {
  const m = l.match(/^##teamcity\[(testStarted|testFailed|testIgnored) name='((?:\|.|[^'|])*)'(?:.*? message='((?:\|.|[^'|])*)')?/)
  if (!m) continue
  if (m[1] === 'testStarted') hechas++
  else if (m[1] === 'testIgnored') saltadas++
  else fallos.push(`${sin(m[2])}: ${sin(m[3] ?? '').slice(0, 300)}`)
}
for (const f of fallos) console.log('FALLA', f)
console.log(`${hechas} pruebas, ${fallos.length} fallan, ${saltadas} saltadas`)
// si se ha cortado a medias, tampoco vale
const entera = r.status === 0 && /testSuiteFinished name='com\.suscripciones\.calendario'/.test(r.stdout)
if (!entera) console.log('No han terminado.', r.status, r.signal, (r.stderr || '').split('\n').filter((l) => !/^(var Module|__|\s*$)/.test(l)).slice(0, 30).map((l) => l.slice(0, 300)).join('\n'))
process.exit(fallos.length || !entera || !hechas ? 1 : 0)
