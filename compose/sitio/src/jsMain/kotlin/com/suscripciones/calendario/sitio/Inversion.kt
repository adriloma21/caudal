package com.suscripciones.calendario.sitio

import com.suscripciones.calendario.ui.Confirmar
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.patrimonio.dividendos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.ModeloPatrimonio
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.pantallas.patrimonio.TAPADO
import com.suscripciones.calendario.pantallas.patrimonio.cantidadDe
import com.suscripciones.calendario.pantallas.patrimonio.colorNumero
import com.suscripciones.calendario.pantallas.patrimonio.comoSeLlama
import com.suscripciones.calendario.pantallas.patrimonio.costeDe
import com.suscripciones.calendario.pantallas.patrimonio.euros
import com.suscripciones.calendario.pantallas.patrimonio.eurosConSigno
import com.suscripciones.calendario.pantallas.patrimonio.logoDe
import com.suscripciones.calendario.pantallas.patrimonio.parteDeHoy
import com.suscripciones.calendario.pantallas.patrimonio.precioDe
import com.suscripciones.calendario.pantallas.patrimonio.queEs
import com.suscripciones.calendario.pantallas.patrimonio.selloDe
import com.suscripciones.calendario.pantallas.patrimonio.soloTraspasada
import com.suscripciones.calendario.pantallas.patrimonio.tanto
import com.suscripciones.calendario.pantallas.patrimonio.textoDelPrecio
import com.suscripciones.calendario.pantallas.patrimonio.tituloDelHistorial
import com.suscripciones.calendario.pantallas.patrimonio.totalDe
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.Fuente
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Movimiento
import com.suscripciones.calendario.patrimonio.Operacion
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.Posicion
import com.suscripciones.calendario.patrimonio.aportacionPendiente
import com.suscripciones.calendario.patrimonio.cambioEnPlazo
import com.suscripciones.calendario.patrimonio.claseDe
import com.suscripciones.calendario.patrimonio.clave
import com.suscripciones.calendario.patrimonio.dividendosEsteAno
import com.suscripciones.calendario.patrimonio.enCentimos
import com.suscripciones.calendario.patrimonio.esElImportePedido
import com.suscripciones.calendario.patrimonio.evolucion
import com.suscripciones.calendario.patrimonio.ganadoEsteAno
import com.suscripciones.calendario.patrimonio.gananciaConDividendos
import com.suscripciones.calendario.patrimonio.irpfDeLaVenta
import com.suscripciones.calendario.patrimonio.nombreDe
import com.suscripciones.calendario.patrimonio.otroLado
import com.suscripciones.calendario.patrimonio.porLugar
import com.suscripciones.calendario.patrimonio.posicionDe
import com.suscripciones.calendario.patrimonio.precioQueNoCuadra
import com.suscripciones.calendario.patrimonio.proximaAportacion
import com.suscripciones.calendario.patrimonio.rentabilidadConDividendos
import com.suscripciones.calendario.patrimonio.simularVenta
import com.suscripciones.calendario.patrimonio.sinMudanza
import com.suscripciones.calendario.patrimonio.textoCantidad
import com.suscripciones.calendario.patrimonio.textoPrecio
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** La ficha de una inversión. */
@Composable
fun FichaInversion(p: ModeloPatrimonio, a: Activo) {
    val pos = remember(a, p.mercado, p.cambios, p.hoy) { posicionDe(a, p.mercado, p.cambios, p.hoy) }
    Portada(p, pos)
    Div({ classes("ficha-cuerpo") }) {
        MediaFicha {
            Div({ classes("acciones") }) {
                Hacer("mas", "Comprar") { p.apuntarEn(a, Movimiento.COMPRA) }
                if (a.clase == Clase.CRIPTO) Hacer("regalo", "Regalo") { p.apuntarEn(a, Movimiento.REGALO) }
                if (!pos.cerrada) { Hacer("moneda", "Vender") { p.apuntarEn(a, Movimiento.VENTA) }; Hacer("editar", "Poner precio") { p.abrir(HojaPatrimonio.Precio(a.id)) } }
            }
            if (!pos.cerrada) {
                var plazo by remember(a.id) { mutableStateOf(com.suscripciones.calendario.patrimonio.Plazo.ANO) }
                val dias = remember(a, p.mercado, p.cambios, p.hoy, plazo) { evolucion(Patrimonio(listOf(a)), p.mercado, p.cambios, p.hoy, plazo, a.id) }
                val cambio = remember(a, dias, plazo) { cambioEnPlazo(Patrimonio(listOf(a)), p.mercado, p.cambios, p.hoy, plazo, dias) }
                Div({ classes("bloque") }) { H3 { Text("Evolución") }; GraficaInversiones(dias, plazo, p.tapado, cambio, 150) { plazo = it } }
            }
            ComoVa(p, pos)
            SeccionPlan(p, a)
            SeccionSimular(p, pos)
        }
        MediaFicha {
            SeccionDividendos(p, a)
            if (a.clase == Clase.CRIPTO) { Lugares(p, pos); SeccionMudanzas(p, a) }
            Historial(p, a)
            Div({ classes("bloque") }) {
                a.nota?.let { Div({ classes("suave", "menor") }) { Text(it) } }
                a.isin?.let { Div({ classes("suave", "menor") }) { Text("ISIN $it") } }
                a.clave?.let { Div({ classes("suave", "menor") }) { Text("Precio de ${if (it.fuente == Fuente.YAHOO) "Yahoo Finance" else "CoinGecko"} (${it.codigo})") } }
            }
            val conTraspasos = if (a.operaciones.any { otroLado(p.patrimonio, a, it) != null }) " Los traspasos con otros fondos se quedan en ellos, con su fecha y su coste." else ""
            Borrable("Eliminar", "Se borrará ${a.nombre} con todo lo que has apuntado en ella.$conTraspasos No se puede deshacer.") { p.borrar(a) }
        }
    }
}

