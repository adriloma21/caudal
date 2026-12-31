package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.ui.Ficha
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.salida
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.vivo

/** Una suscripción en una lista. `barra`: cuánto pesa respecto a la mayor, de 0 a 1. */
@Composable
fun FilaDe(sub: Suscripcion, debajo: List<String>, derecha: String, detalle: String = "", barra: Float? = null, apagada: Boolean = false, alTocar: () -> Unit) {
    val salida = salida()
    Row(Modifier.fillMaxWidth().then(salida.toque).tocable(alTocar = alTocar).alpha(if (apagada) .72f else 1f).heightIn(min = 64.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Ficha(sub, 44.dp, salida)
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
