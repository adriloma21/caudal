package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.leerImporte
import com.suscripciones.calendario.pantallas.ImporteGrande
import com.suscripciones.calendario.pantallas.Signo
import com.suscripciones.calendario.patrimonio.Desvio
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.RepartoObjetivo
import com.suscripciones.calendario.patrimonio.Resumen
import com.suscripciones.calendario.patrimonio.dondeMeter
import com.suscripciones.calendario.patrimonio.leerPorcentaje
import com.suscripciones.calendario.patrimonio.ponerObjetivos
import com.suscripciones.calendario.patrimonio.porcentajesDe
import com.suscripciones.calendario.patrimonio.repartoObjetivo
import com.suscripciones.calendario.patrimonio.resumenDe
import com.suscripciones.calendario.patrimonio.siguienteDe
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Escribir
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.NUMERO
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.anchoDe
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.llevaA
import kotlin.math.abs

/** Cuánto se aparta de lo que se quiere, en puntos de porcentaje. */
internal fun textoDesvio(puntos: Double): String =
    if (abs(puntos) < .05) "justo lo que quieres" else "${tanto(abs(puntos) / 100, 1, signo = false).removeSuffix("\u00a0%")} puntos de ${if (puntos > 0) "más" else "menos"}"

internal fun textoSuma(suma: Int): String = "Suman $suma\u00a0%" + when {
    suma < 100 -> ": falta un ${100 - suma}\u00a0% por repartir."
    suma > 100 -> ": sobra un ${suma - 100}\u00a0%. Baja alguno para poder guardar."
    else -> "."
}

/** Una frase con lo que toca ahora. */
internal fun estadoDelReparto(o: RepartoObjetivo): String = when {
    o.suma != 100 -> "Tus porcentajes suman ${o.suma}\u00a0%. Tienen que sumar 100 para saber dónde meter dinero."
    o.sinPrecio.isNotEmpty() -> "Falta el precio de ${o.sinPrecio.first().nombre} para saber dónde meter dinero."
    o.total <= 0 -> "Cuando tengas algo invertido verás cuánto se desvía."
    o.cuadrado -> "Ahora mismo está como querías."
    else -> siguienteDe(o)?.let { "Lo próximo que metas, mejor a ${it.activo.nombre} para acercarte." } ?: "Ahora mismo está como querías."
}

/** En el resumen: lo que pesa cada una frente a lo que se quiere. */
@Composable
internal fun TarjetaObjetivo(r: Resumen, m: Mesa) {
    val quiere = remember(m.patrimonio) { porcentajesDe(m.patrimonio) }
    val abrir = { m.abrir(HojaPatrimonio.Objetivo) }
    // con una sola inversión no hay nada que repartir
    if (quiere.isEmpty()) { if (r.abiertas.size > 1) Ir("barras", "Reparto que quieres", "Di cuánto quieres en cada inversión", abrir); return }
    val o = remember(r, quiere) { repartoObjetivo(r, quiere) }
    val suyas = o.filas.filter { it.objetivo != null }.sortedByDescending { it.objetivo }
    val resto = o.filas.filter { it.objetivo == null }.sumOf { it.peso ?: 0.0 }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Titulo("Tu reparto")
        for (d in suyas) key(d.activo.id) { Barra(d) }
        if (resto > 0) Suave("Sin porcentaje: ${peso(resto)}", tamano = 14.sp, cifras = true)
        Ir("barras", "Dónde meter dinero", estadoDelReparto(o), abrir)
    }
}

/** Lo que pesa, como barra, y lo que se quiere, como marca. */
@Composable
private fun Barra(d: Desvio) = Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, Arrangement.spacedBy(5.dp)) {
    val color = LocalPaleta.current; val tiene = (d.peso ?: 0.0).toFloat().coerceIn(0f, 1f); val quiere = (d.objetivo ?: 0) / 100f
    Column {
        Texto(d.activo.nombre, tamano = 14.sp, peso = 600, lineas = 2, alto = 1.3f)
        Suave("${d.peso?.let { "Ahora ${peso(it)}" } ?: "Sin precio"} · quieres ${d.objetivo}\u00a0%", tamano = 14.sp, cifras = true)
    }
    Box(Modifier.fillMaxWidth().height(14.dp).drawBehind {
        val alto = 8.dp.toPx(); val arriba = (size.height - alto) / 2; val redondo = CornerRadius(alto / 2)
        drawRoundRect(color.superficie, Offset(0f, arriba), Size(size.width, alto), redondo)
        if (tiene > 0) drawRoundRect(color.marcador, Offset(0f, arriba), Size(maxOf(size.width * tiene, alto), alto), redondo)
        val marca = 3.dp.toPx()
        drawRect(color.texto, Offset((size.width * quiere - marca / 2).coerceIn(0f, size.width - marca), 0f), Size(marca, size.height))
    })
}