@Composable
private fun Portada(p: ModeloPatrimonio, pos: Posicion) {
    val a = pos.activo; val tono = tonoDe(colorNumero(a)); val valor = pos.valor
    Div({ classes("ficha-cabeza"); style { property("background", tono.fondo); property("color", tono.tinta) } }) {
        Div({ classes("fila", "entre") }) {
            Span({ classes("fila", "titulo-ficha") }) { Sello(logoDe(a), selloDe(a.sigla, a.nombre), 38); H2 { Text(a.nombre) } }
            Boton("icono-boton", "Cerrar", p::cerrar) { Icono("cerrar", 20, 2.25) }
        }
        val traspasada = pos.cerrada && soloTraspasada(a)
        val vendida = pos.realizado + pos.dividendos
        val grande = when { traspasada -> "Traspasado"; pos.cerrada -> eurosConSigno(vendida, p.tapado); valor == null -> "Sin precio"; else -> euros(valor, p.tapado) }
        Div({ classes("precio-ficha") }) { Span({ classes("cifra") }) { Text(grande) } }
        Div({ classes("portada-nota") }) {
            if (pos.cerrada) Text(if (a.operaciones.isEmpty()) "Sin compras apuntadas" else if (traspasada) "Su fecha y su coste siguen en el fondo al que fue." else if (vendida < 0) "Es lo que perdiste. Ya no te queda nada." else "Es lo que ganaste. Ya no te queda nada.")
            else if (valor == null) Text(if (p.actualizando && a.clave != null) "Buscando su precio…" else "Ponlo tú para saber cuánto vale.")
            else {
                Div { Variacion(pos.gananciaConDividendos, pos.rentabilidadConDividendos, p.tapado, "en total") }
                pos.hoy?.let { Div { Variacion(it, parteDeHoy(valor, it), p.tapado, if (pos.precio?.dia == p.hoy) "hoy" else "el último día", "menor") } }
            }
        }
    }
}

@Composable
private fun Hacer(icono: String, texto: String, alTocar: () -> Unit) = Boton("accion", alTocar = alTocar) { Icono(icono, 18); Span { Text(texto) } }

