package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.cobros.cuando
import com.suscripciones.calendario.cobros.cuandoCorto
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.datos.Ajustes
import com.suscripciones.calendario.datos.ConContrasena
import com.suscripciones.calendario.datos.Contenido
import com.suscripciones.calendario.datos.Contrasena
import com.suscripciones.calendario.datos.Historial
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.Nube
import com.suscripciones.calendario.datos.Parte
import com.suscripciones.calendario.datos.Trae
import com.suscripciones.calendario.datos.VERSIONES
import com.suscripciones.calendario.datos.Version
import com.suscripciones.calendario.datos.ajustes
import com.suscripciones.calendario.datos.comparar
import com.suscripciones.calendario.pantallas.patrimonio.Aviso
import com.suscripciones.calendario.pantallas.patrimonio.Confirmar
import com.suscripciones.calendario.pantallas.patrimonio.PonerContrasena
import com.suscripciones.calendario.pantallas.patrimonio.Secreto
import com.suscripciones.calendario.pantallas.patrimonio.TextosContrasena
import com.suscripciones.calendario.pantallas.patrimonio.comparar as compararPatrimonio
import com.suscripciones.calendario.pantallas.patrimonio.contenidoDe
import com.suscripciones.calendario.pantallas.patrimonio.probar
import com.suscripciones.calendario.patrimonio.esCorta
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Enlace
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.APARATO
import com.suscripciones.calendario.ui.OTRO_APARATO
import com.suscripciones.calendario.ui.OTROS_APARATOS
import java.time.LocalDate
import kotlinx.coroutines.launch

