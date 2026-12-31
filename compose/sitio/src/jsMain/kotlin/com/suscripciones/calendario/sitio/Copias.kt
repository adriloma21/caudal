package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.cobros.cuando
import com.suscripciones.calendario.datos.ConContrasena
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.datos.Ajustes
import com.suscripciones.calendario.datos.Contenido
import com.suscripciones.calendario.datos.ajustes
import com.suscripciones.calendario.datos.Contrasena
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Historial
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.Nube
import com.suscripciones.calendario.datos.Parte
import com.suscripciones.calendario.datos.TIPO_COPIA
import com.suscripciones.calendario.datos.Trae
import com.suscripciones.calendario.datos.VERSIONES
import com.suscripciones.calendario.datos.Version
import com.suscripciones.calendario.datos.comparar
import com.suscripciones.calendario.pantallas.patrimonio.comparar as compararPatrimonio
import com.suscripciones.calendario.pantallas.patrimonio.contenidoDe
import com.suscripciones.calendario.patrimonio.esCorta
import com.suscripciones.calendario.ui.APARATO
import com.suscripciones.calendario.ui.OTRO_APARATO
import com.suscripciones.calendario.ui.OTROS_APARATOS
import com.suscripciones.calendario.web.puedeCompartir
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.onSubmit
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Hr
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/* La copia de seguridad: una sola, con las suscripciones y el patrimonio, en Google Drive o en un archivo. Lo mismo que en el móvil (pantallas/Copia.kt). */

private fun cuantas(n: Int) = if (n == 1) "1 suscripción" else "$n suscripciones"
/** Lo que trae una copia, dicho corto. */
private fun resumen(c: Contenido) = listOfNotNull(c.subs?.let { cuantas(it.size) }, c.patrimonio?.let { "patrimonio: ${contenidoDe(it)}" }).joinToString(" · ")
private fun deQue(p: Parte) = if (p == Parte.SUSCRIPCIONES) "las suscripciones" else "el patrimonio"
private fun distintas(partes: Collection<Parte>) = when (partes.singleOrNull()) { Parte.SUSCRIPCIONES -> "distintas"; Parte.PATRIMONIO -> "distinto"; null -> "distintos" }

/** Hace algo con la copia y devuelve qué ha fallado, dicho para la persona; null si ha ido bien. */
private suspend fun probar(ilegible: String = Motivo.ILEGIBLE.texto, f: suspend () -> String?): String? =
    try { f() } catch (e: CancellationException) { throw e } catch (e: FalloNube) { if (e.motivo == Motivo.ILEGIBLE) ilegible else e.motivo.texto } catch (_: Exception) { Motivo.OTRO.texto }

@Composable
private fun Si(texto: String, puede: Boolean = true, clases: String = "boton", alTocar: () -> Unit) = Button({
    classes(*clases.split(' ').toTypedArray()); type(ButtonType.Button); if (!puede) attr("disabled", ""); onClick { alTocar() }
}) { Text(texto) }

@Composable
private fun Enlazado(texto: String, puede: Boolean = true, alTocar: () -> Unit) = Div { Si(texto, puede, "enlace", alTocar) }

@Composable
private fun Botones(contenido: @Composable () -> Unit) = Div({ classes("fila", "botones") }) { contenido() }

/** Pregunta en el sitio antes de borrar, con los dos botones que dice el móvil. */
@Composable
private fun Seguro(texto: String, no: String, si: String, puede: Boolean, alNo: () -> Unit, alSi: () -> Unit) = Div({ classes("borrar"); attr("role", "alert") }) {
    Span { Text(texto) }
    Div({ classes("fila", "fin") }) {
        Si(no, puede) { alNo() }
        Si(si, puede, "boton peligro", alSi)
    }
}

/** Una de las dos copias entre las que hay que elegir. */
@Composable
private fun Lado(titulo: String, detalle: String, puede: Boolean, alTocar: () -> Unit) = Button({
    classes("eleccion"); type(ButtonType.Button); if (!puede) attr("disabled", ""); onClick { alTocar() }
}) { Span({ classes("fuerte") }) { Text(titulo) }; Span({ classes("suave", "menor") }) { Text(detalle) } }

