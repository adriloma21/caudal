package com.suscripciones.calendario.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.suscripciones.calendario.R
import com.suscripciones.calendario.cobros.Suscripcion

/** Lo que redondea un móvil el icono de una app. */
val ESQUINA_ICONO = RoundedCornerShape(27)

private fun colorDe(texto: String) = runCatching { Color(android.graphics.Color.parseColor(texto)) }.getOrDefault(Color(0xFF2A2826))

/** Icono cuadrado de una suscripción: su logo, un dibujo o, si no los hay, la inicial. */
@Composable
fun Mosaico(sub: Suscripcion, lado: Dp, modifier: Modifier = Modifier) {
    val marca = MARCAS[sub.aspecto.marca]
    val tinta = Color(marca?.tinta ?: 0xFFFFFFFF)
    val trazo = remember(marca) { marca?.trazo?.let { PathParser().parsePathString(it).toPath() } }
    val dibujo = remember(marca, sub.aspecto.dibujo) { if (marca == null) trazoDe(sub.aspecto.dibujo) else null }
    Box(modifier.size(lado).clip(ESQUINA_ICONO).background(marca?.let { Color(it.fondo) } ?: colorDe(sub.aspecto.color)), Alignment.Center) {
        when {
            sub.aspecto.marca == "synergym" -> Image(painterResource(R.drawable.synergym), null, Modifier.fillMaxSize())
            trazo != null -> Box(Modifier.fillMaxSize().drawBehind {
                val u = size.width / 48
                withTransform({ translate(11 * u, 11 * u); scale(1.0833f * u, 1.0833f * u, Offset.Zero) }) { drawPath(trazo, tinta) }
            })
            dibujo != null -> Box(Modifier.fillMaxSize().drawBehind { val u = size.width / 48; trazar(dibujo, 11 * u, 11 * u, 26 * u, tinta) })
            else -> BasicText(sub.nombre.trim().take(1).uppercase().ifEmpty { "?" }, style = TextStyle(tinta, with(LocalDensity.current) { (lado * .52f).toSp() }, FontWeight(600), fontFamily = Geist))
        }
    }
}
