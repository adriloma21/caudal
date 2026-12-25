package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.datos.analizar
import com.suscripciones.calendario.datos.entero
import com.suscripciones.calendario.datos.lista
import com.suscripciones.calendario.datos.numero
import com.suscripciones.calendario.datos.objeto
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.pow

/*
 * Cuánto poder de compra pierde el dinero quieto. La cifra es la del INE: la subida de los precios en España en doce meses (IPC).
 * Solo se le pide ese número; no se le dice nada de quien pregunta.
 */

/** La subida de los precios en doce meses, en tanto por ciento, hasta el `mes` de `anio`. */
data class Ipc(val tasa: Double, val anio: Int, val mes: Int)

/** El último que se conocía al hacer esta versión, para cuando no se puede preguntar. */
val IPC_CONOCIDO = Ipc(4.0, 2026, 11)

private const val DIRECCION = "https://servicios.ine.es/wstempus/js/ES/DATOS_SERIE/IPC290750?nult=1"

fun leerIpc(cuerpo: String): Ipc? {
    val d = analizar(cuerpo).objeto()?.get("Data").lista()?.lastOrNull().objeto() ?: return null
    val tasa = d["Valor"].numero()?.takeIf { it in -20.0..50.0 } ?: return null
    val anio = d["Anyo"].entero()?.takeIf { it in 2000..2200 } ?: return null
    val mes = d["FK_Periodo"].entero()?.takeIf { it in 1..12 } ?: return null
    return Ipc(tasa, anio.toInt(), mes.toInt())
}

/** null si no hay conexión o lo que llega no se entiende. */
suspend fun pedirIpc(red: suspend (url: String) -> Consulta = ::pedirWeb): Ipc? = try {
    red(DIRECCION).takeIf { it.codigo == 200 }?.let { leerIpc(it.texto) }
} catch (e: CancellationException) { throw e } catch (_: Exception) { null }

private val TASA = Regex("""-?\d{1,2}([.,]\d{1,2})?""")

/** Una inflación escrita a mano, en tanto por ciento. */
fun leerInflacion(texto: String): Double? = texto.replace("%", "").trim().takeIf(TASA::matches)?.replace(',', '.')?.toDouble()?.takeIf { it > -50 }

/** Lo que se podrá comprar dentro de `anos` años con unos `centimos` que no cambian, contado en euros de hoy. */
fun compraDentroDe(centimos: Long, tasa: Double, anos: Int = 1): Long = Math.round(centimos / (1 + tasa / 100).pow(anos))

/** Lo que hará falta dentro de un año para comprar lo que hoy se compra con `centimos`. */
fun haraFalta(centimos: Long, tasa: Double): Long = Math.round(centimos * (1 + tasa / 100))

/** Lo que pagan en un año las cuentas remuneradas, antes de impuestos, con los saldos de ahora. */
fun interesAlAno(cuentas: List<Cuenta>): Long = cuentas.sumOf { c -> c.tae?.let { Math.round(c.saldo * it.toDouble() / 100) } ?: 0L }