/**
 * El apartado de Ajustes.
 */
@Composable
fun Copia(m: Modelo, movil: Movil) {
    DisposableEffect(m) { onDispose { m.olvidarAvisoCopia() } }
    Pista("Tus suscripciones, tu patrimonio y tus ajustes, siempre cifrados.")
    if (m.patrimonioIlegible) Mal("Este $APARATO no puede descifrar el patrimonio guardado, así que la copia no lo recoge. Míralo en su apartado.")
    H3 { Text("En Google Drive") }
    EnDrive(m, movil)
    Hr()
    H3 { Text("En un archivo") }
    Pista("La misma copia en un archivo, para guardarlo donde quieras y traerlo de vuelta sin Google.")
    Botones {
        Si("Guardar en un archivo") { m.abrir(Abierta.GuardarCopia); m.preguntarSiHaceFalta(movil) }
        Si("Restaurar desde un archivo") { movil.abrirCopia() }
    }
    m.avisoCopia?.let { Div({ classes("suave", "menor"); attr("aria-live", "polite") }) { Text(it) } }
}

@Composable
private fun EnDrive(m: Modelo, movil: Movil) {
    val nube = m.nube; val e = nube.enlace; val choque = nube.choque; val libre = !nube.ocupada; val problema = nube.problema
    if (e == null) {
        Pista("Conecta tu cuenta para guardar la copia en tu Drive y recuperarla en $OTRO_APARATO. Caudal no puede ver tus demás archivos.")
        Mal(problema?.texto)
        Botones { Si(if (!libre) "Conectando…" else "Conectar con Google", libre, "boton negro") { m.conectar(movil) } }
        return
    }
    val sinPermiso = problema == Motivo.SIN_PERMISO || problema == Motivo.RECHAZADO
    // lo que falta de contraseñas se explica abajo, con su botón
    val explicado = problema == Motivo.CIFRADA || problema == Motivo.SIN_CONTRASENA || problema == Motivo.ANTIGUA
    Div({ attr("aria-live", "polite") }) {
        Div({ classes("fuerte") }) { Text(e.correo) }
        Div({ classes("suave", "menor") }) { Text(if (!libre) "Copiando…" else nube.guardada?.let { "Última copia: ${cuando(it)}" } ?: "Todavía sin copia") }
    }
    if (!explicado) Mal(problema?.texto)
    val cerrada = nube.antiguaCerrada
    val contrasena = { m.abrirContrasena(movil) }
    if (sinPermiso) Botones { Si(if (!libre) "Conectando…" else "Volver a conectar", libre, "boton negro") { m.conectar(movil) } }
    else if (choque != null) {
        val delPatrimonio = m.patrimonio?.patrimonio
        Pista("La copia de Drive y este $APARATO tienen ${choque.partes.joinToString(" y ") { deQue(it) }} ${distintas(choque.partes)}. Elige cuál conservar. Lo otro quedará en las versiones anteriores.")
        fun de(subs: Int?, patrimonio: String?) = listOfNotNull(subs?.takeIf { Parte.SUSCRIPCIONES in choque.partes }?.let(::cuantas), patrimonio?.takeIf { Parte.PATRIMONIO in choque.partes }).joinToString(" · ")
        Lado("Lo de Drive", de(choque.remota.subs?.size, choque.remota.patrimonio?.let(::contenidoDe)) + ", guardado el ${cuando(choque.remota.guardada)}", libre) { nube.conservar(true) }
        Lado("Lo de este $APARATO", de(m.datos.subs.size, delPatrimonio?.let(::contenidoDe)), libre) { nube.conservar(false) }
    } else if (!nube.puesta) {
        LaunchedEffect(e.correo, nube.ocupada) { if (nube.hayEnDrive == null && !nube.ocupada && nube.problema == null) nube.mirar() }
        when (nube.hayEnDrive) {
            true -> { Pista("En tu Drive ya hay una copia. Escribe su contraseña para seguir copiando desde este $APARATO. Mientras tanto no se cambia nada."); Botones { Si("Escribir la contraseña", libre, alTocar = contrasena) } }
            false -> { Pista("La copia está parada hasta que le pongas una contraseña."); Botones { Si("Poner contraseña", libre, alTocar = contrasena) } }
            null -> Pista("Mirando tu Drive…")
        }
    } else if (cerrada != null) {
        Pista("La copia de antes de ${deQue(cerrada)} tiene otra contraseña. Escríbela para juntarla con lo demás, o sigue sin ella: se quedará en tu Drive como está.")
        Botones { Si("Escribirla", libre) { m.abrir(Abierta.ContrasenaAntigua) }; Si("Seguir sin ella", libre) { nube.seguirSinAntiguas() } }
    } else {
        Botones { Si("Copiar ahora", libre) { nube.sincronizar() }; Si("Cambiar contraseña", libre, alTocar = contrasena) }
        Pista("Si olvidas la contraseña, nadie puede abrir la copia.")
    }
    Botones { Si("Versiones anteriores") { m.verVersiones(); m.preguntarSiHaceFalta(movil) } }
    if (nube.antiguas && nube.puesta && choque == null && cerrada == null) Antiguas(nube, libre)
    Enlazado("Desconectar y conservar la copia en Drive", libre) { nube.desconectar() }
}