@Composable
private fun ComoVa(p: ModeloPatrimonio, pos: Posicion) = Div({ classes("bloque") }) {
    H3 { Text("Cómo va") }
    val regalado = pos.activo.operaciones.filter { it.tipo == Movimiento.REGALO }.sumOf(::totalDe)
    if (!pos.cerrada) {
        Dato("Tienes", cantidadDe(pos.cantidad, p.tapado)); Dato("Has puesto", euros(pos.puesto, p.tapado))
        if (regalado > 0) Dato("Te han regalado", euros(regalado, p.tapado), "Valor al llegar: cuenta como ganancia")
        pos.medio?.takeIf { it.signum() > 0 }?.let { Dato("Precio medio", precioDe(it, p.tapado), if (regalado > 0) "Con la comisión, y los regalos a coste cero" else "Con la comisión de compra") }
        pos.precio?.let { Dato("Precio actual", precioDe(it.precio, p.tapado), textoDelPrecio(it, p.hoy)) }
    }
    if (pos.realizado != 0L || pos.activo.operaciones.any { it.tipo == Movimiento.VENTA }) Dato(if (pos.realizado < 0) "Perdido al vender" else "Ganado al vender", eurosConSigno(pos.realizado, p.tapado))
    if (pos.comisiones > 0) Dato("Comisiones", euros(pos.comisiones, p.tapado))
    pos.alAno?.let { Dato("Al año", tanto(it), "Según cuándo entró y salió el dinero") }
    pos.primera?.let { Dato(if (regalado > 0) "Desde" else "Primera compra", fechaCompleta(it)) }
}

@Composable
private fun SeccionPlan(p: ModeloPatrimonio, a: Activo) {
    val plan = a.plan
    Div({ classes("bloque") }) {
        if (plan == null) Ir("calendario", "Aportación cada mes", "Que te avise el día que toca comprar") { p.abrir(HojaPatrimonio.Plan(a.id)) }
        else {
            val pendiente = aportacionPendiente(a, p.hoy)
            H3 { Text("Aportación cada mes") }
            Dato("Cada mes", euros(plan.euros, p.tapado), "El día ${plan.diaDelMes}")
            if (pendiente != null) Dato("Sin apuntar", fechaCompleta(pendiente))
            else Dato("La próxima", fechaCompleta(proximaAportacion(plan, p.hoy)))
            Div({ classes("fila", "botones") }) {
                if (pendiente != null) Boton(alTocar = { apuntarAportacion(p, a, plan, pendiente) }) { Text("Apuntar compra") }
                Boton(alTocar = { p.abrir(HojaPatrimonio.Plan(a.id)) }) { Text("Cambiar aviso") }
            }
        }
    }
}

/** El resumen de venderlo todo, que lleva a la cuenta entera. */
@Composable
private fun SeccionSimular(p: ModeloPatrimonio, pos: Posicion) {
    if (pos.cerrada) return
    val detalle = remember(pos, p.patrimonio, p.hoy, p.tapado) {
        val v = pos.precio?.let { simularVenta(pos.activo, pos.cantidad, it.precio, p.hoy) }
        if (v == null || p.tapado) "Cuánto ganarías y qué pagarías de IRPF"
        else {
            val irpf = irpfDeLaVenta(v.ganancia, ganadoEsteAno(p.patrimonio, p.hoy), dividendosEsteAno(p.patrimonio, p.hoy))
            (if (v.ganancia < 0) "Perderías ${euros(-v.ganancia)}" else "Ganarías ${euros(v.ganancia)}") +
                (if (irpf > 0) ", con unos ${euros(irpf)} de IRPF" else if (irpf < 0) " y ahorrarías ${euros(-irpf)} de IRPF" else ", sin IRPF")
        }
    }
    Ir("moneda", "Si vendes hoy", detalle) { p.abrir(HojaPatrimonio.Simular(pos.activo.id)) }
}

private const val A_LA_VISTA = 4

@Composable
private fun SeccionDividendos(p: ModeloPatrimonio, a: Activo) {
    // una cripto no paga dividendos: lo que regalan se apunta como regalo
    if (a.dividendos.isEmpty() && (a.clase == Clase.CRIPTO || a.operaciones.isEmpty())) return
    val lista = a.dividendos.sortedByDescending { it.dia }
    var todos by remember(a.id) { mutableStateOf(false) }
    Div({ classes("bloque") }) {
        H3 { Text("Dividendos") }
        if (lista.isEmpty()) Div({ classes("suave", "menor") }) { Text("Si te paga dividendos o intereses, apúntalos y contarán en la rentabilidad.") }
        else {
            val retenido = lista.sumOf { it.retencion }
            Dato("Has cobrado", euros(lista.sumOf { it.neto }, p.tapado), if (retenido > 0) "Además, ${euros(retenido, p.tapado)} de retención" else null)
            for (d in if (todos) lista else lista.take(A_LA_VISTA)) key(d.id) {
                Boton("linea", "Corregir el dividendo del ${fechaCompleta(d.dia)}", { p.abrir(HojaPatrimonio.Dividendo(a.id, d.id)) }) {
                    Span({ classes("linea-texto") }) {
                        Span({ classes("fuerte") }) { Text(fechaCompleta(d.dia)) }
                        Span({ classes("suave", "menor") }) { Text(euros(d.neto, p.tapado) + if (d.retencion > 0) ", retención ${euros(d.retencion, p.tapado)}" else "") }
                    }
                    Icono("seguir", 16)
                }
            }
            if (lista.size > A_LA_VISTA) Boton("enlace", alTocar = { todos = !todos }) { Text(if (todos) "Ver menos" else "Ver los ${lista.size}") }
            Div({ classes("suave", "menor") }) { Text("Ya cuentan en la ganancia en total y en «Al año».") }
        }
        Div({ classes("fila", "botones") }) {
            Boton(alTocar = { p.abrir(HojaPatrimonio.Dividendo(a.id)) }) { Text("Apuntar un dividendo") }
            if (lista.isNotEmpty()) Boton("enlace", alTocar = { p.abrir(HojaPatrimonio.Ventas) }) { Text("Ver dividendos por año") }
        }
    }
}

