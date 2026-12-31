package com.suscripciones.calendario.sitio

import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.ui.APARATO
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Google
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.Pestana
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import kotlinx.browser.document
import org.w3c.dom.HTMLMetaElement
import org.w3c.dom.asList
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
private const val NEGADA = "No se ha podido comprobar que eres tú. Inténtalo otra vez."

/** El ejemplo se ve encima de lo tuyo; si Caudal se ha bloqueado, primero hay que desbloquearlo. */
@Composable
fun Entrada(m: Modelo, movil: Movil, v: Vista, google: Google) {
    val ejemplo = m.ejemploAbierto?.takeIf { !m.tapada && !v.relevada }
    // bloqueado o en otra pestaña, el tour espera detrás
    val paso = m.tour?.takeIf { !m.tapada && !v.relevada }
    // la primera vez, sin nada guardado, el tour sale solo
    LaunchedEffect(m) { m.estrenar() }
    val dentro = paso?.let(::apartadoDelTour)
    if (ejemplo == null) Sitio(m, movil, v, google, velada = paso != null)
    else key(ejemplo) { val suya = remember { Vista(ejemplo.hoy) }; LaunchedEffect(dentro) { dentro?.let { suya.apartado = it } }; Sitio(ejemplo, movil, suya, google, velada = paso != null) }
    if (paso != null) Tour(m, paso, ejemplo ?: m)
}

