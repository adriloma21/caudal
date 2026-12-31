package com.suscripciones.calendario.pantallas.patrimonio

import com.suscripciones.calendario.ui.hito
import com.suscripciones.calendario.patrimonio.enCentimos
import com.suscripciones.calendario.patrimonio.porLugar
import com.suscripciones.calendario.patrimonio.nombreDe
import com.suscripciones.calendario.patrimonio.claseDe
import com.suscripciones.calendario.patrimonio.esElImportePedido
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.precioQueNoCuadra
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Fuente
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Movimiento
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.Plazo
import com.suscripciones.calendario.patrimonio.cambioEnPlazo
import com.suscripciones.calendario.patrimonio.Posicion
import com.suscripciones.calendario.patrimonio.Venta
import com.suscripciones.calendario.patrimonio.clave
import com.suscripciones.calendario.patrimonio.evolucion
import com.suscripciones.calendario.patrimonio.otroLado
import com.suscripciones.calendario.patrimonio.posicionDe
import com.suscripciones.calendario.patrimonio.dividendos
import com.suscripciones.calendario.patrimonio.gananciaConDividendos
import com.suscripciones.calendario.patrimonio.rentabilidadConDividendos
import com.suscripciones.calendario.patrimonio.textoCantidad
import com.suscripciones.calendario.patrimonio.textoPrecio
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Medida
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.asomar
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.viajar
import kotlin.math.max
import kotlin.math.min

/** La ficha de una inversión. Va dentro de un Pliego de `colorDe(a)`. */
@Composable
fun DetalleInversion(a: Activo, m: Mesa) {
    val color = LocalPaleta.current; val fondo = colorDe(a); val tinta = tintaSobre(fondo)
    val p = remember(a, m.mercado, m.cambios, m.hoy) { posicionDe(a, m.mercado, m.cambios, m.hoy) }
    Portada(p, m, fondo, tinta)
    Box(Modifier.fillMaxWidth().asomar().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(20.dp), Arrangement.spacedBy(28.dp)) {
            val botones = @Composable { cada: Modifier ->
                Hacer("mas", "Comprar", cada) { m.apuntarEn(a, Movimiento.COMPRA) }
                if (a.clase == Clase.CRIPTO) Hacer("regalo", "Regalo", cada) { m.apuntarEn(a, Movimiento.REGALO) }
                if (!p.cerrada) { Hacer("moneda", "Vender", cada) { m.apuntarEn(a, Movimiento.VENTA) }; Hacer("editar", "Poner precio", cada) { m.abrir(HojaPatrimonio.Precio(a.id)) } }
            }
            if (letraGrande()) Column(Modifier.fillMaxWidth().hito("inversion"), Arrangement.spacedBy(8.dp)) { botones(Modifier.fillMaxWidth()) }
            else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).hito("inversion"), Arrangement.spacedBy(8.dp)) { botones(Modifier.weight(1f).fillMaxHeight()) }
            if (!p.cerrada) {
                var plazo by rememberSaveable(a.id) { mutableStateOf(Plazo.ANO) }
                val dias = remember(a, m.mercado, m.cambios, m.hoy, plazo) { evolucion(Patrimonio(listOf(a)), m.mercado, m.cambios, m.hoy, plazo, a.id) }
                val cambio = remember(a, dias, plazo) { cambioEnPlazo(Patrimonio(listOf(a)), m.mercado, m.cambios, m.hoy, plazo, dias) }
                Column { Titulo("Evolución", Modifier.padding(bottom = 8.dp)); Grafica(dias, plazo, m.tapado, lineaDe(fondo, color.fondo, color.texto), cambio) { plazo = it } }
            }
            Datos(p, m)
            SeccionPlan(a, m)
            SeccionSimular(p, m)
            SeccionDividendos(a, m)
            if (a.clase == Clase.CRIPTO) { Lugares(p, m); SeccionMudanzas(a, m) }
            Historial(a, m)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                a.nota?.let { Suave(it, tamano = 14.sp) }
                listOfNotNull(a.isin?.let { "ISIN $it" }, a.clave?.let { "Precio de ${if (it.fuente == Fuente.YAHOO) "Yahoo Finance" else "CoinGecko"} (${it.codigo})" }).takeIf { it.isNotEmpty() }?.let { Suave(it.joinToString("\n")) }
            }
            var seguro by remember(a.id) { mutableStateOf(false) }
            if (seguro) Confirmar("Se borrará ${a.nombre} con todo lo que has apuntado en ella.${if (a.operaciones.any { otroLado(m.patrimonio, a, it) != null }) " Los traspasos con otros fondos se quedan en ellos, con su fecha y su coste." else ""} No se puede deshacer.", "Eliminar", alNo = { seguro = false }) { m.borrar(a); m.cerrar() }
            else Peligro("Eliminar") { seguro = true }
        }
    }
}

