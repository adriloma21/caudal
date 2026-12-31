package com.suscripciones.calendario.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.cobros.cuando
import com.suscripciones.calendario.cobros.cuandoCorto
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.datos.Ajustes
import com.suscripciones.calendario.datos.Contenido
import com.suscripciones.calendario.datos.Contrasena
import com.suscripciones.calendario.datos.EstadoDeNube
import com.suscripciones.calendario.datos.Historial
import com.suscripciones.calendario.datos.Manda
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.Nube
import com.suscripciones.calendario.datos.Parte
import com.suscripciones.calendario.datos.TIPO_COPIA
import com.suscripciones.calendario.datos.VERSIONES
import com.suscripciones.calendario.datos.comparar
import com.suscripciones.calendario.pantallas.patrimonio.comparar
import com.suscripciones.calendario.pantallas.patrimonio.contenidoDe
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.esCorta
import com.suscripciones.calendario.ui.*
import java.time.LocalDate

private fun cuantas(n: Int) = if (n == 1) "1 suscripción" else "$n suscripciones"
/** Lo que trae una copia, dicho corto. */
private fun resumen(c: Contenido) = listOfNotNull(c.subs?.let { cuantas(it.size) }, c.patrimonio?.let { "patrimonio: ${contenidoDe(it)}" }).joinToString(" · ")

/* ── cómo está ── */

/** Cómo está la copia de Drive, en dos palabras. `mal`: está parada y hay que hacer algo. */
class EstadoDeCopia(val texto: String, val mal: Boolean = false)
fun estadoDeDrive(nube: Nube, hoy: LocalDate): EstadoDeCopia {
    if (nube.enlace == null) return EstadoDeCopia(if (nube.ocupada) "Conectando…" else "Sin conectar")
    if (nube.ocupada) return EstadoDeCopia("Copiando…")
    return when (val e = nube.estado) {
        is EstadoDeNube.Choque -> EstadoDeCopia("Parada", true)
        is EstadoDeNube.Parada -> if (e.motivo == Motivo.SIN_RED) EstadoDeCopia("Sin conexión") else EstadoDeCopia("Parada", true)
        EstadoDeNube.SinMirar, is EstadoDeNube.AlDia -> EstadoDeCopia(nube.guardada?.let { cuandoCorto(it, hoy) } ?: "Todavía sin copia")
    }
}
/** Lo que se avisa en las demás pestañas si la copia espera a que se haga algo. */
fun avisoDeLaCopia(nube: Nube): String? {
    if (nube.enlace == null) return null
    val falta = when (val e = nube.estado) {
        is EstadoDeNube.Choque -> return "La copia de Drive no coincide con este $APARATO. Elige cuál conservar."
        is EstadoDeNube.Parada -> when (e.motivo) {
            Motivo.SIN_PERMISO -> "Vuelve a conectar tu cuenta."
            Motivo.CIFRADA -> "Falta su contraseña."
            Motivo.SIN_CONTRASENA -> "Ponle una contraseña."
            Motivo.SIN_ALTA, Motivo.SIN_SERVICIOS, Motivo.CANCELADO, Motivo.SIN_RED, Motivo.ILEGIBLE, Motivo.RECHAZADO, Motivo.OTRO -> return null
        }
        EstadoDeNube.SinMirar, is EstadoDeNube.AlDia -> return null
    }
    return "La copia en Drive está parada. $falta"
}

/* ── los apartados de Ajustes ── */

@Composable
private fun SinPatrimonio(m: Modelo) { if (m.patrimonioIlegible) Fallo("Este $APARATO no puede descifrar el patrimonio guardado, así que la copia no lo lleva. Míralo en Patrimonio.") }

