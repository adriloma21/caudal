package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.ModeloPatrimonio
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.cuando
import com.suscripciones.calendario.datos.EnDrive
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.VERSIONES
import com.suscripciones.calendario.datos.Version
import com.suscripciones.calendario.datos.comparar
import com.suscripciones.calendario.pantallas.patrimonio.comparar
import com.suscripciones.calendario.pantallas.patrimonio.contenidoDe
import com.suscripciones.calendario.patrimonio.ConContrasena
import com.suscripciones.calendario.patrimonio.Contrasena
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.ui.APARATO
import com.suscripciones.calendario.ui.OTRO_APARATO
import com.suscripciones.calendario.ui.OTROS_APARATOS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.onSubmit
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/* La copia en Google Drive: la de las suscripciones y la del patrimonio, sus contraseñas y sus versiones anteriores. */

private fun cuantas(n: Int) = if (n == 1) "1 suscripción" else "$n suscripciones"

/** Hace algo con la copia y devuelve qué ha fallado, dicho para la persona; null si ha ido bien. */
private suspend fun probar(ilegible: String = Motivo.ILEGIBLE.texto, f: suspend () -> String?): String? =
    try { f() } catch (e: CancellationException) { throw e } catch (e: FalloNube) { if (e.motivo == Motivo.ILEGIBLE) ilegible else e.motivo.texto } catch (_: Exception) { Motivo.OTRO.texto }

@Composable
private fun Si(texto: String, puede: Boolean = true, clases: String = "boton", alTocar: () -> Unit) = Button({
    classes(*clases.split(' ').toTypedArray()); type(ButtonType.Button); if (!puede) attr("disabled", ""); onClick { alTocar() }
}) { Text(texto) }

@Composable
private fun Enlazado(texto: String, puede: Boolean = true, alTocar: () -> Unit) = Div { Si(texto, puede, "enlace", alTocar) }

/** Pregunta en el sitio antes de dejar de proteger o de copiar, con los dos botones que dice el móvil. */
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

/** El apartado de las suscripciones en Ajustes. `alDesconectar`: para que el navegador olvide también su llave. */
@Composable
fun CopiaSuscripciones(m: Modelo, movil: Movil, disponible: Boolean, alDesconectar: () -> Unit) {
    val nube = m.nube; val e = nube.enlace; val choque = nube.choque; val libre = !nube.ocupada; val problema = nube.problema
    if (!disponible) {
        Pista("Todavía no se puede conectar con Google desde la web. Tus datos están solo en este navegador.")
        return
    }
    if (e == null) Pista("Ahora tus datos están solo en este $APARATO. Conecta tu cuenta para guardar una copia en tu Drive y recuperarla en $OTRO_APARATO. Caudal no puede ver tus demás archivos.")
    else if (choque == null) Div({ attr("aria-live", "polite") }) {
        Div({ classes("fuerte") }) { Text(e.correo) }
        Div({ classes("suave", "menor") }) { Text(if (!libre) "Copiando…" else e.guardada?.let { "Última copia: ${cuando(it)}" } ?: "Todavía sin copia") }
    }
    Mal(problema?.texto)
    if (choque != null) {
        Pista("La copia de Drive y este $APARATO tienen datos distintos. Elige cuál conservar. La otra quedará en las versiones anteriores.")
        Lado("La de Drive", "${cuantas(choque.subs.size)}, guardada el ${cuando(choque.guardada)}", libre) { nube.conservar(true) }
        Lado("La de este $APARATO", cuantas(m.datos.subs.size), libre) { nube.conservar(false) }
    } else Div({ classes("fila", "botones") }) {
        if (e == null || problema == Motivo.SIN_PERMISO || problema == Motivo.RECHAZADO) Si(if (!libre) "Conectando…" else if (e != null) "Volver a conectar" else "Conectar con Google", libre, "boton negro") { m.conectar(movil) }
        else Si("Copiar ahora", libre) { nube.sincronizar() }
        if (e != null) Si("Versiones anteriores") { m.verVersiones() }
    }
    if (e != null && choque == null) Cifrado(m, libre)
    if (e != null) Enlazado("Desconectar y conservar la copia en Drive", libre) { nube.desconectar(); alDesconectar() }
}

