package java.io

/* Lo poco de java.io que usa la app, para el navegador. */

/** Lo que en Android se guarda al girar la pantalla; aquí no hace falta nada. */
interface Serializable

open class IOException(message: String? = null, cause: Throwable? = null) : Exception(message, cause)

abstract class OutputStream : AutoCloseable {
    abstract fun write(b: ByteArray)
    override fun close() {}
}

class ByteArrayOutputStream : OutputStream() {
    private var datos = ByteArray(1024); private var largo = 0
    override fun write(b: ByteArray) {
        if (largo + b.size > datos.size) datos = datos.copyOf(maxOf(datos.size * 2, largo + b.size))
        b.copyInto(datos, largo); largo += b.size
    }
    fun size() = largo
    fun toByteArray(): ByteArray = datos.copyOf(largo)
}