@Composable
fun CopiaEnArchivo(m: Modelo, movil: Movil) {
    DisposableEffect(m) { onDispose { m.olvidarAvisoCopia() } }
    Pista("La misma copia cifrada que la de Drive, en un archivo: para guardarla donde quieras y traerla de vuelta sin Google.")
    SinPatrimonio(m)
    Botones {
        Boton("Guardar en un archivo") { m.abrirPrivada(Abierta.Hoja.GUARDAR_COPIA, movil) }
        Boton("Restaurar desde un archivo", alTocar = movil::abrirCopia)
    }
    m.avisoCopia?.let { Pista(it, vivo = true) }
}

@Composable
fun CopiaEnDrive(m: Modelo, movil: Movil) {
    val nube = m.nube; val libre = !nube.ocupada; val correo = nube.enlace?.correo
    Pista("Tus suscripciones, tu patrimonio y tus ajustes, siempre cifrados.")
    SinPatrimonio(m)
    if (correo == null) {
        Pista("Conecta tu cuenta para guardar la copia en tu Drive y recuperarla en $OTRO_APARATO. Caudal no puede ver tus demás archivos.")
        Fallo(nube.motivo?.texto)
        return Conectar("Conectar con Google", m, movil)
    }
    Doble(correo, if (!libre) "Copiando…" else nube.guardada?.let { "Última copia: ${cuando(it)}" } ?: "Todavía sin copia", vivo = true)
    when (val e = nube.estado) {
        is EstadoDeNube.Choque -> Choque(e, m, libre)
        is EstadoDeNube.Parada -> Parada(e.motivo, m, movil)
        EstadoDeNube.SinMirar, is EstadoDeNube.AlDia -> if (nube.puesta) Puesta(m, movil) else Pista("Mirando tu Drive…")
    }
    Botones { Boton("Versiones anteriores") { m.verVersiones(movil) } }
    Enlace("Desconectar y conservar la copia en Drive", puede = libre, alTocar = nube::desconectar)
}
@Composable
private fun Conectar(texto: String, m: Modelo, movil: Movil) {
    val libre = !m.nube.ocupada
    Botones { BotonFuerte(if (libre) texto else "Conectando…", libre) { m.conectar(movil) } }
}
@Composable
private fun Puesta(m: Modelo, movil: Movil) {
    val libre = !m.nube.ocupada
    Botones {
        Boton("Copiar ahora", puede = libre, alTocar = m.nube::sincronizar)
        Boton("Cambiar contraseña", puede = libre) { m.abrirContrasena(movil) }
    }
    Pista("Si olvidas la contraseña, nadie puede abrir la copia.")
}
@Composable
private fun Parada(motivo: Motivo, m: Modelo, movil: Movil) {
    @Composable fun pedir(explicacion: String, boton: String) { Pista(explicacion); Botones { Boton(boton, puede = !m.nube.ocupada) { m.abrirContrasena(movil) } } }
    when (motivo) {
        Motivo.SIN_PERMISO, Motivo.RECHAZADO -> { Fallo(motivo.texto); Conectar("Volver a conectar", m, movil) }
        Motivo.CIFRADA -> pedir("En tu Drive ya hay una copia. Escribe su contraseña para seguir copiando desde este $APARATO. Mientras tanto no se cambia nada.", "Escribir la contraseña")
        Motivo.SIN_CONTRASENA -> pedir("La copia está parada hasta que le pongas una contraseña.", "Poner contraseña")
        Motivo.SIN_ALTA, Motivo.SIN_SERVICIOS, Motivo.CANCELADO, Motivo.SIN_RED, Motivo.ILEGIBLE, Motivo.OTRO -> {
            Fallo(motivo.texto)
            if (m.nube.puesta) Puesta(m, movil) else Botones { Boton("Reintentar", puede = !m.nube.ocupada, alTocar = m.nube::sincronizar) }
        }
    }
}
/** Hay que elegir entre lo de Drive y lo de aquí. */
@Composable
private fun Choque(e: EstadoDeNube.Choque, m: Modelo, libre: Boolean) {
    val que = when (e.partes.singleOrNull()) {
        Parte.SUSCRIPCIONES -> "las suscripciones distintas"
        Parte.PATRIMONIO -> "el patrimonio distinto"
        null -> "las suscripciones y el patrimonio distintos"
    }
    fun de(subs: Int?, p: Patrimonio?) =
        listOfNotNull(subs?.takeIf { Parte.SUSCRIPCIONES in e.partes }?.let(::cuantas), p?.takeIf { Parte.PATRIMONIO in e.partes }?.let(::contenidoDe)).joinToString(" · ")
    Pista("La copia de Drive y este $APARATO tienen $que. Elige cuál conservar. Lo otro quedará en las versiones anteriores.")
    Eleccion("Lo de Drive", de(e.remota.subs?.size, e.remota.patrimonio) + ", guardado el ${cuando(e.remota.guardada)}", libre) { m.nube.conservar(Manda.DRIVE) }
    Eleccion("Lo de este $APARATO", de(m.datos.subs.size, m.patrimonio?.patrimonio), libre) { m.nube.conservar(Manda.AQUI) }
}