@Composable
private fun Portada(p: Posicion, m: Mesa, fondo: Color, tinta: Color) {
    val a = p.activo; val nombre = remember { Medida() }; val precio = remember { Medida() }; val valor = p.valor
    // por delante del resto: al abrirse desde abajo, la sigla cruza la pantalla
    Box(Modifier.zIndex(1f).fillMaxWidth().background(fondo).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp)) {
            Box(Modifier.asomar().offset(x = (-12).dp).tocable(alTocar = m::cerrar).size(48.dp).semantics { contentDescription = "Volver" }, Alignment.Center) { Icono("volver", tinta, lado = 26.dp, grosor = 2.25f) }
            Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Sello(remember(a) { logoDe(a)?.dibujado }, remember(a.sigla, a.nombre) { selloDe(a.sigla, a.nombre) }, 42.dp, tinta, Modifier.viajar("logo"))
                Texto(a.nombre, Modifier.weight(1f).viajar("nombre", nombre).semantics { heading() }, 24.sp, tinta, peso = 700, familia = Ancha, lineas = 5, alto = 1.15f, juntar = -.02f, alMedir = nombre.alMedir)
            }
            val traspasada = p.cerrada && soloTraspasada(a)
            val vendida = p.realizado + p.dividendos
            val grande = when { traspasada -> "Traspasado"; p.cerrada -> eurosConSigno(vendida, m.tapado); valor == null -> "Sin precio"; else -> euros(valor, m.tapado) }
            BasicText(
                grande, Modifier.padding(top = 16.dp, bottom = 4.dp).viajar("precio", precio), estiloDe(60.sp, tinta, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.04f), precio.alMedir,
                maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased((18 / LocalDensity.current.fontScale.coerceAtLeast(1f)).sp, 60.sp, 1.sp),
            )
            Column(Modifier.asomar(tarde = true), Arrangement.spacedBy(2.dp)) {
                if (p.cerrada) Texto(if (a.operaciones.isEmpty()) "Sin compras apuntadas" else if (traspasada) "Su fecha y su coste siguen en el fondo al que fue." else if (vendida < 0) "Es lo que perdiste. Ya no te queda nada." else "Es lo que ganaste. Ya no te queda nada.", tamano = 17.sp, color = tinta, alto = 1.35f)
                else if (valor == null) Texto(if (m.actualizando && a.clave != null) "Buscando su precio…" else "Ponlo tú para saber cuánto vale.", tamano = 17.sp, color = tinta, alto = 1.35f)
                else {
                    Variacion(p.gananciaConDividendos, p.rentabilidadConDividendos, m.tapado, cuando = "en total", tamano = 17.sp, tinta = tinta)
                    p.hoy?.let { Variacion(it, parteDeHoy(valor, it), m.tapado, cuando = if (p.precio?.dia == m.hoy) "hoy" else "el último día", tamano = 15.sp, peso = 500, tinta = tinta) }
                }
            }
        }
    }
}

