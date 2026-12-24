package com.suscripciones.calendario.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.suscripciones.calendario.R
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Suscripcion

/** Lo lejos que está un color del gris, de 0 a 255. */
private fun viveza(c: Long): Int { val p = listOf(16, 8, 0).map { (c shr it and 0xFF).toInt() }; return p.max() - p.min() }
/** El más vivo de los colores, o null si todos son casi grises. */
fun masVivo(vararg colores: Long): Long? = colores.maxBy(::viveza).takeIf { viveza(it) >= 45 }

/** El color que llena lo que es de una suscripción, o null si su marca es en blanco y negro. */
fun vivoDe(a: Aspecto): Color? {
    val marca = MARCAS[a.marca]
    val c = if (a.marca == "synergym") 0xFF1FB5A8 else if (marca != null) masVivo(marca.fondo, marca.tinta) else masVivo(colorDe(a.color).toArgb().toLong() and 0xFFFFFFFF)
    return c?.let { Color(it) }
}
/** A las marcas en blanco y negro les toca el color del texto, que se ve en claro y en oscuro. */
fun Paleta.vivo(a: Aspecto): Color = vivoDe(a) ?: texto
private val NEGRO = Color(0xFF050505)
/** Lo que se lee encima: blanco si contrasta bastante; si no, casi negro. */
fun tintaSobre(fondo: Color): Color = if (contraste(Color.White, fondo) >= 4.5f) Color.White else NEGRO
fun contraste(a: Color, b: Color): Float { val x = a.luminance() + .05f; val y = b.luminance() + .05f; return maxOf(x, y) / minOf(x, y) }

/** El logo suelto, de un solo color: el de la marca, un dibujo o la inicial. */
@Composable
fun Logo(sub: Suscripcion, lado: Dp, tinta: Color, modifier: Modifier = Modifier) = Logo(sub.aspecto, sub.nombre, lado, tinta, modifier)
@Composable
fun Logo(a: Aspecto, nombre: String, lado: Dp, tinta: Color, modifier: Modifier = Modifier) {
    val marca = MARCAS[a.marca]
    val trazo = remember(marca) { trazoDe(marca) }; val dibujo = remember(marca, a.dibujo) { if (marca == null) trazoDe(a.dibujo) else null }
    Box(modifier.size(lado), Alignment.Center) {
        when {
            // el suyo es una imagen con letras, que en pequeño no se leen
            a.marca == "synergym" && lado >= 20.dp -> Image(painterResource(R.drawable.synergym), null, Modifier.fillMaxSize().clip(ESQUINA_ICONO))
            trazo != null -> Box(Modifier.fillMaxSize().drawBehind { scale(size.width / 24, Offset.Zero) { drawPath(trazo, tinta) } })
            dibujo != null -> Box(Modifier.fillMaxSize().drawBehind { trazar(dibujo, 0f, 0f, size.width, tinta) })
            else -> BasicText(inicial(nombre), Modifier.wrapContentSize(unbounded = true), TextStyle(tinta, with(LocalDensity.current) { (lado * .95f).toSp() }, FontWeight(700), fontFamily = Ancha, lineHeight = 1.em))
        }
    }
}

/** El icono de una suscripción en una lista. */
@Composable
fun Ficha(sub: Suscripcion, lado: Dp, salida: Salida) {
    val vivo = LocalPaleta.current.vivo(sub.aspecto)
    Box(salida.hueco.size(lado).clip(ESQUINA_ICONO).background(vivo), Alignment.Center) { Logo(sub, lado * if (sub.aspecto.marca == "synergym") .74f else .55f, tintaSobre(vivo), salida.parte("logo")) }
}
