package com.suscripciones.calendario.patrimonio

import java.math.BigDecimal
import java.time.LocalDate

/** Qué se escribe además de la cantidad: lo que cuesta cada una o lo que se pagó en total. */
enum class Modo { PRECIO, TOTAL }

/** Lo escrito al apuntar una compra o una venta. `activo`: uno que ya se tiene; si es null, `hallazgo` o uno propio. */
data class FormularioInversion(
    val activo: Activo? = null, val hallazgo: Hallazgo? = null,
    /** La que se corrige; null si es nueva. */
    val corrige: Operacion? = null,
    val nombre: String = "", val clase: Clase = Clase.FONDO,
    val tipo: Movimiento = Movimiento.COMPRA, val dia: LocalDate, val cantidad: String = "", val modo: Modo = Modo.PRECIO,
    /** El precio por unidad o el total sin comisión, según `modo`, en euros. */
    val importe: String = "", val comision: String = "",
    /** Cuántas veces se ha intentado guardar: los fallos se enseñan a partir de la primera. */
    val intentos: Int = 0,
)
/** `operacion` es null mientras algo no valga; entonces los fallos dicen qué, en una frase para la persona. */
data class VistaInversion(
    val operacion: Operacion?, val falloNombre: String? = null, val falloCantidad: String? = null, val falloImporte: String? = null, val falloComision: String? = null, val falloDia: String? = null,
    /** Lo que sale de lo escrito: «Total: 1.234,50 € con comisión» o «Sale a 12,3456 € cada una». */
    val calculo: String? = null,
    /** Para una venta: lo que se tiene ese día. */
    val disponible: BigDecimal? = null,
)

fun formularioDe(a: Activo, tipo: Movimiento, hoy: LocalDate, corrige: Operacion? = null): FormularioInversion = TODO()
fun vistaDe(f: FormularioInversion, hoy: LocalDate, nuevoId: String): VistaInversion = TODO()
/** El patrimonio con lo del formulario ya apuntado; el mismo si no vale. */
fun apuntar(p: Patrimonio, f: FormularioInversion, hoy: LocalDate, nuevoId: () -> String): Patrimonio = TODO()
/** Sin esa operación. null si entonces se habría vendido más de lo que se tenía. */
fun sinOperacion(a: Activo, operacion: String): Activo? = TODO()
/** «1.234,5678» o «0.00012»: una cantidad o un precio mayor que cero; null si no se entiende. */
fun leerDecimal(texto: String): BigDecimal? = TODO()
/** Una cantidad, sin ceros de más y con coma: «12,3456». */
fun textoCantidad(n: BigDecimal): String = TODO()
/** Un precio por unidad, con los decimales que haga falta: «45.170,00 €», «14,5568 €», «0,00001234 €». */
fun textoPrecio(n: BigDecimal): String = TODO()
