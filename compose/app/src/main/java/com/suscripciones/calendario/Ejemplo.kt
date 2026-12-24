package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Periodo
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.Tipo
import com.suscripciones.calendario.cobros.Tramo
import com.suscripciones.calendario.cobros.mismoDia
import com.suscripciones.calendario.ui.MARCAS
import java.time.LocalDate
import java.time.YearMonth

/** Datos inventados: el prototipo no lee los de la app de verdad. */
fun ejemplo(hoy: LocalDate): List<Suscripcion> {
    val inicio = YearMonth.from(hoy).minusMonths(14)
    fun sub(marca: String, dia: Int, centimos: Long, cada: String = "month", tipo: Tipo = Tipo.RENUEVA, desde: LocalDate = mismoDia(inicio.atDay(1).withDayOfMonth(dia), inicio), marcas: Map<LocalDate, Estado> = emptyMap()) =
        Suscripcion(marca, MARCAS.getValue(marca).nombre, Aspecto(marca), listOf(Tramo(desde, desde, Periodo.de(cada), centimos, tipo)), marcas = marcas)
    val fallo = YearMonth.from(hoy).atDay(20).let { if (it < hoy) it else it.minusMonths(1) }
    return listOf(
        sub("synergym", 1, 2490), sub("movistar", 1, 3800), sub("spotify", 5, 1299), sub("icloud", 15, 299),
        sub("chatgpt", 20, 2300, marcas = mapOf(fallo to Estado.FALLIDO)), sub("netflix", 28, 1499), sub("disney", 31, 1099),
        sub("playstation", 12, 7199, "year"), sub("nordvpn", 1, 8900, "3y", Tipo.UNICO, hoy.plusDays(18).minusYears(3)), sub("youtube", 1, 1399, tipo = Tipo.PRUEBA, desde = hoy.plusDays(10)),
    )
}
