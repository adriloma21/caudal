package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.QuienPaga
import com.suscripciones.calendario.cobros.Situacion
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.deudasDe
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.largo
import com.suscripciones.calendario.cobros.mensajePara
import com.suscripciones.calendario.cobros.pagoYo
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.hito
import com.suscripciones.calendario.ui.sistema
import java.time.LocalDate

/** Cuántos cobros pendientes se pueden marcar de uno en uno; los más antiguos se marcan con «Me ha pagado». */
private const val SUELTOS = 12

/** En la ficha de una compartida: quién la paga y, si eres tú, cuánto te debe cada uno, marcar lo que te devuelven y pedirlo. */
@Composable
fun LaGente(sub: Suscripcion, hoy: LocalDate, alCobrar: (Int, List<LocalDate>, Boolean) -> Unit, alDecirQuienPaga: (Boolean) -> Unit, alPonerNombres: () -> Unit) {
    // si la paga otra persona, nadie te debe nada
    if (sub.laPago == false) return
    // sin nadie apuntado solo hay algo que decir si hoy se comparte y todavía se puede editar
    if (sub.gente.isEmpty() && (sub.tramo.reparto == null || sub.situacion == Situacion.CANCELADA)) return
    if (!sub.pagoYo) return Column(Modifier.fillMaxWidth().hito("ficha-gente"), Arrangement.spacedBy(8.dp)) {
        Titulo("Quién la paga")
        Suave("Si la pagas tú, puedes apuntar quién te devuelve su parte.", tamano = 14.sp)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            Boton(QuienPaga.YO.nombre, Modifier.weight(1f)) { alDecirQuienPaga(true) }
            Boton(QuienPaga.OTRO.nombre, Modifier.weight(1f)) { alDecirQuienPaga(false) }
        }
    }
    val color = LocalPaleta.current
    val deudas = remember(sub, hoy) { sub.gente.map { deudasDe(sub, it, hoy) } }
    Column(Modifier.fillMaxWidth().hito("ficha-gente")) {
        Titulo("Quién te debe", Modifier.padding(bottom = 4.dp))
        if (sub.gente.isEmpty()) {
            Suave("Pon nombre a quienes la comparten y apunta quién te ha pagado.", Modifier.padding(bottom = 12.dp), 14.sp)
            Boton("Poner nombres", alTocar = alPonerNombres)
            return@Column
        }
        val total = deudas.sumOf { l -> l.sumOf { it.centimos } }
        Suave(if (total > 0) "Entre todos, ${dinero(total)}" else "Todos al día", tamano = 14.sp, cifras = true)
        sub.gente.forEachIndexed { i, persona ->
            val suyas = deudas[i]; val debe = suyas.sumOf { it.centimos }
            // lo último marcado aquí, por si ha sido sin querer
            var marcado by remember(sub.id, i, persona.nombre) { mutableStateOf(emptyList<LocalDate>()) }
            var enviado by remember(sub.id, i, persona.nombre, debe) { mutableStateOf<String?>(null) }
            fun pagar(dias: List<LocalDate>) { marcado = dias; alCobrar(i, dias, true) }
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
                Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        Texto(persona.nombre, Modifier.weight(1f), peso = 600, lineas = 1)
                        Texto(if (debe > 0) dinero(debe) else "Al día", peso = if (debe > 0) 700 else 400, color = if (debe > 0) color.texto else color.textoSuave, cifras = true)
                    }
                    if (suyas.size == 1) Suave("Del cobro del ${largo(suyas[0].dia, hoy)}", tamano = 14.sp)
                    else if (suyas.size > 1) Suave("De ${suyas.size} cobros. Toca uno si solo te ha pagado ese.", tamano = 14.sp)
                }
                if (suyas.size > 1) Sueltos(suyas.takeLast(SUELTOS).map { it.dia }, persona.nombre) { pagar(listOf(it)) }
                if (debe > 0 || marcado.isNotEmpty()) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    if (debe > 0) {
                        val sistema = sistema()
                        Boton(enviado ?: "Pedírselo", Modifier.weight(1f)) { enviado = sistema.compartir(mensajePara(sub, persona.nombre, suyas, hoy)) }
                        Boton("Me ha pagado", Modifier.weight(1f), color.texto, color.fondo) { pagar(suyas.map { it.dia }) }
                    }
                    if (marcado.isNotEmpty()) Boton("Deshacer", if (debe > 0) Modifier else Modifier.weight(1f)) { alCobrar(i, marcado, false); marcado = emptyList() }
                }
            }
            Raya()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Sueltos(dias: List<LocalDate>, nombre: String, alPagar: (LocalDate) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    for (dia in dias) Boton(diaCorto(dia), Modifier.semantics { contentDescription = "$nombre ha pagado el del ${diaCorto(dia)}" }) { alPagar(dia) }
}