/** Las que quedan de cuando había dos. */
@Composable
private fun Antiguas(nube: Nube, libre: Boolean) {
    var seguro by remember { mutableStateOf(false) }; var mal by remember { mutableStateOf(false) }; val ambito = rememberCoroutineScope()
    Pista("En tu Drive siguen las copias de antes de juntarlas, y alguna puede estar sin cifrar. Actualiza antes todos tus aparatos: uno sin actualizar seguiría guardando en ellas.")
    if (seguro) Seguro("Se borrarán de tu Drive las copias de antes y sus versiones anteriores. Antes se comprueba que la nueva se abre.", "Conservarlas", "Borrarlas", libre, { seguro = false }) {
        seguro = false; ambito.launch { mal = !nube.borrarAntiguas() }
    } else Botones { Si("Borrar las copias de antes", libre) { seguro = true; mal = false } }
    if (mal) Mal("No se han podido borrar. No se ha perdido nada; inténtalo de nuevo.")
}

/* ── la contraseña ── */

private enum class Paso { MIRANDO, PRIMERA, ABRIR, CAMBIAR }

/** Lo que se explica en cada paso. `olvido` y `olvidar`: qué pasa al seguir sin la que no se puede abrir, y su botón. */
private class TextosContrasena(val primera: String, val abrir: String, val cambiar: String, val olvido: String, val olvidar: String)

/** La hoja donde se pone, se escribe o se cambia. */
@Composable
fun ContrasenaDeCopias(m: Modelo) {
    if (m.nube.enlace == null) return Pista("Conecta antes tu cuenta de Google en Ajustes.")
    PonerContrasena(m.nube, TextosContrasena(
        "Con ella se cifran tus suscripciones y tu patrimonio antes de subirlos a tu Drive. Te la pedirá en tus $OTROS_APARATOS, que necesitarán Caudal 4.1 o una versión posterior.",
        "En tu Drive ya hay una copia. Escribe la contraseña que le pusiste (si tenías dos, la del patrimonio). Si no es la correcta, no se cambia nada.",
        "La copia y sus versiones anteriores se volverán a cifrar con la nueva. En tus $OTROS_APARATOS te la pedirá.",
        "Sin la contraseña nadie puede abrir esa copia. Puedes empezar otra: la copia única de Drive, si la hay, se borrará con sus versiones, y las de antes de juntarlas se quedan como están. Lo de este $APARATO no se toca.",
        "Empezar otra",
    ), m::cerrar)
}