/* ── la contraseña ── */

private enum class Paso(val texto: String, val boton: String) {
    PRIMERA("Con ella se cifran tus suscripciones y tu patrimonio antes de subirlos a tu Drive. Te la pedirá en tus $OTROS_APARATOS.", "Poner contraseña"),
    ABRIR("En tu Drive ya hay una copia. Escribe la contraseña que le pusiste. Si no es la correcta, no se cambia nada.", "Abrir la copia"),
    CAMBIAR("La copia y sus versiones anteriores se volverán a cifrar con la nueva. En tus $OTROS_APARATOS te la pedirá.", "Cambiar contraseña"),
}
/** null: todavía no se sabe si en Drive hay una copia. */
private fun pasoDe(nube: Nube): Paso? = when {
    nube.puesta -> Paso.CAMBIAR
    nube.motivo == Motivo.CIFRADA -> Paso.ABRIR
    nube.motivo == Motivo.SIN_CONTRASENA -> Paso.PRIMERA
    else -> null
}

/** La hoja donde se pone, se escribe o se cambia la contraseña de la copia. */
@Composable
fun ContrasenaDeCopias(m: Modelo) {
    val nube = m.nube; val tarea = recordarTarea()
    // decidido el paso, la hoja no cambia sola: ni mientras se trabaja ni mientras baja
    var decidido by remember { mutableStateOf(pasoDe(nube)) }
    if (nube.enlace == null) return Parrafo("Conecta antes tu cuenta de Google en Ajustes.")
    val paso = decidido ?: pasoDe(nube)?.also { decidido = it } ?: return Mirando(nube)
    val clave = remember(paso) { ClaveEscrita(paso != Paso.ABRIR) }
    Parrafo(paso.texto)
    PedirClave(clave, paso.boton, tarea) { texto ->
        when (if (paso == Paso.CAMBIAR) nube.cambiar(texto) else nube.poner(texto)) {
            Contrasena.BIEN -> { m.cerrar(); null }
            Contrasena.CORTA -> CORTA
            Contrasena.NO_ES -> { decidido = Paso.ABRIR; "Esa contraseña no abre la copia de tu Drive." }
        }
    }
    if (paso == Paso.ABRIR) Olvidada(tarea) { if (nube.borrarDeDrive()) { decidido = Paso.PRIMERA; null } else "No se ha podido. Inténtalo de nuevo." }
}
@Composable
private fun Mirando(nube: Nube) {
    LaunchedEffect(nube) { if (!nube.ocupada && nube.motivo == null) nube.sincronizar() }
    val motivo = nube.motivo?.takeUnless { nube.ocupada } ?: return Parrafo("Mirando si ya hay una copia en tu Drive…", vivo = true)
    Fallo(motivo.texto)
    Botones { Boton("Reintentar", alTocar = nube::sincronizar) }
}
@Composable
private fun Olvidada(tarea: Tarea, borrar: suspend () -> String?) {
    var seguro by remember { mutableStateOf(false) }
    if (!seguro) return Enlace("He olvidado la contraseña", puede = !tarea.enMarcha) { seguro = true }
    Confirmar(
        "Sin la contraseña nadie puede abrir esa copia. Puedes empezar otra: la de Drive se borrará con sus versiones. Lo de este $APARATO no se toca.",
        "Empezar otra", puede = !tarea.enMarcha, alNo = { seguro = false },
    ) { tarea.hacer(borrar) }
}

