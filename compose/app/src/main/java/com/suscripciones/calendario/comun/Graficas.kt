package com.suscripciones.calendario.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.datos.dia
import com.suscripciones.calendario.pantallas.patrimonio.bancoDe
import com.suscripciones.calendario.pantallas.patrimonio.dentroDe
import com.suscripciones.calendario.pantallas.patrimonio.escalaDe
import com.suscripciones.calendario.pantallas.patrimonio.euros
import com.suscripciones.calendario.pantallas.patrimonio.gananciaDe
import com.suscripciones.calendario.pantallas.patrimonio.inversiones
import com.suscripciones.calendario.pantallas.patrimonio.lugarDe
import com.suscripciones.calendario.pantallas.patrimonio.momentoDe
import com.suscripciones.calendario.pantallas.patrimonio.nombreDe
import com.suscripciones.calendario.pantallas.patrimonio.parteDe
import com.suscripciones.calendario.pantallas.patrimonio.variacionLeida
import com.suscripciones.calendario.patrimonio.CambioPlazo
import com.suscripciones.calendario.patrimonio.Cuenta
import com.suscripciones.calendario.patrimonio.Dia
import com.suscripciones.calendario.patrimonio.Futuro
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Plazo
import com.suscripciones.calendario.patrimonio.completoDesde
import com.suscripciones.calendario.patrimonio.totalEnElTiempo
import com.suscripciones.calendario.patrimonio.primerDia
import com.suscripciones.calendario.patrimonio.primerSaldo
import com.suscripciones.calendario.ui.*
import java.time.LocalDate
import kotlin.math.abs

/**
 * Lo que se dibuja en una gráfica. Todo va de 0 a 1: `xs` de izquierda a derecha y las alturas de arriba abajo.
 * `puesto`: lo metido, a trazos. `saltos`: no sube poco a poco, salta el día en que se compra.
 */
class Curva(val xs: List<Float>, val vale: List<Float>, val puesto: List<Float> = emptyList(), private val saltos: Boolean = false) {
    fun cerca(x: Float): Int = xs.indices.minBy { abs(xs[it] - x) }
    val linea get() = xs.zip(vale)
    val trazos get() = if (!saltos) xs.zip(puesto) else puesto.flatMapIndexed { i, y -> listOfNotNull(if (i > 0) xs[i] to puesto[i - 1] else null, xs[i] to y) }
    /** Las alturas que se marcan en el punto elegido. */
    fun marcas(i: Int) = listOfNotNull(vale[i], if (saltos) null else puesto.getOrNull(i))
}
enum class AltoGrafica { PESTANA, HOJA }

private fun entre(dias: List<Dia>) = "Entre ${euros(dias.minOf { it.valor })} y ${euros(dias.maxOf { it.valor })}"
private fun conAno(dia: LocalDate) = "${diaCorto(dia)} ${dia.year}"
private fun curvaDe(dias: List<Dia>, conPuesto: Boolean): Curva {
    val escala = escalaDe(dias)
    return Curva(dias.map { lugarDe(it.dia, dias) }, dias.map { escala.y(it.valor) }, if (conPuesto) dias.map { escala.y(it.puesto) } else emptyList(), saltos = true)
}

/** Lo que se lee encima de la gráfica: de qué días es o, al señalar uno, el suyo. */
@Composable
private fun DeLosDias(dias: List<Dia>, tapado: Boolean, elegido: Int?, delDia: @Composable (Int) -> Unit) = Lectura {
    val d = elegido?.let(dias::getOrNull)
    if (d == null) { Pista("Del ${conAno(dias.first().dia)} al ${conAno(dias.last().dia)}"); Fuerte(if (tapado) "$COMO_SE_SENALA para ver cada día" else entre(dias)) }
    else { Pista(fechaCompleta(d.dia)); Fuerte(euros(d.valor, tapado)); delDia(elegido) }
}
@Composable
private fun Plazos(elegido: Plazo, alElegir: (Plazo) -> Unit) = Segmentos(Plazo.entries.map { it to it.nombre }, elegido, "Plazo", alElegir)

/** La evolución: lo que vale y, a trazos, lo que se ha puesto. `tinte`: el color de la inversión, si solo es una. */
@Composable
fun GraficaInversiones(dias: List<Dia>, plazo: Plazo, tapado: Boolean, cambio: CambioPlazo?, alto: AltoGrafica, tinte: Emblema? = null, alPlazo: (Plazo) -> Unit) = Separados {
    if (dias.size < 2) { Pista("Aún no hay precios de bastantes días para dibujar este plazo."); return@Separados Plazos(plazo, alPlazo) }
    var elegido by remember(dias) { mutableStateOf<Int?>(null) }; val visto = elegido?.let(dias::getOrNull) ?: dias.last()
    if (cambio != null) Filas {
        Pista(if (cambio.entero) "Desde el principio" else when (plazo) { Plazo.MES -> "En el último mes"; Plazo.MEDIO -> "En los últimos 6 meses"; Plazo.ANO, Plazo.TODO -> "En el último año" })
        // sin contar el dinero que se ha metido o sacado
        Variacion(cambio.centimos, cambio.parte, tapado, realce = Realce.FUERTE)
        Pista(if (cambio.movido) "Sin contar lo que has metido o sacado" else "No has metido ni sacado dinero")
    }
    DeLosDias(dias, tapado, elegido) { Variacion(null, gananciaDe(dias[it]), tapado) }
    Lienzo(
        remember(dias) { curvaDe(dias, true) }, alto, elegido, "Evolución" + if (tapado) "" else ". ${entre(dias)}",
        fechaCompleta(visto.dia) + ": " + (if (tapado) "" else "${euros(visto.valor)}, ") + variacionLeida(null, gananciaDe(visto), tapado), tinte, plazo,
    ) { elegido = it }
    BajoGrafica { Leyenda("Lo que vale", "Lo que has puesto", tinte); Plazos(plazo, alPlazo) }
}

