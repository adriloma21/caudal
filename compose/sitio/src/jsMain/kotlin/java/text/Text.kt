package java.text

import java.util.Locale

/* Ordenar y normalizar texto, con lo que trae el navegador. */

private fun comparar(a: String, b: String, idioma: String): Int = js("Math.sign(a.localeCompare(b, idioma))")

class Collator private constructor(private val idioma: String) : Comparator<String> {
    override fun compare(a: String, b: String): Int = comparar(a, b, idioma)
    companion object { fun getInstance(donde: Locale) = Collator(donde.etiqueta) }
}

private fun normaliza(t: String, forma: String): String = js("t.normalize(forma)")

object Normalizer {
    enum class Form { NFD, NFC, NFKD, NFKC }
    fun normalize(texto: String, forma: Form): String = normaliza(texto, forma.name)
}
