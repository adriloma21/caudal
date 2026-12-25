package com.suscripciones.calendario.pantallas.patrimonio

import com.suscripciones.calendario.patrimonio.regalosDe
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.diaYMes
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.ventasDe
import com.suscripciones.calendario.patrimonio.dividendosDe
import com.suscripciones.calendario.patrimonio.primerAnoConDividendos
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.tocable

/** Lo vendido y lo regalado cada año, con lo que se ganó o se perdió. */
@Composable
internal fun VentasPorAno(m: Mesa) {
    val anos = remember(m.patrimonio, m.hoy) { anosDeVentas(m.patrimonio, m.hoy).let { minOf(it.first, primerAnoConDividendos(m.patrimonio) ?: it.first)..it.last } }; var ano by rememberSaveable { mutableIntStateOf(m.hoy.year) }
    val ventas = remember(m.patrimonio, ano) { ventasDe(m.patrimonio, ano).sortedByDescending { it.dia } }; val total = ventas.sumOf { it.ganancia }
    val regalos = remember(m.patrimonio, ano) { regalosDe(m.patrimonio, ano).sortedByDescending { it.dia } }
    Column {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Texto("$ano", Modifier.weight(1f).semantics { heading() }, 22.sp, peso = 700, familia = Ancha, cifras = true, alto = 1.2f)
            Flecha("volver", "Año anterior", ano > anos.first) { ano-- }; Flecha("seguir", "Año siguiente", ano < anos.last) { ano++ }
        }
        Column(Modifier.fillMaxWidth().padding(top = 8.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(2.dp)) {
            if (ventas.isEmpty()) Suave("No has apuntado ninguna venta en $ano.", tamano = 16.sp)
            else {
                val letra = LocalDensity.current.fontScale.coerceAtLeast(1f)
                BasicText(eurosConSigno(total, m.tapado), Modifier.fillMaxWidth(), estiloDe(48.sp, if (total < 0) LocalPaleta.current.mal else LocalPaleta.current.texto, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.03f), maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased((18 / letra).sp, 48.sp, 1.sp))
                Suave(if (total < 0) "perdidos al vender" else "ganados al vender", tamano = 16.sp)
            }
        }
    }
    if (ventas.isNotEmpty()) {
        Column { Dato("Cobrado", euros(ventas.sumOf { it.cobrado }, m.tapado)); Dato("Lo que te costó", euros(ventas.sumOf { it.coste }, m.tapado)) }
        Column {
            Titulo("Ventas", Modifier.padding(bottom = 4.dp))
            for (v in ventas) {
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(2.dp)) {
                    Texto(v.activo.nombre, peso = 600, lineas = 2, alto = 1.3f)
                    Suave("${diaYMes(v.dia).replaceFirstChar(Char::uppercase)}, ${cantidadDe(v.cantidad, m.tapado)}", tamano = 14.sp, cifras = true)
                    Suave("Cobrado ${euros(v.cobrado, m.tapado)}, costó ${euros(v.coste, m.tapado)}", tamano = 14.sp, cifras = true)
                    Variacion(v.ganancia, if (v.coste > 0) v.ganancia.toDouble() / v.coste else null, m.tapado)
                }
                Raya()
            }
        }
    }
    if (regalos.isNotEmpty()) Column {
        Titulo("Regalos", Modifier.padding(bottom = 4.dp))
        for (r in regalos) Dato(r.activo.nombre, euros(r.valor, m.tapado), "${diaYMes(r.dia).replaceFirstChar(Char::uppercase)}, ${cantidadDe(r.cantidad, m.tapado)}")
        Suave("Es lo que valían el día que llegaron, y no se suma a las ventas. Si vendes criptos regaladas, aquí salen con coste cero. En la declaración, lo recibido puede contar ya el año en que llega: consúltalo para no contarlo dos veces.", Modifier.padding(top = 12.dp), 14.sp)
    }
    DividendosDelAno(m, ano)
    Suave("Orientativo: cuenta como vendido primero lo más antiguo (FIFO). No es asesoramiento fiscal; compruébalo con los datos de tu entidad.", tamano = 14.sp)
}
@Composable
private fun DividendosDelAno(m: Mesa, ano: Int) {
    val cobrado = remember(m.patrimonio, ano) { dividendosDe(m.patrimonio, ano) }
    if (cobrado.isEmpty()) return
    val neto = cobrado.sumOf { it.neto }; val retenido = cobrado.sumOf { it.retencion }
    Column {
        Titulo("Dividendos e intereses", Modifier.padding(bottom = 4.dp))
        Dato("Te ha llegado", euros(neto, m.tapado))
        if (retenido > 0) { Dato("Retención", euros(retenido, m.tapado)); Dato("Antes de la retención", euros(neto + retenido, m.tapado)) }
        Titulo("De dónde", Modifier.padding(top = 20.dp, bottom = 4.dp))
        for (c in cobrado) Dato(c.activo.nombre, euros(c.neto, m.tapado), if (c.cobros == 1) "1 cobro" else "${c.cobros} cobros")
    }
}
@Composable
private fun Flecha(icono: String, nombre: String, puede: Boolean, alTocar: () -> Unit) = LocalPaleta.current.let { color ->
    Box(Modifier.alpha(if (puede) 1f else .35f).tocable(puede = puede, alTocar = alTocar).size(48.dp).clip(CONTROL).background(color.superficie).semantics { contentDescription = nombre }, Alignment.Center) { Icono(icono, color.texto) }
}
