package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.cobros.leerImporte
import com.suscripciones.calendario.cobros.nombreMes
import com.suscripciones.calendario.pantallas.ImporteGrande
import com.suscripciones.calendario.pantallas.Signo
import com.suscripciones.calendario.patrimonio.Avance
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Meta
import com.suscripciones.calendario.patrimonio.Resumen
import com.suscripciones.calendario.patrimonio.Ritmo
import com.suscripciones.calendario.patrimonio.avanceDe
import com.suscripciones.calendario.patrimonio.resumenDe
import com.suscripciones.calendario.patrimonio.ritmoDeAhorro
import com.suscripciones.calendario.ui.CampoDia
import com.suscripciones.calendario.ui.CampoTexto
import com.suscripciones.calendario.ui.Enlace
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.tocable
import java.math.BigDecimal
import java.time.LocalDate

/** «marzo de 2029» */
internal fun mesDe(dia: LocalDate) = "${nombreMes(dia)} de ${dia.year}"

/** Cuándo se llegaría al ritmo de ahora, y si eso cumple con la fecha puesta. */
internal fun cuandoSeLlega(a: Avance, ritmo: Ritmo?): String {
    val prevista = a.prevista
    return when {
        a.conseguida -> "¡Conseguida!"
        prevista != null -> "A tu ritmo llegas hacia ${mesDe(prevista)}" + if (a.tarde) ", más tarde de lo que quieres." else "."
        a.muyLejos -> "Al ritmo de ahora tardarías más de 50 años."
        ritmo == null -> "Aún no se puede saber cuándo llegarás: hacen falta dos meses de datos."
        else -> "Al ritmo de ahora no hay fecha: lo que tienes apartado no está subiendo."
    }
}
/** Lo que haría falta para llegar a tiempo; null si no se ha puesto fecha o ya está conseguida. */
internal fun paraLlegar(meta: Meta, a: Avance, tapado: Boolean): String? {
    val fecha = meta.fecha?.takeUnless { a.conseguida } ?: return null
    val falta = a.hacenFalta ?: return "La fecha que pusiste ya ha pasado."
    return "Para llegar el ${fechaCompleta(fecha)}: ${euros(falta, tapado)} al mes."
}

