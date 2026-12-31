@file:UseSerializers(EnDia::class)

package com.suscripciones.calendario.datos

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate

/** Lo que cambió en una versión. */
@Serializable
class Nota(
    val version: String, @SerialName("title") val titulo: String, @SerialName("day") val dia: LocalDate,
    @SerialName("added") private val anadido: List<String> = emptyList(), @SerialName("improved") private val mejorado: List<String> = emptyList(),
    @SerialName("removed") private val eliminado: List<String> = emptyList(),
) {
    /** En el orden en que se enseñan. */
    val cambios get() = listOf(Clase.ANADIDO to anadido, Clase.MEJORADO to mejorado, Clase.ELIMINADO to eliminado).filter { it.second.isNotEmpty() }
}
enum class Clase(val nombre: String, val icono: String) { ANADIDO("Añadido", "anadido"), MEJORADO("Mejorado", "mejorado"), ELIMINADO("Eliminado", "eliminado") }

/** De la más nueva a la más antigua. Con ellas, `node scripts/notas.mjs` escribe CHANGELOG.md. */
fun leerNotas(texto: String): List<Nota> = leerJson<List<Nota>>(texto).orEmpty()
