// Genera caudal.ico y caudal.png a partir del icono del móvil. Uso: node hacer.mjs (necesita Playwright).
import { readFileSync, writeFileSync } from 'node:fs'
import { createRequire } from 'node:module'
const { chromium } = createRequire(import.meta.url)('playwright')

const aqui = new URL('.', import.meta.url)
const vector = readFileSync(new URL('../../app/src/main/res/drawable/ic_launcher_foreground.xml', aqui), 'utf8')
const trazos = [...vector.matchAll(/fillColor="(#\w+)" android:pathData="([^"]+)"/g)].map(([, c, d]) => `<path fill="${c}" d="${d}"/>`).join('')
// de los 108 del icono de Android se ven los 72 del centro
const svg = (lado) => `<svg xmlns="http://www.w3.org/2000/svg" width="${lado}" height="${lado}" viewBox="18 18 72 72"><rect x="21" y="21" width="66" height="66" rx="15" fill="#101214"/>${trazos}</svg>`

const navegador = await chromium.launch()
const pagina = await navegador.newPage()
async function dibujar(lado) {
  await pagina.setViewportSize({ width: lado, height: lado })
  await pagina.setContent(`<style>body{margin:0}svg{display:block}</style>${svg(lado)}`)
  return pagina.screenshot({ omitBackground: true })
}
const lados = [16, 20, 24, 32, 40, 48, 64, 128, 256]
const imagenes = []
for (const lado of lados) imagenes.push(await dibujar(lado))
writeFileSync(new URL('caudal.png', aqui), imagenes.at(-1))
await navegador.close()

// un .ico es una cabecera, una ficha por tamaño y los PNG detrás
const cabecera = Buffer.alloc(6 + 16 * lados.length)
cabecera.writeUInt16LE(1, 2); cabecera.writeUInt16LE(lados.length, 4)
let sitio = cabecera.length
imagenes.forEach((png, i) => {
  const f = 6 + 16 * i
  cabecera.writeUInt8(lados[i] % 256, f); cabecera.writeUInt8(lados[i] % 256, f + 1)
  cabecera.writeUInt16LE(1, f + 4); cabecera.writeUInt16LE(32, f + 6)
  cabecera.writeUInt32LE(png.length, f + 8); cabecera.writeUInt32LE(sitio, f + 12)
  sitio += png.length
})
writeFileSync(new URL('caudal.ico', aqui), Buffer.concat([cabecera, ...imagenes]))