private fun cuantas(n: Int) = if (n == 1) "1 suscripción" else "$n suscripciones"
/** Lo que trae una copia, dicho corto. */
private fun resumen(c: Contenido) = listOfNotNull(c.subs?.let { cuantas(it.size) }, c.patrimonio?.let { "patrimonio: ${contenidoDe(it)}" }).joinToString(" · ")
private fun deQue(p: Parte) = if (p == Parte.SUSCRIPCIONES) "las suscripciones" else "el patrimonio"
private fun distintas(partes: Collection<Parte>) = when (partes.singleOrNull()) { Parte.SUSCRIPCIONES -> "distintas"; Parte.PATRIMONIO -> "distinto"; null -> "distintos" }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Botones(contenido: @Composable () -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { contenido() }

/** Cómo está la copia de Drive, en dos palabras. `mal`: está parada y hay que hacer algo. */
class EstadoDeCopia(val texto: String, val mal: Boolean = false)
fun estadoDeDrive(nube: Nube, hoy: LocalDate): EstadoDeCopia = when {
    nube.enlace == null -> EstadoDeCopia(if (nube.ocupada) "Conectando…" else "Sin conectar")
    nube.ocupada -> EstadoDeCopia("Copiando…")
    nube.problema == Motivo.SIN_RED -> EstadoDeCopia("Sin conexión")
    nube.problema != null || nube.choque != null || nube.antiguaCerrada != null || !nube.puesta -> EstadoDeCopia("Parada", true)
    else -> EstadoDeCopia(nube.guardada?.let { cuandoCorto(it, hoy) } ?: "Todavía sin copia")
}

@Composable
private fun SinPatrimonio(m: Modelo) { if (m.patrimonioIlegible) Fallo("Este ${APARATO} no puede descifrar el patrimonio guardado, así que la copia no lo recoge. Míralo en su pestaña.") }

@Composable
fun CopiaEnDrive(m: Modelo, movil: Movil) {
    Suave("Tus suscripciones, tu patrimonio y tus ajustes, siempre cifrados.", tamano = 14.sp)
    SinPatrimonio(m)
    EnDrive(m, movil)
}

@Composable
fun CopiaEnArchivo(m: Modelo, movil: Movil) {
    DisposableEffect(m) { onDispose { m.olvidarAvisoCopia() } }
    Suave("La misma copia cifrada que la de Drive, en un archivo: para guardarla donde quieras y traerla de vuelta sin Google.", tamano = 14.sp)
    SinPatrimonio(m)
    Botones { Boton("Guardar en un archivo") { m.abrirDesdeAjustes(Abierta.GuardarCopia) }; Boton("Restaurar desde un archivo", alTocar = movil::abrirCopia) }
    m.avisoCopia?.let { Suave(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 14.sp) }
}

@Composable
private fun EnDrive(m: Modelo, movil: Movil) {
    val nube = m.nube; val e = nube.enlace; val choque = nube.choque; val libre = !nube.ocupada; val problema = nube.problema
    if (e == null) {
        Suave("Conecta tu cuenta para guardar la copia en tu Drive y recuperarla en ${OTRO_APARATO}. La app no puede ver tus demás archivos.", tamano = 14.sp)
        Fallo(problema?.texto)
        return Botones { Boton(if (!libre) "Conectando…" else "Conectar con Google", puede = libre) { m.conectar(movil) } }
    }
    val sinPermiso = problema == Motivo.SIN_PERMISO || problema == Motivo.RECHAZADO
    // lo que falta de contraseñas se explica abajo, con su botón
    val explicado = problema == Motivo.CIFRADA || problema == Motivo.SIN_CONTRASENA || problema == Motivo.ANTIGUA
    Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        Texto(e.correo); Suave(if (!libre) "Copiando…" else nube.guardada?.let { "Última copia: ${cuando(it)}" } ?: "Todavía sin copia")
    }
    if (!explicado) Fallo(problema?.texto)
    val cerrada = nube.antiguaCerrada
    val contrasena = { m.abrirContrasena(movil) }
    if (sinPermiso) Botones { Boton(if (!libre) "Conectando…" else "Volver a conectar", puede = libre) { m.conectar(movil) } }
    else if (choque != null) {
        val delPatrimonio = m.patrimonio?.patrimonio
        Suave("La copia de Drive y este ${APARATO} tienen ${choque.partes.joinToString(" y ") { deQue(it) }} ${distintas(choque.partes)}. Elige cuál conservar. Lo otro quedará en las versiones anteriores.", tamano = 14.sp)
        fun de(subs: Int?, patrimonio: String?) = listOfNotNull(subs?.takeIf { Parte.SUSCRIPCIONES in choque.partes }?.let(::cuantas), patrimonio?.takeIf { Parte.PATRIMONIO in choque.partes }).joinToString(" · ")
        Lado("Lo de Drive", de(choque.remota.subs?.size, choque.remota.patrimonio?.let(::contenidoDe)) + ", guardado el ${cuando(choque.remota.guardada)}", libre) { nube.conservar(true) }
        Lado("Lo de este ${APARATO}", de(m.datos.subs.size, delPatrimonio?.let(::contenidoDe)), libre) { nube.conservar(false) }
    } else if (!nube.puesta) {
        LaunchedEffect(e.correo, nube.ocupada) { if (nube.hayEnDrive == null && !nube.ocupada && nube.problema == null) nube.mirar() }
        when (nube.hayEnDrive) {
            true -> { Suave("En tu Drive ya hay una copia. Escribe su contraseña para seguir copiando desde este ${APARATO}. Mientras tanto no se cambia nada.", tamano = 14.sp); Botones { Boton("Escribir la contraseña", puede = libre, alTocar = contrasena) } }
            false -> { Suave("La copia está parada hasta que le pongas una contraseña.", tamano = 14.sp); Botones { Boton("Poner contraseña", puede = libre, alTocar = contrasena) } }
            null -> Suave("Mirando tu Drive…", tamano = 14.sp)
        }
    } else if (cerrada != null) {
        Suave("La copia de antes de ${deQue(cerrada)} tiene otra contraseña. Escríbela para juntarla con lo demás, o sigue sin ella: se quedará en tu Drive como está.", tamano = 14.sp)
        Botones { Boton("Escribirla", puede = libre) { m.abrirDesdeAjustes(Abierta.ContrasenaAntigua) }; Boton("Seguir sin ella", puede = libre) { nube.seguirSinAntiguas() } }
    } else {
        Botones { Boton("Copiar ahora", puede = libre, alTocar = nube::sincronizar); Boton("Cambiar contraseña", puede = libre, alTocar = contrasena) }
        Suave("Si olvidas la contraseña, nadie puede abrir la copia.", tamano = 14.sp)
    }
    Botones { Boton("Versiones anteriores", alTocar = m::verVersiones) }
    if (nube.antiguas && nube.puesta && choque == null && cerrada == null) Antiguas(nube, libre)
    Enlace("Desconectar y conservar la copia en Drive", puede = libre, alTocar = nube::desconectar)
}