/** Si las copias van cifradas, y qué hacer cuando falta la contraseña o en otro aparato se ha quitado. */
@Composable
private fun Cifrado(m: Modelo, libre: Boolean) {
    val nube = m.nube; val c = nube.candado; var seguro by remember { mutableStateOf(false) }
    val abrir = { m.abrir(Abierta.Contrasena) }
    @Composable fun botones(vararg cuales: Pair<String, () -> Unit>) = Div({ classes("fila", "botones") }) { for ((texto, hacer) in cuales) Si(texto, libre, alTocar = hacer) }
    if (!c.puesto) {
        Div({ classes("fuerte") }) { Text("Copias sin cifrar") }
        Pista("Quien consiguiera estas copias podría leer tus suscripciones. Puedes cifrarlas con una contraseña que solo sepas tú.")
        if (c.repasar) Pista("Alguna versión anterior sigue cifrada en tu Drive. Se le quitará en la próxima copia.")
        return botones("Cifrar con contraseña" to abrir)
    }
    if (nube.problema == Motivo.DESCIFRADA) {
        Pista("La contraseña se ha quitado en $OTRO_APARATO, o las copias son de antes de ponerla. Si vuelves a cifrarlas, te pedirá la contraseña en los demás.")
        return botones("Volver a cifrar" to { if (c.llave != null) nube.volverACifrar() else abrir() }, "Dejar sin cifrar" to { nube.dejarDeCifrar(); Unit })
    }
    if (c.llave == null) {
        if (nube.enDrive == EnDrive.NADA) {
            Pista("Ya no hay ninguna copia en tu Drive. Pon una contraseña para volver a copiar, o sigue sin cifrar.")
            botones("Poner contraseña" to abrir, "Seguir sin cifrar" to { nube.dejarDeCifrar(); Unit })
        } else {
            Pista("Escribe la contraseña de tus copias para seguir copiando desde este $APARATO. Mientras tanto no se cambia nada, ni aquí ni en tu Drive.")
            botones("Escribir la contraseña" to abrir)
        }
        return
    }
    Div({ classes("fuerte") }) { Text("Copias cifradas con tu contraseña") }
    Pista("Si la olvidas, nadie puede recuperar las copias. En este $APARATO tus suscripciones siguen guardadas sin cifrar.")
    if (c.repasar) Pista("Alguna versión anterior aún no está cifrada con esta contraseña. Se intentará de nuevo en la próxima copia.")
    if (seguro) Seguro("La copia de tu Drive y sus versiones anteriores volverán a guardarse sin cifrar, y quien las consiguiera podría leerlas.", "Seguir cifrando", "Dejar de cifrar", libre, { seguro = false }) { seguro = false; nube.dejarDeCifrar() }
    else {
        botones("Cambiar contraseña" to abrir)
        Enlazado("Dejar de cifrar las copias", libre) { seguro = true }
    }
}

