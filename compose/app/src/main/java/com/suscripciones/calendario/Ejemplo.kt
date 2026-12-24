package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Divisa
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Periodo
import com.suscripciones.calendario.cobros.Reparto
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.Tipo
import com.suscripciones.calendario.cobros.Tramo
import com.suscripciones.calendario.cobros.mismoDia
import com.suscripciones.calendario.ui.MARCAS
import java.time.LocalDate
import java.time.YearMonth

/** Datos inventados para la versión de prueba, que no lee los de la app de verdad. */
fun ejemplo(hoy: LocalDate): List<Suscripcion> {
    val inicio = YearMonth.from(hoy).minusMonths(14)
    fun sub(marca: String, dia: Int, centimos: Long, cada: String = "month", tipo: Tipo = Tipo.RENUEVA, desde: LocalDate = mismoDia(inicio.atDay(1).withDayOfMonth(dia), inicio), marcas: Map<LocalDate, Estado> = emptyMap(), categoria: Categoria = Categoria.VIDEO, reparto: Reparto? = null, divisa: Divisa? = null) =
        Suscripcion(marca, MARCAS.getValue(marca).nombre, Aspecto(marca), listOf(Tramo(desde, desde, Periodo.de(cada), centimos, tipo, reparto, divisa)), marcas = marcas, categoria = categoria, aviso = when (tipo) { Tipo.UNICO -> 7; Tipo.PRUEBA -> 2; Tipo.RENUEVA -> 1 })
    val fallo = YearMonth.from(hoy).atDay(20).let { if (it < hoy) it else it.minusMonths(1) }
    return listOf(
        sub("synergym", 1, 2490, categoria = Categoria.DEPORTE), sub("movistar", 1, 3800, categoria = Categoria.CASA), sub("spotify", 5, 1299, categoria = Categoria.MUSICA), sub("icloud", 15, 299, categoria = Categoria.APPS),
        sub("audible", 1, 999, desde = hoy.minusMonths(3), categoria = Categoria.OTROS),
        sub("chatgpt", 20, 2018, marcas = mapOf(fallo to Estado.FALLIDO), categoria = Categoria.APPS, divisa = Divisa("USD", 2300, null, 1.1398, hoy.minusDays(1))),
        sub("netflix", 28, 500, reparto = Reparto(1499, 3)).copy(cuenta = "ana@ejemplo.es", web = "https://www.netflix.com/cancelplan", notas = "La pago yo y me lo devuelven por Bizum."), sub("disney", 31, 1099),
        sub("playstation", 12, 7199, "year", categoria = Categoria.JUEGOS), sub("nordvpn", 1, 8900, "3y", Tipo.UNICO, hoy.plusDays(18).minusYears(3), categoria = Categoria.APPS), sub("youtube", 1, 1399, tipo = Tipo.PRUEBA, desde = hoy.plusDays(10)),
    )
}
