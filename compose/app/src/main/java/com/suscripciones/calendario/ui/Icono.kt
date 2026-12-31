package com.suscripciones.calendario.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Un dibujo de línea de 24 × 24 puntos, de los de `ICONOS`. */
fun trazoDe(nombre: String?): Path? = ICONOS[nombre]?.let { d -> Path().apply { for (parte in d.split("|")) addPath(PathParser().parsePathString(parte).toPath()) } }
fun DrawScope.trazar(trazo: Path, x: Float, y: Float, lado: Float, color: Color, grosor: Float = 2f) =
    withTransform({ translate(x, y); scale(lado / 24, lado / 24, Offset.Zero) }) { drawPath(trazo, color, style = Stroke(grosor, cap = StrokeCap.Round, join = StrokeJoin.Round)) }

@Composable
fun Icono(nombre: String, color: Color, modifier: Modifier = Modifier, lado: Dp = 20.dp, grosor: Float = 2f) {
    val trazo = remember(nombre) { trazoDe(nombre) ?: Path() }
    Box(modifier.size(lado).drawBehind { trazar(trazo, 0f, 0f, size.width, color, grosor) })
}
