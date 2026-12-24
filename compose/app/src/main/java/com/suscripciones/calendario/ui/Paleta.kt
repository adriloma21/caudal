package com.suscripciones.calendario.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.suscripciones.calendario.R
import kotlin.math.cos
import kotlin.math.sin

/** Los colores se escriben como en la hoja de estilos de la app web, para que sean los mismos. */
private fun oklch(l: Double, c: Double, h: Double): Color {
    val r = Math.toRadians(h)
    return Color(l.toFloat() / 100, (c * cos(r)).toFloat(), (c * sin(r)).toFloat(), 1f, ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
}

@Immutable
class Paleta(
    val oscura: Boolean, val fondo: Color, val texto: Color, val textoSuave: Color, val superficie: Color, val borde: Color,
    val papel: Color, val canto: Color, val reverso: Color, val etiqueta: Color, val sombra: Color, val fuerzaSombra: Float, val fuerzaBrillo: Float,
    val agujero: Color, val tinta: Color, val tintaSuave: Color, val tintaTenue: Color, val marcador: Color, val relieve: Color,
    val bien: Color, val mal: Color, val sobreMal: Color,
    val tarjeta: Color, val linea: Color, val sobreMarcador: Color, val sombraHoja: Color = oklch(15.0, .01, 75.0).copy(.45f),
)

val CLARA = Paleta(
    false, oklch(96.8, .007, 85.0), oklch(20.0, .006, 70.0), oklch(45.0, .01, 75.0), oklch(93.8, .008, 85.0), oklch(80.0, .01, 80.0),
    papel = oklch(99.6, .001, 90.0), canto = oklch(92.5, .003, 80.0), reverso = oklch(98.8, .002, 85.0), etiqueta = oklch(99.6, .001, 90.0),
    sombra = oklch(36.0, .012, 70.0), fuerzaSombra = 1f, fuerzaBrillo = 1f, agujero = oklch(80.0, .004, 80.0),
    tinta = oklch(20.0, .004, 70.0), tintaSuave = oklch(53.0, .005, 75.0), tintaTenue = oklch(77.0, .004, 80.0),
    marcador = oklch(90.0, .115, 98.0), relieve = oklch(42.0, .012, 75.0), bien = oklch(50.0, .12, 162.0), mal = oklch(53.0, .18, 10.0), sobreMal = Color.White,
    tarjeta = oklch(99.4, .002, 90.0), linea = oklch(89.5, .008, 82.0), sobreMarcador = oklch(20.0, .006, 70.0),
)
val OSCURA = Paleta(
    true, oklch(19.0, .004, 75.0), oklch(95.0, .004, 85.0), oklch(75.0, .006, 82.0), oklch(29.0, .004, 75.0), oklch(42.0, .005, 78.0),
    papel = oklch(27.5, .002, 75.0), canto = oklch(35.0, .002, 75.0), reverso = oklch(39.0, .002, 78.0), etiqueta = oklch(40.0, .002, 78.0),
    sombra = oklch(7.0, .006, 75.0), fuerzaSombra = 1.9f, fuerzaBrillo = .22f, agujero = oklch(15.0, .004, 80.0),
    tinta = oklch(95.0, .002, 85.0), tintaSuave = oklch(73.0, .003, 82.0), tintaTenue = oklch(52.0, .003, 80.0),
    marcador = oklch(49.0, .075, 92.0), relieve = oklch(8.0, .008, 75.0), bien = oklch(79.0, .14, 162.0), mal = oklch(71.0, .155, 8.0), sobreMal = oklch(18.0, .01, 20.0),
    tarjeta = oklch(25.0, .004, 75.0), linea = oklch(32.0, .004, 75.0), sobreMarcador = oklch(97.0, .01, 95.0),
)
val LocalPaleta = staticCompositionLocalOf { CLARA }

private fun familia(archivo: Int) = FontFamily(listOf(400, 500, 600).map { Font(archivo, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) })
val Inter = familia(R.font.inter)
val Geist = familia(R.font.geist)
val CIFRAS = TextStyle(fontFamily = Inter, fontFeatureSettings = "tnum")
