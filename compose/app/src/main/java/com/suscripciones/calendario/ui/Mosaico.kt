package com.suscripciones.calendario.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.suscripciones.calendario.R
import com.suscripciones.calendario.cobros.Aspecto

/** Lo que redondea un móvil el icono de una app. */
val ESQUINA_ICONO = RoundedCornerShape(27)

internal fun colorDe(texto: String) = runCatching { Color(android.graphics.Color.parseColor(texto)) }.getOrDefault(Color(0xFF2A2826))

internal fun trazoDe(marca: Marca?): Path? = marca?.trazo?.let { PathParser().parsePathString(it).toPath() }
internal fun inicial(nombre: String) = nombre.trim().take(1).uppercase().ifEmpty { "?" }

/** El logo suelto como imagen, que es lo que puede enseñar un widget. */
fun pintarLogo(contexto: Context, a: Aspecto, nombre: String, lado: Int, tinta: Color) = pintar(lado) { logo(contexto, a, nombre, 0f, lado.toFloat(), tinta) }
/** Lo mismo que `Ficha`, como imagen. */
fun pintarFicha(contexto: Context, a: Aspecto, nombre: String, lado: Int) = pintar(lado) {
    val vivo = vivoDe(a) ?: SIN_COLOR; val hueco = lado * if (a.marca == "synergym") .13f else .225f
    drawRoundRect(vivo, cornerRadius = CornerRadius(lado * .27f)); logo(contexto, a, nombre, hueco, lado - 2 * hueco, tintaSobre(vivo))
}
/** El de las marcas en blanco y negro en el widget: se ve en claro y en oscuro. */
val SIN_COLOR = Color(0xFF454C54)

private fun pintar(lado: Int, dibujar: DrawScope.() -> Unit): Bitmap {
    val imagen = ImageBitmap(lado, lado); CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(imagen), Size(lado.toFloat(), lado.toFloat()), dibujar); return imagen.asAndroidBitmap()
}
private fun DrawScope.logo(contexto: Context, a: Aspecto, nombre: String, hueco: Float, lado: Float, tinta: Color) {
    val marca = MARCAS[a.marca]; val trazo = trazoDe(marca); val dibujo = if (marca == null) trazoDe(a.dibujo) else null
    if (a.marca == "synergym") clipPath(Path().apply { addRoundRect(RoundRect(hueco, hueco, hueco + lado, hueco + lado, CornerRadius(lado * .27f))) }) {
        drawImage(ImageBitmap.imageResource(contexto.resources, R.drawable.synergym), dstOffset = IntOffset(hueco.toInt(), hueco.toInt()), dstSize = IntSize(lado.toInt(), lado.toInt()), filterQuality = FilterQuality.High)
    } else if (trazo != null) withTransform({ translate(hueco, hueco); scale(lado / 24, lado / 24, Offset.Zero) }) { drawPath(trazo, tinta) }
    else if (dibujo != null) trazar(dibujo, hueco, hueco, lado, tinta)
    else {
        val letra = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tinta.toArgb(); textSize = lado * .95f; textAlign = Paint.Align.CENTER; typeface = contexto.resources.getFont(R.font.archivo); fontVariationSettings = "'wght' 700, 'wdth' 112" }
        drawContext.canvas.nativeCanvas.drawText(inicial(nombre), hueco + lado / 2, hueco + (lado - letra.ascent() - letra.descent()) / 2, letra)
    }
}
