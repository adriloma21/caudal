package com.suscripciones.calendario.patrimonio

import java.math.BigDecimal
import java.time.LocalDate

/*
 * El patrimonio: lo que se tiene y cómo se compró. Es lo más privado de la app, así que nunca se escribe sin cifrar
 * (ver Boveda) ni se envía a nadie; a las fuentes de precios solo se les pregunta por el código de un producto.
 * Las cantidades y los precios son BigDecimal: una cripto puede llevar muchos decimales. Los totales van en céntimos de euro.
 */

enum class Clase(val clave: String, val nombre: String, val plural: String) {
    FONDO("fund", "Fondo", "Fondos"), ETF("etf", "ETF", "ETF"), ACCION("stock", "Acción", "Acciones"), CRIPTO("crypto", "Cripto", "Criptos"), OTRO("other", "Otro", "Otros")
}
/** De dónde sale el precio. A MANO: no hay fuente, lo pone la persona. */
enum class Fuente(val clave: String) { YAHOO("yahoo"), COINGECKO("coingecko"), A_MANO("manual") }
/**
 * Un traspaso son dos operaciones con el mismo `id`: la ENTRADA en el fondo al que llega y, si el de origen está en la app, su SALIDA.
 * No es una venta: no se gana ni se pierde nada, y lo que llega conserva la fecha y el coste de sus compras.
 */
enum class Movimiento(val clave: String) {
    COMPRA("buy"), VENTA("sell"), ENTRADA("in"), SALIDA("out"),
    /** Criptos que llegan sin pagarlas: un bono o una promoción. No cuestan nada, y su `precio` es lo que valían ese día. */
    REGALO("gift");
    val suma get() = this == COMPRA || this == ENTRADA || this == REGALO
}
/** Una compra del fondo de origen, o la parte que se traspasó. `cantidad`: de participaciones de aquel fondo; solo sirve para repartir las que llegan. `coste`: en euros, con comisión. */
data class Origen(val dia: LocalDate, val cantidad: BigDecimal, val coste: BigDecimal)

/** Dónde están unas criptos: la clave de un exchange o de una wallet de la lista (ver Sitio) o, si es otro, la de su clase con el `nombre` que escribió la persona. */
data class Lugar(val clave: String, val nombre: String? = null)

/** `precio`: euros por unidad, sin la comisión. `comision`: en céntimos. */
data class Operacion(
    val id: String, val dia: LocalDate, val tipo: Movimiento, val cantidad: BigDecimal, val precio: BigDecimal, val comision: Long = 0,
    /** El precio que dio el banco, si se escribió junto al total. Con la cantidad redondeada no da justo lo pagado: para las cuentas vale `precio`. */
    val cotizado: BigDecimal? = null,
    /** Solo en una ENTRADA, y nunca vacío: de qué compras viene. Es una copia: si se borra el fondo de origen, se conserva. */
    val origen: List<Origen> = emptyList(),
    /** Solo de una cripto: dónde está ahora lo comprado o, en una venta, de dónde salió. null: sin indicar. */
    val lugar: Lugar? = null,
) {
    /** El que se enseña. */
    val visto get() = cotizado ?: precio
}
/** Un precio que ha escrito la persona, en euros por unidad. */
data class PrecioAMano(val dia: LocalDate, val precio: BigDecimal)

/** Un dividendo o un interés cobrado. `neto`: lo que llegó; `retencion`: lo que Hacienda se quedó antes. En céntimos. */
data class Dividendo(val id: String, val dia: LocalDate, val neto: Long, val retencion: Long = 0)
/** Criptos que pasan de un sitio a otro: no es una venta. `cantidad`: lo que sale de `de`; `comision`: las que se quedan por el camino, en unidades. */
data class Mudanza(val id: String, val dia: LocalDate, val cantidad: BigDecimal, val de: Lugar?, val a: Lugar?, val comision: BigDecimal = BigDecimal.ZERO)
/** Una aportación que se repite cada mes. `euros` en céntimos; `diaDelMes` de 1 a 31; `saltado`: la última fecha a la que se dijo «este mes no». */
data class Plan(val euros: Long, val diaDelMes: Int, val desde: LocalDate, val saltado: LocalDate? = null)
/** Adónde se quiere llegar, en céntimos, y para cuándo si se ha puesto fecha. */
data class Meta(val euros: Long, val fecha: LocalDate? = null, val nombre: String? = null)
/** Un saldo de antes. */
data class Saldo(val dia: LocalDate, val saldo: Long)