/**
 * Todo el patrimonio, con los bancos y restando lo que se debe, desde que se sabe el saldo de todos.
 * `conSoloInversiones`: al lado está el botón para ver solo las inversiones.
 */
@Composable
fun GraficaTotal(m: Mesa, plazo: Plazo, conSoloInversiones: Boolean, alPlazo: (Plazo) -> Unit) = Separados {
    val cuentas = m.patrimonio.cuentas; val deudas = m.patrimonio.deudas; val completo = completoDesde(cuentas, deudas) ?: return@Separados
    val totales = remember(m.patrimonio, m.mercado, m.cambios, m.hoy, plazo) { totalEnElTiempo(m.patrimonio, m.mercado, m.cambios, m.hoy, plazo) }
    // si de un banco o una deuda se sabe desde más tarde que de otro, la gráfica empieza con él y se dice por qué
    val bancos = cuentas.map { it.primerSaldo to (bancoDe(it.banco)?.nombre ?: it.nombre ?: "tu último banco") }; val debes = deudas.map { it.primerDia to "«${nombreDe(it)}»" }
    val ultimo = (bancos + debes).maxBy { it.first }; val tarde = ultimo.second.takeIf { (bancos + debes).any { it.first < completo } }
    if (totales.size < 2) return@Separados Pista(
        when {
            tarde != null -> "Hoy has apuntado $tarde. Tu total se dibuja desde que se sabe ${if (deudas.isEmpty()) "el saldo de todos tus bancos" else "lo de todos tus bancos y deudas"}, así que vuelve a empezar: mañana verás cómo cambia."
            deudas.isEmpty() -> "Tu total, con los bancos, empieza hoy: de antes no se sabe cuánto tenías en ellos. Mañana verás aquí cómo cambia."
            else -> "Tu total, restando lo que debes, empieza hoy: de antes no se sabe cuánto debías${if (cuentas.isEmpty()) "" else " ni cuánto tenías en los bancos"}. Mañana verás aquí cómo cambia."
        } + if (conSoloInversiones) " Cómo han ido tus inversiones está en «Solo inversiones»." else "",
    )
    var elegido by remember(totales) { mutableStateOf<Int?>(null) }; val visto = elegido?.let(totales::getOrNull) ?: totales.last()
    val dias = remember(totales) { totales.map { Dia(it.dia, it.total, it.total) } }; val m0 = totales.first()
    Filas {
        // las cifras, las fechas y la línea son de los mismos días
        Variacion(totales.last().total - m0.total, null, m.tapado, "desde el ${conAno(m0.dia)}", Realce.FUERTE)
        Pista("Cuenta lo ahorrado y lo que suben o bajan tus inversiones" + if (deudas.isEmpty()) "" else ", menos lo que debes")
    }
    DeLosDias(dias, m.tapado, elegido) { Pista(parteDe(totales[it], m.tapado)) }
    Lienzo(
        remember(dias) { curvaDe(dias, false) }, AltoGrafica.PESTANA, elegido, "Tu total en el tiempo" + if (m.tapado) "" else ". ${entre(dias)}",
        fechaCompleta(visto.dia) + ": " + (if (m.tapado) "" else "${euros(visto.total)}. ") + parteDe(visto, m.tapado), llave = plazo,
    ) { elegido = it }
    // solo cuando el plazo elegido llegaría más atrás
    if (tarde != null && m0.dia == completo) Pista("Empieza cuando apuntaste $tarde: antes no se sabía ${if (ultimo in debes) "cuánto debías" else "cuánto había en todos tus bancos"}.")
    BajoGrafica { Plazos(plazo, alPlazo) }
}

/** Año a año: lo que habría y, a trazos, lo que se habría puesto. Empieza en cero, para que se vea cuánto es cada cosa. */
@Composable
fun CurvaDeFuturo(anos: List<Futuro>, hoy: LocalDate, tapado: Boolean) = Separados {
    var elegido by remember(anos) { mutableStateOf<Int?>(null) }; val fin = anos.last(); val visto = elegido?.let(anos::getOrNull) ?: fin; val cuando = momentoDe(visto.anos, hoy)
    val curva = remember(anos) {
        val tope = maxOf(fin.total, fin.puesto, 1L).toDouble(); fun y(centimos: Long) = (1 - centimos / tope).toFloat()
        Curva(anos.indices.map { it.toFloat() / anos.lastIndex }, anos.map { y(it.total) }, anos.map { y(it.puesto) })
    }
    Lectura { Pista(cuando); Fuerte("Tendrías ${euros(visto.total, tapado)}"); Normal("Habrías puesto ${euros(visto.puesto, tapado)}") }
    Lienzo(
        curva, AltoGrafica.HOJA, elegido,
        "Gráfica de cómo crecería ${dentroDe(fin.anos)}" + if (tapado) "" else ": de ${euros(anos.first().total)} hoy a ${euros(fin.total)}, de los que habrías puesto ${euros(fin.puesto)}",
        cuando + if (tapado) "" else ": tendrías ${euros(visto.total)}, habrías puesto ${euros(visto.puesto)}",
    ) { elegido = it }
    Extremos("Hoy", "En ${fin.anos} años")
    Leyenda("Lo que tendrías", "Lo que habrías puesto")
    Pista("$COMO_SE_SENALA por la gráfica para ver cada año.")
}
