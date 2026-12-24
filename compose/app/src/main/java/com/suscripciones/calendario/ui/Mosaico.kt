package com.suscripciones.calendario.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.suscripciones.calendario.R
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Suscripcion

/** Lo que redondea un móvil el icono de una app. */
val ESQUINA_ICONO = RoundedCornerShape(27)

internal fun colorDe(texto: String) = runCatching { Color(android.graphics.Color.parseColor(texto)) }.getOrDefault(Color(0xFF2A2826))

internal fun trazoDe(marca: Marca?): Path? = marca?.trazo?.let { PathParser().parsePathString(it).toPath() }
private fun DrawScope.logo(trazo: Path, tinta: Color) { val u = size.width / 48; withTransform({ translate(11 * u, 11 * u); scale(1.0833f * u, 1.0833f * u, Offset.Zero) }) { drawPath(trazo, tinta) } }
private fun DrawScope.dibujo(trazo: Path, tinta: Color) { val u = size.width / 48; trazar(trazo, 11 * u, 11 * u, 26 * u, tinta) }
internal fun inicial(nombre: String) = nombre.trim().take(1).uppercase().ifEmpty { "?" }

@Composable
fun Mosaico(sub: Suscripcion, lado: Dp, modifier: Modifier = Modifier) = Mosaico(sub.aspecto, sub.nombre, lado, modifier)

/** Icono cuadrado de una suscripción: su logo, un dibujo o, si no los hay, la inicial. */
@Composable
fun Mosaico(aspecto: Aspecto, nombre: String, lado: Dp, modifier: Modifier = Modifier) {
    val marca = MARCAS[aspecto.marca]
    val tinta = Color(marca?.tinta ?: 0xFFFFFFFF)
    val trazo = remember(marca) { trazoDe(marca) }
    val dibujo = remember(marca, aspecto.dibujo) { if (marca == null) trazoDe(aspecto.dibujo) else null }
    Box(modifier.size(lado).clip(ESQUINA_ICONO).background(marca?.let { Color(it.fondo) } ?: colorDe(aspecto.color)), Alignment.Center) {
        when {
            aspecto.marca == "synergym" -> Image(painterResource(R.drawable.synergym), null, Modifier.fillMaxSize())
            trazo != null -> Box(Modifier.fillMaxSize().drawBehind { logo(trazo, tinta) })
            dibujo != null -> Box(Modifier.fillMaxSize().drawBehind { dibujo(dibujo, tinta) })
            else -> BasicText(inicial(nombre), style = TextStyle(tinta, with(LocalDensity.current) { (lado * .52f).toSp() }, FontWeight(600), fontFamily = Ancha))
        }
    }
}

/** El mismo mosaico como imagen, que es lo que puede enseñar un widget. */
fun pintarMosaico(contexto: Context, aspecto: Aspecto, nombre: String, lado: Int): Bitmap {
    val marca = MARCAS[aspecto.marca]; val tinta = Color(marca?.tinta ?: 0xFFFFFFFF); val imagen = ImageBitmap(lado, lado); val medida = Size(lado.toFloat(), lado.toFloat())
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(imagen), medida) {
        drawRoundRect(marca?.let { Color(it.fondo) } ?: colorDe(aspecto.color), cornerRadius = CornerRadius(lado * .27f))
        val trazo = trazoDe(marca); val dibujo = if (marca == null) trazoDe(aspecto.dibujo) else null
        if (aspecto.marca == "synergym") drawImage(ImageBitmap.imageResource(contexto.resources, R.drawable.synergym), dstSize = IntSize(lado, lado), filterQuality = FilterQuality.High, blendMode = BlendMode.SrcAtop)
        else if (trazo != null) logo(trazo, tinta)
        else if (dibujo != null) dibujo(dibujo, tinta)
        else {
            val letra = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tinta.toArgb(); textSize = lado * .52f; textAlign = Paint.Align.CENTER; typeface = contexto.resources.getFont(R.font.archivo); fontVariationSettings = "'wght' 700, 'wdth' 112" }
            drawContext.canvas.nativeCanvas.drawText(inicial(nombre), lado / 2f, (lado - letra.ascent() - letra.descent()) / 2, letra)
        }
        // que se distinga sobre el widget oscuro
        drawRoundRect(Color(0x40808080), Offset(.5f, .5f), Size(lado - 1f, lado - 1f), CornerRadius(lado * .27f), Stroke(1f))
    }
    return imagen.asAndroidBitmap()
}