/** Las que quedan de cuando había dos. */
@Composable
private fun Antiguas(nube: Nube, libre: Boolean) {
    var seguro by remember { mutableStateOf(false) }; var mal by remember { mutableStateOf(false) }; val ambito = rememberCoroutineScope()
    Suave("En tu Drive siguen las copias de antes de juntarlas, y alguna puede estar sin cifrar. Actualiza antes todos tus aparatos: uno sin actualizar seguiría guardando en ellas.", tamano = 14.sp)
    if (seguro) Confirmar("Se borrarán de tu Drive las copias de antes y sus versiones anteriores. Antes se comprueba que la nueva se abre.", "Borrarlas", "Conservarlas", libre, { seguro = false }) {
        seguro = false; ambito.launch { mal = !nube.borrarAntiguas() }
    } else Botones { Boton("Borrar las copias de antes", puede = libre) { seguro = true; mal = false } }
    if (mal) Fallo("No se han podido borrar. No se ha perdido nada; inténtalo de nuevo.")
}

/** La hoja donde se pone, se escribe o se cambia. */
@Composable
fun ContrasenaDeCopias(m: Modelo, alCerrar: () -> Unit) {
    if (m.nube.enlace == null) return Suave("Conecta antes tu cuenta de Google en Ajustes.", tamano = 16.sp)
    PonerContrasena(m.nube, TextosContrasena(
        "Con ella se cifran tus suscripciones y tu patrimonio antes de subirlos a tu Drive. Te la pedirá en tus ${OTROS_APARATOS}, que necesitarán esta versión de la app o una posterior.",
        "En tu Drive ya hay una copia. Escribe la contraseña que le pusiste (si tenías dos, la del patrimonio). Si no es la correcta, no se cambia nada.",
        "La copia y sus versiones anteriores se volverán a cifrar con la nueva. En tus ${OTROS_APARATOS} te la pedirá.",
        "Sin la contraseña nadie puede abrir esa copia. Puedes empezar otra: la copia única de Drive, si la hay, se borrará con sus versiones, y las de antes de juntarlas se quedan como están. Lo de este ${APARATO} no se toca.",
        "Empezar otra",
    ), alCerrar)
}
/** La de una copia de antes, que tenía otra contraseña. */
@Composable
fun ContrasenaDeAntes(nube: Nube, alCerrar: () -> Unit) {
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
    ), alCerrar, alOlvidar = alCerrar)
}

/** Dos campos para una contraseña nueva. */
@Composable
private fun Nueva(una: TextFieldState, otra: TextFieldState, probado: Boolean, alAcabar: () -> Unit) {
    var ver by remember { mutableStateOf(false) }
    Aviso()
    Secreto("Contraseña nueva", una, ver, probado && una.text.isEmpty(), null)
    Secreto("Repítela", otra, ver, probado && una.text.toString() != otra.text.toString(), alAcabar)
    Enlace(if (ver) "Ocultar lo escrito" else "Ver lo escrito") { ver = !ver }
}

