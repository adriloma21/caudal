package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.Pestana
import com.suscripciones.calendario.comun.avisoDeLaCopia
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.ui.SIN_AVISOS
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.delay
import org.jetbrains.compose.web.dom.Aside
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Main
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.HTMLMetaElement
import org.w3c.dom.asList
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent

private const val GOTA = "gota.svg"
private const val NEGADA = "No se ha podido comprobar que eres tú. Inténtalo otra vez. Si te sale el gestor de contraseñas, pulsa el icono de la llave de su aviso."

/** El ejemplo se ve encima de lo tuyo; si Caudal se ha bloqueado, primero hay que desbloquearlo. */
@Composable
fun Entrada(m: Modelo, movil: Movil, v: Vista) {
    val ejemplo = m.ejemploAbierto?.takeIf { !m.tapada && !v.relevada }
    // bloqueado o en otra pestaña, el tour espera detrás
    val paso = m.tour?.takeIf { !m.tapada && !v.relevada }
    // la primera vez, sin nada guardado, el tour sale solo
    LaunchedEffect(m) { m.estrenar() }
    if (ejemplo == null) Sitio(m, movil, v, velada = paso != null)
    else key(ejemplo) { val suya = remember { Vista(ejemplo.hoy) }; Sitio(ejemplo, movil, suya, velada = paso != null) }
    if (paso != null) Tour(m, paso, ejemplo ?: m)
}

/** El aspecto elegido, también en la barra del navegador y en la de la app instalada. */
private fun pintarDe(tema: Tema) {
    val barras = document.querySelectorAll("meta[name=theme-color]").asList().filterIsInstance<HTMLMetaElement>(); val claro = "#ffffff"; val oscuro = "#0E0F11"
    val (nombre, colores) = when (tema) { Tema.CLARO -> "claro" to listOf(claro, claro); Tema.OSCURO -> "oscuro" to listOf(oscuro, oscuro); Tema.SISTEMA -> "sistema" to listOf(claro, oscuro) }
    document.documentElement?.setAttribute("data-tema", nombre)
    for ((barra, color) in barras.zip(colores)) barra.content = color
}

@Composable
private fun Sitio(m: Modelo, movil: Movil, v: Vista, velada: Boolean) {
    LaunchedEffect(m.datos.ajustes.tema) { pintarDe(m.datos.ajustes.tema) }
    LaunchedEffect(m.pestana) { if (m.pestana == Pestana.PATRIMONIO || m.pestana == Pestana.AJUSTES) m.abrirBoveda() }
    // aquí no se pide la llave sola al entrar: varios navegadores solo la dan al pulsar un botón
    LaunchedEffect(m.enPatrimonio, m.tapada) { if (m.enPatrimonio && !m.tapada) m.patrimonio?.alMirar() }
    if (!velada) Atajos(m, v)
    if (v.relevada) return Aviso("Caudal está abierto en otra pestaña", "Para no perder cambios, solo guarda una.", "Usar esta") { window.location.reload() }
    if (m.tapada && m.datos.ajustes.bloqueo) return Aviso("Caudal está bloqueado", if (m.sinLlave) "Este aparato no tiene huella, cara ni PIN que pedir." else if (m.negada) NEGADA else ABRELO, "Desbloquear") { m.desbloquear(movil) }
    Div({ classes("app"); if (velada) attr("inert", "") }) {
        Lado(m)
        Main({ classes("centro") }) { Centro(m, movil, v) }
        Abajo(m)
    }
    // durante el tour, lo abierto se mira y no se toca
    Div({ if (velada) attr("inert", "") }) { Capas(m, movil) }
    // en el móvil una página no puede sacar avisos: no se ofrecen
    if (m.pedir && !velada && SIN_AVISOS == null) Div({ classes("flota", "ancha-flota") }) {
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

@Composable
private fun Centro(m: Modelo, movil: Movil, v: Vista) {
    // que se note que lo que se ve es inventado, y cómo salir
    if (m.ejemplo) Div({ classes("cinta", "ejemplo") }) {
        Span { Text("Ejemplo · datos inventados") }
        Boton("boton", alTocar = m::salirDelEjemplo) { Text("Salir") }
    }
    if (m.prueba) Div({ classes("cinta") }) { Text("Versión de prueba con datos inventados") }
    if (m.problema.isNotEmpty()) Div({ classes("cinta", "mal") }) { Text(m.problema) }
    // sin bloqueo puesto, solo se tapa lo de Patrimonio: el menú sigue a mano
    if (m.tapada) return Candado(m, movil)
    if (m.pestana != Pestana.AJUSTES) CopiaParada(m)
    when (m.pestana) {
        Pestana.CALENDARIO -> Mes(m, v)
        Pestana.LISTA -> Cuotas(m, v)
        Pestana.PATRIMONIO -> Patrimonio(m)
        Pestana.AJUSTES -> Ajustes(m, movil)
    }
}

/** La copia de Drive parada o en conflicto se avisa en las otras pestañas, como en el móvil, y lleva a Ajustes. */
@Composable
private fun CopiaParada(m: Modelo) {
    val texto = avisoDeLaCopia(m.nube) ?: return
    Boton("cinta mal parada", alTocar = { m.pestana = Pestana.AJUSTES }) { Text(texto) }
}

private const val ABRELO = "Ábrelo con tu huella, tu cara o el PIN del aparato."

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
        Div({ classes("suave"); attr("aria-live", "polite") }) { Text(if (m.negada) NEGADA else ABRELO) }
        Boton("boton negro", alTocar = { m.desbloquear(movil) }) { Text("Abrir mi patrimonio") }
        Boton("enlace", alTocar = m::salirDePatrimonio) { Text("Volver") }
    }
}

