package com.suscripciones.calendario.patrimonio

import java.math.BigDecimal
import java.time.LocalDate

/* Criptos que pasan de un sitio a otro. No es una venta: lo que se puso no cambia, y la comisión de red solo deja menos cantidad. */

/** Lo escrito en «Mover de sitio». `de` null: de lo que no dice dónde está. */
data class FormularioMudanza(val dia: LocalDate, val cantidad: String = "", val de: Lugar? = null, val a: SitioEscrito = SitioEscrito(), val comision: String = "") : java.io.Serializable

/** `mudanza` es null mientras algo no valga. `disponible`: lo que había ese día en el sitio del que salen. */
data class VistaMudanza(
    val mudanza: Mudanza?, val falloDia: String? = null, val falloCantidad: String? = null, val falloDestino: String? = null, val falloComision: String? = null,
    val disponible: BigDecimal = BigDecimal.ZERO, val llegan: BigDecimal? = null,
)

/** Lo que queda en cada sitio, sin ajustar; puede salir negativo. */
internal fun saldosPorSitio(ops: List<Operacion>, mudanzas: List<Mudanza>): Map<Lugar?, BigDecimal> {
    val saldos = mutableMapOf<Lugar?, BigDecimal>()
    fun suma(l: Lugar?, n: BigDecimal) { saldos[l] = (saldos[l] ?: BigDecimal.ZERO) + n }
    for (o in ops) suma(o.lugar, if (o.tipo.suma) o.cantidad else -o.cantidad)
    for (m in mudanzas) { suma(m.de, -m.cantidad); suma(m.a, m.cantidad - m.comision) }
    return saldos
}

private fun escrito(n: BigDecimal) = if (n.signum() == 0) "" else n.stripTrailingZeros().toPlainString().replace('.', ',')

/** Nueva: se propone sacar de donde más hay y llevar a lo contrario, de un exchange a una wallet o al revés. */
fun formularioDeMudanza(a: Activo, hoy: LocalDate, corrige: Mudanza? = null): FormularioMudanza {
    if (corrige != null) return FormularioMudanza(corrige.dia, escrito(corrige.cantidad), corrige.de, escritoDe(corrige.a), escrito(corrige.comision))
    val de = porLugar(a).partes.firstOrNull()?.first
    val destino = if (de != null && claseDe(de) == ClaseDeSitio.WALLET) ClaseDeSitio.EXCHANGE else ClaseDeSitio.WALLET
    return FormularioMudanza(hoy, de = de, a = SitioEscrito(destino))
}

/** Lo que hay en `l` ese día y lo menos que hay desde ese día en adelante: más no puede salir. */
private fun enElSitio(a: Activo, l: Lugar?, dia: LocalDate, sin: String): Pair<BigDecimal, BigDecimal> {
    fun al(d: LocalDate) = porLugar(a.copy(operaciones = a.operaciones.filter { it.dia <= d }, mudanzas = a.mudanzas.filter { it.dia <= d && it.id != sin }))
        .partes.firstOrNull { it.first == l }?.second ?: BigDecimal.ZERO
    val eseDia = al(dia)
    val despues = (a.operaciones.map { it.dia } + a.mudanzas.map { it.dia }).filter { it > dia }.toSet()
    return eseDia to despues.fold(eseDia) { menos, d -> menos.min(al(d)) }
}

private val CERO = Regex("0+([.,]0+)?")

/** `id`: el de la que se corrige o el que tendrá la nueva. */
fun vistaDeMudanza(a: Activo, f: FormularioMudanza, hoy: LocalDate, id: String): VistaMudanza {
    val cantidad = leerDecimal(f.cantidad)
    val comision = if (f.comision.isBlank() || CERO.matches(f.comision.trim())) BigDecimal.ZERO else leerDecimal(f.comision)
    val (eseDia, puede) = enElSitio(a, f.de, f.dia, id)
    val falloDia = if (f.dia > hoy) "Elige hoy o un día anterior" else null
    val falloCantidad = when {
        cantidad == null -> "Escribe cuántas salen, por ejemplo 0,5"
        falloDia != null || cantidad <= puede -> null
        eseDia.signum() <= 0 -> "Ese día no tenías nada allí"
        puede.signum() <= 0 -> "Lo que tenías allí salió después: cambia la fecha"
        puede < eseDia -> "Después salieron de allí: pon ${textoCantidad(puede)} o menos"
        else -> "Ese día tenías ${textoCantidad(eseDia)} allí: pon ${textoCantidad(eseDia)} o menos"
    }
    val destino = f.a.lugar
    val falloDestino = f.a.fallo ?: if (destino == null) "Elige a dónde van" else if (destino == f.de) "Elige un sitio distinto del de salida" else null
    val falloComision = when {
        comision == null -> "Escribe la comisión, por ejemplo 0,0001, o déjala vacía"
        cantidad != null && comision >= cantidad -> "La comisión tiene que ser menor que lo que mueves"
        // lo que se queda por el camino ya no se puede haber vendido después
        falloDia == null && falloCantidad == null && comision.signum() > 0 && comision > loQueHay(a, f.dia, id).second -> "Con esa comisión no llega para lo que vendiste después: revísala"
        else -> null
    }
    val vale = listOf(falloDia, falloCantidad, falloDestino, falloComision).all { it == null }
    return VistaMudanza(
        if (vale) Mudanza(id, f.dia, cantidad!!, f.de, destino, comision!!) else null, falloDia, falloCantidad, falloDestino, falloComision,
        eseDia.max(BigDecimal.ZERO), if (vale) cantidad!! - comision!! else null,
    )
}

private fun Patrimonio.enEl(activo: String, cambio: (List<Mudanza>) -> List<Mudanza>) = copy(activos = activos.map { if (it.id == activo) it.copy(mudanzas = cambio(it.mudanzas)) else it })
fun conMudanza(p: Patrimonio, activo: String, m: Mudanza) = p.enEl(activo) { l -> if (l.any { it.id == m.id }) l.map { if (it.id == m.id) m else it } else l + m }
fun sinMudanza(p: Patrimonio, activo: String, id: String) = p.enEl(activo) { l -> l.filter { it.id != id } }