/** El apartado del patrimonio en Ajustes. */
@Composable
fun CopiaPatrimonio(p: ModeloPatrimonio, disponible: Boolean) {
    val n = p.nube; val libre = !n.ocupada; val poner = { p.abrir(HojaPatrimonio.Contrasena) }
    if (p.cuenta == null) {
        Pista(if (disponible) "Tu patrimonio está solo en este navegador. Para guardar también una copia en tu Drive, conecta antes tu cuenta de Google." else "Tu patrimonio está solo en este navegador.")
        return
    }
    if (!n.puesta) {
        LaunchedEffect(p.cuenta, n.ocupada) { if (n.hayEnDrive == null && !n.ocupada && n.problema == null) n.mirar() }
        val hay = n.hayEnDrive == true
        Pista(if (hay) "En tu Drive hay una copia de tu patrimonio. Escribe su contraseña para traerla a este $APARATO." else "Tu patrimonio está solo en este $APARATO. La copia va aparte de la de tus suscripciones y cifrada: ponle una contraseña que solo sepas tú.")
        Mal(n.problema?.texto)
        Div { Si(if (hay) "Escribir la contraseña" else "Poner contraseña", alTocar = poner) }
        return
    }
    val choque = n.choque; val problema = n.problema
    if (choque != null) {
        Pista("El patrimonio de Drive y el de este $APARATO son distintos. Elige cuál conservar. El otro quedará en las versiones anteriores.")
        Lado("El de Drive", contenidoDe(choque) + (n.guardada?.let { ", guardado el ${cuando(it)}" } ?: ""), libre) { n.conservar(true) }
        Lado("El de este $APARATO", contenidoDe(p.patrimonio), libre) { n.conservar(false) }
        Mal(problema?.texto)
        return
    }
    Div({ attr("aria-live", "polite") }) {
        Div({ classes("fuerte") }) { Text(if (!libre) "Copiando…" else if (problema != null) "Sin copiar los últimos cambios" else if (n.guardada != null) "Al día y cifrada" else "Todavía sin copia") }
        n.guardada?.let { Div({ classes("suave", "menor") }) { Text("Última copia: ${cuando(it)}") } }
    }
    Mal(problema?.texto)
    Div({ classes("fila", "botones") }) {
        Si("Copiar ahora", libre) { n.sincronizar() }
        Si("Versiones anteriores") { p.abrir(HojaPatrimonio.Versiones) }
        Si("Cambiar contraseña", libre, alTocar = poner)
    }
    var seguro by remember { mutableStateOf(false) }
    if (seguro) Seguro("Este $APARATO dejará de copiar tu patrimonio. La copia se queda en tu Drive y, para volver a usarla, necesitarás la contraseña.", "Seguir copiando", "Dejar de copiar", libre, { seguro = false }) { seguro = false; n.quitar() }
    else Enlazado("Dejar de copiar desde este $APARATO", libre) { seguro = true }
}

/* ── la contraseña ── */

private enum class Paso { MIRANDO, PRIMERA, ABRIR, CAMBIAR }

/** Lo que se explica en cada paso. `olvido`: qué se pierde al borrar la copia que no se puede abrir. */
private class TextosContrasena(val primera: String, val abrir: String, val cambiar: String, val olvido: String)

@Composable
fun ContrasenaDeSuscripciones(m: Modelo) = PonerContrasena(
    m.nube,
    TextosContrasena(
        "Con ella se cifran tus suscripciones antes de subirlas a tu Drive. Las versiones anteriores que ya hay allí, hasta $VERSIONES, también se cifran, y las que se podían leer se borran. Te la pedirá en tus $OTROS_APARATOS. Es aparte de la del patrimonio.",
        "Las copias de tu Drive están cifradas. Escribe la contraseña que les pusiste. Si no es la correcta, no se cambia nada.",
        "La copia y sus versiones anteriores se volverán a cifrar con la nueva. En tus $OTROS_APARATOS te la pedirá.",
        "Sin la contraseña nadie puede abrir esas copias. Si las borras, se perderán para siempre con sus versiones anteriores. Lo de este $APARATO no se toca, y podrás volver a copiarlo con otra contraseña.",
    ),
    m::cerrar,
)

@Composable
fun ContrasenaDePatrimonio(p: ModeloPatrimonio) {
    if (p.cuenta == null) return Pista("Conecta antes tu cuenta de Google en Ajustes.")
    PonerContrasena(
        p.nube,
        TextosContrasena(
            "Con ella se cifra tu patrimonio antes de subirlo a tu Drive. Te la pedirá al recuperarlo en $OTRO_APARATO.",
            "En tu Drive ya hay una copia de tu patrimonio. Escribe la contraseña que le pusiste.",
            "La copia se volverá a cifrar con la nueva. En tus $OTROS_APARATOS te la pedirá.",
            "Sin la contraseña nadie puede abrir esa copia. Si la borras, se perderá para siempre con sus versiones anteriores y podrás empezar otra. Lo de este $APARATO no se toca.",
        ),
        p::cerrar,
    )
}

