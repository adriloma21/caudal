package com.suscripciones.calendario.cobros

import java.net.IDN

private val ESQUEMA = Regex("^[a-z][a-z0-9+.-]*:(?![0-9]).*", RegexOption.IGNORE_CASE)
private val WEB = Regex("^(https?):/*([^/?#]+)([^?#]*)(\\?[^#]*)?(#.*)?$", RegexOption.IGNORE_CASE)
private val DOMINIO = Regex("[^.]+(\\.[^.]+)+"); private val PROHIBIDO = Regex("[\\s<>\\[\\]^|%\"`{}\\\\]")

private fun cifrar(texto: String, deja: (Char) -> Boolean) = buildString { for (b in texto.toByteArray()) { val c = (b.toInt() and 255).toChar(); if (c.code < 128 && deja(c)) append(c) else append("%%%02X".format(b.toInt() and 255)) } }

/** Una dirección web escrita a mano, con https si no lo lleva. null si no es una web: así nunca se abre otra cosa. */
fun leerEnlace(texto: String): String? {
    val t = texto.trim()
    if (t.isEmpty() || t.any { it.isWhitespace() || it == '\u00a0' }) return null
    val (esquema, sitio, ruta, busca, ancla) = WEB.matchEntire(if (ESQUEMA.matches(t)) t else "https://$t")?.destructured ?: return null
    if ('@' in sitio) return null
    val puerto = sitio.substringAfter(':', ""); val seguro = esquema.lowercase()
    val servidor = runCatching { IDN.toASCII(sitio.substringBefore(':'), IDN.ALLOW_UNASSIGNED).lowercase() }.getOrNull() ?: return null
    if (!DOMINIO.matches(servidor) || PROHIBIDO.containsMatchIn(servidor) || (puerto.isNotEmpty() && (puerto.toIntOrNull() ?: 99999) !in 0..65535)) return null
    val fin = if (puerto.isEmpty() || puerto.toInt() == (if (seguro == "https") 443 else 80)) "" else ":${puerto.toInt()}"
    return "$seguro://$servidor$fin${cifrar(ruta.ifEmpty { "/" }) { it !in "\"<>`{}^" }}${cifrar(busca) { it !in "\"<>'" }}${cifrar(ancla) { it !in "\"<>`" }}"
}
fun buscarComoCancelar(nombre: String) = "https://www.google.com/search?q=${cifrar("cómo cancelar la suscripción a $nombre") { it.isLetterOrDigit() || it in "-_.!~*'()" }}"