/** La hoja de «Guardar en un archivo». */
@Composable
fun GuardarCopia(m: Modelo, movil: Movil, alCerrar: () -> Unit) {
    val puesta = m.nube.puesta; val ambito = rememberCoroutineScope()
    // con `remember`: Android guardaría la contraseña fuera de la app
    val una = remember { TextFieldState() }; val otra = remember { TextFieldState() }
    var probado by remember { mutableStateOf(false) }; var trabajando by remember { mutableStateOf(false) }; var fallo by remember { mutableStateOf<String?>(null) }
    fun hacer(compartir: Boolean) {
        probado = true; fallo = null
        val clave = if (puesta) null else una.text.toString()
        if (clave != null) {
            if (clave != otra.text.toString()) { fallo = "Las contraseñas no coinciden."; return }
            if (esCorta(clave)) { fallo = "Es demasiado corta. Usa al menos 10 caracteres."; return }
        }
        if (trabajando) return
        trabajando = true
        ambito.launch {
            fallo = probar {
                if (!m.prepararCopia(clave)) "No se ha podido crear el archivo." else {
                    // sin `probado`, los campos ya vacíos no se marcan como error mientras la hoja baja
                    probado = false; una.clearText(); otra.clearText(); if (compartir) movil.compartirCopia() else movil.guardarCopia(); alCerrar(); null
                }
            }
            trabajando = false
        }
    }
    Suave("Lleva tus suscripciones, tu patrimonio y tus ajustes, cifrados." + if (puesta) " Se abre con la contraseña de tu copia de Drive." else "", tamano = 16.sp)
    if (m.patrimonioIlegible) Fallo("Este ${APARATO} no puede descifrar el patrimonio guardado, así que el archivo no lo llevará.")
    if (!puesta) Nueva(una, otra, probado) { hacer(false) }
    Fallo(fallo)
    Principal(if (trabajando) "Espera…" else "Guardar archivo", Modifier.fillMaxWidth(), puede = !trabajando) { hacer(false) }
    Botones { Boton("Compartir", puede = !trabajando) { hacer(true) } }
}

