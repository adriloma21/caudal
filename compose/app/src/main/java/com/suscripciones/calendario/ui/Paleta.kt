package com.suscripciones.calendario.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.suscripciones.calendario.R

@Immutable
class Paleta(
    val oscura: Boolean, val fondo: Color, val texto: Color, val textoSuave: Color, val superficie: Color, val borde: Color, val linea: Color, val tarjeta: Color,
    /** Lo elegido se invierte: no hay un segundo color. */
    val marcador: Color, val sobreMarcador: Color, val mal: Color, val sobreMal: Color,
    /** La hoja del mes, que se dobla al pasarla. */
    val canto: Color, val reverso: Color, val relieve: Color, val sombra: Color, val fuerzaSombra: Float, val fuerzaBrillo: Float,
    val sombraHoja: Color = Color(0x80000000),
) {
    /** La misma, para lo que se escribe sobre un color vivo. */
    fun sobre(tinta: Color) = Paleta(oscura, fondo, tinta, tinta.copy(alpha = .72f), superficie, tinta.copy(alpha = .4f), linea, tarjeta, marcador, sobreMarcador, tinta, sobreMal, canto, reverso, relieve, sombra, fuerzaSombra, fuerzaBrillo, sombraHoja)
}

val CLARA = Paleta(
    false, Color.White, Color(0xFF101214), Color(0xFF5A6168), Color(0xFFEFF1F3), Color(0xFFC9CED3), Color(0xFFE4E7EA), Color.White,
    marcador = Color(0xFF101214), sobreMarcador = Color.White, mal = Color(0xFFC01227), sobreMal = Color.White,
    canto = Color(0xFFDDE1E5), reverso = Color(0xFFF1F3F5), relieve = Color(0xFF454C54), sombra = Color(0xFF2B3036), fuerzaSombra = 1f, fuerzaBrillo = 1f,
)
val OSCURA = Paleta(
    true, Color(0xFF0E0F11), Color(0xFFF3F4F5), Color(0xFFA3AAB1), Color(0xFF222529), Color(0xFF3E444B), Color(0xFF282C30), Color(0xFF17191C),
    marcador = Color(0xFFF3F4F5), sobreMarcador = Color(0xFF0E0F11), mal = Color(0xFFFF7B86), sobreMal = Color(0xFF1A0508),
    canto = Color(0xFF3A3F45), reverso = Color(0xFF2B2F34), relieve = Color.Black, sombra = Color.Black, fuerzaSombra = 1.9f, fuerzaBrillo = .22f,
)
val LocalPaleta = staticCompositionLocalOf { CLARA }

private fun familia(ancho: Float) = FontFamily(listOf(400, 500, 600, 700).map { Font(R.font.archivo, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it), FontVariation.width(ancho))) })
val Archivo = familia(100f)
/** Para títulos y cifras grandes. */
val Ancha = familia(110f)
val CIFRAS = TextStyle(fontFamily = Archivo, fontFeatureSettings = "tnum")
