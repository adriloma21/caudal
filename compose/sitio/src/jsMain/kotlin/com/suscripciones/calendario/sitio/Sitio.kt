package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.Pestana
import com.suscripciones.calendario.datos.Tema
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.delay
import org.jetbrains.compose.web.dom.Aside
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Main
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent

private const val GOTA = "gota.svg"

@Composable
fun Sitio(m: Modelo, movil: Movil, v: Vista) {
    LaunchedEffect(m.datos.tema) { document.documentElement?.setAttribute("data-tema", when (m.datos.tema) { Tema.CLARO -> "claro"; Tema.OSCURO -> "oscuro"; Tema.SISTEMA -> "sistema" }) }
    Atajos(m, v)
    if (v.relevada) Aviso("Caudal está abierto en otra pestaña", "Para no perder cambios, solo guarda una.", "Usar esta") { window.location.reload() }
    else if (m.tapada) Aviso("Caudal está bloqueado", if (m.sinLlave) "Este aparato no tiene huella, cara ni PIN que pedir." else "Ábrelo con tu huella, tu cara o el PIN del aparato.", "Desbloquear") { m.desbloquear(movil) }
    else {
        Div({ classes("app") }) {
            Lado(m)
            Main({ classes("centro") }) {
                if (m.prueba) Div({ classes("cinta") }) { Text("Versión de prueba con datos inventados") }
                if (m.problema.isNotEmpty()) Div({ classes("cinta", "mal") }) { Text(m.problema) }
                when (m.pestana) {
                    Pestana.CALENDARIO -> Mes(m, v)
                    Pestana.LISTA -> Cuotas(m, movil, v)
                    Pestana.PATRIMONIO -> Pronto("Patrimonio")
                    Pestana.AJUSTES -> Pronto("Ajustes")
                }
            }
            Abajo(m)
        }
        Capas(m)
        if (m.pedir) Div({ classes("flota", "ancha-flota") }) {
            Span { Text("¿Quieres que Caudal te avise antes de cada cobro? Llegan mientras esté abierto en el navegador.") }
            Boton("boton negro", alTocar = { m.pedir = false; movil.pedirPermiso() }) { Text("Avisarme") }
            Boton("boton", alTocar = { m.pedir = false }) { Text("Ahora no") }
        }
        v.hecho?.let { h ->
            key(h) { LaunchedEffect(h) { delay(6000); if (v.hecho === h) v.hecho = null } }
            Div({ classes("flota"); attr("role", "status") }) {
                Span { Text(h.texto) }
                Boton("boton", alTocar = { h.deshacer(); v.hecho = null }) { Text("Deshacer") }
            }
        }
    }
}

@Composable
private fun Aviso(titulo: String, texto: String, boton: String, alTocar: () -> Unit) = Div({ classes("tapa") }) {
    Div({ classes("tapa-caja") }) {
        org.jetbrains.compose.web.dom.Img(GOTA, "") { classes("tapa-gota") }
        org.jetbrains.compose.web.dom.H1 { Text(titulo) }
        Div({ classes("suave") }) { Text(texto) }
        Boton("boton negro", alTocar = alTocar) { Text(boton) }
    }
}

@Composable
private fun Pronto(que: String) = Div({ classes("pronto") }) {
    org.jetbrains.compose.web.dom.H1 { Text(que) }
    Div({ classes("suave") }) { Text("Esta parte todavía se está construyendo.") }
}

private val ICONO = mapOf(Pestana.CALENDARIO to "calendario", Pestana.LISTA to "lista", Pestana.PATRIMONIO to "patrimonio", Pestana.AJUSTES to "ajustes")

@Composable
private fun Lado(m: Modelo) = Aside({ classes("lado") }) {
    Div({ classes("logo") }) { org.jetbrains.compose.web.dom.Img(GOTA, "") ; Span { Text("Caudal") } }
    Boton("boton negro anadir", alTocar = { m.abrir(Abierta.Buscar) }) {
        Span({ classes("fila") }) { Icono("mas", 18, 2.5); Text("Añadir") }
        Span({ classes("tecla") }) { Text("N") }
    }
    Nav { for (p in Pestana.entries) Boton(if (m.pestana == p) "pestana si" else "pestana", alTocar = { m.pestana = p }) { Icono(ICONO.getValue(p)); Span { Text(p.nombre) } } }
    Div({ classes("copia", "suave") }) { Text(m.nube.enlace?.correo ?: "Los datos se guardan en este navegador") }
}

@Composable
private fun Abajo(m: Modelo) = Nav({ classes("abajo") }) {
    for (p in Pestana.entries) Boton(if (m.pestana == p) "pestana si" else "pestana", alTocar = { m.pestana = p }) { Icono(ICONO.getValue(p), 21); Span { Text(p.nombre) } }
    Boton("boton negro mas", "Añadir suscripción", { m.abrir(Abierta.Buscar) }) { Icono("mas", 22, 2.5) }
}

/** N añade, Ctrl K busca, las flechas cambian de mes y Esc cierra lo de arriba. */
@Composable
private fun Atajos(m: Modelo, v: Vista) = DisposableEffect(m) {
    val escuchar: (Event) -> Unit = tecla@{ e ->
        e as KeyboardEvent
        if (m.tapada || v.relevada) return@tecla
        if (e.key == "Escape") { if (m.abierta != null) m.cerrar(); return@tecla }
        if ((e.ctrlKey || e.metaKey) && e.key.lowercase() == "k") { e.preventDefault(); m.abrir(Abierta.Buscar); return@tecla }
        val en = document.activeElement?.tagName
        if (e.ctrlKey || e.metaKey || e.altKey || m.abierta != null || en == "INPUT" || en == "TEXTAREA" || en == "SELECT") return@tecla
        when (e.key) {
            "n", "N" -> { e.preventDefault(); m.abrir(Abierta.Buscar) }
            "ArrowLeft" -> if (m.pestana == Pestana.CALENDARIO) v.mes = v.mes.plusMonths(-1)
            "ArrowRight" -> if (m.pestana == Pestana.CALENDARIO) v.mes = v.mes.plusMonths(1)
        }
    }
    window.addEventListener("keydown", escuchar)
    onDispose { window.removeEventListener("keydown", escuchar) }
}
