package com.suscripciones.calendario.patrimonio

import java.math.BigDecimal
import kotlin.math.pow

/*
 * Lo que da al mes una cuenta remunerada. Es aproximado y antes de impuestos, y no toca el saldo: ese lo escribe la persona.
 * La TAE es lo que se gana en un año, así que el mes es la parte que, doce veces seguidas, da justo eso.
 */

/** En céntimos; null si no tiene interés o no llega a un céntimo. */
fun interesAlMes(saldo: Long, tae: BigDecimal?): Long? =
    tae?.let { Math.round(saldo * ((1 + it.toDouble() / 100).pow(1.0 / 12) - 1)) }?.takeIf { it > 0 }

/** Más que esto no lo paga ninguna cuenta: será un error al escribirlo. */
private val TAE_MAXIMA = BigDecimal(20)
private val TAE = Regex("""\d{1,2}([.,]\d{1,3})?""")

/** «2,02» o «2,02 %», de 0 a 20; null si no vale. */
fun leerTae(texto: String): BigDecimal? =
    texto.replace("%", "").trim().takeIf(TAE::matches)?.let { BigDecimal(it.replace(',', '.')) }?.takeIf { it <= TAE_MAXIMA }