@Composable
private fun Sitio(m: Modelo, movil: Movil, v: Vista, google: Google, velada: Boolean) {
    LaunchedEffect(m.datos.tema) { document.documentElement?.setAttribute("data-tema", when (m.datos.tema) { Tema.CLARO -> "claro"; Tema.OSCURO -> "oscuro"; Tema.SISTEMA -> "sistema" }) }
    // la barra del navegador y la de la app instalada siguen el aspecto elegido
    LaunchedEffect(m.datos.tema) {
        val barras = document.querySelectorAll("meta[name=theme-color]").asList().filterIsInstance<HTMLMetaElement>()
        for ((i, barra) in barras.withIndex()) barra.content = when (m.datos.tema) { Tema.CLARO -> "#ffffff"; Tema.OSCURO -> "#0E0F11"; Tema.SISTEMA -> if (i == 0) "#ffffff" else "#0E0F11" }
    }
    LaunchedEffect(m.pestana) { if (m.pestana == Pestana.PATRIMONIO || m.pestana == Pestana.AJUSTES) m.abrirBoveda() }
    // aquí no se pide la llave sola al entrar: varios navegadores solo la dan al pulsar un botón
    LaunchedEffect(m.enPatrimonio, m.tapada) { if (m.enPatrimonio && !m.tapada) m.patrimonio?.alMirar() }
    if (!velada) Atajos(m, v)
    if (v.relevada) Aviso("Caudal está abierto en otra pestaña", "Para no perder cambios, solo guarda una.", "Usar esta") { window.location.reload() }
    else if (m.tapada && m.datos.bloqueo) Aviso("Caudal está bloqueado", if (m.sinLlave) "Este aparato no tiene huella, cara ni PIN que pedir." else if (m.negada) NEGADA else "Ábrelo con tu huella, tu cara o el PIN del aparato.", "Desbloquear") { m.desbloquear(movil) }
    else {
        Div({ classes("app"); if (velada) attr("inert", "") }) {
            Lado(m)
            Main({ classes("centro") }) {
                // que se note que lo que se ve es inventado, y cómo salir
                if (m.ejemplo) Div({ classes("cinta", "ejemplo") }) {
                    Span { Text("Ejemplo · datos inventados") }
                    Boton("boton", alTocar = m::salirDelEjemplo) { Text("Salir") }
                }
                if (m.prueba) Div({ classes("cinta") }) { Text("Versión de prueba con datos inventados") }
                if (m.problema.isNotEmpty()) Div({ classes("cinta", "mal") }) { Text(m.problema) }
                if (!m.tapada && m.pestana != Pestana.AJUSTES) CopiaParada(m)
                // sin bloqueo puesto, solo se tapa lo de Patrimonio: el menú sigue a mano
                if (m.tapada) Candado(m, movil)
                else when (m.pestana) {
                    Pestana.CALENDARIO -> Mes(m, v)
                    Pestana.LISTA -> Cuotas(m, v)
                    Pestana.PATRIMONIO -> Patrimonio(m, v)
                    Pestana.AJUSTES -> Ajustes(m, movil)
                }
            }
            Abajo(m)
        }
        // durante el tour, lo abierto se mira y no se toca
        Div({ if (velada) attr("inert", "") }) { Capas(m, movil) }
        // en el móvil una página no puede sacar avisos: no se ofrecen
        if (m.pedir && !velada && !sinAvisos()) Div({ classes("flota", "ancha-flota") }) {
            Span { Text("¿Quieres que Caudal te mande avisos? Llegan mientras esté abierto en el navegador.") }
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

/** La copia de Drive parada o en conflicto se avisa en las otras pestañas, como en el móvil, y lleva a Ajustes. */
@Composable
private fun CopiaParada(m: Modelo) {
    if (m.nube.enlace == null) return
    val texto = when {
        m.nube.choque != null -> "La copia de Drive no coincide con este $APARATO. Elige cuál conservar."
        m.nube.problema == Motivo.SIN_PERMISO -> "La copia en Drive está parada. Vuelve a conectar tu cuenta."
        m.nube.problema == Motivo.CIFRADA -> "La copia en Drive está parada. Falta su contraseña."
        m.nube.problema == Motivo.SIN_CONTRASENA -> "La copia en Drive está parada. Ponle una contraseña."
        m.nube.problema == Motivo.ANTIGUA -> "La copia en Drive está parada. Una copia de antes tiene otra contraseña."
        else -> return
    }
    Boton("cinta mal parada", alTocar = { m.pestana = Pestana.AJUSTES }) { Text(texto) }
}

@Composable
private fun Aviso(titulo: String, texto: String, boton: String, alTocar: () -> Unit) = Div({ classes("tapa") }) {
    Div({ classes("tapa-caja") }) {
        org.jetbrains.compose.web.dom.Img(GOTA, "") { classes("tapa-gota") }
        org.jetbrains.compose.web.dom.H1 { Text(titulo) }
        Div({ classes("suave"); attr("aria-live", "polite") }) { Text(texto) }
        Boton("boton negro", alTocar = alTocar) { Text(boton) }
    }
}

@Composable
private fun Candado(m: Modelo, movil: Movil) = Div({ classes("tapa") }) {
    Div({ classes("tapa-caja") }) {
        Icono("candado", 40)
        org.jetbrains.compose.web.dom.H1 { Text("Patrimonio") }
        Div({ classes("suave"); attr("aria-live", "polite") }) { Text(if (m.negada) NEGADA else "Ábrelo con tu huella, tu cara o el PIN del aparato.") }
        Boton("boton negro", alTocar = { m.desbloquear(movil) }) { Text("Abrir mi patrimonio") }
        Boton("enlace", alTocar = m::salirDePatrimonio) { Text("Volver") }
    }
}

/** En Patrimonio se añade una inversión; en lo demás, una suscripción. */
private fun anadir(m: Modelo) {
    val p = m.patrimonio
    if (m.enPatrimonio && p != null) p.abrir(HojaPatrimonio.Buscar) else m.abrir(Abierta.Buscar)
}

private val ICONO = mapOf(Pestana.CALENDARIO to "calendario", Pestana.LISTA to "lista", Pestana.PATRIMONIO to "patrimonio", Pestana.AJUSTES to "ajustes")

@Composable
private fun Lado(m: Modelo) = Aside({ classes("lado") }) {
    Div({ classes("logo") }) { org.jetbrains.compose.web.dom.Img(GOTA, "") ; Span { Text("Caudal") } }
    Boton("boton negro anadir", "Añadir", { anadir(m) }) {
        Span({ classes("fila") }) { Icono("mas", 18, 2.5); Text("Añadir") }
        Span({ classes("tecla") }) { Text("N") }
    }
    Nav { for (p in Pestana.entries) Boton(if (m.pestana == p) "pestana si" else "pestana", p.nombre, { m.pestana = p }) { Icono(ICONO.getValue(p)); Span { Text(p.nombre) } } }
    Div({ classes("copia", "suave") }) { Text(if (m.ejemplo) "En el ejemplo no se guarda nada" else m.nube.enlace?.correo ?: "Los datos se guardan en este navegador") }
}

@Composable
private fun Abajo(m: Modelo) = Nav({ classes("abajo") }) {
    for (p in Pestana.entries) Boton(if (m.pestana == p) "pestana si" else "pestana", alTocar = { m.pestana = p }) { Icono(ICONO.getValue(p), 21); Span { Text(p.nombre) } }
    Boton("boton negro mas", if (m.enPatrimonio) "Apuntar una compra" else "Añadir suscripción", { anadir(m) }) { Icono("mas", 22, 2.5) }
}

/** N añade, Ctrl K busca, las flechas cambian de mes y Esc cierra lo de arriba. */
@Composable
private fun Atajos(m: Modelo, v: Vista) = DisposableEffect(m) {
    val escuchar: (Event) -> Unit = tecla@{ e ->
        e as KeyboardEvent
        if (m.tapada || v.relevada) return@tecla
        if (e.key == "Escape") { if (m.abierta != null) m.cerrar(); return@tecla }
        if ((e.ctrlKey || e.metaKey) && e.key.lowercase() == "k") { e.preventDefault(); anadir(m); return@tecla }
        val en = document.activeElement?.tagName
        if (e.ctrlKey || e.metaKey || e.altKey || m.abierta != null || en == "INPUT" || en == "TEXTAREA" || en == "SELECT") return@tecla
        when (e.key) {
            "n", "N" -> { e.preventDefault(); anadir(m) }
            "ArrowLeft" -> if (m.pestana == Pestana.CALENDARIO) v.mes = v.mes.plusMonths(-1)
            "ArrowRight" -> if (m.pestana == Pestana.CALENDARIO) v.mes = v.mes.plusMonths(1)
        }
    }
    window.addEventListener("keydown", escuchar)
    onDispose { window.removeEventListener("keydown", escuchar) }
}

/** En las pantallas vacías: la app llena de datos inventados. */
@Composable
internal fun VerUnEjemplo(m: Modelo) = Boton("boton ver-ejemplo", alTocar = m::verEjemplo) { Text("Ver un ejemplo") }
