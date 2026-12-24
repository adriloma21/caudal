package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.cobros.Cambios
import java.math.BigDecimal
import java.time.LocalDate

/** Un precio ya en euros. `aMano`: lo escribió la persona. */
data class EnEuros(val precio: BigDecimal, val dia: LocalDate, val aMano: Boolean)

/** Cómo va una inversión. Lo que depende del precio es null si no se sabe. Los importes, en céntimos. */
data class Posicion(
    val activo: Activo,
    /** Lo que queda sin vender. */
    val cantidad: BigDecimal,
    /** Lo que costó cada unidad de las que quedan, con su comisión de compra. */
    val medio: BigDecimal?,
    /** Lo que costaron las que quedan, con comisión. */
    val puesto: Long,
    val precio: EnEuros?, val valor: Long?,
    /** De lo que queda: valor menos puesto, y en tanto por uno. */
    val ganancia: Long?, val rentabilidad: Double?,
    /** Lo que ha cambiado el valor desde el cierre anterior. */
    val hoy: Long?,
    /** Lo ganado o perdido en lo ya vendido, con sus comisiones, vendiendo primero lo más antiguo. */
    val realizado: Long,
    val comisiones: Long, val primera: LocalDate?,
    /** Al año, contando cuándo entró y salió cada euro (TIR). null con menos de un año o si no se puede saber. */
    val alAno: Double?,
) { val cerrada get() = cantidad.signum() == 0 }

data class Parte(val clase: Clase, val valor: Long, /** De 0 a 1. */ val peso: Double)
data class Resumen(
    /** Las que aún se tienen, de más a menos valor; las que no tienen precio, al final. */
    val abiertas: List<Posicion>, val cerradas: List<Posicion>,
    /** Solo de las que tienen precio, para que valor, puesto y ganancia cuadren. */
    val valor: Long, val puesto: Long, val ganancia: Long, val rentabilidad: Double?, val hoy: Long?,
    val realizado: Long, val comisiones: Long, val alAno: Double?, val reparto: List<Parte>,
    val sinPrecio: List<Posicion>,
    /** El precio más antiguo de los que se usan. */
    val precioMasViejo: LocalDate?,
)

/** Lo vendido con ganancia o pérdida en un año, para la declaración. Orientativo. */
data class Venta(val activo: Activo, val dia: LocalDate, val cantidad: BigDecimal, val cobrado: Long, val coste: Long) { val ganancia get() = cobrado - coste }

/** Un día de la evolución: lo que valía y lo que se había puesto, en céntimos. */
data class Dia(val dia: LocalDate, val valor: Long, val puesto: Long)
enum class Plazo(val nombre: String, val meses: Long?) { MES("1 mes", 1), MEDIO("6 meses", 6), ANO("1 año", 12), TODO("Todo", null) }

fun posicionDe(a: Activo, mercado: Mercado, cambios: Cambios?, hoy: LocalDate): Posicion = TODO()
fun resumenDe(p: Patrimonio, mercado: Mercado, cambios: Cambios?, hoy: LocalDate): Resumen = TODO()
/** Para la gráfica. Vacía si no hay con qué dibujarla. `activo`: solo ese. */
fun evolucion(p: Patrimonio, mercado: Mercado, cambios: Cambios?, hoy: LocalDate, plazo: Plazo, activo: String? = null): List<Dia> = TODO()
fun ventasDe(p: Patrimonio, ano: Int): List<Venta> = TODO()