@Composable
private fun Secreto(nombre: String, valor: String, ver: Boolean, mal: Boolean, nueva: Boolean, alEscribir: (String) -> Unit) = Label(attrs = { classes("campo") }) {
    Span { Text(nombre) }
    Input(if (ver) InputType.Text else InputType.Password) {
        value(valor); attr("autocomplete", if (nueva) "new-password" else "current-password"); attr("autocapitalize", "none"); attr("spellcheck", "false")
        if (mal) attr("aria-invalid", "true"); onInput { alEscribir(it.value) }
    }
}

/** Poner la contraseña de una copia por primera vez, abrir la que ya hay o cambiarla. */
@Composable
private fun PonerContrasena(n: ConContrasena, textos: TextosContrasena, alCerrar: () -> Unit) {
    val ambito = rememberCoroutineScope()
    var una by remember { mutableStateOf("") }; var otra by remember { mutableStateOf("") }; var ver by remember { mutableStateOf(false) }
    var trabajando by remember { mutableStateOf(false) }; var hecho by remember { mutableStateOf(false) }; var probado by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf<String?>(null) }; var olvido by remember { mutableStateOf(false) }
    // al acertar cambia lo que hay puesto, pero esta hoja sigue igual mientras se cierra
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
                Contrasena.BIEN -> { hecho = true; una = ""; otra = ""; alCerrar(); null }
                Contrasena.CORTA -> "Es demasiado corta. Usa al menos 10 caracteres."
                Contrasena.NO_ES -> "Esa contraseña no abre la copia de tu Drive."
            }
        }
    }

    Div { Text(when (paso) { Paso.ABRIR -> textos.abrir; Paso.CAMBIAR -> textos.cambiar; else -> textos.primera }) }
    if (nueva) Div({ classes("borrar") }) {
        Span({ classes("fuerte") }) { Text("Si la olvidas, nadie puede recuperarla") }
        Span { Text("Ni Google ni Caudal la saben. Perderías la copia. Guárdala en un gestor de contraseñas o apúntala en un sitio seguro.") }
    }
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
        Button({ classes("boton", "negro", "guardar"); type(ButtonType.Submit); if (trabajando) attr("disabled", "") }) {
            Text(if (trabajando) "Espera…" else when (paso) { Paso.ABRIR -> "Abrir la copia"; Paso.CAMBIAR -> "Cambiar contraseña"; else -> "Poner contraseña" })
        }
    }
    if (paso == Paso.ABRIR) {
        if (olvido) Confirmar(textos.olvido, "Borrar la copia", { olvido = false }) {
            hacer { if (n.borrarDeDrive()) { olvido = false; probado = false; una = ""; null } else "No se ha podido borrar. Inténtalo de nuevo." }
        } else Enlazado("He olvidado la contraseña", !trabajando) { olvido = true }
    }
}

/* ── las versiones anteriores ── */

@Composable
private fun Diferentes(grupos: List<Pair<String, List<String>>>) {
    for ((titulo, cuales) in grupos) if (cuales.isNotEmpty()) Div {
        Div({ classes("suave", "menor") }) { Text(titulo) }
        Div({ classes("fuerte") }) { Text(cuales.joinToString(", ")) }
    }
}

@Composable
private fun UnaVersion(guardada: String, detalle: String, puede: Boolean, alTocar: () -> Unit) = Button({
    classes("linea", "version"); type(ButtonType.Button); if (!puede) attr("disabled", ""); onClick { alTocar() }
}) {
    Span({ classes("linea-texto") }) { Span({ classes("fuerte") }) { Text(cuando(guardada)) }; Span({ classes("suave", "menor") }) { Text(detalle) } }
    Icono("seguir", 16)
}

private const val SIN_VERSIONES = "Todavía no hay ninguna. Se guardará una cada vez que cambies algo y se actualice la copia. Quedan las $VERSIONES más recientes."

