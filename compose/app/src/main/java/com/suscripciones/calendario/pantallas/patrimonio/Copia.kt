package com.suscripciones.calendario.pantallas.patrimonio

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
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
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
import com.suscripciones.calendario.cobros.cuando
import com.suscripciones.calendario.datos.VERSIONES
import com.suscripciones.calendario.datos.Version
import com.suscripciones.calendario.patrimonio.Contrasena
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Patrimonio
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
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.tocable
import kotlin.math.min
import kotlinx.coroutines.launch
import com.suscripciones.calendario.ui.APARATO

/** La sección de Ajustes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CopiaPatrimonio(m: Mesa) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val n = m.nube; val libre = !n.ocupada; val poner = { m.abrir(HojaPatrimonio.Contrasena) }
    Titulo("Copia del patrimonio")
    if (m.cuenta == null) return@Column Suave("Tu patrimonio está cifrado y solo en este ${APARATO}. Para guardar también una copia en tu Drive, conecta antes tu cuenta de Google.", tamano = 14.sp)
    if (!n.puesta) {
        LaunchedEffect(m.cuenta, n.ocupada) { if (n.hayEnDrive == null && !n.ocupada && n.problema == null) n.mirar() }
        val hay = n.hayEnDrive == true
        Suave(if (hay) "En tu Drive hay una copia de tu patrimonio. Escribe su contraseña para traerla a este ${APARATO}." else "Tu patrimonio está solo en este ${APARATO}. La copia va aparte de la de tus suscripciones y cifrada: ponle una contraseña que solo sepas tú.", tamano = 14.sp)
        Fallo(n.problema?.texto)
        return@Column Boton(if (hay) "Escribir la contraseña" else "Poner contraseña", alTocar = poner)
    }
    val choque = n.choque; val problema = n.problema
    if (choque != null) {
        Suave("El patrimonio de Drive y el de este ${APARATO} son distintos. Elige cuál conservar. El otro quedará en las versiones anteriores.", tamano = 14.sp)
        Lado("El de Drive", contenidoDe(choque) + (n.guardada?.let { ", guardado el ${cuando(it)}" } ?: ""), libre) { n.conservar(true) }
        Lado("El de este ${APARATO}", contenidoDe(m.patrimonio), libre) { n.conservar(false) }
        return@Column Fallo(problema?.texto)
    }
    Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        Texto(if (!libre) "Copiando…" else if (problema != null) "Sin copiar los últimos cambios" else if (n.guardada != null) "Al día y cifrada" else "Todavía sin copia")
        n.guardada?.let { Suave("Última copia: ${cuando(it)}") }
    }
    Fallo(problema?.texto)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Boton("Copiar ahora", puede = libre, alTocar = n::sincronizar); Boton("Versiones anteriores") { m.abrir(HojaPatrimonio.Versiones) }; Boton("Cambiar contraseña", puede = libre, alTocar = poner)
    }
    var seguro by remember { mutableStateOf(false) }
    if (seguro) Confirmar("Este ${APARATO} dejará de copiar tu patrimonio. La copia se queda en tu Drive y, para volver a usarla, necesitarás la contraseña.", "Dejar de copiar", "Seguir copiando", libre, { seguro = false }) { seguro = false; n.quitar() }
    else Enlace("Dejar de copiar desde este ${APARATO}", puede = libre) { seguro = true }
}
@Composable
private fun Lado(titulo: String, detalle: String, puede: Boolean, alTocar: () -> Unit) = LocalPaleta.current.let { color ->
    Column(Modifier.fillMaxWidth().alpha(if (puede) 1f else .5f).tocable(puede = puede, alTocar = alTocar).clip(CONTROL).background(color.tarjeta).border(1.dp, color.borde, CONTROL).heightIn(min = 64.dp).padding(16.dp, 12.dp), Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
        Texto(titulo, peso = 500); Suave(detalle)
    }
}

/** Las copias anteriores de Drive: ver qué cambiaría y volver a una. */
@Composable
internal fun VersionesPatrimonio(m: Mesa) {
    val n = m.nube; val ambito = rememberCoroutineScope()
    var lista by remember { mutableStateOf<List<Version>?>(null) }; var elegida by remember { mutableStateOf<Pair<Version, Patrimonio>?>(null) }
    var trabajando by remember { mutableStateOf<String?>(null) }; var fallo by remember { mutableStateOf<String?>(null) }
    fun hacer(que: String, f: suspend () -> String?) { if (trabajando != null) return; trabajando = que; fallo = null; ambito.launch { fallo = probar("Esta versión no se puede leer. Prueba con otra.", f); trabajando = null } }
    fun leer() = hacer("lista") { lista = n.versiones(); null }
    LaunchedEffect(Unit) { leer() }
    val e = elegida; val todas = lista
    if (e != null) {
        val d = remember(m.patrimonio, e) { comparar(m.patrimonio, e.second) }
        Column { Texto(cuando(e.first.guardada), peso = 500); Suave(contenidoDe(e.second)) }
        if (d.ninguna) Suave("Es igual que lo que tienes ahora.", tamano = 14.sp)
        else {
            for ((titulo, cuales) in listOf("Volverán" to d.vuelven, "Desaparecerán" to d.seVan, "Volverán a como estaban" to d.cambian)) if (cuales.isNotEmpty())
                Column(Modifier.semantics(mergeDescendants = true) { }) { Suave(titulo, tamano = 14.sp); Texto(cuales.joinToString(", ") { it.nombre }, peso = 500) }
            Suave("Lo que tienes ahora se guarda también como versión anterior, por si te arrepientes.", tamano = 14.sp)
        }
        Fallo(fallo)
        if (!d.ninguna) Principal(if (trabajando != null) "Espera…" else "Volver a esta versión", Modifier.fillMaxWidth(), puede = trabajando == null && !n.ocupada) {
            hacer("recuperar") { if (n.recuperar(e.second)) { m.cerrar(); null } else "No se ha podido recuperar. No se ha cambiado nada; inténtalo de nuevo." }
        }
        return Enlace("Ver las demás versiones", puede = trabajando == null) { elegida = null; fallo = null }
    }
    Fallo(fallo)
    if (todas == null) { if (fallo != null) Boton("Reintentar") { leer() } else Suave("Buscando versiones…", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 16.sp) }
    else if (todas.isEmpty()) Suave("Todavía no hay ninguna. Se guardará una cada vez que cambies algo y se actualice la copia. Quedan las $VERSIONES más recientes.", tamano = 16.sp)
    else Column {
        Suave("Se conservan las $VERSIONES más recientes.", tamano = 14.sp)
        for (v in todas) {
            Row(Modifier.fillMaxWidth().tocable(puede = trabajando == null) { hacer(v.archivo) { elegida = v to n.abrir(v); null } }.heightIn(min = 64.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Texto(cuando(v.guardada), peso = 500); Suave(if (trabajando == v.archivo) "Abriendo…" else "Ver qué cambiaría") }
                Icono("seguir", LocalPaleta.current.textoSuave)
            }
            Raya()
        }
    }
}
