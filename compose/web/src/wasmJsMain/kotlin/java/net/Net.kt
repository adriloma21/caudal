package java.net

private fun dominio(servidor: String): String? = js("(() => { try { return new URL('http://' + servidor).hostname } catch (e) { return null } })()")

object IDN {
    const val ALLOW_UNASSIGNED = 1
    /** El servidor en su forma de ASCII (punycode). Falla si no puede ser un servidor. */
    fun toASCII(servidor: String, @Suppress("UNUSED_PARAMETER") marcas: Int = 0): String {
        require(servidor.isNotEmpty() && servidor.none { it in "/?#@\\:% " }) { "no es un servidor" }
        return dominio(servidor) ?: throw IllegalArgumentException("no es un servidor")
    }
}

object URLEncoder {
    /** Como el de Java: el espacio es «+» y solo quedan tal cual las letras, las cifras y «.-*_». */
    fun encode(texto: String, @Suppress("UNUSED_PARAMETER") juego: String): String = buildString {
        for (b in texto.encodeToByteArray()) {
            val c = (b.toInt() and 255).toChar()
            when {
                c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c in ".-*_" -> append(c)
                c == ' ' -> append('+')
                else -> append('%').append((c.code).toString(16).uppercase().padStart(2, '0'))
            }
        }
    }
}
