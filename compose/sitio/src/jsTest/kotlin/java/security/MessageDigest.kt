package java.security

private fun huella(base64: String): String = js("process.getBuiltinModule('crypto').createHash('sha256').update(Buffer.from(base64, 'base64')).digest('base64')")

class MessageDigest private constructor() {
    fun digest(b: ByteArray): ByteArray = kotlin.io.encoding.Base64.Default.decode(huella(kotlin.io.encoding.Base64.Default.encode(b)))
    companion object { fun getInstance(algoritmo: String) = MessageDigest().also { require(algoritmo == "SHA-256") } }
}