/** La de una copia de antes, que tenía otra contraseña. */
@Composable
fun ContrasenaDeAntes(m: Modelo) {
    val nube = m.nube
    val antes = remember(nube) {
        object : ConContrasena {
            override val puesta get() = false; override val hayEnDrive get() = true
            override val ocupada get() = nube.ocupada; override val problema get() = null
            override fun mirar() {}
            override suspend fun poner(contrasena: String): Contrasena = nube.abrirAntigua(contrasena)
            override suspend fun cambiar(nueva: String) = poner(nueva)
            override suspend fun borrarDeDrive(): Boolean { nube.seguirSinAntiguas(); return true }
        }
    }
    PonerContrasena(antes, TextosContrasena("", "Escribe la contraseña que le pusiste a esa copia. Si no es la correcta, no se cambia nada.", "",
        "Se juntará lo demás. Esa copia se queda en tu Drive como está y podrás abrirla desde las versiones anteriores cuando la recuerdes.", "Seguir sin ella",
    ), m::cerrar, alOlvidar = m::cerrar)
}

@Composable
private fun Secreto(nombre: String, valor: String, ver: Boolean, mal: Boolean, nueva: Boolean, alEscribir: (String) -> Unit) = Label(attrs = { classes("campo") }) {
    Span { Text(nombre) }
    Input(if (ver) InputType.Text else InputType.Password) {
        value(valor); attr("autocomplete", if (nueva) "new-password" else "current-password"); attr("autocapitalize", "none"); attr("spellcheck", "false")
        if (mal) attr("aria-invalid", "true"); onInput { alEscribir(it.value) }
    }
}

@Composable
private fun AvisoContrasena() = Div({ classes("borrar", "fijo") }) {
    Span({ classes("fuerte") }) { Text("Si la olvidas, nadie puede recuperarla") }
    Span { Text("Ni Google ni Caudal la saben. Perderías la copia. Guárdala en un gestor de contraseñas o apúntala en un sitio seguro.") }
}

/** El botón que manda un formulario. */
@Composable
private fun Mandar(texto: String, puede: Boolean) = Button({ classes("boton", "negro", "guardar"); type(ButtonType.Submit); if (!puede) attr("disabled", "") }) { Text(texto) }

/** Poner la contraseña de una copia por primera vez, abrir la que ya hay o cambiarla. */
@Composable
private fun PonerContrasena(n: ConContrasena, textos: TextosContrasena, alCerrar: () -> Unit, alOlvidar: () -> Unit = {}) {
    val ambito = rememberCoroutineScope()
    var una by remember { mutableStateOf("") }; var otra by remember { mutableStateOf("") }; var ver by remember { mutableStateOf(false) }
    var trabajando by remember { mutableStateOf(false) }; var hecho by remember { mutableStateOf(false) }; var probado by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf<String?>(null) }; var olvido by remember { mutableStateOf(false) }
    // al acertar se vacían los campos y cambia lo que hay puesto, pero esta hoja sigue igual mientras se cierra
    val ultimo = remember { arrayOf(Paso.MIRANDO) }
    val paso = if (trabajando || hecho) ultimo[0] else (if (n.puesta) Paso.CAMBIAR else when (n.hayEnDrive) { null -> Paso.MIRANDO; true -> Paso.ABRIR; false -> Paso.PRIMERA }).also { ultimo[0] = it }
    LaunchedEffect(n.ocupada) { if (!n.puesta && n.hayEnDrive == null && !n.ocupada && n.problema == null) n.mirar() }
    if (paso == Paso.MIRANDO) {
        val problema = n.problema
        if (problema != null && !n.ocupada) { Mal(problema.texto); Div { Si("Reintentar") { n.mirar() } } }
        else Div({ classes("suave"); attr("aria-live", "polite") }) { Text("Mirando si ya hay una copia en tu Drive…") }
        return
    }
    val nueva = paso != Paso.ABRIR; val distintas = nueva && una != otra
    fun hacer(f: suspend () -> String?) { if (trabajando || hecho) return; trabajando = true; fallo = null; ambito.launch { fallo = probar(f = f); trabajando = false } }
    fun guardar() {
        probado = true; fallo = null
        // se lee al momento: la pantalla puede ir un paso por detrás de lo escrito
        val clave = una
        if (clave.isEmpty() || (nueva && clave != otra)) return
        hacer {
            when (if (paso == Paso.CAMBIAR) n.cambiar(clave) else n.poner(clave)) {
                Contrasena.BIEN -> { hecho = true; probado = false; una = ""; otra = ""; alCerrar(); null }
                Contrasena.CORTA -> "Es demasiado corta. Usa al menos 10 caracteres."
                Contrasena.NO_ES -> "Esa contraseña no abre la copia de tu Drive."
            }
        }
    }

    Div { Text(when (paso) { Paso.ABRIR -> textos.abrir; Paso.CAMBIAR -> textos.cambiar; else -> textos.primera }) }
    if (nueva) AvisoContrasena()
    Form(attrs = { classes("formulario"); attr("novalidate", ""); onSubmit { it.preventDefault(); guardar() } }) {
        Secreto(if (nueva) "Contraseña nueva" else "Contraseña", una, ver, probado && una.isEmpty(), nueva) { una = it }
        if (probado && una.isEmpty()) Mal("Escribe la contraseña")
        if (nueva) {
            Secreto("Repítela", otra, ver, probado && distintas, true) { otra = it }
            if (probado && distintas) Mal("No coinciden")
            Pista("Varias palabras que solo tú juntarías valen más que una con símbolos.")
        }
        Enlazado(if (ver) "Ocultar lo escrito" else "Ver lo escrito") { ver = !ver }
        Mal(fallo)
        Mandar(if (trabajando) "Espera…" else when (paso) { Paso.ABRIR -> "Abrir la copia"; Paso.CAMBIAR -> "Cambiar contraseña"; else -> "Poner contraseña" }, !trabajando)
    }
    if (paso == Paso.ABRIR) {
        if (olvido) Seguro(textos.olvido, "Conservar", textos.olvidar, !trabajando, { olvido = false }) {
            hacer { if (n.borrarDeDrive()) { olvido = false; probado = false; una = ""; alOlvidar(); null } else "No se ha podido. Inténtalo de nuevo." }
        } else Enlazado("He olvidado la contraseña", !trabajando) { olvido = true }
    }
}

