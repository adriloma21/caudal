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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.cuando
import com.suscripciones.calendario.datos.Historial
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.Nube
import com.suscripciones.calendario.datos.VERSIONES
import com.suscripciones.calendario.datos.comparar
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

private fun cuantas(n: Int) = if (n == 1) "1 suscripción" else "$n suscripciones"

/** El apartado de Ajustes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Copia(nube: Nube, hay: Int, alConectar: () -> Unit, alVersiones: () -> Unit) {
    val e = nube.enlace; val choque = nube.choque; val libre = !nube.ocupada; val problema = nube.problema
    if (e == null) Suave("Ahora tus datos están solo en este móvil. Conecta tu cuenta para guardar una copia en tu Drive y recuperarla en otro teléfono. La app no puede ver tus demás archivos.", tamano = 14.sp)
    else if (choque == null) Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        Texto(e.correo); Suave(if (!libre) "Copiando…" else e.guardada?.let { "Última copia: ${cuando(it)}" } ?: "Todavía sin copia")
    }
    Fallo(problema?.texto)
    if (choque != null) {
        Suave("La copia de Drive y este móvil tienen datos distintos. Elige cuál conservar. La otra quedará en las versiones anteriores.", tamano = 14.sp)
        Lado("La de Drive", "${cuantas(choque.subs.size)}, guardada el ${cuando(choque.guardada)}", libre) { nube.conservar(true) }
        Lado("La de este móvil", cuantas(hay), libre) { nube.conservar(false) }
    } else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (e == null || problema == Motivo.SIN_PERMISO || problema == Motivo.RECHAZADO) Boton(if (!libre) "Conectando…" else if (e != null) "Volver a conectar" else "Conectar con Google", puede = libre, alTocar = alConectar)
        else Boton("Copiar ahora", puede = libre, alTocar = nube::sincronizar)
        if (e != null) Boton("Versiones anteriores", alTocar = alVersiones)
    }
    if (e != null) Enlace("Desconectar y conservar la copia en Drive", puede = libre, alTocar = nube::desconectar)
}
@Composable
private fun Lado(titulo: String, detalle: String, puede: Boolean, alTocar: () -> Unit) = LocalPaleta.current.let { color ->
    Column(Modifier.fillMaxWidth().alpha(if (puede) 1f else .5f).tocable(puede = puede, alTocar = alTocar).clip(CONTROL).background(color.tarjeta).border(1.dp, color.borde, CONTROL).heightIn(min = 64.dp).padding(16.dp, 12.dp), Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
        Texto(titulo, peso = 500); Suave(detalle)
    }
}

@Composable
fun Versiones(h: Historial, subs: List<Suscripcion>, ocupada: Boolean, alAcabar: () -> Unit) {
    val e = h.elegida; val lista = h.lista
    if (e != null) {
        val d = remember(subs, e) { comparar(subs, e.subs) }; val igual = d.vuelven.isEmpty() && d.seVan.isEmpty() && d.cambian.isEmpty()
        Column { Texto(cuando(e.version.guardada), peso = 500); Suave(cuantas(e.subs.size)) }
        if (igual) Suave("Es igual que lo que tienes ahora.", tamano = 14.sp)
        else for ((titulo, cuales) in listOf("Volverán" to d.vuelven, "Desaparecerán" to d.seVan, "Volverán a como estaban" to d.cambian)) if (cuales.isNotEmpty())
            Column(Modifier.semantics(mergeDescendants = true) { }) { Suave(titulo, tamano = 14.sp); Texto(cuales.joinToString(", ") { it.nombre }, peso = 500) }
        if (!igual) Suave("Lo que tienes ahora se guarda también como versión anterior, por si te arrepientes.", tamano = 14.sp)
        Fallo(h.fallo)
        if (!igual) Principal(if (ocupada) "Espera…" else "Volver a esta versión", Modifier.fillMaxWidth(), puede = !ocupada) { h.recuperar(alAcabar) }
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
                Column(Modifier.weight(1f)) { Texto(cuando(v.guardada), peso = 500); Suave(if (h.abriendo == v.archivo) "Abriendo…" else cuantas(v.cuantas)) }
                Icono("seguir", LocalPaleta.current.textoSuave)
            }
            Raya()
        }
    }
}