@Composable
private fun Hacer(icono: String, texto: String, modifier: Modifier, alTocar: () -> Unit) = LocalPaleta.current.let { color ->
    Column(modifier.tocable(alTocar = alTocar).clip(CONTROL).background(color.superficie).heightIn(min = 68.dp).padding(4.dp), Arrangement.spacedBy(5.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Icono(icono, color.texto, grosor = 1.75f); Texto(texto, tamano = 14.sp, peso = 600, alinear = TextAlign.Center, alto = 1.2f)
    }
}

@Composable
private fun Datos(p: Posicion, m: Mesa) = Column {
    Titulo("Cómo va", Modifier.padding(bottom = 4.dp))
    val regalado = p.activo.operaciones.filter { it.tipo == Movimiento.REGALO }.sumOf(::totalDe)
    if (!p.cerrada) {
        Dato("Tienes", cantidadDe(p.cantidad, m.tapado)); Dato("Has puesto", euros(p.puesto, m.tapado))
        if (regalado > 0) Dato("Te han regalado", euros(regalado, m.tapado), "Valor al llegar: cuenta como ganancia")
        p.medio?.takeIf { it.signum() > 0 }?.let { Dato("Precio medio", precioDe(it, m.tapado), if (regalado > 0) "Con la comisión, y los regalos a coste cero" else "Con la comisión de compra") }
        p.precio?.let { Dato("Precio actual", precioDe(it.precio, m.tapado), textoDelPrecio(it, m.hoy)) }
    }
    if (p.realizado != 0L || p.activo.operaciones.any { it.tipo == Movimiento.VENTA }) Dato(if (p.realizado < 0) "Perdido al vender" else "Ganado al vender", eurosConSigno(p.realizado, m.tapado))
    if (p.comisiones > 0) Dato("Comisiones", euros(p.comisiones, m.tapado))
    p.alAno?.let { Dato("Al año", tanto(it), "Según cuándo entró y salió el dinero") }
    p.primera?.let { Dato(if (regalado > 0) "Desde" else "Primera compra", fechaCompleta(it)) }
}

/** Cuántas hay en cada exchange o wallet. */
@Composable
private fun Lugares(p: Posicion, m: Mesa) {
    val r = remember(p.activo) { porLugar(p.activo) }; val precio = p.precio
    if (p.cerrada || p.activo.mudanzas.isEmpty() && p.activo.operaciones.none { it.lugar != null }) return
    Column {
        Titulo("Dónde están", Modifier.padding(bottom = 4.dp))
        for ((lugar, cuantas) in r.partes) Dato(lugar?.let(::nombreDe) ?: "Sin indicar", if (precio == null) cantidadDe(cuantas, m.tapado) else euros(enCentimos(cuantas * precio.precio), m.tapado), listOfNotNull(lugar?.let(::claseDe)?.nombre, precio?.let { cantidadDe(cuantas, m.tapado) }).joinToString(" · ").ifEmpty { null })
        if (r.descuadra) Suave("No cuadra: de algún sitio vendiste o moviste más de lo que tienes apuntado en él. Revisa dónde está cada una.", Modifier.padding(top = 8.dp), 14.sp)
    }
}

@Composable
private fun Historial(a: Activo, m: Mesa) = Column {
    val color = LocalPaleta.current; val lista = remember(a.operaciones) { a.operaciones.sortedByDescending { it.dia } }
    // las acciones se dividen y Yahoo rehace los precios de antes: una compra antigua bien apuntada parecería mal
    val serie = a.clave?.takeIf { a.clase != Clase.ACCION }?.let { m.mercado.series[it] }; val raras = remember(a.operaciones, serie) { a.operaciones.filter { it.tipo != Movimiento.SALIDA && precioQueNoCuadra(it, serie) != null }.map { it.id }.toSet() }
    val pedidas = remember(a.operaciones, serie) { a.operaciones.filter { esElImportePedido(it, a.clase, serie) }.map { it.id }.toSet() }
    var aBorrar by remember(a.id) { mutableStateOf<String?>(null) }; var fallo by remember(a.id) { mutableStateOf<String?>(null) }
    Titulo(tituloDelHistorial(a.operaciones)); Suave(if (lista.isEmpty()) "Todavía no hay ninguna." else "Toca una para corregirla.", Modifier.padding(bottom = 4.dp), 14.sp)
    for (o in lista) key(o.id) {
        val esta = when (o.tipo) { Movimiento.COMPRA -> "la compra"; Movimiento.REGALO -> "el regalo"; Movimiento.VENTA -> "la venta"; else -> "el traspaso" }; val traspaso = o.tipo == Movimiento.ENTRADA || o.tipo == Movimiento.SALIDA
        val otro = remember(m.patrimonio, a, o) { otroLado(m.patrimonio, a, o) }; val suya = otro?.operaciones?.find { it.id == o.id }
        // un traspaso se corrige en el fondo al que llegó; si aquel ya no está, solo se puede borrar
        val corregir: (() -> Unit)? = if (o.tipo != Movimiento.SALIDA) ({ m.apuntarEn(a, o.tipo, o) }) else if (otro != null && suya != null) ({ m.apuntarEn(otro, suya.tipo, suya) }) else null
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).then(if (corregir != null) Modifier.tocable("Corregir", alTocar = corregir) else Modifier).heightIn(min = 64.dp).padding(vertical = 10.dp), Arrangement.Center) {
                Texto(if (traspaso) queEs(o, otro?.nombre) else "${queEs(o, null)} de ${euros(totalDe(o), m.tapado)}", peso = 600, cifras = true, alto = 1.3f)
                Suave(fechaCompleta(o.dia), tamano = 14.sp)
                o.lugar?.let { Suave("${if (o.tipo == Movimiento.VENTA) "Desde" else "En"} ${nombreDe(it)}", tamano = 14.sp) }
                Suave(if (m.tapado) TAPADO else "${textoCantidad(o.cantidad)} a ${textoPrecio(o.visto)}" + if (o.comision > 0) ", comisión ${euros(o.comision)}" else "", tamano = 14.sp, cifras = true)
                if (traspaso) Suave("Por ${euros(totalDe(o), m.tapado)}", tamano = 14.sp, cifras = true)
                if (o.origen.isNotEmpty()) Suave("Costó ${euros(costeDe(o), m.tapado)}, desde el ${fechaCompleta(o.origen.minOf { it.dia })}", tamano = 14.sp, cifras = true)
                if (o.id in raras) Texto("Revísala: no cuadra con lo que valía ese día", tamano = 14.sp, color = color.mal)
                else if (o.id in pedidas) Texto("Revísala: pon el importe neto de la orden", tamano = 14.sp, color = color.mal)
            }
            Box(Modifier.tocable { fallo = null; aBorrar = o.id }.size(48.dp).semantics { contentDescription = "Borrar $esta del ${fechaCompleta(o.dia)}" }, Alignment.Center) { Icono("borrar", color.textoSuave, lado = 19.dp) }
        }
        if (aBorrar == o.id) Column(Modifier.padding(bottom = 12.dp)) {
            Confirmar(if (traspaso) "¿Borrar este traspaso?${if (otro != null) " Se quitará también de ${otro.nombre}." else ""}" else if (o.tipo == Movimiento.REGALO) "¿Borrar este regalo?" else if (o.tipo == Movimiento.COMPRA) "¿Borrar esta compra?" else "¿Borrar esta venta?", "Borrar", alNo = { aBorrar = null; fallo = null }) { if (m.borrar(a, o)) aBorrar = null else fallo = "No se puede: habrías vendido más de lo que tenías. Borra antes ${if (traspaso) "lo que salió después" else if (a.mudanzas.isEmpty()) "la venta" else "la venta o el cambio de sitio"}." }
            Fallo(fallo)
        }
        Raya()
    }
}
