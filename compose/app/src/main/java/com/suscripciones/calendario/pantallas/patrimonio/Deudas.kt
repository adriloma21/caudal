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
import com.suscripciones.calendario.pantallas.ImporteGrande
import com.suscripciones.calendario.pantallas.Signo
import com.suscripciones.calendario.patrimonio.Deuda
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.TipoDeuda
import com.suscripciones.calendario.patrimonio.leerSaldo
import com.suscripciones.calendario.ui.CampoTexto
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.Opciones
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.tocable

private fun dibujoDe(t: TipoDeuda) = when (t) { TipoDeuda.HIPOTECA -> "home"; TipoDeuda.PRESTAMO -> "card"; TipoDeuda.OTRA -> "moneda" }

/** Una deuda en «Lo que tengo». */
@Composable
internal fun FilaDeuda(d: Deuda, m: Mesa) {
    val grande = letraGrande(); val nombre = nombreDe(d)
    val cuanto = @Composable { Texto(if (d.pendiente == 0L) "Pagada" else euros(d.pendiente, m.tapado), peso = 600, cifras = true, alto = 1.3f) }
    Row(Modifier.fillMaxWidth().tocable { m.abrir(HojaPatrimonio.Deuda(d.id)) }.heightIn(min = 68.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        InsigniaAccion(dibujoDe(d.tipo))
        Column(Modifier.weight(1f)) {
            Texto(nombre, peso = 600, lineas = 2, alto = 1.3f)
            Suave(listOfNotNull(d.tipo.nombre.takeIf { d.nombre != null }, "Anotado ${cuandoEs(d.dia, m.hoy).removePrefix("de ").removePrefix("del ")}").joinToString(" · "), tamano = 14.sp, cifras = true)
            if (grande) cuanto()
        }
        if (!grande) cuanto()
    }
}

/** Apuntar una deuda o poner al día lo que queda. */
@Composable
internal fun HojaDeuda(h: HojaPatrimonio.Deuda, m: Mesa) {
    val d = m.patrimonio.deudas.find { it.id == h.id }
    if (d != null && m.tapado) {
        ImporteOculto("lo que te queda por pagar")
        MostrarImportes(m)
        return
    }
    var tipo by rememberSaveable(h) { mutableStateOf(d?.tipo ?: TipoDeuda.HIPOTECA) }
    var nombre by rememberSaveable(h) { mutableStateOf(d?.nombre.orEmpty()) }
    var escrito by rememberSaveable(h) { mutableStateOf(d?.let { escritoDelSaldo(it.pendiente) }.orEmpty()) }
    var probado by rememberSaveable(h) { mutableStateOf(false) }
    val pendiente = remember(escrito) { leerSaldo(escrito) }
    Opciones(TipoDeuda.entries.map { it to it.nombre }, tipo) { tipo = it }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        ImporteGrande(escrito, "Lo que queda por pagar, en euros", probado && pendiente == null, { escrito = it }) { Signo("€") }
        Suave("lo que te queda por pagar", tamano = 16.sp)
        if (probado && pendiente == null) Fallo("Escribe la cantidad, por ejemplo 85.000")
    }
    Column {
        CampoTexto("Nombre", nombre, ejemplo = "Opcional: piso, coche…") { nombre = it }
        Suave("Se resta de tu total. Vuelve a escribirlo cuando vayas pagando: lo de antes se recuerda. Cuando la termines, pon 0.", Modifier.padding(top = 8.dp), 14.sp)
    }
    Principal(if (d == null) "Añadir" else "Guardar", Modifier.fillMaxWidth()) { probado = true; if (pendiente != null) m.ponerDeuda(d?.id, tipo, nombre, pendiente) }
    if (d != null) {
        var seguro by remember { mutableStateOf(false) }
        if (seguro) Confirmar("Se quitará ${nombreDe(d)} también de la gráfica de antes, como si nunca la hubieras debido. Si ya la has pagado, mejor pon 0.", "Quitar", alNo = { seguro = false }) { m.borrar(d) }
        else Peligro("Quitar") { seguro = true }
    }
}