/* ── en un archivo ── */

/** La hoja de «Guardar en un archivo». */
@Composable
fun GuardarCopia(m: Modelo, movil: Movil) {
    val puesta = m.nube.puesta; val ambito = rememberCoroutineScope()
    var una by remember { mutableStateOf("") }; var otra by remember { mutableStateOf("") }; var ver by remember { mutableStateOf(false) }
    var probado by remember { mutableStateOf(false) }; var trabajando by remember { mutableStateOf(false) }; var fallo by remember { mutableStateOf<String?>(null) }
    fun hacer(compartir: Boolean) {
        probado = true; fallo = null
        val clave = if (puesta) null else una
        if (clave != null) {
            if (clave != otra) { fallo = "Las contraseñas no coinciden."; return }
            if (esCorta(clave)) { fallo = "Es demasiado corta. Usa al menos 10 caracteres."; return }
        }
        if (trabajando) return
        trabajando = true
        ambito.launch {
            fallo = probar {
                if (!m.prepararCopia(clave)) "No se ha podido crear el archivo." else {
                    probado = false; una = ""; otra = ""; if (compartir) movil.compartirCopia() else movil.guardarCopia(); m.cerrar(); null
                }
            }
            trabajando = false
        }
    }
    Div { Text("Lleva tus suscripciones, tu patrimonio y tus ajustes, cifrados." + if (puesta) " Se abre con la contraseña de tu copia de Drive." else "") }
    if (m.patrimonioIlegible) Mal("Este $APARATO no puede descifrar el patrimonio guardado, así que el archivo no lo llevará.")
    if (!puesta) AvisoContrasena()
    Form(attrs = { classes("formulario"); attr("novalidate", ""); onSubmit { it.preventDefault(); hacer(false) } }) {
        if (!puesta) {
            Secreto("Contraseña nueva", una, ver, probado && una.isEmpty(), true) { una = it }
            Secreto("Repítela", otra, ver, probado && una != otra, true) { otra = it }
            Enlazado(if (ver) "Ocultar lo escrito" else "Ver lo escrito") { ver = !ver }
        }
        Mal(fallo)
        Mandar(if (trabajando) "Espera…" else "Guardar archivo", !trabajando)
    }
    // solo donde el navegador sabe compartir un archivo así; en los demás repetiría el de guardar
    if (puedeCompartir(m.nombreCopia, TIPO_COPIA)) Botones { Si("Compartir", !trabajando) { hacer(true) } }
}

