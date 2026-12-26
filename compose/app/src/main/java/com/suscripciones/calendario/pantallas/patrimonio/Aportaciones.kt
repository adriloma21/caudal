package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.cobros.leerImporte
import com.suscripciones.calendario.pantallas.ImporteGrande
import com.suscripciones.calendario.pantallas.Signo
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Movimiento
import com.suscripciones.calendario.patrimonio.Plan
import com.suscripciones.calendario.patrimonio.aportacionPendiente
import com.suscripciones.calendario.patrimonio.aportacionesPendientes
import com.suscripciones.calendario.patrimonio.clave
import com.suscripciones.calendario.patrimonio.conAportacion
import com.suscripciones.calendario.patrimonio.conPlan
import com.suscripciones.calendario.patrimonio.proximaAportacion
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CampoElegir
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import java.time.LocalDate

private val DIAS_DEL_MES = (1..31).map { it to "El día $it" }

private fun Mesa.cambiarActivo(id: String, cambio: (Activo) -> Activo) = guardar { p -> p.copy(activos = p.activos.map { if (it.id == id) cambio(it) else it }) }

/** Abre la compra con lo de la aportación ya escrito. */
private fun Mesa.apuntarAportacion(a: Activo, plan: Plan, toca: LocalDate) {
    apuntarEn(a, Movimiento.COMPRA)
    formulario?.let { escribir(it.conAportacion(plan.euros, toca, a.clave?.let { c -> mercado.series[c] })) }
}

private fun cuandoToca(toca: LocalDate, hoy: LocalDate) = if (toca == hoy) "Es hoy" else "Tocaba el ${diaCorto(toca)}"

/** Poner, cambiar o quitar la aportación de cada mes. */
@Composable internal fun HojaPlan(a: Activo, m: Mesa) {
    val plan = a.plan
    if (plan != null && m.tapado) {
        Texto(a.nombre, tamano = 17.sp, peso = 600)
        ImporteOculto("cada mes")
        MostrarImportes(m)
        return
    }
    var escrito by rememberSaveable(a.id) { mutableStateOf(plan?.let { if (it.euros % 100 == 0L) "${it.euros / 100}" else "${it.euros / 100},${"${it.euros % 100}".padStart(2, '0')}" }.orEmpty()) }
    var dia by rememberSaveable(a.id) { mutableIntStateOf(plan?.diaDelMes ?: m.hoy.dayOfMonth) }
    var probado by rememberSaveable(a.id) { mutableStateOf(false) }
    val euros = remember(escrito) { leerImporte(escrito) }; val mal = probado && euros == null
    Texto(a.nombre, tamano = 17.sp, peso = 600)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        ImporteGrande(escrito, "Cuánto quieres poner cada mes", mal, { escrito = it }) { Signo("€") }
        Suave("cada mes", tamano = 16.sp)
        if (mal) Fallo("Escribe cuánto, por ejemplo 150")
    }
    CampoElegir("Qué día", DIAS_DEL_MES, dia) { dia = it }
    Suave("Ese día aparecerá un aviso en Patrimonio para que apuntes la compra. En los meses más cortos, el último día. La app no compra nada ni mueve tu dinero.", tamano = 14.sp)
    Principal("Guardar aviso", Modifier.fillMaxWidth()) {
        probado = true
        if (euros != null) { m.cambiarActivo(a.id) { it.conPlan(euros, dia, m.hoy) }; m.cerrar() }
    }
    if (plan != null) Peligro("Quitar el aviso") { m.cambiarActivo(a.id) { it.copy(plan = null) }; m.cerrar() }
}

/** En la ficha de una inversión: su aportación, o cómo ponerla. */
@Composable internal fun SeccionPlan(a: Activo, m: Mesa) {
    val plan = a.plan ?: return Ir("calendario", "Aportación cada mes", "Que te avise el día que toca comprar") { m.abrir(HojaPatrimonio.Plan(a.id)) }
    val pendiente = remember(a, m.hoy) { aportacionPendiente(a, m.hoy) }
    Column {
        Titulo("Aportación cada mes", Modifier.padding(bottom = 4.dp))
        Dato("Cada mes", euros(plan.euros, m.tapado), "El día ${plan.diaDelMes}")
        if (pendiente != null) Dato("Sin apuntar", fechaCompleta(pendiente))
        else Dato("La próxima", fechaCompleta(proximaAportacion(plan, m.hoy)))
        Botones(Modifier.padding(top = 12.dp)) {
            if (pendiente != null) Boton("Apuntar compra") { m.apuntarAportacion(a, plan, pendiente) }
            Boton("Cambiar aviso") { m.abrir(HojaPatrimonio.Plan(a.id)) }
        }
    }
}

/** Arriba de Patrimonio, solo cuando toca aportar. */
@Composable internal fun AvisoAportaciones(m: Mesa) {
    val pendientes = remember(m.patrimonio, m.hoy) { aportacionesPendientes(m.patrimonio, m.hoy) }
    if (pendientes.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for ((a, toca) in pendientes) key(a.id) {
            val plan = a.plan!! // sin plan no hay nada pendiente
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(LocalPaleta.current.superficie).padding(14.dp), Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    Insignia(remember(a) { logoDe(a) }, remember(a.sigla, a.nombre) { selloDe(a.sigla, a.nombre) }, colorDe(a))
                    Column(Modifier.weight(1f)) {
                        Texto("Toca aportar ${if (m.tapado) "" else "${euros(plan.euros)} "}a ${a.nombre}", peso = 600, lineas = 6, alto = 1.3f, cifras = true)
                        Suave(cuandoToca(toca, m.hoy), tamano = 14.sp)
                    }
                }
                Botones {
                    Boton("Apuntar compra", fondo = LocalPaleta.current.marcador, tinta = LocalPaleta.current.sobreMarcador) { m.apuntarAportacion(a, plan, toca) }
                    Boton("Este mes no", fondo = LocalPaleta.current.tarjeta) { m.cambiarActivo(a.id) { it.copy(plan = it.plan?.copy(saltado = toca)) } }
                }
                Suave("Sale rellena aproximada: compruébala antes de guardar.")
            }
        }
    }
}

/** Uno al lado de otro y, si no caben, debajo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Botones(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) =
    FlowRow(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) { contenido() }
