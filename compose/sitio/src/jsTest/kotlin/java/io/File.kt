package java.io

private fun leerDe(ruta: String): String = js("process.getBuiltinModule('fs').readFileSync(process.getBuiltinModule('path').resolve(process.env.CAUDAL_APP, ruta), 'utf8')")
private fun escribirEn(ruta: String, texto: String): Unit = js("{ const fs = process.getBuiltinModule('fs'), p = process.getBuiltinModule('path'); const f = p.resolve(process.env.CAUDAL_APP, ruta); fs.mkdirSync(p.dirname(f), { recursive: true }); fs.writeFileSync(f, texto); }")

/** Un archivo del módulo del móvil. */
class File(private val ruta: String) {
    fun readText() = leerDe(ruta)
    fun writeText(t: String) = escribirEn(ruta, t)
}
