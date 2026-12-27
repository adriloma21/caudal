package com.suscripciones.calendario.patrimonio

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/*
 * El recordatorio de poner al día lo que hay en los bancos: la app no se conecta con ellos,
 * así que el total solo es cierto si se vuelven a escribir los saldos.
 */

/** Desde qué día toca: un mes después del saldo más viejo, o de la última vez que se dijo «ahora no». null: no hay bancos. */
fun tocaSaldos(cuentas: List<Cuenta>, aplazado: LocalDate?): LocalDate? {
    val toca = cuentas.minOfOrNull { it.dia }?.plusMonths(1) ?: return null
    return maxOf(toca, aplazado?.plusMonths(1) ?: toca)
}

/** El aviso del móvil que estuviera a la vista ya no pinta nada. */
fun sobraElAvisoDeSaldos(cuentas: List<Cuenta>, aplazado: LocalDate?, hoy: LocalDate): Boolean = tocaSaldos(cuentas, aplazado).let { it == null || it > hoy }

/** Cuándo dar el aviso del móvil: el día que toca y, mientras no se haga, una vez al mes. `avisado`: la última vez que se dio. null: no hay bancos. */
fun proximoAvisoDeSaldos(cuentas: List<Cuenta>, hora: LocalTime, hoy: LocalDate, avisado: LocalDate?, aplazado: LocalDate?): LocalDateTime? {
    val toca = tocaSaldos(cuentas, aplazado) ?: return null
    // si se atrasa el reloj, lo avisado no puede quedar en el futuro
    val otra = avisado?.let { minOf(it, hoy).plusMonths(1) } ?: toca
    return maxOf(toca, otra, hoy).atTime(hora)
}
