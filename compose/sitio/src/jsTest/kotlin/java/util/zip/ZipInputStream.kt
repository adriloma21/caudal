package java.util.zip

/* Para leer en las pruebas el zip sin comprimir que hace ZipOutputStream. */

class Flujo(val bytes: ByteArray)

class ZipInputStream(private val de: Flujo) : AutoCloseable {
    private var i = 0; private var cuerpo = ByteArray(0)
    private fun numero(desde: Int, cuantos: Int) = (0 until cuantos).fold(0) { n, k -> n or ((de.bytes[desde + k].toInt() and 255) shl (8 * k)) }
    val nextEntry: ZipEntry? get() {
        if (i + 30 > de.bytes.size || numero(i, 4) != 0x04034b50) return null
        val largo = numero(i + 18, 4); val nombre = numero(i + 26, 2)
        val entrada = ZipEntry(de.bytes.decodeToString(i + 30, i + 30 + nombre))
        val desde = i + 30 + nombre + numero(i + 28, 2); cuerpo = de.bytes.copyOfRange(desde, desde + largo); i = desde + largo
        return entrada
    }
    fun readBytes() = cuerpo
    override fun close() {}
}
