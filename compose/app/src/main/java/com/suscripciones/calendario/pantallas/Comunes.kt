package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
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
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.DECIMAL
import com.suscripciones.calendario.ui.Escribir
import com.suscripciones.calendario.ui.Ficha
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.anchoDe
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.salida
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.vivo

/** Una suscripción en una lista. `barra`: cuánto pesa respecto a la mayor, de 0 a 1. */
@Composable
fun FilaDe(sub: Suscripcion, debajo: List<String>, derecha: String, detalle: String = "", barra: Float? = null, apagada: Boolean = false, alTocar: () -> Unit) {
    val salida = salida()
    Row(Modifier.fillMaxWidth().then(salida.toque).tocable(alTocar = alTocar).alpha(if (apagada) .72f else 1f).heightIn(min = 64.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Ficha(sub, 44.dp, salida.hueco)
        Column(Modifier.weight(1f)) { Texto(sub.nombre, peso = 600, lineas = 1, alto = 1.3f); for (t in debajo) if (t.isNotEmpty()) Suave(t, tamano = 14.sp)
            if (barra != null) Box(Modifier.padding(top = 6.dp).fillMaxWidth(barra).widthIn(min = 6.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(LocalPaleta.current.vivo(sub.aspecto)))
        }
        Column(horizontalAlignment = Alignment.End) { Texto(derecha, peso = 600, cifras = true, alto = 1.3f); if (detalle.isNotEmpty()) Suave(detalle, tamano = 14.sp, cifras = true) }
    }
}

/** Cuánto se va en cada categoría, con su barra. */
@Composable
fun Desglose(partes: List<Triple<Categoria, String, Float>>) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
    for ((categoria, importe, parte) in partes) Column(Modifier.semantics(mergeDescendants = true) { }, Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Texto(categoria.nombre, tamano = 14.sp); Texto(importe, tamano = 14.sp, peso = 500, cifras = true) }
        Box(Modifier.fillMaxWidth(parte).widthIn(min = 6.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(LocalPaleta.current.marcador))
    }
}

/** El importe grande que se escribe, tan ancho como lo escrito, y al lado su moneda. */
@Composable
fun ImporteGrande(valor: String, etiqueta: String, mal: Boolean, alCambiar: (String) -> Unit, moneda: @Composable RowScope.() -> Unit) {
    val color = LocalPaleta.current; val raya = if (mal) color.mal else color.borde
    val cifra = estiloDe(44.sp, color.texto, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.03f); val ancho = anchoDe(valor.ifEmpty { "0,00" }, cifra).coerceIn(20.dp, 230.dp)
    Row(Modifier.drawBehind { drawRect(raya, Offset(0f, size.height - 2.dp.toPx()), Size(size.width, 2.dp.toPx())) }.padding(bottom = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Escribir(valor, etiqueta, Modifier.width(ancho), "0,00", cifra, DECIMAL, 16, alCambiar = alCambiar)
        moneda()
    }
}
/** El símbolo que acompaña al importe. */
@Composable
fun Signo(texto: String) = Texto(texto, tamano = 44.sp, peso = 700, familia = Ancha, alto = 1.1f, juntar = -.03f)
