package java.util

/* Lo poco de java.util que usa la app, para el navegador. */

class Locale private constructor(val etiqueta: String) {
    override fun toString() = etiqueta
    companion object { fun forLanguageTag(etiqueta: String) = Locale(etiqueta) }
}

private fun nuevoUuid(): String = js("crypto.randomUUID()")

class UUID private constructor(private val texto: String) {
    override fun toString() = texto
    override fun equals(other: Any?) = other is UUID && other.texto == texto
    override fun hashCode() = texto.hashCode()
    companion object { fun randomUUID() = UUID(nuevoUuid()) }
}

@OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
object Base64 {
    class Encoder { fun encodeToString(b: ByteArray): String = kotlin.io.encoding.Base64.Default.encode(b) }
    class Decoder {
        /** Como el de Java, se admite sin los «=» del final. */
        fun decode(t: String?): ByteArray = kotlin.io.encoding.Base64.Default.withPadding(kotlin.io.encoding.Base64.PaddingOption.PRESENT_OPTIONAL).decode(t!!)
    }
    fun getEncoder() = Encoder()
    fun getDecoder() = Decoder()
}

/** Un mapa que se recorre por orden de clave. */
class TreeMap<K : Comparable<K>, V> : AbstractMutableMap<K, V>() {
    private val dentro = LinkedHashMap<K, V>()
    override fun put(key: K, value: V): V? = dentro.put(key, value)
    override val entries: MutableSet<MutableMap.MutableEntry<K, V>> get() = LinkedHashSet(dentro.entries.sortedBy { it.key })
}
