package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.cobros.leerImporte
import com.suscripciones.calendario.pantallas.ImporteGrande
import com.suscripciones.calendario.pantallas.Signo
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.EnEuros
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Posicion
import com.suscripciones.calendario.patrimonio.SimulacionVenta
import com.suscripciones.calendario.patrimonio.cantidadPara
import com.suscripciones.calendario.patrimonio.clave
import com.suscripciones.calendario.patrimonio.dividendosEsteAno
import com.suscripciones.calendario.patrimonio.enCentimos
import com.suscripciones.calendario.patrimonio.ganadoEsteAno
import com.suscripciones.calendario.patrimonio.irpfDeLaVenta
import com.suscripciones.calendario.patrimonio.posicionDe
import com.suscripciones.calendario.patrimonio.simularVenta
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.tocable
import java.math.RoundingMode
import kotlin.math.abs

/** Las compras que se enseñan una a una. */
private const val COMPRAS = 8

/** Cuánto se ganaría y se pagaría vendiendo hoy, todo o una parte. No apunta nada. */
@Composable internal fun HojaSimular(a: Activo, m: Mesa) {
    val p = remember(a, m.mercado, m.cambios, m.hoy) { posicionDe(a, m.mercado, m.cambios, m.hoy) }
    val precio = p.precio
    var parte by rememberSaveable(a.id) { mutableStateOf(false) }
    var escrito by rememberSaveable(a.id) { mutableStateOf("") }
    Texto(a.nombre, tamano = 17.sp, peso = 600, lineas = 4)
    if (p.cerrada) Suave("Ya no te queda nada que vender.", tamano = 16.sp)
    else if (precio == null) {
        Suave(if (m.actualizando && a.clave != null) "Buscando su precio…" else "Para hacer la cuenta hace falta saber cuánto vale.", tamano = 16.sp)
        Principal("Poner precio", Modifier.fillMaxWidth()) { m.abrir(HojaPatrimonio.Precio(a.id)) }
    } else {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            Opcion("Todo", !parte, Modifier.weight(1f)) { parte = false }
            Opcion("Una parte", parte, Modifier.weight(1f)) { parte = true }
        }
        val pedido = remember(escrito) { leerImporte(escrito) }
        if (parte) Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            val mal = escrito.isNotBlank() && pedido == null
            ImporteGrande(escrito, "Cuánto quieres sacar", mal, { escrito = it }) { Signo("€") }
            if (mal) Fallo("Escribe cuánto, por ejemplo 500")
            else if (pedido == null) Suave("Cuánto quieres sacar, antes de impuestos", tamano = 14.sp)
            else if (p.valor != null && pedido > p.valor) Suave("No tienes tanto: se calcula vendiéndolo todo.", tamano = 14.sp)
        }
        val cantidad = if (!parte) p.cantidad else pedido?.let { cantidadPara(it, p.cantidad, precio.precio) }
        val venta = remember(a, cantidad, precio, m.hoy) { cantidad?.let { simularVenta(a, it, precio.precio, m.hoy) } }
        if (venta != null) Resultado(a, venta, precio, m)
    }
}

