package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.DIAS_POSIBLES
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.conDividendo
import com.suscripciones.calendario.patrimonio.sinDividendo
import com.suscripciones.calendario.patrimonio.vistaDividendo
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CampoDia
import com.suscripciones.calendario.ui.CampoTexto
import com.suscripciones.calendario.ui.DECIMAL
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
import java.time.LocalDate
import kotlin.random.Random

private fun comoSeEscribe(centimos: Long) = "${centimos / 100}" + (centimos % 100).let { if (it == 0L) "" else ",${it.toString().padStart(2, '0')}" }

/** Apuntar un dividendo de `a` o corregir el que tiene ese `id`. */
@Composable internal fun HojaDividendo(a: Activo, id: String?, m: Mesa) {
    val antes = a.dividendos.find { it.id == id }
    if (antes != null && m.tapado) {
        Texto(a.nombre, tamano = 17.sp, peso = 600)
        ImporteOculto("lo que te llegó el ${fechaCompleta(antes.dia)}")
        MostrarImportes(m)
        return
    }
    val suyo = rememberSaveable(a.id, id) { id ?: "d${Random.nextLong().toULong().toString(36)}" }
    var neto by rememberSaveable(a.id, id) { mutableStateOf(antes?.let { comoSeEscribe(it.neto) }.orEmpty()) }
    var retencion by rememberSaveable(a.id, id) { mutableStateOf(antes?.takeIf { it.retencion > 0 }?.let { comoSeEscribe(it.retencion) }.orEmpty()) }
    var escritoDia by rememberSaveable(a.id, id) { mutableStateOf((antes?.dia ?: m.hoy).toString()) }
    var probado by rememberSaveable(a.id, id) { mutableStateOf(false) }
    val dia = remember(escritoDia) { LocalDate.parse(escritoDia) }
    val v = vistaDividendo(a, dia, neto, retencion, m.hoy, suyo, antes)

    Texto(a.nombre, tamano = 17.sp, peso = 600)
    Column {
        CampoDia("Día en que llegó", dia, m.hoy, DIAS_POSIBLES.start..m.hoy) { escritoDia = it.toString() }
        Fallo(v.falloDia)
        CampoTexto("Lo que te llegó en euros", neto, ejemplo = "0,00", teclado = DECIMAL, maximo = 16) { neto = it }
        Fallo(v.falloNeto.takeIf { probado })
        CampoTexto("Retención en euros", retencion, ejemplo = "Opcional", teclado = DECIMAL, maximo = 16) { retencion = it }
        Fallo(v.falloRetencion.takeIf { probado })
        v.dividendo?.takeIf { it.retencion > 0 && !m.tapado }?.let { Texto("Antes de la retención eran ${euros(it.neto + it.retencion)}", Modifier.padding(top = 12.dp), peso = 600, cifras = true) }
        Suave("La retención es lo que Hacienda se quedó antes de que te llegara el dinero. Si no la sabes, déjala en blanco.", Modifier.padding(top = 8.dp), 14.sp)
    }
    Principal(if (antes == null) "Guardar dividendo" else "Guardar cambios", Modifier.fillMaxWidth()) {
        probado = true
        v.dividendo?.let { d -> m.guardar { conDividendo(it, a.id, d) }; m.cerrar() }
    }
    if (antes != null) {
        var seguro by remember { mutableStateOf(false) }
        if (seguro) Confirmar("¿Borrar este dividendo del ${fechaCompleta(antes.dia)}?", "Borrar", alNo = { seguro = false }) { m.guardar { sinDividendo(it, a.id, antes.id) }; m.cerrar() }
        else Peligro("Borrar") { seguro = true }
    }
}

private const val A_LA_VISTA = 4

/** Lo cobrado, en la ficha de la inversión. */
@Composable internal fun SeccionDividendos(a: Activo, m: Mesa) {
    // una cripto no paga dividendos: lo que regalan se apunta como regalo
    if (a.dividendos.isEmpty() && (a.clase == Clase.CRIPTO || a.operaciones.isEmpty())) return
    val lista = remember(a.dividendos) { a.dividendos.sortedByDescending { it.dia } }
    var todos by rememberSaveable(a.id) { mutableStateOf(false) }
    Column {
        Titulo("Dividendos", Modifier.padding(bottom = 4.dp))
        if (lista.isEmpty()) Suave("Si te paga dividendos o intereses, apúntalos y contarán en la rentabilidad.", Modifier.padding(bottom = 12.dp), 14.sp)
        else {
            val retenido = lista.sumOf { it.retencion }
            Dato("Has cobrado", euros(lista.sumOf { it.neto }, m.tapado), if (retenido > 0) "Además, ${euros(retenido, m.tapado)} de retención" else null)
            for (d in if (todos) lista else lista.take(A_LA_VISTA)) {
                Row(Modifier.fillMaxWidth().tocable("Corregir") { m.abrir(HojaPatrimonio.Dividendo(a.id, d.id)) }.heightIn(min = 60.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Texto(fechaCompleta(d.dia), peso = 600, alto = 1.3f)
                        Suave(euros(d.neto, m.tapado) + if (d.retencion > 0) ", retención ${euros(d.retencion, m.tapado)}" else "", tamano = 14.sp, cifras = true)
                    }
                    Icono("seguir", LocalPaleta.current.textoSuave)
                }
                Raya()
            }
            if (lista.size > A_LA_VISTA) Enlace(if (todos) "Ver menos" else "Ver los ${lista.size}") { todos = !todos }
            Suave("Ya cuentan en la ganancia en total y en «Al año».", Modifier.padding(top = 8.dp, bottom = 12.dp), 14.sp)
        }
        Boton("Apuntar un dividendo") { m.abrir(HojaPatrimonio.Dividendo(a.id)) }
        if (lista.isNotEmpty()) Enlace("Ver dividendos por año") { m.abrir(HojaPatrimonio.Ventas) }
    }
}
