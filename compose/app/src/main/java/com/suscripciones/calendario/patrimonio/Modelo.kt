@file:UseSerializers(EnDia::class, EnDecimal::class)

package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.datos.EnDecimal
import com.suscripciones.calendario.datos.EnDia
import com.suscripciones.calendario.datos.JSON
import com.suscripciones.calendario.datos.SinSigno
import com.suscripciones.calendario.datos.leerJson
import kotlinx.serialization.Required
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.math.BigDecimal
import java.time.LocalDate

/*
 * El patrimonio: lo que se tiene y cómo se compró. Es lo más privado de la app, así que nunca se escribe sin cifrar
 * (ver Boveda) ni se envía a nadie; a las fuentes de precios solo se les pregunta por el código de un producto.
 * Las cantidades y los precios son BigDecimal: una cripto puede llevar muchos decimales. Los totales van en céntimos de euro.
 */

/** En céntimos, y nunca negativo. */
typealias Centimos = @Serializable(SinSigno::class) Long

@Serializable
enum class Clase(val nombre: String, val plural: String) {
    @SerialName("fund") FONDO("Fondo", "Fondos"), @SerialName("etf") ETF("ETF", "ETF"), @SerialName("stock") ACCION("Acción", "Acciones"),
    @SerialName("crypto") CRIPTO("Cripto", "Criptos"), @SerialName("other") OTRO("Otro", "Otros"),
}
/** De dónde sale el precio. A MANO: no hay fuente, lo pone la persona. */
@Serializable
enum class Fuente { @SerialName("yahoo") YAHOO, @SerialName("coingecko") COINGECKO, @SerialName("manual") A_MANO }
/**
 * Un traspaso son dos operaciones con el mismo `id`: la ENTRADA en el fondo al que llega y, si el de origen está en la app, su SALIDA.
 * No es una venta: no se gana ni se pierde nada, y lo que llega conserva la fecha y el coste de sus compras.
 */
@Serializable
enum class Movimiento {
    @SerialName("buy") COMPRA, @SerialName("sell") VENTA, @SerialName("in") ENTRADA, @SerialName("out") SALIDA,
    /** Criptos que llegan sin pagarlas: un bono o una promoción. No cuestan nada, y su `precio` es lo que valían ese día. */
    @SerialName("gift") REGALO;
    val suma get() = this == COMPRA || this == ENTRADA || this == REGALO
}
/** Una compra del fondo de origen, o la parte que se traspasó. `cantidad`: de participaciones de aquel fondo; solo sirve para repartir las que llegan. `coste`: en euros, con comisión. */
@Serializable
data class Origen(@SerialName("day") val dia: LocalDate, @SerialName("amount") val cantidad: BigDecimal, @SerialName("cost") val coste: BigDecimal)

/** Dónde están unas criptos: la clave de un exchange o de una wallet de la lista (ver Sitio) o, si es otro, la de su clase con el `nombre` que escribió la persona. */
@Serializable
data class Lugar(@SerialName("id") val clave: String, @SerialName("name") val nombre: String? = null) : java.io.Serializable

/** `precio`: euros por unidad, sin la comisión. `comision`: en céntimos. */
@Serializable
data class Operacion(
    val id: String, @SerialName("day") val dia: LocalDate, @SerialName("kind") val tipo: Movimiento,
    @SerialName("amount") val cantidad: BigDecimal, @SerialName("price") val precio: BigDecimal, @Required @SerialName("fee") val comision: Centimos = 0,
    /** El precio que dio el banco, si se escribió junto al total. Con la cantidad redondeada no da justo lo pagado: para las cuentas vale `precio`. */
    @SerialName("quoted") val cotizado: BigDecimal? = null,
    /** Solo en una ENTRADA, y nunca vacío: de qué compras viene. Es una copia: si se borra el fondo de origen, se conserva. */
    @SerialName("origin") val origen: List<Origen> = emptyList(),
    /** Solo de una cripto: dónde está ahora lo comprado o, en una venta, de dónde salió. null: sin indicar. */
    @SerialName("place") val lugar: Lugar? = null,
) {
    /** El que se enseña. */
    val visto get() = cotizado ?: precio
}
/** Un precio que ha escrito la persona, en euros por unidad. */
@Serializable
data class PrecioAMano(@SerialName("day") val dia: LocalDate, @SerialName("price") val precio: BigDecimal)