/** La hoja de «Restaurar desde un archivo»: pide la contraseña si hace falta y enseña lo que trae antes de cambiar nada. */
@Composable
fun RestaurarCopia(m: Modelo) {
    val ambito = rememberCoroutineScope()
    var clave by remember { mutableStateOf("") }; var ver by remember { mutableStateOf(false) }
    var trabajando by remember { mutableStateOf(false) }; var fallo by remember { mutableStateOf<String?>(null) }
    fun hacer(f: suspend () -> String?) { if (trabajando) return; trabajando = true; fallo = null; ambito.launch { fallo = probar(f = f); trabajando = false } }
    val dentro = m.contenidoElegido
    if (dentro == null) {
        fun abrir() { val escrita = clave; if (escrita.isNotEmpty()) hacer { if (m.abrirElegido(escrita)) { clave = ""; null } else "Esa contraseña no abre este archivo." } }
        Div { Text("Escribe la contraseña con la que se guardó este archivo.") }
        Form(attrs = { classes("formulario"); attr("novalidate", ""); onSubmit { it.preventDefault(); abrir() } }) {
            Secreto("Contraseña", clave, ver, false, false) { clave = it }
            Enlazado(if (ver) "Ocultar lo escrito" else "Ver lo escrito") { ver = !ver }
            Mal(fallo)
            Mandar(if (trabajando) "Espera…" else "Abrir el archivo", !trabajando)
        }
        return
    }
    Div { Div({ classes("fuerte") }) { Text("Copia del ${cuando(dentro.guardada)}") }; Div({ classes("suave", "menor") }) { Text(resumen(dentro)) } }
    Cambios(m, dentro, dentro.ajustes)
    Mal(fallo)
    Principal(if (trabajando) "Espera…" else "Restaurar", !trabajando && !m.nube.ocupada) {
        hacer { if (m.restaurarElegido()) { m.cerrar(); null } else "No se ha podido restaurar. Inténtalo de nuevo." }
    }
}

private fun ajustesQueCambian(a: Ajustes, b: Ajustes) = listOfNotNull(
    if (a.tope == b.tope) null else b.tope?.let { "tope de ${dinero(it)} al mes" } ?: "sin tope mensual",
    "tema".takeIf { a.tema != b.tema }, "avisos a las ${b.hora}".takeIf { a.hora != b.hora },
    if (a.bloqueo == b.bloqueo) null else if (b.bloqueo) "con bloqueo al abrir" else "sin bloqueo al abrir",
    "recordatorio de saldos".takeIf { a.avisarSaldos != b.avisarSaldos }, "repaso de suscripciones".takeIf { a.repasoCada != b.repasoCada },
)

/** Qué cambiaría al poner esto. `ajustes`: los que se pondrían; de una versión anterior no se toca ninguno. */
@Composable
private fun Cambios(m: Modelo, c: Contenido, ajustes: Ajustes? = null) {
    val grupos = ArrayList<Pair<String, String>>()
    c.subs?.let { subs ->
        val d = comparar(m.datos.subs, subs)
        for ((titulo, cuales) in listOf("Volverán" to d.vuelven, "Desaparecerán" to d.seVan, "Volverán a como estaban" to d.cambian)) if (cuales.isNotEmpty()) grupos += titulo to cuales.joinToString(", ") { it.nombre }
    }
    val ahora = m.patrimonio?.patrimonio
    if (c.patrimonio != null && ahora != null) {
        val d = compararPatrimonio(ahora, c.patrimonio)
        for ((titulo, cuales) in listOf("Volverán, del patrimonio" to d.vuelven, "Desaparecerán, del patrimonio" to d.seVan, "Volverán a como estaban, del patrimonio" to d.cambian)) if (cuales.isNotEmpty()) grupos += titulo to cuales.joinToString(", ") { it.nombre }
    }
    ajustes?.let { ajustesQueCambian(m.datos.ajustes, it) }?.takeIf { it.isNotEmpty() }?.let { grupos += "Cambiarán, de los ajustes" to it.joinToString(", ") }
    if (grupos.isEmpty()) Pista("Es igual que lo que tienes ahora.")
    for ((titulo, cuales) in grupos) Div {
        Div({ classes("suave", "menor") }) { Text(titulo) }
        Div({ classes("fuerte") }) { Text(cuales) }
    }
    if (c.subs == null) Pista("Solo trae el patrimonio: tus suscripciones no se tocan.")
    if (c.patrimonio == null) Pista("Solo trae las suscripciones: tu patrimonio no se toca.")
}

