package com.suscripciones.calendario.patrimonio

import java.math.BigDecimal
import java.time.LocalDate

/* Criptos que pasan de un sitio a otro. No es una venta: lo que se puso no cambia, y la comisión de red solo deja menos cantidad. */

/** Lo escrito en «Mover de sitio». `de` null: de lo que no dice dónde está. */
data class FormularioMudanza(val dia: LocalDate, val cantidad: String = "", val de: Lugar? = null, val a: SitioEscrito = SitioEscrito(), val comision: String = "") : java.io.Serializable

/** `mudanza` es null mientras algo no valga. `disponible`: lo que había ese día en el sitio del que salen. */
class VistaMudanza(val mudanza: Mudanza?, val fallos: Fallos, val disponible: BigDecimal, val llegan: BigDecimal?)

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
private fun enElSitio(a: Activo, l: Lugar?, dia: LocalDate, sin: String): LoQueHay {
    fun al(d: LocalDate) = porLugar(a.copy(operaciones = a.operaciones.filter { it.dia <= d }, mudanzas = a.mudanzas.filter { it.dia <= d && it.id != sin }))
        .partes.firstOrNull { it.first == l }?.second ?: BigDecimal.ZERO
    val eseDia = al(dia)
    val despues = (a.operaciones.map { it.dia } + a.mudanzas.map { it.dia }).filter { it > dia }.toSet()
    return LoQueHay(eseDia, despues.fold(eseDia) { menos, d -> menos.min(al(d)) })
}

/** `id`: el de la que se corrige o el que tendrá la nueva. */
fun vistaDeMudanza(a: Activo, f: FormularioMudanza, hoy: LocalDate, id: String): VistaMudanza {
    val cantidad = leerDecimal(f.cantidad); val comision = comisionDe(f.comision, BigDecimal.ZERO, ::leerDecimal); val destino = f.a.lugar
    val hay = enElSitio(a, f.de, f.dia, id)
    val antes = fallosDe(
        Dato.DIA to falloDelDia(f.dia, hoy),
        Dato.CANTIDAD to if (cantidad == null) "Escribe cuántas salen, por ejemplo 0,5" else if (f.dia > hoy) null
            else hay.fallo(cantidad, "Ese día no tenías nada allí", "Lo que tenías allí salió después: cambia la fecha", "Después salieron de allí", " allí"),
        Dato.DESTINO to (f.a.fallo ?: if (destino == null) "Elige a dónde van" else if (destino == f.de) "Elige un sitio distinto del de salida" else null),
    )
    val fallos = antes + fallosDe(Dato.COMISION to when {
        comision == null -> "Escribe la comisión, por ejemplo 0,0001, o déjala vacía"
        cantidad != null && comision >= cantidad -> "La comisión tiene que ser menor que lo que mueves"
        // lo que se queda por el camino ya no se puede haber vendido después
        Dato.DIA !in antes && Dato.CANTIDAD !in antes && comision.signum() > 0 && comision > loQueHay(a, f.dia, id).luego -> "Con esa comisión no llega para lo que vendiste después: revísala"
        else -> null
    })
    val mudanza = if (fallos.isNotEmpty() || cantidad == null || comision == null) null else Mudanza(id, f.dia, cantidad, f.de, destino, comision)
    return VistaMudanza(mudanza, fallos, hay.eseDia.max(BigDecimal.ZERO), mudanza?.let { it.cantidad - it.comision })
}

private fun Patrimonio.enEl(activo: String, cambio: (List<Mudanza>) -> List<Mudanza>) = copy(activos = activos.map { if (it.id == activo) it.copy(mudanzas = cambio(it.mudanzas)) else it })
fun conMudanza(p: Patrimonio, activo: String, m: Mudanza) = p.enEl(activo) { l -> l.con(m) { it.id == m.id } }
fun sinMudanza(p: Patrimonio, activo: String, id: String) = p.enEl(activo) { l -> l.filter { it.id != id } }