/** La barra, el tanto por ciento y cuánto se lleva. El porcentaje se ve aunque los importes estén tapados. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Barra(meta: Meta, a: Avance, tapado: Boolean, importes: Boolean = true) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
    val color = LocalPaleta.current; val forma = RoundedCornerShape(5.dp)
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Titulo(meta.nombre ?: "Tu meta", Modifier.padding(end = 12.dp))
        Texto("${a.tanto}\u00a0%", tamano = 18.sp, peso = 700, cifras = true, alto = 1.3f)
    }
    Box(Modifier.fillMaxWidth().height(10.dp).clip(forma).background(color.linea).clearAndSetSemantics { }) {
        if (a.parte > 0f) Box(Modifier.fillMaxWidth(a.parte).widthIn(min = 10.dp).height(10.dp).clip(forma).background(color.marcador))
    }
    if (importes) Suave("${euros(a.total, tapado)} de ${euros(meta.euros, tapado)}", tamano = 14.sp, cifras = true)
}

@Composable internal fun TarjetaMeta(r: Resumen, m: Mesa) {
    val meta = m.patrimonio.meta
    if (meta == null) return Ir("moneda", "Ponte una meta", "Cuánto quieres tener y para cuándo") { m.abrir(HojaPatrimonio.Meta) }
    val ritmo = remember(m.patrimonio, m.hoy) { ritmoDeAhorro(m.patrimonio, m.hoy) }
    val a = avanceDe(meta, r.valor + m.patrimonio.enBancos, ritmo, m.hoy)
    Column(Modifier.fillMaxWidth().tocable("Ver tu meta") { m.abrir(HojaPatrimonio.Meta) }.semantics(mergeDescendants = true) { }, Arrangement.spacedBy(8.dp)) {
        // los importes y lo que habría que apartar salen al tocarla
        Barra(meta, a, m.tapado, importes = false)
        Texto(cuandoSeLlega(a, ritmo), tamano = 15.sp)
    }
}

@Composable internal fun HojaMeta(m: Mesa) {
    val meta = m.patrimonio.meta
    if (meta != null) Como(meta, m)
    // cómo va se sigue viendo, en tanto por ciento
    if (meta != null && m.tapado) {
        MostrarImportes(m)
        return
    }
    var nombre by rememberSaveable { mutableStateOf(meta?.nombre.orEmpty()) }
    var escrito by rememberSaveable { mutableStateOf(if (meta == null) "" else if (meta.euros % 100 == 0L) "${meta.euros / 100}" else "${BigDecimal.valueOf(meta.euros, 2)}".replace('.', ',')) }
    var fecha by rememberSaveable { mutableStateOf(meta?.fecha?.toString()) }
    var probado by rememberSaveable { mutableStateOf(false) }
    val euros = leerImporte(escrito)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        ImporteGrande(escrito, "Cuánto quieres tener, en euros", probado && euros == null, { escrito = it }) { Signo("€") }
        Suave("lo que quieres llegar a tener", tamano = 16.sp)
        if (probado && euros == null) Fallo("Escribe la cantidad, por ejemplo 30.000")
    }
    Column {
        CampoTexto("Nombre", nombre, ejemplo = "Opcional: entrada del piso…") { nombre = it }
        val dia = fecha?.let(LocalDate::parse)
        // una fecha que ya pasó se sigue viendo, para cambiarla
        CampoDia("Para cuándo", dia, m.hoy, minOf(dia ?: m.hoy, m.hoy.plusDays(1))..maxOf(dia ?: m.hoy, m.hoy.plusYears(50))) { fecha = it.toString() }
        if (dia != null) Enlace("Sin fecha") { fecha = null }
    }
    Principal(if (meta == null) "Ponerme esta meta" else "Guardar", Modifier.fillMaxWidth()) {
        probado = true
        if (euros != null) { val nueva = Meta(euros, fecha?.let(LocalDate::parse), nombre.trim().ifEmpty { null }); m.guardar { it.copy(meta = nueva) }; m.cerrar() }
    }
    if (meta != null) {
        var seguro by remember { mutableStateOf(false) }
        if (seguro) Confirmar("Se quitará tu meta. Tu patrimonio no cambia.", "Quitar", alNo = { seguro = false }) { m.guardar { it.copy(meta = null) }; m.cerrar() }
        else Peligro("Quitar la meta") { seguro = true }
    }
}

/** Cómo va la meta que ya está puesta. */
@Composable
private fun Como(meta: Meta, m: Mesa) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
    val r = remember(m.patrimonio, m.mercado, m.cambios, m.hoy) { resumenDe(m.patrimonio, m.mercado, m.cambios, m.hoy) }
    val ritmo = remember(m.patrimonio, m.hoy) { ritmoDeAhorro(m.patrimonio, m.hoy) }
    val a = avanceDe(meta, r.valor + m.patrimonio.enBancos, ritmo, m.hoy)
    Barra(meta, a, m.tapado)
    Texto(cuandoSeLlega(a, ritmo), tamano = 15.sp)
    paraLlegar(meta, a, m.tapado)?.let { Suave(it, tamano = 14.sp, cifras = true) }
    Column {
        if (!a.conseguida) Dato("Te falta", euros(a.falta, m.tapado))
        if (ritmo != null) Dato("Apartas de media", "${euros(ritmo.alMes, m.tapado)} al mes", "En ${if (ritmo.meses == 12) "el último año" else "los últimos ${ritmo.meses} meses"}")
    }
    Suave((if (m.patrimonio.deudas.isEmpty()) "Cuenta todo tu patrimonio." else "Cuenta lo que tienes en inversiones y bancos, sin restar lo que debes: la meta es lo que quieres juntar.") + " Lo que apartas sale de lo que has metido en inversiones y de cómo han cambiado tus bancos; lo que suban o bajen las inversiones no entra en el cálculo." +
        if (r.sinPrecio.isNotEmpty()) " No cuenta ${inversiones(r.sinPrecio.size)} sin precio." else "")
}