/* ── las versiones anteriores ── */

private fun traeDe(v: Version) = (if (v.antigua) "De antes de juntarlas · " else "") + when (v.trae) { Trae.TODO -> "Suscripciones y patrimonio"; Trae.SUSCRIPCIONES -> "Solo suscripciones"; Trae.PATRIMONIO -> "Solo patrimonio" }
private fun cuandoDe(v: Version) = v.guardada.takeIf { it.isNotEmpty() }?.let(::cuando) ?: "Copia de antes"

@Composable
private fun UnaVersion(cuandoFue: String, detalle: String, puede: Boolean, alTocar: () -> Unit) = Button({
    classes("linea", "version"); type(ButtonType.Button); if (!puede) attr("disabled", ""); onClick { alTocar() }
}) {
    Span({ classes("linea-texto") }) { Span({ classes("fuerte") }) { Text(cuandoFue) }; Span({ classes("suave", "menor") }) { Text(detalle) } }
    Icono("seguir", 16)
}

@Composable
fun Versiones(m: Modelo) {
    val h: Historial = m.historial ?: return
    val e = h.elegida; val lista = h.lista; val ocupada = m.nube.ocupada
    DisposableEffect(h) { onDispose { h.volver() } }
    val cerrada = h.cerrada
    if (cerrada != null) {
        var clave by remember(cerrada) { mutableStateOf("") }; var ver by remember { mutableStateOf(false) }
        fun abrir() { if (clave.isNotEmpty()) h.abrirCon(clave) }
        Div { Text("${cuandoDe(cerrada)} tiene otra contraseña. Escríbela para verla.") }
        Form(attrs = { classes("formulario"); attr("novalidate", ""); onSubmit { it.preventDefault(); abrir() } }) {
            Secreto("Contraseña", clave, ver, false, false) { clave = it }
            Enlazado(if (ver) "Ocultar lo escrito" else "Ver lo escrito") { ver = !ver }
            Mal(h.fallo)
            Mandar(if (h.abriendo != null) "Espera…" else "Abrir la copia", h.abriendo == null)
        }
        Enlazado("Ver las demás versiones", alTocar = h::volver)
        return
    }
    if (e != null) {
        Div { Div({ classes("fuerte") }) { Text(cuandoDe(e.version)) }; Div({ classes("suave", "menor") }) { Text(resumen(e.dentro)) } }
        Cambios(m, e.dentro)
        Pista("Lo que tienes ahora se guarda también como versión anterior, por si te arrepientes.")
        Mal(h.fallo)
        if (!m.nube.puesta) Pista("Para volver a ella, pon antes la contraseña de la copia en Ajustes.")
        else Principal(if (ocupada) "Espera…" else "Volver a esta versión", !ocupada) { h.recuperar(m::cerrar) }
        Enlazado("Ver las demás versiones", alTocar = h::volver)
        return
    }
    Mal(h.fallo)
    if (lista == null) { if (h.fallo != null) Div { Si("Reintentar") { h.buscar() } } else Div({ classes("suave"); attr("aria-live", "polite") }) { Text("Buscando versiones…") } }
    else if (lista.isEmpty()) Pista("Todavía no hay ninguna. Se guardará una cada vez que cambies algo y se actualice la copia. Quedan las $VERSIONES más recientes.")
    else Div {
        Pista("Se conservan las $VERSIONES más recientes.")
        for (v in lista) UnaVersion(cuandoDe(v), if (h.abriendo == v.archivo) "Abriendo…" else traeDe(v), h.abriendo == null) { h.abrir(v) }
    }
}