/** Un dividendo o un interés cobrado. `neto`: lo que llegó; `retencion`: lo que Hacienda se quedó antes. En céntimos. */
@Serializable
data class Dividendo(val id: String, @SerialName("day") val dia: LocalDate, @SerialName("net") val neto: Centimos, @Required @SerialName("tax") val retencion: Centimos = 0)
/** Criptos que pasan de un sitio a otro: no es una venta. `cantidad`: lo que sale de `de`; `comision`: las que se quedan por el camino, en unidades. */
@Serializable
data class Mudanza(
    val id: String, @SerialName("day") val dia: LocalDate, @SerialName("amount") val cantidad: BigDecimal,
    @SerialName("from") val de: Lugar? = null, @SerialName("to") val a: Lugar? = null, @Required @SerialName("fee") val comision: BigDecimal = BigDecimal.ZERO,
)
/** Una aportación que se repite cada mes. `euros` en céntimos; `diaDelMes` de 1 a 31; `saltado`: la última fecha a la que se dijo «este mes no». */
@Serializable
data class Plan(@SerialName("amount") val euros: Centimos, @SerialName("dayOfMonth") val diaDelMes: Int, @SerialName("since") val desde: LocalDate, @SerialName("skipped") val saltado: LocalDate? = null)
/** Adónde se quiere llegar, en céntimos, y para cuándo si se ha puesto fecha. */
@Serializable
data class Meta(@SerialName("amount") val euros: Centimos, @SerialName("day") val fecha: LocalDate? = null, @SerialName("name") val nombre: String? = null)
/** Un saldo de antes. */
@Serializable
data class Saldo(@SerialName("day") val dia: LocalDate, @SerialName("balance") val saldo: Centimos)

/** `codigo`: con el que se pregunta a la fuente, por ejemplo «IWDA.AS» o «bitcoin». `sigla`: la que se enseña, si la tiene. */
@Serializable
data class Activo(
    val id: String, @SerialName("name") val nombre: String, @SerialName("class") val clase: Clase, @SerialName("source") val fuente: Fuente,
    @SerialName("code") val codigo: String? = null, val isin: String? = null, @SerialName("ticker") val sigla: String? = null,
    /** En el orden en que se apuntaron; para los cálculos se ordenan por día. */
    @Required @SerialName("moves") val operaciones: List<Operacion> = emptyList(), @SerialName("manual") val aMano: PrecioAMano? = null,
    @SerialName("note") val nota: String? = null, @SerialName("dividends") val dividendos: List<Dividendo> = emptyList(),
    @SerialName("transfers") val mudanzas: List<Mudanza> = emptyList(), val plan: Plan? = null,
    /** Cuánto se quiere que pese sobre lo invertido, de 0 a 100. */
    @SerialName("target") val objetivo: Int? = null,
)
/** Dinero en un banco. `banco`: su clave en la lista de bancos, o null si es otro. `saldo`: en céntimos, el que escribió la persona `dia`. */
@Serializable
data class Cuenta(
    val id: String, @SerialName("bank") val banco: String? = null, @SerialName("name") val nombre: String? = null,
    @SerialName("balance") val saldo: Centimos, @SerialName("day") val dia: LocalDate,
    /** El interés anual que paga, en tanto por ciento, si es remunerada. */
    @SerialName("rate") val tae: BigDecimal? = null,
    /** Los saldos que se escribieron antes, del más antiguo al más nuevo. */
    @SerialName("past") val antes: List<Saldo> = emptyList(),
)
@Serializable
enum class TipoDeuda(val nombre: String) { @SerialName("mortgage") HIPOTECA("Hipoteca"), @SerialName("loan") PRESTAMO("Préstamo"), @SerialName("other") OTRA("Otra deuda") }
/**
 * Dinero que se debe: se resta del total. `pendiente`: lo que quedaba por pagar, en céntimos, el que escribió la persona `dia`; 0 si ya está pagada.
 * No es una inversión que pierde: no entra en las ganancias ni en la rentabilidad.
 */
