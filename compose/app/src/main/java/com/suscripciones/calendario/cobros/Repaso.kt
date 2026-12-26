package com.suscripciones.calendario.cobros

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/*
 * El repaso: cada pocos meses se pregunta, una a una, si se siguen usando. Contestar solo apunta:
 * la app no se conecta con ningún servicio, así que la baja de verdad la hace cada uno en el suyo.
 */

/** Las que tiene sentido preguntar, de la que más cuesta a la que menos: las que se siguen cobrando. Un pago único no se renueva. */
fun repasables(subs: List<Suscripcion>): List<Suscripcion> = subs.filter { it.situacion == Situacion.ACTIVA && it.tipo != Tipo.UNICO }.sortedByDescending { alAno(it.tramo) }

/** Las que faltan por contestar: lo dicho hace menos de un mes no se vuelve a preguntar. */
fun porRepasar(subs: List<Suscripcion>, hoy: LocalDate): List<Suscripcion> = repasables(subs).filter { s -> s.repaso?.let { it.dia <= hoy.minusMonths(1) } ?: true }

/**
 * Desde qué día toca. `cada`: meses entre repasos, 0 si no se quiere. `desde`: el último repaso completo o, si no hubo ninguno,
 * cuando se empezó a contar. `aplazado`: la última vez que se dijo «ahora no». null: no toca.
 */
fun tocaRepaso(subs: List<Suscripcion>, cada: Int, desde: LocalDate?, aplazado: LocalDate?): LocalDate? {
    if (cada <= 0 || desde == null) return null
    // si en otro móvil ya se contestó todo, se cuenta desde entonces
    val masVieja = repasables(subs).minOfOrNull { it.repaso?.dia ?: desde } ?: return null
    val toca = maxOf(desde, masVieja).plusMonths(cada.toLong())
    return maxOf(toca, aplazado?.plusMonths(1) ?: toca)
}

/** Días que se dejan entre este aviso y el de los saldos del banco, para que no lleguen juntos. */
private const val SEPARACION = 3L

/**
 * Cuándo dar el aviso del móvil: el día que toca, una vez; si no se hace, no insiste hasta pasados otros `cada` meses.
 * `avisado`: la última vez que se dio. `saldos`: los días del aviso de los saldos, el último y el siguiente.
 */
fun proximoAvisoDeRepaso(toca: LocalDate, cada: Int, hora: LocalTime, hoy: LocalDate, avisado: LocalDate?, saldos: List<LocalDate>): LocalDateTime {
    // si se atrasa el reloj, lo avisado no puede quedar en el futuro
    val ultimo = avisado?.let { minOf(it, hoy) }
    var dia = maxOf(if (ultimo != null && ultimo >= toca) ultimo.plusMonths(cada.toLong()) else toca, hoy)
    for (s in saldos.sorted()) if (s > dia.minusDays(SEPARACION) && s < dia.plusDays(SEPARACION)) dia = s.plusDays(SEPARACION)
    return dia.atTime(hora)
}

/** Unas cuantas suscripciones con lo que cuesta cada una al año, de más a menos. `aprox`: alguna va en otra moneda. */
data class AlAno(val subs: List<Pair<Suscripcion, Long>>) {
    val total get() = subs.sumOf { it.second }
    val aprox get() = subs.any { it.first.tramo.divisa != null }
    val texto get() = (if (aprox) "unos " else "") + dinero(total)
}
private fun alAnoDe(subs: List<Suscripcion>) = AlAno(subs.map { it to Math.round(alAno(it.tramo)) }.sortedByDescending { it.second })

/** Lo que se deja de pagar con las dadas de baja. */
fun bajas(subs: List<Suscripcion>): AlAno = alAnoDe(subs.filter { it.situacion == Situacion.CANCELADA && it.tipo != Tipo.UNICO })
/** Las que se dijo que no se usan y siguen cobrándose. */
fun porDarDeBaja(subs: List<Suscripcion>): AlAno = alAnoDe(repasables(subs).filter { it.repaso?.usa == false })
