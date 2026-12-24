package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.ui.DECIMAL
import com.suscripciones.calendario.ui.ESQUINA_ICONO
import com.suscripciones.calendario.ui.Escribir
import com.suscripciones.calendario.ui.Geist
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Mosaico
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.anchoDe
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.tocable

/** Una suscripción en una lista. */
@Composable
fun FilaDe(sub: Suscripcion, debajo: List<String>, derecha: String, detalle: String = "", apagada: Boolean = false, alTocar: () -> Unit) =
    Row(Modifier.fillMaxWidth().tocable(alTocar = alTocar).alpha(if (apagada) .72f else 1f).heightIn(min = 64.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Mosaico(sub, 40.dp, Modifier.border(.5.dp, LocalPaleta.current.borde, ESQUINA_ICONO))
        Column(Modifier.weight(1f)) { Texto(sub.nombre, peso = 500, lineas = 1); for (t in debajo) if (t.isNotEmpty()) Suave(t) }
        Column(horizontalAlignment = Alignment.End) { Texto(derecha, peso = 500, cifras = true); if (detalle.isNotEmpty()) Suave(detalle, cifras = true) }
    }

/** Cuánto se va en cada categoría, con su barra. */
@Composable
fun Desglose(partes: List<Triple<Categoria, String, Float>>) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
    for ((categoria, importe, parte) in partes) Column(Modifier.semantics(mergeDescendants = true) { }, Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Texto(categoria.nombre, tamano = 14.sp); Texto(importe, tamano = 14.sp, peso = 500, cifras = true) }
        Box(Modifier.fillMaxWidth(parte).widthIn(min = 6.dp).height(10.dp).clip(RoundedCornerShape(3.dp, 5.dp, 4.dp, 6.dp)).background(LocalPaleta.current.marcador))
    }
}

/** El importe grande que se escribe, tan ancho como lo escrito, y al lado su moneda. */
@Composable
fun ImporteGrande(valor: String, etiqueta: String, mal: Boolean, alCambiar: (String) -> Unit, moneda: @Composable RowScope.() -> Unit) {
    val color = LocalPaleta.current; val raya = if (mal) color.mal else color.borde
    val cifra = estiloDe(40.sp, color.texto, 500, Geist, cifras = true, alto = 1.1f, juntar = -.03f); val ancho = anchoDe(valor.ifEmpty { "0,00" }, cifra).coerceIn(20.dp, 220.dp)
    Row(Modifier.drawBehind { drawRect(raya, Offset(0f, size.height - 2.dp.toPx()), Size(size.width, 2.dp.toPx())) }.padding(bottom = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Escribir(valor, etiqueta, Modifier.width(ancho), "0,00", cifra, DECIMAL, 16, alCambiar = alCambiar)
        moneda()
    }
}
/** El símbolo que acompaña al importe. */
@Composable
fun Signo(texto: String) = Texto(texto, tamano = 40.sp, peso = 500, familia = Geist, alto = 1.1f, juntar = -.03f)