/** La hoja de «Restaurar desde un archivo»: pide la contraseña si hace falta y enseña lo que trae antes de cambiar nada. */
@Composable
fun RestaurarCopia(m: Modelo, alCerrar: () -> Unit) {
    val ambito = rememberCoroutineScope(); val clave = remember { TextFieldState() }
    var trabajando by remember { mutableStateOf(false) }; var fallo by remember { mutableStateOf<String?>(null) }; var ver by remember { mutableStateOf(false) }
    fun hacer(f: suspend () -> String?) { if (trabajando) return; trabajando = true; fallo = null; ambito.launch { fallo = probar(f = f); trabajando = false } }
    val dentro = m.contenidoElegido
    if (dentro == null) {
        fun abrir() { if (clave.text.isNotEmpty()) hacer { if (m.abrirElegido(clave.text.toString())) { clave.clearText(); null } else "Esa contraseña no abre este archivo." } }
        Suave("Escribe la contraseña con la que se guardó este archivo.", tamano = 16.sp)
        Secreto("Contraseña", clave, ver, false, ::abrir)
        Enlace(if (ver) "Ocultar lo escrito" else "Ver lo escrito") { ver = !ver }
        Fallo(fallo)
        Principal(if (trabajando) "Espera…" else "Abrir el archivo", Modifier.fillMaxWidth(), puede = !trabajando, alTocar = ::abrir)
        return
    }
    Column { Texto("Copia del ${cuando(dentro.guardada)}", peso = 500); Suave(resumen(dentro)) }
    Cambios(m, dentro, dentro.ajustes)
    Fallo(fallo)
    Principal(if (trabajando) "Espera…" else "Restaurar", Modifier.fillMaxWidth(), puede = !trabajando && !m.nube.ocupada) {
        hacer { if (m.restaurarElegido()) { alCerrar(); null } else "No se ha podido restaurar. Inténtalo de nuevo." }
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
    if (grupos.isEmpty()) Suave("Es igual que lo que tienes ahora.", tamano = 14.sp)
    for ((titulo, cuales) in grupos) Column(Modifier.semantics(mergeDescendants = true) { }) { Suave(titulo, tamano = 14.sp); Texto(cuales, peso = 500) }
    if (c.subs == null) Suave("Solo trae el patrimonio: tus suscripciones no se tocan.", tamano = 14.sp)
    if (c.patrimonio == null) Suave("Solo trae las suscripciones: tu patrimonio no se toca.", tamano = 14.sp)
}

private fun traeDe(v: Version) = (if (v.antigua) "De antes de juntarlas · " else "") + when (v.trae) { Trae.TODO -> "Suscripciones y patrimonio"; Trae.SUSCRIPCIONES -> "Solo suscripciones"; Trae.PATRIMONIO -> "Solo patrimonio" }
private fun cuandoDe(v: Version) = v.guardada.takeIf { it.isNotEmpty() }?.let(::cuando) ?: "Copia de antes"

@Composable
fun Versiones(h: Historial, m: Modelo, alAcabar: () -> Unit) {
    val e = h.elegida; val lista = h.lista; val ocupada = m.nube.ocupada
    DisposableEffect(h) { onDispose { h.volver() } }
    val cerrada = h.cerrada
    if (cerrada != null) {
        val clave = remember(cerrada) { TextFieldState() }; var ver by remember { mutableStateOf(false) }
        fun abrir() { if (clave.text.isNotEmpty()) h.abrirCon(clave.text.toString()) }
        Suave("${cuandoDe(cerrada)} tiene otra contraseña. Escríbela para verla.", tamano = 16.sp)
        Secreto("Contraseña", clave, ver, false, ::abrir)
        Enlace(if (ver) "Ocultar lo escrito" else "Ver lo escrito") { ver = !ver }
        Fallo(h.fallo)
        Principal(if (h.abriendo != null) "Espera…" else "Abrir la copia", Modifier.fillMaxWidth(), puede = h.abriendo == null, alTocar = ::abrir)
        Enlace("Ver las demás versiones", alTocar = h::volver)
        return
    }
    if (e != null) {
        Column { Texto(cuandoDe(e.version), peso = 500); Suave(resumen(e.dentro)) }
        Cambios(m, e.dentro)
        Suave("Lo que tienes ahora se guarda también como versión anterior, por si te arrepientes.", tamano = 14.sp)
        Fallo(h.fallo)
        if (!m.nube.puesta) Suave("Para volver a ella, pon antes la contraseña de la copia en Ajustes.", tamano = 14.sp)
        else Principal(if (ocupada) "Espera…" else "Volver a esta versión", Modifier.fillMaxWidth(), puede = !ocupada) { h.recuperar(alAcabar) }
        Enlace("Ver las demás versiones", alTocar = h::volver)
        return
    }
    Fallo(h.fallo)
    if (lista == null) { if (h.fallo != null) Boton("Reintentar", alTocar = h::buscar) else Suave("Buscando versiones…", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 16.sp) }
    else if (lista.isEmpty()) Suave("Todavía no hay ninguna. Se guardará una cada vez que cambies algo y se actualice la copia. Quedan las $VERSIONES más recientes.", tamano = 16.sp)
    else Column {
        Suave("Se conservan las $VERSIONES más recientes.", tamano = 14.sp)
        for (v in lista) {
            Row(Modifier.fillMaxWidth().tocable(puede = h.abriendo == null) { h.abrir(v) }.heightIn(min = 64.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Texto(cuandoDe(v), peso = 500); Suave(if (h.abriendo == v.archivo) "Abriendo…" else traeDe(v)) }
                Icono("seguir", LocalPaleta.current.textoSuave)
            }
            Raya()
        }
    }
}

@Composable
private fun Lado(titulo: String, detalle: String, puede: Boolean, alTocar: () -> Unit) = LocalPaleta.current.let { color ->
    Column(Modifier.fillMaxWidth().alpha(if (puede) 1f else .5f).tocable(puede = puede, alTocar = alTocar).clip(CONTROL).background(color.tarjeta).border(1.dp, color.borde, CONTROL).heightIn(min = 64.dp).padding(16.dp, 12.dp), Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
        Texto(titulo, peso = 500); Suave(detalle)
    }
}