/** Poner los porcentajes y ver cómo repartir el próximo dinero. */
@Composable
internal fun HojaObjetivo(m: Mesa) {
    val r = remember(m.patrimonio, m.mercado, m.cambios, m.hoy) { resumenDe(m.patrimonio, m.mercado, m.cambios, m.hoy) }
    val guardados = remember(m.patrimonio) { porcentajesDe(m.patrimonio) }
    var escritos by rememberSaveable { mutableStateOf(HashMap(porcentajesDe(m.patrimonio).mapValues { it.value.toString() })) }
    var dinero by rememberSaveable { mutableStateOf("") }
    // con el reparto ya puesto, lo que se viene a mirar es dónde meter; si no, primero se pone
    val primeroDinero = rememberSaveable { porcentajesDe(m.patrimonio).values.sum() == 100 }
    val porcentajes = escritos.mapNotNull { (id, t) -> leerPorcentaje(t)?.let { id to it } }.toMap()
    val mal = escritos.values.any { it.isNotBlank() && leerPorcentaje(it) == null }
    val o = repartoObjetivo(r, porcentajes)
    val filas = remember(r, guardados) { repartoObjetivo(r, guardados).filas }

    Suave("Di cuánto quieres que pese cada inversión en todo lo que tienes invertido. El dinero de los bancos no cuenta.", tamano = 15.sp)
    val meter = @Composable { DondeMeter(o, dinero, m.tapado) { dinero = it } }
    if (primeroDinero) meter()
    Column {
        Titulo("Tu reparto", Modifier.padding(bottom = 4.dp))
        for (f in filas) key(f.activo.id) {
            val ahora = o.filas.find { it.activo.id == f.activo.id }
            Porcentaje(f, ahora, escritos[f.activo.id].orEmpty()) { t -> escritos = HashMap(escritos).apply { put(f.activo.id, t) } }
        }
        Texto(textoSuma(o.suma), Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, 15.sp, if (o.suma > 100) LocalPaleta.current.mal else LocalPaleta.current.texto, 600, cifras = true)
        if (mal) Fallo("Los porcentajes son números enteros de 0 a 100.")
        if (o.suma == 100 && o.filas.any { it.objetivo == null && (it.peso ?: 0.0) > 0 }) Suave("Las que dejas sin porcentaje cuentan como 0\u00a0%: no se les mete dinero.", Modifier.padding(top = 4.dp), 14.sp)
    }
    if (!primeroDinero) meter()
    Principal("Guardar reparto", Modifier.fillMaxWidth(), puede = !mal && o.suma <= 100 && (porcentajes.isNotEmpty() || guardados.isNotEmpty())) {
        m.guardar { ponerObjetivos(it, porcentajes) }; m.cerrar()
    }
    if (guardados.isNotEmpty()) {
        var seguro by remember { mutableStateOf(false) }
        if (seguro) Confirmar("Se borrarán los porcentajes de todas tus inversiones.", "Quitar", alNo = { seguro = false }) { m.guardar { ponerObjetivos(it, emptyMap()) }; m.cerrar() }
        else Peligro("Quitar el reparto") { seguro = true }
    }
    Suave("Es una cuenta hecha con tus porcentajes, no un consejo de inversión. No tiene en cuenta comisiones ni impuestos.", tamano = 14.sp)
}

/** Una inversión con su casilla. */
@Composable
private fun Porcentaje(f: Desvio, ahora: Desvio?, escrito: String, alCambiar: (String) -> Unit) = Column {
    val foco = remember { FocusRequester() }; val color = LocalPaleta.current
    val estilo = estiloDe(18.sp, peso = 600, alinear = TextAlign.End, cifras = true)
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Texto(f.activo.nombre, peso = 600, lineas = 3, alto = 1.3f)
            val peso = f.peso
            Suave(if (peso == null) "Sin precio" else "Ahora ${peso(peso)}" + (ahora?.puntos?.let { ", ${textoDesvio(it)}" } ?: ""), tamano = 14.sp, cifras = true)
        }
        Row(Modifier.llevaA(foco).clip(CONTROL).background(color.superficie).heightIn(min = 48.dp).padding(horizontal = 12.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            Escribir(escrito, "Porcentaje que quieres de ${f.activo.nombre}", Modifier.focusRequester(foco).width(anchoDe("100", estilo)), "—", estilo, NUMERO, 3, marcarTodo = true, vale = Char::isDigit, alCambiar = alCambiar)
            Texto("%", tamano = 16.sp)
        }
    }
    Raya()
}

/** Cuánto se va a meter y a qué inversiones, para acercarse al reparto sin vender. */
@Composable
private fun DondeMeter(o: RepartoObjetivo, escrito: String, tapado: Boolean, alCambiar: (String) -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
    Titulo("¿Cuánto vas a meter?")
    if (!o.sirve) {
        Suave(if (o.sinPrecio.isNotEmpty()) "Falta el precio de ${o.sinPrecio.first().nombre}: ponlo para saber dónde meter dinero." else "Cuando tus porcentajes sumen 100 verás aquí dónde meterlo.", tamano = 15.sp)
        return@Column
    }
    val cuanto = remember(escrito) { leerImporte(escrito) }; val mal = escrito.isNotBlank() && cuanto == null
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        ImporteGrande(escrito, "Dinero que vas a meter, en euros", mal, alCambiar) { Signo("€") }
        if (mal) Fallo("Escribe una cantidad, por ejemplo 300")
    }
    val aportes = remember(o, cuanto) { cuanto?.let { dondeMeter(o, it) }.orEmpty() }
    if (aportes.isEmpty()) Suave(estadoDelReparto(o), tamano = 15.sp)
    else Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        for (a in aportes.sortedByDescending { it.meter }) key(a.activo.id) {
            val quiere = o.filas.first { it.activo.id == a.activo.id }.objetivo
            Dato(a.activo.nombre, euros(a.meter, tapado), "Quedaría en ${peso(a.peso)} · quieres $quiere\u00a0%")
        }
        Suave("Sin vender nada: primero a lo que más le falta.", Modifier.padding(top = 8.dp), 14.sp)
    }
}