@Serializable
data class Deuda(
    val id: String, @SerialName("kind") val tipo: TipoDeuda, @SerialName("name") val nombre: String? = null,
    @SerialName("balance") val pendiente: Centimos, @SerialName("day") val dia: LocalDate,
    /** Lo que quedaba antes, de lo más antiguo a lo más nuevo. */
    @SerialName("past") val antes: List<Saldo> = emptyList(),
)
@Serializable
data class Patrimonio(
    @Required @SerialName("assets") val activos: List<Activo> = emptyList(), @SerialName("accounts") val cuentas: List<Cuenta> = emptyList(),
    @SerialName("goal") val meta: Meta? = null, @SerialName("debts") val deudas: List<Deuda> = emptyList(),
) {
    /** Sube cuando una versión anterior perdería algo al guardar: así no lo lee. */
    @Required @SerialName("format") private val formato = FORMATO
    init { require(formato in 1..FORMATO) }
    val vacio get() = activos.isEmpty() && cuentas.isEmpty() && deudas.isEmpty()
    /** Lo que los tipos no dicen: una entrada sin sus compras contaría como dinero nuevo, y una cantidad a cero acabaría dividiendo. */
    internal val cuadra get() = activos.all { a ->
        (a.objetivo ?: 0) in 0..100 && (a.plan?.diaDelMes ?: 1) in 1..31 && a.mudanzas.all { it.cantidad.signum() > 0 } && a.operaciones.all { o ->
            (o.tipo == Movimiento.ENTRADA) == o.origen.isNotEmpty() && o.cotizado?.signum() != 0 && o.origen.all { it.cantidad.signum() > 0 }
        }
    }
    /** Lo que se debe, en céntimos. */
    val debe get() = deudas.sumOf { it.pendiente }
    /** Lo que hay en los bancos, en céntimos. */
    val enBancos get() = cuentas.sumOf { it.saldo }
}

private const val FORMATO = 6
fun escribirPatrimonio(p: Patrimonio): String = JSON.encodeToString(p)
/** null si no se entiende entero o es de una versión más nueva. */
fun leerPatrimonio(texto: String?): Patrimonio? = leerJson<Patrimonio>(texto)?.takeIf { it.cuadra }
/** Por lo que se guardaría: para BigDecimal «1E+2» y «100» no son iguales, y tras guardarlo parecería un cambio. */
internal fun igual(a: Patrimonio, b: Patrimonio) = a == b || escribirPatrimonio(a) == escribirPatrimonio(b)

/** Un producto en una fuente. */
@Serializable
data class Clave(val fuente: Fuente, val codigo: String)
/** En la moneda en la que cotiza. `momento`: el del precio, no el de la consulta (ms). `anterior`: el cierre del día antes. */
@Serializable
data class Cotizacion(val precio: BigDecimal, val divisa: String, val momento: Long, val anterior: BigDecimal? = null)
@Serializable
data class Punto(val dia: LocalDate, val precio: BigDecimal)
/** Precios pasados en su moneda, del más antiguo al más nuevo y uno por día como mucho. */
@Serializable
data class Serie(val divisa: String, val puntos: List<Punto>)
/** Lo último que se sabe de los precios. `consultado`: ms de la última consulta que fue bien. */
@Serializable
data class Mercado(val consultado: Long = 0, val cotizaciones: Map<Clave, Cotizacion> = emptyMap(), val series: Map<Clave, Serie> = emptyMap())
/** Lo que se encuentra al buscar un producto. `mercado`: dónde cotiza, para distinguir los que se llaman igual. */
data class Hallazgo(val nombre: String, val clase: Clase, val clave: Clave, val sigla: String? = null, val isin: String? = null, val mercado: String? = null)

/** null: no hay código o el precio va a mano. */
val Activo.clave: Clave? get() = codigo?.takeIf { fuente != Fuente.A_MANO }?.let { Clave(fuente, it) }
