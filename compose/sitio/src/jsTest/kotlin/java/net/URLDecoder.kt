package java.net

private fun descodificar(t: String): String = js("decodeURIComponent(t.replace(/\\+/g, ' '))")
object URLDecoder { fun decode(t: String, juego: String): String = descodificar(t) }
