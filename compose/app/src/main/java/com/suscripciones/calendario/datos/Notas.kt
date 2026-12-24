package com.suscripciones.calendario.datos

import java.time.LocalDate

/** Lo que cambió en una versión. Las alphas no llevan fecha. */
class Nota(val version: String, val titulo: String, val dia: LocalDate?, val cambios: List<Pair<Clase, List<String>>>)
/** En el orden en que se enseñan. */
enum class Clase(val clave: String, val nombre: String, val icono: String) { ANADIDO("added", "Añadido", "anadido"), MEJORADO("improved", "Mejorado", "mejorado"), ELIMINADO("removed", "Eliminado", "eliminado") }

/** De la más nueva a la más antigua. El archivo lo prepara `herramientas.mjs`. */
fun leerNotas(texto: String): List<Nota> = analizar(texto).lista().orEmpty().mapNotNull { e ->
    val o = e.objeto() ?: return@mapNotNull null
    Nota(o["version"].texto() ?: return@mapNotNull null, o["title"].texto().orEmpty(), o["day"].dia(), Clase.entries.mapNotNull { c -> o[c.clave].lista()?.mapNotNull { it.texto() }?.let { c to it } })
}
