package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.enDivisa
import com.suscripciones.calendario.cobros.filaDe
import com.suscripciones.calendario.cobros.salidas
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.hito
import java.time.LocalDate

/** Qué se paga con cada tarjeta o cuenta, y cuánto saldrá de cada una en los próximos días. */
@Composable
fun Pagos(subs: List<Suscripcion>, hoy: LocalDate, alAbrir: (Suscripcion) -> Unit) {
    val grupos = remember(subs, hoy) { salidas(subs, hoy) }
    Column(Modifier.fillMaxWidth().hito("pagos"), Arrangement.spacedBy(24.dp)) {
        if (grupos.isEmpty()) return@Column Suave("No hay ninguna suscripción por cobrar.", tamano = 16.sp)
        Column(Modifier.semantics(mergeDescendants = true) { }) {
            Texto(dinero(grupos.sumOf { it.total }), tamano = 34.sp, peso = 700, familia = Ancha, cifras = true, alto = 1.2f, juntar = -.03f)
            Suave("salen en los próximos 30 días", tamano = 16.sp)
        }
        if (grupos.all { it.nombre == null }) Suave("Aún no has dicho con qué pagas ninguna. Toca una, pulsa Editar y rellena «Se paga con».", tamano = 14.sp)
        for (g in grupos) Column {
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(12.dp)) {
                Titulo(g.nombre ?: "Sin indicar", Modifier.weight(1f).alignByBaseline())
                Texto(dinero(g.total), Modifier.alignByBaseline(), 18.sp, peso = 700, cifras = true)
            }
            for (l in g.lineas) {
                val f = filaDe(l.sub, hoy)
                // si tienes apuntado quién te devuelve su parte, lo que sale es el recibo entero
                val entero = l.sub.tramo.reparto?.takeIf { l.sub.gente.isNotEmpty() }
                FilaDe(f.sub, listOf(f.cuando), entero?.let { r -> l.sub.tramo.divisa?.let { enDivisa(it.total ?: it.centimos, it.codigo) } ?: dinero(r.total) } ?: f.precio, f.detalle, apagada = f.apagada) { alAbrir(f.sub) }
            }
        }
        val (conNombres, sinNombres) = grupos.flatMap { g -> g.lineas.map { it.sub } }.filter { it.tramo.reparto != null }.partition { it.gente.isNotEmpty() }
        if (conNombres.isNotEmpty()) Suave("En las que tienen nombres apuntados cuenta el recibo entero: lo pagas tú y luego te devuelven su parte.", tamano = 14.sp)
        if (sinNombres.isNotEmpty()) Suave("De ${if (conNombres.isEmpty()) "las" else "las demás"} que compartes cuenta solo tu parte.", tamano = 14.sp)
    }
}