/** `codigo`: con el que se pregunta a la fuente, por ejemplo «IWDA.AS» o «bitcoin». `sigla`: la que se enseña, si la tiene. */
data class Activo(
    val id: String, val nombre: String, val clase: Clase, val fuente: Fuente, val codigo: String? = null, val isin: String? = null, val sigla: String? = null,
    /** En el orden en que se apuntaron; para los cálculos se ordenan por día. */
    val operaciones: List<Operacion> = emptyList(), val aMano: PrecioAMano? = null, val nota: String? = null,
    val dividendos: List<Dividendo> = emptyList(), val mudanzas: List<Mudanza> = emptyList(), val plan: Plan? = null,
    /** Cuánto se quiere que pese sobre lo invertido, de 0 a 100. */
    val objetivo: Int? = null,
)
/** Dinero en un banco. `banco`: su clave en la lista de bancos, o null si es otro. `saldo`: en céntimos, el que escribió la persona `dia`. */
data class Cuenta(
    val id: String, val banco: String?, val nombre: String?, val saldo: Long, val dia: LocalDate,
    /** El interés anual que paga, en tanto por ciento, si es remunerada. */
    val tae: BigDecimal? = null,
    /** Los saldos que se escribieron antes, del más antiguo al más nuevo. */
    val antes: List<Saldo> = emptyList(),
)
enum class TipoDeuda(val clave: String, val nombre: String) { HIPOTECA("mortgage", "Hipoteca"), PRESTAMO("loan", "Préstamo"), OTRA("other", "Otra deuda") }
/**
 * Dinero que se debe: se resta del total. `pendiente`: lo que quedaba por pagar, en céntimos, el que escribió la persona `dia`; 0 si ya está pagada.
 * No es una inversión que pierde: no entra en las ganancias ni en la rentabilidad.
 */
data class Deuda(
    val id: String, val tipo: TipoDeuda, val nombre: String?, val pendiente: Long, val dia: LocalDate,
    /** Lo que quedaba antes, de lo más antiguo a lo más nuevo. */
    val antes: List<Saldo> = emptyList(),
)
data class Patrimonio(val activos: List<Activo> = emptyList(), val cuentas: List<Cuenta> = emptyList(), val meta: Meta? = null, val deudas: List<Deuda> = emptyList()) {
    val vacio get() = activos.isEmpty() && cuentas.isEmpty() && deudas.isEmpty()
    /** Lo que se debe, en céntimos. */
    val debe get() = deudas.sumOf { it.pendiente }
    /** Lleva algo que las versiones hasta la 3.10 no entienden. */
    val conNovedades get() = meta != null || cuentas.any { it.tae != null || it.antes.isNotEmpty() } || activos.any { it.dividendos.isNotEmpty() || it.mudanzas.isNotEmpty() || it.plan != null || it.objetivo != null }
    /** Lo que hay en los bancos, en céntimos. */
    val enBancos get() = cuentas.sumOf { it.saldo }
}

/** Un producto en una fuente. */
data class Clave(val fuente: Fuente, val codigo: String)
/** En la moneda en la que cotiza. `momento`: el del precio, no el de la consulta (ms). `anterior`: el cierre del día antes. */
data class Cotizacion(val precio: BigDecimal, val divisa: String, val momento: Long, val anterior: BigDecimal? = null)
data class Punto(val dia: LocalDate, val precio: BigDecimal)
/** Precios pasados en su moneda, del más antiguo al más nuevo y uno por día como mucho. */
data class Serie(val divisa: String, val puntos: List<Punto>)
/** Lo último que se sabe de los precios. `consultado`: ms de la última consulta que fue bien. */
data class Mercado(val consultado: Long = 0, val cotizaciones: Map<Clave, Cotizacion> = emptyMap(), val series: Map<Clave, Serie> = emptyMap())
/** Lo que se encuentra al buscar un producto. `mercado`: dónde cotiza, para distinguir los que se llaman igual. */
data class Hallazgo(val nombre: String, val clase: Clase, val clave: Clave, val sigla: String? = null, val isin: String? = null, val mercado: String? = null)

/** null: no hay código o el precio va a mano. */
val Activo.clave: Clave? get() = codigo?.takeIf { fuente != Fuente.A_MANO }?.let { Clave(fuente, it) }