/** Cuántas hay en cada exchange o wallet. */
@Composable
private fun Lugares(p: ModeloPatrimonio, pos: Posicion) {
    val r = remember(pos.activo) { porLugar(pos.activo) }; val precio = pos.precio
    if (pos.cerrada || pos.activo.mudanzas.isEmpty() && pos.activo.operaciones.none { it.lugar != null }) return
    Div({ classes("bloque") }) {
        H3 { Text("Dónde están") }
        for ((lugar, cuantas) in r.partes) Dato(
            lugar?.let(::nombreDe) ?: "Sin indicar",
            if (precio == null) cantidadDe(cuantas, p.tapado) else euros(enCentimos(cuantas * precio.precio), p.tapado),
            listOfNotNull(lugar?.let(::claseDe)?.nombre, precio?.let { cantidadDe(cuantas, p.tapado) }).joinToString(" · ").ifEmpty { null },
        )
        if (r.descuadra) Div({ classes("suave", "menor") }) { Text("No cuadra: de algún sitio vendiste o moviste más de lo que tienes apuntado en él. Revisa dónde está cada una.") }
    }
}

@Composable
private fun SeccionMudanzas(p: ModeloPatrimonio, a: Activo) {
    val hay = remember(a) { porLugar(a).partes.isNotEmpty() }
    if (!hay && a.mudanzas.isEmpty()) return
    var aBorrar by remember(a.id) { mutableStateOf<String?>(null) }
    Div({ classes("bloque") }) {
        H3 { Text("Cambios de sitio") }
        if (a.mudanzas.isNotEmpty()) Div({ classes("suave", "menor") }) { Text("Toca uno para corregirlo.") }
        for (t in a.mudanzas.sortedByDescending { it.dia }) key(t.id) {
            Div({ classes("linea") }) {
                Boton("linea-texto", "Corregir el cambio de sitio del ${fechaCompleta(t.dia)}", { p.abrir(HojaPatrimonio.Mudanza(a.id, t.id)) }) {
                    Span({ classes("fuerte") }) { Text("De ${comoSeLlama(t.de)} a ${comoSeLlama(t.a)}") }
                    Span({ classes("suave", "menor") }) { Text(fechaCompleta(t.dia)) }
                    Span({ classes("suave", "menor") }) { Text(if (p.tapado) TAPADO else textoCantidad(t.cantidad) + if (t.comision.signum() > 0) ", comisión de red ${textoCantidad(t.comision)}" else "") }
                }
                Boton("icono-boton", "Borrar el cambio de sitio del ${fechaCompleta(t.dia)}", { aBorrar = t.id }) { Icono("borrar", 17) }
            }
            if (aBorrar == t.id) Confirmar("¿Borrar este cambio de sitio? Las criptos vuelven a donde estaban.", "Borrar", alNo = { aBorrar = null }) { p.guardar { x -> sinMudanza(x, a.id, t.id) }; aBorrar = null }
        }
        if (hay) Ir("renovar", "Mover de sitio", "De un exchange a tu wallet, o al revés") { p.abrir(HojaPatrimonio.Mudanza(a.id)) }
    }
}

