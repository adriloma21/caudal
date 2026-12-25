package com.suscripciones.calendario.calendario

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.suscripciones.calendario.ui.Paleta
import kotlin.math.min
import kotlin.math.roundToInt
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.VertexMode

/* El paso de hoja del calendario en Windows y en la web, que dibujan con Skia. El del móvil está en DobladaAndroid. */

internal val DOBLA = true

private fun Color.tono() = Tono(red, green, blue)

/** La hoja que se está pasando: su foto sobre franjas curvadas, el reverso encima y la sombra que deja en la de abajo. */
@Composable
internal fun HojaDoblada(foto: ImageBitmap, bloc: Bloc, ancho: Dp, color: Paleta, modifier: Modifier) {
    val densidad = LocalDensity.current.density
    val margen = with(LocalDensity.current) { MARGEN.roundToPx() } / densidad
    val papel = remember(ancho) { Hoja(ancho.value, ALTO.value) }
    val luces = remember(color) { Luces(color.fondo.tono(), color.reverso.tono(), color.sombra.tono(), color.fuerzaSombra, color.fuerzaBrillo) }
    // de los puntos de la hoja, en dp desde su centro, a los de la foto
    val encaje = remember(foto, densidad) { Matrix33(1 / densidad, 0f, -foto.width / 2f / densidad, 0f, 1 / densidad, -foto.height / 2f / densidad, 0f, 0f, 1f) }
    fun pincel(imagen: ImageBitmap) = Paint().apply {
        shader = Image.makeFromBitmap(imagen.asSkiaBitmap()).makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, FilterMipmap(FilterMode.LINEAR, MipmapMode.NONE), encaje)
    }
    val delante = remember(foto, encaje) { pincel(foto) }
    // blanco: el color del reverso, ya con su luz, lo ponen las franjas
    val detras = remember(foto.width, foto.height, encaje) {
        ImageBitmap(foto.width, foto.height).also { b ->
            val m = margen * densidad; val r = CornerRadius(ESQUINA.value * densidad)
            val forma = Path().apply { addRoundRect(RoundRect(Rect(m, m, b.width - m, b.height - m), bottomLeft = r, bottomRight = r)) }
            androidx.compose.ui.graphics.Canvas(b).drawPath(forma, androidx.compose.ui.graphics.Paint().apply { this.color = Color.White })
        }.let(::pincel)
    }
    Canvas(modifier) {
        val p = bloc.p; val inclinacion = bloc.inclinacion; val suelta = bloc.suelta
        val opaca = 1 - ((suelta - .35f) / .6f).coerceIn(0f, 1f)
        val oscuro = .34f * min(1f, p / 70) * (1 - suelta)
        if (oscuro > .002f) {
            val y = center.y + (papel.bajo(inclinacion) - p) * density; val r = radio(p) * density; val desde = y - r; val hasta = y + r * 3.2f
            fun tinte(a: Float) = color.sombra.copy(min(.92f, a * color.fuerzaSombra))
            val r0 = CornerRadius(ESQUINA.toPx())
            clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), bottomLeft = r0, bottomRight = r0)) }) {
                rotateRad(inclinacion, center) {
                    drawRect(Brush.verticalGradient(0f to tinte(0f), r / (r * 4.2f) to tinte(oscuro), 2 / 4.2f to tinte(oscuro * .35f), 1f to tinte(0f), startY = desde, endY = hasta), Offset(-size.width, desde), Size(size.width * 3, hasta - desde))
                }
            }
        }
        if (opaca <= 0f) return@Canvas
        papel.curvar(p, inclinacion, suelta, luces)
        translate(center.x, center.y) {
            scale(density, Offset.Zero) {
                drawIntoCanvas { lienzo ->
                    val n = lienzo.nativeCanvas
                    val antes = n.saveCount
                    if (opaca < 1) n.saveLayer(org.jetbrains.skia.Rect.makeLTRB(-papel.ancho, -papel.alto * 2, papel.ancho, papel.alto), Paint().apply { alpha = (opaca * 255).roundToInt() }) else n.save()
                    for ((cinta, pincel) in listOf(papel.anverso to delante, papel.reverso to detras))
                        n.drawVertices(VertexMode.TRIANGLE_STRIP, cinta.puntos, cinta.colores, cinta.origen, null, BlendMode.MODULATE, pincel)
                    n.restoreToCount(antes)
                }
            }
        }
    }
}
