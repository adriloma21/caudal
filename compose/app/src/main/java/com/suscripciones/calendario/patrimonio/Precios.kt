package com.suscripciones.calendario.patrimonio

import java.time.LocalDate

class Consulta(val codigo: Int, val texto: String)
/** No hay red, o la fuente no responde o contesta algo que no se entiende. */
class SinPrecios(detalle: String, causa: Throwable? = null) : Exception(detalle, causa)

/** Yahoo Finance para fondos, ETF y acciones, y CoinGecko para criptos. Espera a la red: fuera de la pantalla. */
class Mercados(private val red: (url: String) -> Consulta = { TODO() }, private val ahora: () -> Long = System::currentTimeMillis) {
    /** Por nombre, sigla o ISIN. Falla con SinPrecios solo si no responde ninguna fuente. */
    fun buscar(texto: String): List<Hallazgo> = TODO()
    /**
     * Pone al día los precios de `claves`. Lo que falle conserva lo que hubiera en `viejo`; `SinPrecios` solo si fallan todos.
     * `desde`: el primer día que hace falta de cada serie.
     */
    fun poner(claves: Map<Clave, LocalDate>, viejo: Mercado): Mercado = TODO()
}
/** Ya toca volver a preguntar. */
fun caducado(m: Mercado, ahora: Long): Boolean = TODO()