@Composable
private fun Historial(p: ModeloPatrimonio, a: Activo) = Div({ classes("bloque") }) {
    val lista = remember(a.operaciones) { a.operaciones.sortedByDescending { it.dia } }
    // las acciones se dividen y Yahoo rehace los precios de antes: una compra antigua bien apuntada parecería mal
    val serie = a.clave?.takeIf { a.clase != Clase.ACCION }?.let { p.mercado.series[it] }
    val raras = remember(a.operaciones, serie) { a.operaciones.filter { it.tipo != Movimiento.SALIDA && precioQueNoCuadra(it, serie) != null }.map { it.id }.toSet() }
    val pedidas = remember(a.operaciones, serie) { a.operaciones.filter { esElImportePedido(it, a.clase, serie) }.map { it.id }.toSet() }
    var aBorrar by remember(a.id) { mutableStateOf<String?>(null) }; var fallo by remember(a.id) { mutableStateOf<String?>(null) }
    H3 { Text(tituloDelHistorial(a.operaciones)) }
    Div({ classes("suave", "menor") }) { Text(if (lista.isEmpty()) "Todavía no hay ninguna." else "Toca una para corregirla.") }
    for (o in lista) key(o.id) {
        val traspaso = o.tipo == Movimiento.ENTRADA || o.tipo == Movimiento.SALIDA
        val otro = otroLado(p.patrimonio, a, o); val suya = otro?.operaciones?.find { it.id == o.id }
        // un traspaso se corrige en el fondo al que llegó; si aquel ya no está, solo se puede borrar
        val corregir: (() -> Unit)? = if (o.tipo != Movimiento.SALIDA) ({ p.apuntarEn(a, o.tipo, o) }) else if (otro != null && suya != null) ({ p.apuntarEn(otro, suya.tipo, suya) }) else null
        val esta = when (o.tipo) { Movimiento.COMPRA -> "la compra"; Movimiento.REGALO -> "el regalo"; Movimiento.VENTA -> "la venta"; else -> "el traspaso" }
        Div({ classes("linea", "operacion") }) {
            Boton("linea-texto", "Corregir $esta del ${fechaCompleta(o.dia)}", { corregir?.invoke() }) { Renglones(p, o, if (traspaso) queEs(o, otro?.nombre) else "${queEs(o, null)} de ${euros(totalDe(o), p.tapado)}", traspaso, o.id in raras, o.id in pedidas) }
            Boton("icono-boton", "Borrar $esta del ${fechaCompleta(o.dia)}", { fallo = null; aBorrar = o.id }) { Icono("borrar", 17) }
        }
        if (aBorrar == o.id) {
            val pregunta = if (traspaso) "¿Borrar este traspaso?${if (otro != null) " Se quitará también de ${otro.nombre}." else ""}" else if (o.tipo == Movimiento.REGALO) "¿Borrar este regalo?" else if (o.tipo == Movimiento.COMPRA) "¿Borrar esta compra?" else "¿Borrar esta venta?"
            Confirmar(pregunta, "Borrar", alNo = { aBorrar = null }) {
                if (p.borrar(a, o)) aBorrar = null else fallo = "No se puede borrar: se habría vendido más de lo que se tenía."
            }
            Fallo(fallo)
        }
    }
}

@Composable
private fun Renglones(p: ModeloPatrimonio, o: Operacion, titulo: String, traspaso: Boolean, rara: Boolean, pedida: Boolean) {
    Span({ classes("fuerte") }) { Text(titulo) }
    val lineas = listOfNotNull(
        fechaCompleta(o.dia),
        o.lugar?.let { "${if (o.tipo == Movimiento.VENTA) "Desde" else "En"} ${nombreDe(it)}" },
        if (p.tapado) TAPADO else "${textoCantidad(o.cantidad)} a ${textoPrecio(o.visto)}" + if (o.comision > 0) ", comisión ${euros(o.comision)}" else "",
        if (traspaso) "Por ${euros(totalDe(o), p.tapado)}" else null,
        if (o.origen.isNotEmpty()) "Costó ${euros(costeDe(o), p.tapado)}, desde el ${fechaCompleta(o.origen.minOf { it.dia })}" else null,
    )
    for (l in lineas) Span({ classes("suave", "menor") }) { Text(l) }
    if (rara) Span({ classes("mal", "menor") }) { Text("Revísala: no cuadra con lo que valía ese día") }
    else if (pedida) Span({ classes("mal", "menor") }) { Text("Revísala: pon el importe neto de la orden") }
}