@Composable
private fun Resultado(a: Activo, v: SimulacionVenta, precio: EnEuros, m: Mesa) {
    val color = LocalPaleta.current
    val ganado = remember(m.patrimonio, m.hoy) { ganadoEsteAno(m.patrimonio, m.hoy) }
    val dividendos = remember(m.patrimonio, m.hoy) { dividendosEsteAno(m.patrimonio, m.hoy) }
    val irpf = irpfDeLaVenta(v.ganancia, ganado, dividendos); val pierde = v.ganancia < 0
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(2.dp)) {
        val letra = LocalDensity.current.fontScale.coerceAtLeast(1f)
        BasicText(eurosConSigno(v.ganancia, m.tapado), Modifier.fillMaxWidth(), estiloDe(48.sp, if (pierde) color.mal else color.texto, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.03f), maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased((18 / letra).sp, 48.sp, 1.sp))
        Suave(if (pierde) "perderías vendiendo hoy" else "ganarías vendiendo hoy", tamano = 16.sp)
    }
    Column {
        Dato("Cobrarías", euros(v.cobrado, m.tapado), "A ${precioDe(precio.precio, m.tapado)} cada una\n${textoDelPrecio(precio, m.hoy)}")
        Dato("Te costó", euros(v.coste, m.tapado), "Con la comisión de compra")
        if (irpf < 0) Dato("IRPF que te ahorrarías", euros(-irpf, m.tapado), "De lo que pagarías por este año")
        else Dato("IRPF aproximado", euros(irpf, m.tapado), if (irpf > 0 && v.ganancia > 0) "El ${tanto(irpf.toDouble() / v.ganancia, 1, signo = false)} de la ganancia" else "Por esta venta")
        if (irpf > 0) Dato("Te quedaría", euros(v.cobrado - irpf, m.tapado), "Lo cobrado menos el IRPF")
    }
    val avisos = listOfNotNull(
        yaEsteAno(ganado, dividendos, m.tapado),
        "Como este año llevas pérdidas, esta ganancia no paga, o paga menos.".takeIf { ganado < 0 && v.ganancia > 0 },
        "La pérdida que no puedas restar este año se puede restar en los cuatro siguientes.".takeIf { pierde && ganado + v.ganancia < 0 },
        (if (a.clase == Clase.CRIPTO) "Ojo: si vuelves a comprar la misma cripto en el año siguiente, puede que la pérdida no se pueda restar todavía."
        else "Ojo: si compras lo mismo en los dos meses de antes o de después de vender (un año si no cotiza en bolsa), la pérdida no se puede restar todavía.").takeIf { pierde },
        "Si en vez de vender lo traspasas a otro fondo, ahora no pagas IRPF.".takeIf { a.clase == Clase.FONDO && v.ganancia > 0 },
        "Incluye criptos regaladas, que aquí cuentan con coste cero. En la declaración, lo recibido puede contar ya el año en que llegó: consúltalo.".takeIf { v.conRegalos },
    )
    if (avisos.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { for (t in avisos) Suave(t, tamano = 14.sp, cifras = true) }
    Column {
        Titulo("Qué compras salen", Modifier.padding(bottom = 4.dp))
        Suave("Primero lo más antiguo. Lo que llegó por un traspaso cuenta desde que se compró.", tamano = 14.sp)
        for (c in v.compras.take(COMPRAS)) Dato(fechaCompleta(c.dia), euros(enCentimos(c.coste), m.tapado), cantidadDe(c.cantidad.setScale(8, RoundingMode.HALF_UP).stripTrailingZeros(), m.tapado))
        val resto = v.compras.size - COMPRAS
        if (resto > 0) Suave(if (resto == 1) "Y una compra más, del ${fechaCompleta(v.compras.last().dia)}." else "Y $resto compras más, hasta la del ${fechaCompleta(v.compras.last().dia)}.", Modifier.padding(top = 12.dp), 14.sp)
    }
    Suave("Orientativo: no sirve para la declaración. Usa los tramos del ahorro (19\u00a0% hasta 6.000 €, 21\u00a0% hasta 50.000 €, 23\u00a0% hasta 200.000 €, 27\u00a0% hasta 300.000 € y 30\u00a0% desde ahí), que no valen en el País Vasco ni en Navarra. No cuenta la comisión por vender, las pérdidas de otros años ni lo que no esté apuntado aquí, como los intereses de tus cuentas.", tamano = 14.sp)
}

/** Con qué se ha contado de este año, porque cambia el tramo en el que cae la venta. */
private fun yaEsteAno(ganado: Long, dividendos: Long, tapado: Boolean): String? {
    val partes = listOfNotNull(
        "${euros(abs(ganado), tapado)} ${if (ganado < 0) "perdidos" else "ganados"} al vender".takeIf { ganado != 0L },
        "${euros(dividendos, tapado)} de dividendos e intereses".takeIf { dividendos > 0 },
    )
    return if (partes.isEmpty()) null else "He contado lo que llevas este año: ${partes.joinToString(" y ")}."
}

/** En la ficha de una inversión: el resumen de venderlo todo, que lleva a la cuenta entera. */
@Composable internal fun SeccionSimular(p: Posicion, m: Mesa) {
    if (p.cerrada) return
    val detalle = remember(p, m.patrimonio, m.hoy, m.tapado) {
        val v = p.precio?.let { simularVenta(p.activo, p.cantidad, it.precio, m.hoy) }
        if (v == null || m.tapado) "Cuánto ganarías y qué pagarías de IRPF"
        else {
            val irpf = irpfDeLaVenta(v.ganancia, ganadoEsteAno(m.patrimonio, m.hoy), dividendosEsteAno(m.patrimonio, m.hoy))
            (if (v.ganancia < 0) "Perderías ${euros(-v.ganancia)}" else "Ganarías ${euros(v.ganancia)}") +
                (if (irpf > 0) ", con unos ${euros(irpf)} de IRPF" else if (irpf < 0) " y ahorrarías ${euros(-irpf)} de IRPF" else ", sin IRPF")
        }
    }
    Ir("moneda", "Si vendes hoy", detalle) { m.abrir(HojaPatrimonio.Simular(p.activo.id)) }
}

@Composable
private fun Opcion(texto: String, elegida: Boolean, modifier: Modifier, alTocar: () -> Unit) = LocalPaleta.current.let { color ->
    Box(modifier.tocable(rol = Role.RadioButton, alTocar = alTocar).semantics { selected = elegida }.clip(CONTROL).background(if (elegida) color.marcador else color.superficie).heightIn(min = 48.dp).padding(horizontal = 8.dp), Alignment.Center) {
        Texto(texto, color = if (elegida) color.sobreMarcador else color.texto, peso = 600)
    }
}