@Composable
fun VersionesDeSuscripciones(m: Modelo) {
    val h = m.historial ?: return
    val subs: List<Suscripcion> = m.datos.subs; val e = h.elegida; val lista = h.lista
    if (e != null) {
        val d = remember(subs, e) { comparar(subs, e.subs) }; val igual = d.vuelven.isEmpty() && d.seVan.isEmpty() && d.cambian.isEmpty()
        Div { Div({ classes("fuerte") }) { Text(cuando(e.version.guardada)) }; Div({ classes("suave", "menor") }) { Text(cuantas(e.subs.size)) } }
        if (igual) Pista("Es igual que lo que tienes ahora.")
        else Diferentes(listOf("Volverán" to d.vuelven.map { it.nombre }, "Desaparecerán" to d.seVan.map { it.nombre }, "Volverán a como estaban" to d.cambian.map { it.nombre }))
        if (!igual) Pista("Lo que tienes ahora se guarda también como versión anterior, por si te arrepientes.")
        Mal(h.fallo)
        if (!igual) Principal(if (m.nube.ocupada) "Espera…" else "Volver a esta versión", !m.nube.ocupada) { h.recuperar(m::cerrar) }
        Enlazado("Ver las demás versiones", alTocar = h::volver)
        return
    }
    Mal(h.fallo)
    if (lista == null) { if (h.fallo != null) Div { Si("Reintentar") { h.buscar() } } else Div({ classes("suave"); attr("aria-live", "polite") }) { Text("Buscando versiones…") } }
    else if (lista.isEmpty()) Pista(SIN_VERSIONES)
    else Div {
        Pista("Se conservan las $VERSIONES más recientes.")
        for (v in lista) UnaVersion(v.guardada, if (h.abriendo == v.archivo) "Abriendo…" else if (v.cuantas == 0) "Cifrada" else cuantas(v.cuantas), h.abriendo == null) { h.abrir(v) }
    }
}

@Composable
fun VersionesDePatrimonio(p: ModeloPatrimonio) {
    val n = p.nube; val ambito = rememberCoroutineScope()
    var lista by remember { mutableStateOf<List<Version>?>(null) }; var elegida by remember { mutableStateOf<Pair<Version, Patrimonio>?>(null) }
    var trabajando by remember { mutableStateOf<String?>(null) }; var fallo by remember { mutableStateOf<String?>(null) }
    fun hacer(que: String, f: suspend () -> String?) { if (trabajando != null) return; trabajando = que; fallo = null; ambito.launch { fallo = probar("Esta versión no se puede leer. Prueba con otra.", f); trabajando = null } }
    fun leer() = hacer("lista") { lista = n.versiones(); null }
    LaunchedEffect(Unit) { leer() }
    val e = elegida; val todas = lista
    if (e != null) {
        val d = remember(p.patrimonio, e) { comparar(p.patrimonio, e.second) }
        Div { Div({ classes("fuerte") }) { Text(cuando(e.first.guardada)) }; Div({ classes("suave", "menor") }) { Text(contenidoDe(e.second)) } }
        if (d.ninguna) Pista("Es igual que lo que tienes ahora.")
        else {
            Diferentes(listOf("Volverán" to d.vuelven.map { it.nombre }, "Desaparecerán" to d.seVan.map { it.nombre }, "Volverán a como estaban" to d.cambian.map { it.nombre }))
            Pista("Lo que tienes ahora se guarda también como versión anterior, por si te arrepientes.")
        }
        Mal(fallo)
        if (!d.ninguna) Principal(if (trabajando != null) "Espera…" else "Volver a esta versión", trabajando == null && !n.ocupada) {
            hacer("recuperar") { if (n.recuperar(e.second)) { p.cerrar(); null } else "No se ha podido recuperar. No se ha cambiado nada; inténtalo de nuevo." }
        }
        Enlazado("Ver las demás versiones", trabajando == null) { elegida = null; fallo = null }
        return
    }
    Mal(fallo)
    if (todas == null) { if (fallo != null) Div { Si("Reintentar") { leer() } } else Div({ classes("suave"); attr("aria-live", "polite") }) { Text("Buscando versiones…") } }
    else if (todas.isEmpty()) Pista(SIN_VERSIONES)
    else Div {
        Pista("Se conservan las $VERSIONES más recientes.")
        for (v in todas) UnaVersion(v.guardada, if (trabajando == v.archivo) "Abriendo…" else "Ver qué cambiaría", trabajando == null) { hacer(v.archivo) { elegida = v to n.abrir(v); null } }
    }
}
