package com.suscripciones.calendario.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.pantallas.patrimonio.*
import com.suscripciones.calendario.patrimonio.*
import com.suscripciones.calendario.ui.*

/* La ficha de una inversión. El móvil la pone en una columna y la web en dos. */

/** Lo que va en grande arriba. `nota`: lo que lo explica; null si debajo va cómo ha ido. */
class Portada(val grande: String, val nota: String?)
fun portadaDe(p: Posicion, m: Mesa): Portada {
    val a = p.activo; val valor = p.valor; val vendida = p.realizado + p.dividendos
    return when {
        p.cerrada && soloTraspasada(a) -> Portada("Traspasado", "Su fecha y su coste siguen en el fondo al que fue.")
        p.cerrada -> Portada(eurosConSigno(vendida, m.tapado), if (a.operaciones.isEmpty()) "Sin compras apuntadas" else if (vendida < 0) "Es lo que perdiste. Ya no te queda nada." else "Es lo que ganaste. Ya no te queda nada.")
        valor == null -> Portada("Sin precio", if (m.actualizando && a.clave != null) "Buscando su precio…" else "Ponlo tú para saber cuánto vale.")
        else -> Portada(euros(valor, m.tapado), null)
    }
}

class Accion(val icono: String, val nombre: String, val hacer: () -> Unit)
fun accionesDe(p: Posicion, m: Mesa): List<Accion> = listOfNotNull(
    Accion("mas", "Comprar") { m.apuntarEn(p.activo, Movimiento.COMPRA) },
    Accion("regalo", "Regalo") { m.apuntarEn(p.activo, Movimiento.REGALO) }.takeIf { p.activo.clase == Clase.CRIPTO },
    Accion("moneda", "Vender") { m.apuntarEn(p.activo, Movimiento.VENTA) }.takeUnless { p.cerrada },
    Accion("editar", "Poner precio") { m.abrir(HojaPatrimonio.Precio(p.activo.id)) }.takeUnless { p.cerrada },
)

