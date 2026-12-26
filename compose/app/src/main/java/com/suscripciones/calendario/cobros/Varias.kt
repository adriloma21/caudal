package com.suscripciones.calendario.cobros

import java.time.LocalDate

/** Una de las que se añaden de golpe: solo lo que no se puede adivinar. Lo demás se cambia luego en su ficha. */
data class Rapida(val inicio: Inicio, val importe: String = "", val cada: Habitual = Habitual.MES, val dia: LocalDate)

/** Lo que se guardaría, igual que si se hubiera escrito en el formulario; null si falta algo. */
fun borradorDe(r: Rapida, hoy: LocalDate): Borrador? =
    vistaDe(formularioNuevo(r.inicio, hoy).copy(importe = r.importe, habitual = r.cada, dia = r.dia, diaTocado = true), emptyList(), null, null, hoy).borrador
