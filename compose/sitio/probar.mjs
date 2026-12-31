// Los tests del móvil, pasados a JavaScript como la web:  cd compose && node sitio/probar.mjs
// Los lanza el propio Node, sin Karma ni Mocha.
import { execFileSync, spawnSync } from 'node:child_process'
import { fileURLToPath } from 'node:url'
import path from 'node:path'

const sitio = path.dirname(fileURLToPath(import.meta.url)); const compose = path.dirname(sitio); const windows = process.platform === 'win32'
const tarea = ['-p', 'sitio', '-q', 'jsTestTestDevelopmentExecutableCompileSync']
execFileSync(windows ? 'gradlew.bat' : 'sh', windows ? tarea : ['gradlew', ...tarea], { cwd: compose, stdio: 'inherit', shell: windows })

// kotlin.test busca «describe» e «it» como los de Mocha
const antes = `import { describe, it } from 'node:test'; Object.assign(globalThis, { describe, it, xdescribe: describe.skip, xit: it.skip })`
const r = spawnSync(process.execPath, ['--import', `data:text/javascript,${encodeURIComponent(antes)}`, '--test-reporter=dot', '--test-reporter-destination=stdout', path.join(sitio, 'build/js/packages/caudal-test/kotlin/caudal-test.mjs')], {
  // los tests leen los archivos del módulo del móvil, y sus fechas son las de España
  env: { ...process.env, TZ: 'Europe/Madrid', CAUDAL_APP: path.join(compose, 'app') }, stdio: 'inherit', timeout: 300_000,
})
process.exit(r.status ?? 1)