/* ── en un archivo ── */

/** La hoja de «Guardar en un archivo». */
@Composable
fun GuardarCopia(m: Modelo, movil: Movil) {
    val tarea = recordarTarea(); val clave = remember { ClaveEscrita(nueva = true) }
    suspend fun guardar(contrasena: String?, hacer: () -> Unit): String? {
        if (!m.prepararCopia(contrasena)) return "No se ha podido crear el archivo."
        hacer(); m.cerrar()
        return null
    }
    Parrafo("Lleva tus suscripciones, tu patrimonio y tus ajustes, cifrados." + if (m.nube.puesta) " Se abre con la contraseña de tu copia de Drive." else "")
    SinPatrimonio(m)
    val libre = !tarea.enMarcha; val compartir = movil.puedeCompartir(m.nombreCopia, TIPO_COPIA)
    if (m.nube.puesta) {
        Fallo(tarea.fallo)
        Principal(if (libre) "Guardar archivo" else ESPERA, puede = libre) { tarea.hacer { guardar(null, movil::guardarCopia) } }
        if (compartir) Botones { Boton("Compartir", puede = libre) { tarea.hacer { guardar(null, movil::compartirCopia) } } }
    } else {
        PedirClave(clave, "Guardar archivo", tarea) { guardar(it, movil::guardarCopia) }
        if (compartir) Botones { Boton("Compartir", puede = libre) { clave.leer()?.let { t -> tarea.hacer { if (esCorta(t)) CORTA else guardar(t, movil::compartirCopia) } } } }
    }
}

/** La hoja de «Restaurar desde un archivo»: pide la contraseña si hace falta y enseña lo que trae antes de cambiar nada. */
@Composable
fun RestaurarCopia(m: Modelo) {
    val tarea = recordarTarea(); val dentro = m.elegido?.dentro
    if (dentro == null) {
        Parrafo("Escribe la contraseña con la que se guardó este archivo.")
        return PedirClave(remember { ClaveEscrita(nueva = false) }, "Abrir el archivo", tarea) { if (m.abrirElegido(it)) null else "Esa contraseña no abre este archivo." }
    }
    Doble("Copia del ${cuando(dentro.guardada)}", resumen(dentro))
    Cambios(m, dentro, dentro.ajustes)
    Fallo(tarea.fallo)
    Principal(if (tarea.enMarcha) ESPERA else "Restaurar", puede = !tarea.enMarcha && !m.nube.ocupada) {
        tarea.hacer { if (m.restaurarElegido()) { m.cerrar(); null } else "No se ha podido restaurar. Inténtalo de nuevo." }
    }
}

