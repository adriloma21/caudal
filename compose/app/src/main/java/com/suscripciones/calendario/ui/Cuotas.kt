package com.suscripciones.calendario.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.AnoDeUna
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Barra
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.comun.Pulsador
import com.suscripciones.calendario.comun.Realce
import kotlin.math.max
import kotlin.math.min

/*
 * Las piezas de Cuotas. La web tiene este mismo archivo, con las mismas firmas y su propio aspecto.
 */

/** Lo primero de una hoja, que se dice al cambiar. `sub`: con su logo al lado. */
@Composable
fun Encabezado(texto: String, sub: Suscripcion? = null) = Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
    if (sub != null) Ficha(sub, 52.dp, salida())
    Texto(texto, Modifier.weight(1f).semantics { heading() }, 22.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
}
@Composable
fun Cifra(cifra: String, debajo: String? = null, encima: String? = null) = Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }) {
    if (encima != null) Suave(encima, tamano = 14.sp)
    CifraGrande(cifra, 34.sp)
    if (debajo != null) Suave(debajo, tamano = 16.sp)
}
@Composable
fun Tarjeta(contenido: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().clip(TARJETA).background(LocalPaleta.current.superficie).padding(16.dp)) { contenido() }

/* ── botones ── */

/** Las respuestas a una pregunta, una debajo de otra. */
@Composable
fun Apilados(contenido: @Composable () -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) { contenido() }
@Composable
fun BotonAncho(texto: String, alTocar: () -> Unit) = Boton(texto, Modifier.fillMaxWidth(), alTocar = alTocar)
/** Uno de muchos, corto. `leido`: cómo se dice en voz alta. */
@Composable
fun Chip(texto: String, leido: String, alTocar: () -> Unit) = Boton(texto, Modifier.semantics { contentDescription = leido }, alTocar = alTocar)
/** Botones igual de anchos, de dos en dos. */
@Composable
fun Mitades(botones: List<Pulsador>) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val color = LocalPaleta.current
    for (dos in botones.chunked(2)) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        for (b in dos) Boton(b.texto, Modifier.weight(1f), if (b.fuerte) color.texto else color.superficie, if (b.fuerte) color.fondo else color.texto, alTocar = b.alTocar)
    }
}
/** Lo que se puede hacer con lo que se está viendo. */
@Composable
fun Acciones(acciones: List<Pulsador>) {
    val cada = @Composable { a: Pulsador, modifier: Modifier ->
        val color = LocalPaleta.current
        Column(modifier.tocable(alTocar = a.alTocar).clip(CONTROL).background(color.superficie).heightIn(min = 68.dp).padding(4.dp), Arrangement.spacedBy(5.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            if (a.icono != null) Icono(a.icono, color.texto, grosor = 1.75f)
            Texto(a.texto, tamano = 14.sp, peso = 600, alinear = TextAlign.Center, alto = 1.2f)
        }
    }
    if (letraGrande()) Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { for (a in acciones) cada(a, Modifier.fillMaxWidth()) }
    else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) { for (a in acciones) cada(a, Modifier.weight(1f).fillMaxHeight()) }
}
@Composable
fun AbrirWeb(texto: String, web: String) {
    val color = LocalPaleta.current; val sistema = sistema()
    Row(Modifier.padding(top = 8.dp).fillMaxWidth().tocable { sistema.abrirWeb(web) }.clip(CONTROL).background(color.superficie).heightIn(min = 52.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Texto(texto, Modifier.weight(1f), 15.sp, peso = 600); Icono("fuera", color.textoSuave, lado = 18.dp)
    }
}

/* ── filas ── */

/** Una suscripción en una lista. `barra`: cuánto pesa respecto a la mayor, de 0 a 1. */
@Composable
fun FilaDe(sub: Suscripcion, debajo: List<String>, derecha: String, detalle: String = "", barra: Float? = null, apagada: Boolean = false, alTocar: () -> Unit) {
    val salida = salida()
    Row(Modifier.fillMaxWidth().then(salida.toque).tocable(alTocar = alTocar).alpha(if (apagada) .72f else 1f).heightIn(min = 64.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Ficha(sub, 44.dp, salida)
        Column(Modifier.weight(1f)) {
            Texto(sub.nombre, peso = 600, lineas = 1, alto = 1.3f)
            for (t in debajo) if (t.isNotEmpty()) Suave(t, tamano = 14.sp)
            if (barra != null) Barra(barra, 8.dp, LocalPaleta.current.vivo(sub.aspecto), Modifier.padding(top = 6.dp))
        }
        Column(horizontalAlignment = Alignment.End) { Texto(derecha, peso = 600, cifras = true, alto = 1.3f); if (detalle.isNotEmpty()) Suave(detalle, tamano = 14.sp, cifras = true) }
    }
}
/** Un dato y lo que se puede hacer con él. Dos botones van debajo, para que se lea entero. */
@Composable
fun LineaCon(botones: List<Pulsador>, contenido: @Composable () -> Unit) {
    if (botones.size > 1) Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(8.dp)) { contenido(); Mitades(botones) }
    else Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { contenido() }
        for (b in botones) Boton(b.texto, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, alTocar = b.alTocar)
    }
    Raya()
}
/** Alguien con quien se comparte. `debe`: null si está al día. */
@Composable
fun Persona(nombre: String, debe: String?, detalle: String?, contenido: @Composable () -> Unit) {
    val color = LocalPaleta.current
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Texto(nombre, Modifier.weight(1f), peso = 600, lineas = 1)
                Texto(debe ?: "Al día", peso = if (debe != null) 700 else 400, color = if (debe != null) color.texto else color.textoSuave, cifras = true)
            }
            Pista(detalle)
        }
        contenido()
    }
    Raya()
}
/** Una línea que enseña algo más al tocarla. */
@Composable
fun Plegable(icono: String, titulo: String, detalle: String, contenido: @Composable () -> Unit) = Column(Modifier.fillMaxWidth()) {
    var abierto by remember { mutableStateOf(false) }
    Acceso(icono, titulo, detalle, Modifier.semantics { stateDescription = if (abierto) "Abierto" else "Cerrado" }, if (abierto) "desplegar" else "seguir") { abierto = !abierto }
    if (abierto) Column(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(12.dp)) { contenido() }
}
/** Una línea que abre otra pantalla. */
@Composable
fun Acceso(icono: String, titulo: String, debajo: String, modifier: Modifier = Modifier, flecha: String = "seguir", alTocar: () -> Unit) {
    val color = LocalPaleta.current
    Row(modifier.fillMaxWidth().tocable(alTocar = alTocar).heightIn(min = 56.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Icono(icono, color.texto, lado = 24.dp)
        Column(Modifier.weight(1f)) { Texto(titulo, peso = 600, alto = 1.3f); Suave(debajo, tamano = 14.sp, cifras = true) }
        Icono(flecha, color.textoSuave)
    }
}

/* ── barras ── */

/** Un nombre, su valor y una barra según lo que pesa. */
@Composable
fun BarraCon(nombre: String, valor: String, parte: Float, realce: Realce = Realce.NORMAL, debajo: List<String> = emptyList()) {
    val color = LocalPaleta.current; val fuerte = realce == Realce.FUERTE
    Column(Modifier.padding(vertical = 6.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(5.dp)) {
        FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Texto(nombre, Modifier.padding(end = 12.dp), 14.sp, peso = if (fuerte) 700 else 400)
            Texto(valor, tamano = 14.sp, peso = if (fuerte) 700 else 500, cifras = true)
        }
        if (parte > 0) Barra(parte, 8.dp, when (realce) { Realce.NORMAL -> color.marcador; Realce.FLOJO -> color.borde; Realce.FUERTE -> color.texto })
        for (d in debajo) Suave(d, tamano = 14.sp, cifras = true)
    }
}
/** Los meses de un año, en columnas. Al tocar uno se elige, y al volver a tocarlo se ve otra vez el año. */
@Composable
fun Meses(barras: List<Barra>, maximo: String, elegido: Int?, alElegir: (Int?) -> Unit) = Column {
    val color = LocalPaleta.current
    Suave(maximo, Modifier.clearAndSetSemantics { }, 12.sp, cifras = true); Raya()
    Row(Modifier.fillMaxWidth()) {
        for (b in barras) {
            val si = elegido == b.mes; val tono = if (elegido == null || si) color.texto else lerp(color.tarjeta, color.textoSuave, .62f)
            Column(Modifier.weight(1f).alpha(if (b.llego) 1f else .45f).tocable(puede = b.llego) { alElegir(b.mes.takeUnless { si }) }.clearAndSetSemantics { contentDescription = b.texto; selected = si }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(131.dp), Alignment.BottomCenter) {
                    if (b.lleno > 0) Box(Modifier.fillMaxWidth(.78f).widthIn(max = 28.dp).fillMaxHeight(b.lleno).heightIn(min = 3.dp).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(tono))
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(color.borde))
                Texto(b.letra, Modifier.padding(vertical = 6.dp), 13.sp, if (si) color.texto else color.textoSuave, if (si) 700 else 400)
            }
        }
    }
    // guarda su sitio aunque no haga falta, para que nada salte al elegir un mes
    if (elegido != null) Enlace("Ver todo el año", Modifier.padding(top = 8.dp)) { alElegir(null) } else Texto("", Modifier.padding(top = 8.dp).padding(vertical = 12.dp), 14.sp)
}
/** Los doce meses: lleno si se pagó, con borde rojo si falló y gris si no hay nada o está por llegar. */
@Composable
fun DoceMeses(ano: AnoDeUna, aspecto: Aspecto) = LocalPaleta.current.let { color ->
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = ano.leido }, Arrangement.spacedBy(4.dp)) {
        for (c in ano.casillas) Column(Modifier.weight(1f), Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
            val forma = RoundedCornerShape(6.dp)
            Box(Modifier.fillMaxWidth().aspectRatio(1 / 1.5f).clip(forma).then(when (c.estado) { Estado.PAGADO -> Modifier.background(color.vivo(aspecto)); Estado.FALLIDO -> Modifier.border(2.dp, color.mal, forma); else -> Modifier.background(color.superficie) }))
            Suave(c.letra, alinear = TextAlign.Center)
        }
    }
}