/** En Patrimonio se añade una inversión; en lo demás, una suscripción. */
private fun anadir(m: Modelo) {
    val p = m.patrimonio
    if (m.enPatrimonio && p != null) p.abrir(HojaPatrimonio.Buscar) else m.abrir(Abierta.Hoja.BUSCAR)
}

@Composable
private fun Lado(m: Modelo) = Aside({ classes("lado") }) {
    Div({ classes("logo") }) { org.jetbrains.compose.web.dom.Img(GOTA, "") ; Span { Text("Caudal") } }
    Boton("boton negro anadir", "Añadir", { anadir(m) }) {
        Span({ classes("fila") }) { Icono("mas", 18, 2.5); Text("Añadir") }
        Span({ classes("tecla") }) { Text("N") }
    }
    Nav { for (p in Pestana.entries) Boton(if (m.pestana == p) "pestana si" else "pestana", p.nombre, { m.pestana = p }) { Icono(p.icono); Span { Text(p.nombre) } } }
    Div({ classes("copia", "suave") }) { Text(if (m.ejemplo) "En el ejemplo no se guarda nada" else m.nube.enlace?.correo ?: "Los datos se guardan en este navegador") }
}

@Composable
private fun Abajo(m: Modelo) = Nav({ classes("abajo") }) {
    for (p in Pestana.entries) Boton(if (m.pestana == p) "pestana si" else "pestana", alTocar = { m.pestana = p }) { Icono(p.icono, 21); Span { Text(p.nombre) } }
    Boton("boton negro mas", if (m.enPatrimonio) "Apuntar una compra" else "Añadir suscripción", { anadir(m) }) { Icono("mas", 22, 2.5) }
}

private val DONDE_SE_ESCRIBE = setOf("INPUT", "TEXTAREA", "SELECT")
/** N añade, Ctrl K busca, las flechas cambian de mes y Esc cierra lo de arriba. */
@Composable
private fun Atajos(m: Modelo, v: Vista) = DisposableEffect(m) {
    val escuchar: (Event) -> Unit = tecla@{ e ->
        e as KeyboardEvent
        if (m.tapada || v.relevada) return@tecla
        if (e.key == "Escape") { if (m.abierta != null) m.cerrar(); return@tecla }
        if ((e.ctrlKey || e.metaKey) && e.key.lowercase() == "k") { e.preventDefault(); anadir(m); return@tecla }
        val en = document.activeElement?.tagName
        if (e.ctrlKey || e.metaKey || e.altKey || m.abierta != null || en in DONDE_SE_ESCRIBE) return@tecla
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