/** Cómo va y lo que se puede calcular con ella. */
@Composable
fun ComoVa(p: Posicion, m: Mesa) {
    val regalado = p.activo.operaciones.filter { it.tipo == Movimiento.REGALO }.sumOf(::totalDe)
    Seccion("Cómo va") {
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
    SeccionPlan(p.activo, m)
    SeccionSimular(p, m)
}

/** Lo que se ha apuntado en ella. */
@Composable
fun LoApuntado(p: Posicion, m: Mesa) {
    val a = p.activo
    SeccionDividendos(a, m)
    if (a.clase == Clase.CRIPTO) { Lugares(p, m); SeccionMudanzas(a, m) }
    Historial(a, m)
    Bloque {
        Pista(a.nota)
        Pista(a.isin?.let { "ISIN $it" })
        Pista(a.clave?.let { c -> when (c.fuente) { Fuente.YAHOO -> "Yahoo Finance"; Fuente.COINGECKO -> "CoinGecko"; Fuente.A_MANO -> null }?.let { "Precio de $it (${c.codigo})" } })
    }
    val conTraspasos = a.operaciones.any { otroLado(m.patrimonio, a, it) != null }
    Borrable("Eliminar", "Se borrará ${a.nombre} con todo lo que has apuntado en ella.${if (conTraspasos) " Los traspasos con otros fondos se quedan en ellos, con su fecha y su coste." else ""} No se puede deshacer.") { m.borrar(a) }
}

private const val A_LA_VISTA = 4

@Composable
private fun SeccionDividendos(a: Activo, m: Mesa) {
    // una cripto no paga dividendos: lo que regalan se apunta como regalo
    if (a.dividendos.isEmpty() && (a.clase == Clase.CRIPTO || a.operaciones.isEmpty())) return
    val lista = a.dividendos.sortedByDescending { it.dia }; val retenido = lista.sumOf { it.retencion }
    var todos by remember(a.id) { mutableStateOf(false) }
    Seccion("Dividendos") {
        if (lista.isEmpty()) Pista("Si te paga dividendos o intereses, apúntalos y contarán en la rentabilidad.")
        else {
            Dato("Has cobrado", euros(lista.sumOf { it.neto }, m.tapado), if (retenido > 0) "Además, ${euros(retenido, m.tapado)} de retención" else null)
            for (d in if (todos) lista else lista.take(A_LA_VISTA)) key(d.id) {
                Apunte(
                    fechaCompleta(d.dia), listOf(euros(d.neto, m.tapado) + if (d.retencion > 0) ", retención ${euros(d.retencion, m.tapado)}" else ""),
                    "el dividendo del ${fechaCompleta(d.dia)}", corregir = { m.abrir(HojaPatrimonio.Dividendo(a.id, d.id)) },
                )
            }
            if (lista.size > A_LA_VISTA) Enlace(if (todos) "Ver menos" else "Ver los ${lista.size}") { todos = !todos }
            Nota("Ya cuentan en la ganancia en total y en «Al año».")
        }
        Botones {
            Boton("Apuntar un dividendo") { m.abrir(HojaPatrimonio.Dividendo(a.id)) }
            if (lista.isNotEmpty()) Enlace("Ver dividendos por año") { m.abrir(HojaPatrimonio.Ventas) }
        }
    }
}

/** Cuántas hay en cada exchange o wallet. */
@Composable
private fun Lugares(p: Posicion, m: Mesa) {
    if (p.cerrada || p.activo.mudanzas.isEmpty() && p.activo.operaciones.none { it.lugar != null }) return
    val r = remember(p.activo) { porLugar(p.activo) }; val precio = p.precio
    Seccion("Dónde están") {
        for ((lugar, cuantas) in r.partes) {
            val clase = lugar?.let(::claseDe)?.nombre; val cantidad = cantidadDe(cuantas, m.tapado)
            if (precio == null) Dato(comoSeLlama(lugar), cantidad, clase) else Dato(comoSeLlama(lugar), euros(enCentimos(cuantas * precio.precio), m.tapado), listOfNotNull(clase, cantidad).joinToString(" · "))
        }
        if (r.descuadra) Nota("No cuadra: de algún sitio vendiste o moviste más de lo que tienes apuntado en él. Revisa dónde está cada una.")
    }
}

@Composable
private fun SeccionMudanzas(a: Activo, m: Mesa) {
    val hay = remember(a) { porLugar(a).partes.isNotEmpty() }
    if (!hay && a.mudanzas.isEmpty()) return
    Seccion("Cambios de sitio") {
        if (a.mudanzas.isNotEmpty()) Pista("Toca uno para corregirlo.")
        for (t in a.mudanzas.sortedByDescending { it.dia }) key(t.id) {
            ConBorrado("¿Borrar este cambio de sitio? Las criptos vuelven a donde estaban.", { m.guardar { sinMudanza(it, a.id, t.id) }; null }) { borrar ->
                Apunte(
                    "De ${comoSeLlama(t.de)} a ${comoSeLlama(t.a)}",
                    listOf(fechaCompleta(t.dia), if (m.tapado) TAPADO else textoCantidad(t.cantidad) + if (t.comision.signum() > 0) ", comisión de red ${textoCantidad(t.comision)}" else ""),
                    "el cambio de sitio del ${fechaCompleta(t.dia)}", { m.abrir(HojaPatrimonio.Mudanza(a.id, t.id)) }, borrar,
                )
            }
        }
        if (hay) Ir("renovar", "Mover de sitio", "De un exchange a tu wallet, o al revés") { m.abrir(HojaPatrimonio.Mudanza(a.id)) }
    }
}

/** Una línea y, al ir a borrarla, su pregunta debajo. `alBorrar` devuelve por qué no se puede. */
@Composable
private fun ConBorrado(pregunta: String, alBorrar: () -> String?, linea: @Composable (borrar: () -> Unit) -> Unit) {
    var seguro by remember { mutableStateOf(false) }; var fallo by remember { mutableStateOf<String?>(null) }
    linea { fallo = null; seguro = true }
    if (seguro) { Confirmar(pregunta, "Borrar", alNo = { seguro = false }) { fallo = alBorrar(); seguro = fallo != null }; Fallo(fallo) }
}

@Composable
private fun Historial(a: Activo, m: Mesa) {
    // las acciones se dividen y Yahoo rehace los precios de antes: una compra antigua bien apuntada parecería mal
    val serie = a.clave?.takeIf { a.clase != Clase.ACCION }?.let { m.mercado.series[it] }
    val avisos = remember(a.operaciones, serie) {
        a.operaciones.associate { o ->
            o.id to if (o.tipo != Movimiento.SALIDA && precioQueNoCuadra(o, serie) != null) "Revísala: no cuadra con lo que valía ese día"
            else if (esElImportePedido(o, a.clase, serie)) "Revísala: pon el importe neto de la orden" else null
        }
    }
    Seccion(tituloDelHistorial(a.operaciones)) {
        Pista(if (a.operaciones.isEmpty()) "Todavía no hay ninguna." else "Toca una para corregirla.")
        for (o in a.operaciones.sortedByDescending { it.dia }) key(o.id) { UnaOperacion(a, o, avisos[o.id], m) }
    }
}

@Composable
private fun UnaOperacion(a: Activo, o: Operacion, aviso: String?, m: Mesa) {
    val traspaso = o.tipo == Movimiento.ENTRADA || o.tipo == Movimiento.SALIDA; val palabras = o.tipo.palabras
    val otro = remember(m.patrimonio, a, o) { otroLado(m.patrimonio, a, o) }; val suya = otro?.operaciones?.find { it.id == o.id }
    // un traspaso se corrige en el fondo al que llegó; si aquel ya no está, solo se puede borrar
    val corregir: (() -> Unit)? = if (o.tipo != Movimiento.SALIDA) ({ m.apuntarEn(a, o.tipo, o) }) else if (otro != null && suya != null) ({ m.apuntarEn(otro, suya.tipo, suya) }) else null
    ConBorrado("¿Borrar ${palabras.este}?" + if (otro != null) " Se quitará también de ${otro.nombre}." else "", {
        if (m.borrar(a, o)) null
        else "No se puede: habrías vendido más de lo que tenías. Borra antes ${if (traspaso) "lo que salió después" else if (a.mudanzas.isEmpty()) "la venta" else "la venta o el cambio de sitio"}."
    }) { borrar ->
        Apunte(
            if (traspaso) queEs(o, otro?.nombre) else "${queEs(o, null)} de ${euros(totalDe(o), m.tapado)}",
            listOfNotNull(
                fechaCompleta(o.dia),
                o.lugar?.let { "${if (o.tipo == Movimiento.VENTA) "Desde" else "En"} ${nombreDe(it)}" },
                if (m.tapado) TAPADO else "${textoCantidad(o.cantidad)} a ${textoPrecio(o.visto)}" + if (o.comision > 0) ", comisión ${euros(o.comision)}" else "",
                if (traspaso) "Por ${euros(totalDe(o), m.tapado)}" else null,
                if (o.origen.isNotEmpty()) "Costó ${euros(costeDe(o), m.tapado)}, desde el ${fechaCompleta(o.origen.minOf { it.dia })}" else null,
            ),
            "${palabras.cual} del ${fechaCompleta(o.dia)}", corregir, borrar, aviso,
        )
    }
}
