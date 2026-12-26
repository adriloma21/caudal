package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.DIAS_POSIBLES
import com.suscripciones.calendario.cobros.Habitual
import com.suscripciones.calendario.cobros.Rapida
import com.suscripciones.calendario.cobros.borradorDe
import com.suscripciones.calendario.ui.CampoDia
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.DECIMAL
import com.suscripciones.calendario.ui.Desplegable
import com.suscripciones.calendario.ui.Escribir
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Logo
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.tocable
import java.time.LocalDate

private val CADAS = Habitual.entries.map { it to "Cada ${it.nombre}" }

/** Las marcadas en el buscador, con lo único que no se puede adivinar de cada una. */
@Composable
fun Varias(varias: List<Rapida>, intentos: Int, hoy: LocalDate, alCambiar: (Int, Rapida) -> Unit, alQuitar: (Int) -> Unit, alGuardar: () -> Unit) {
    val color = LocalPaleta.current
    val primeraMal = varias.indexOfFirst { borradorDe(it, hoy) == null }
    // al guardar con algo sin poner, lleva hasta lo primero que falta
    val sitios = remember(varias.size) { List(varias.size) { BringIntoViewRequester() } }
    LaunchedEffect(intentos) { if (intentos > 0 && primeraMal >= 0) sitios[primeraMal].bringIntoView() }

    Suave("Pon lo que pagas y el día del cobro. Si ya lo pagaste, el día en que lo pagaste. Lo demás lo cambias después tocando cada una.", tamano = 14.sp)
    varias.forEachIndexed { i, r -> key(r.inicio) {
        val mal = intentos > 0 && borradorDe(r, hoy) == null
        Column(Modifier.fillMaxWidth().bringIntoViewRequester(sitios[i])) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Logo(r.inicio.aspecto, r.inicio.nombre, 28.dp, color.texto)
                Texto(r.inicio.nombre, Modifier.weight(1f), 18.sp, peso = 700, lineas = 1)
                Box(Modifier.tocable { alQuitar(i) }.size(44.dp).semantics { contentDescription = "Quitar ${r.inicio.nombre}" }, Alignment.Center) { Icono("cerrar", color.textoSuave) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Row(Modifier.weight(1f).clip(CONTROL).background(color.superficie).then(if (mal) Modifier.border(2.dp, color.mal, CONTROL) else Modifier).heightIn(min = 48.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Escribir(r.importe, "Importe de ${r.inicio.nombre}", Modifier.weight(1f), "0,00", estiloDe(cifras = true), DECIMAL, 16) { alCambiar(i, r.copy(importe = it)) }
                    Suave("€", tamano = 16.sp)
                }
                Desplegable("Cada cuánto se cobra ${r.inicio.nombre}", CADAS, r.cada, { alCambiar(i, r.copy(cada = it)) }) {
                    Row(Modifier.clip(CONTROL).background(color.superficie).heightIn(min = 48.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        Texto("Cada ${r.cada.nombre}", tamano = 14.sp, peso = 600, lineas = 1); Icono("desplegar", color.textoSuave, lado = 16.dp)
                    }
                }
            }
            if (mal) Fallo("Escribe un importe, por ejemplo 12,99")
            CampoDia("Fecha de pago", r.dia, hoy, DIAS_POSIBLES) { alCambiar(i, r.copy(dia = it)) }
        }
    } }
    Principal(if (varias.size == 1) "Añadir suscripción" else "Añadir ${varias.size} suscripciones", Modifier.fillMaxWidth(), alTocar = alGuardar)
}
