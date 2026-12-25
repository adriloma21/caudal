package java.util.zip

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/* Un zip sin comprimir: es lo único que necesita el Excel. */

class ZipEntry(val name: String)

private val TABLA = IntArray(256) { n -> var c = n; repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xEDB88320.toInt() else c ushr 1 }; c }
private fun crc(b: ByteArray): Int { var c = -1; for (x in b) c = TABLA[(c xor x.toInt()) and 255] xor (c ushr 8); return c.inv() }

class ZipOutputStream(private val salida: OutputStream) : AutoCloseable {
    private class Hecha(val nombre: ByteArray, val crc: Int, val largo: Int, val desde: Int)
    private val hechas = mutableListOf<Hecha>()
    private var escrito = 0; private var nombre: String? = null; private var cuerpo = ByteArrayOutputStream(); private var cerrado = false

    private fun sale(b: ByteArray) { salida.write(b); escrito += b.size }
    private fun dos(n: Int) = byteArrayOf(n.toByte(), (n shr 8).toByte())
    private fun cuatro(n: Int) = dos(n) + dos(n shr 16)
    /** Versión, marcas (nombres en UTF-8), sin comprimir, sin hora, fecha 1-1-1980. */
    private fun comun(h: Hecha) = dos(20) + dos(0x800) + dos(0) + dos(0) + dos(33) + cuatro(h.crc) + cuatro(h.largo) + cuatro(h.largo) + dos(h.nombre.size) + dos(0)

    fun putNextEntry(entrada: ZipEntry) { closeEntry(); nombre = entrada.name; cuerpo = ByteArrayOutputStream() }
    fun write(b: ByteArray) = cuerpo.write(b)
    fun closeEntry() {
        val n = nombre ?: return; nombre = null
        val datos = cuerpo.toByteArray(); val h = Hecha(n.encodeToByteArray(), crc(datos), datos.size, escrito)
        sale(cuatro(0x04034b50) + comun(h) + h.nombre); sale(datos); hechas += h
    }
    override fun close() {
        if (cerrado) return
        closeEntry(); cerrado = true
        val indice = escrito
        for (h in hechas) sale(cuatro(0x02014b50) + dos(20) + comun(h) + dos(0) + dos(0) + dos(0) + cuatro(0) + cuatro(h.desde) + h.nombre)
        val largo = escrito - indice
        sale(cuatro(0x06054b50) + dos(0) + dos(0) + dos(hechas.size) + dos(hechas.size) + cuatro(largo) + cuatro(indice) + dos(0))
        salida.close()
    }
}