private fun ajustesQueCambian(a: Ajustes, b: Ajustes) = listOfNotNull(
    if (a.tope == b.tope) null else b.tope?.let { "tope de ${dinero(it)} al mes" } ?: "sin tope mensual",
    "tema".takeIf { a.tema != b.tema }, "avisos a las ${b.hora}".takeIf { a.hora != b.hora },
    if (a.bloqueo == b.bloqueo) null else if (b.bloqueo) "con bloqueo al abrir" else "sin bloqueo al abrir",
    "recordatorio de saldos".takeIf { a.avisarSaldos != b.avisarSaldos }, "repaso de suscripciones".takeIf { a.repasoCada != b.repasoCada },
)
/** Qué cambiaría al poner `c`, por grupos. */
private fun cambiosDe(m: Modelo, c: Contenido, ajustes: Ajustes?): List<Pair<String, List<String>>> {
    val subs = c.subs?.let { comparar(m.datos.subs, it) }; val ahora = m.patrimonio?.patrimonio
    val suyo = c.patrimonio?.let { p -> ahora?.let { comparar(it, p) } }
    return listOf(
        "Volverán" to subs?.vuelven.orEmpty().map { it.nombre },
        "Desaparecerán" to subs?.seVan.orEmpty().map { it.nombre },
        "Volverán a como estaban" to subs?.cambian.orEmpty().map { it.nombre },
        "Volverán, del patrimonio" to suyo?.vuelven.orEmpty().map { it.nombre },
        "Desaparecerán, del patrimonio" to suyo?.seVan.orEmpty().map { it.nombre },
        "Volverán a como estaban, del patrimonio" to suyo?.cambian.orEmpty().map { it.nombre },
        "Cambiarán, de los ajustes" to ajustes?.let { ajustesQueCambian(m.datos.ajustes, it) }.orEmpty(),
    ).filter { it.second.isNotEmpty() }
}
/** `ajustes`: los que se pondrían; de una versión anterior no se toca ninguno. */
@Composable
private fun Cambios(m: Modelo, c: Contenido, ajustes: Ajustes? = null) {
    val grupos = cambiosDe(m, c, ajustes)
    if (grupos.isEmpty()) Pista("Es igual que lo que tienes ahora.")
    for ((titulo, cuales) in grupos) Grupo(titulo, cuales.joinToString(", "))
    if (c.subs == null) Pista("Solo trae el patrimonio: tus suscripciones no se tocan.")
    if (c.patrimonio == null) Pista("Solo trae las suscripciones: tu patrimonio no se toca.")
}

/* ── las versiones anteriores ── */

@Composable
fun Versiones(m: Modelo) {
    val h = m.historial ?: return
    DisposableEffect(h) { onDispose { h.volver() } }
    when (val v = h.vista) {
        Historial.Vista.Lista -> ListaDeVersiones(h)
        is Historial.Vista.Cerrada -> {
            Parrafo("La copia del ${cuando(v.version.guardada)} tiene otra contraseña. Escríbela para verla.")
            PedirClave(remember(v) { ClaveEscrita(nueva = false) }, "Abrir la copia", recordarTarea()) { h.abrir(v.version, it) }
            Enlace("Ver las demás versiones", alTocar = h::volver)
        }
        is Historial.Vista.Dentro -> {
            Doble(cuando(v.version.guardada), resumen(v.contenido))
            Cambios(m, v.contenido)
            Pista("Lo que tienes ahora se guarda también como versión anterior, por si te arrepientes.")
            Fallo(h.fallo)
            if (!m.nube.puesta) Pista("Para volver a ella, pon antes la contraseña de la copia en Ajustes.")
            else Principal(if (m.nube.ocupada) ESPERA else "Volver a esta versión", puede = !m.nube.ocupada) { h.recuperar(v.contenido, m::cerrar) }
            Enlace("Ver las demás versiones", alTocar = h::volver)
        }
    }
}
@Composable
private fun ListaDeVersiones(h: Historial) {
    val lista = h.lista
    Fallo(h.fallo)
    if (lista == null) return if (h.fallo == null) Parrafo("Buscando versiones…", vivo = true) else Botones { Boton("Reintentar", alTocar = h::buscar) }
    if (lista.isEmpty()) return Parrafo("Todavía no hay ninguna. Se guardará una cada vez que cambies algo y se actualice la copia. Quedan las $VERSIONES más recientes.")
    Pista("Se conservan las $VERSIONES más recientes.")
    Filas { for (v in lista) Fila(cuando(v.guardada), if (h.abriendo == v.archivo) "Abriendo…" else "Suscripciones y patrimonio", h.abriendo == null) { h.mirar(v) } }
}
