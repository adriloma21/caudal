package com.suscripciones.calendario.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

val CONTROL = RoundedCornerShape(14.dp)

@Composable
fun estiloDe(tamano: TextUnit = 16.sp, color: Color = LocalPaleta.current.texto, peso: Int = 400, familia: FontFamily = Archivo, alinear: TextAlign = TextAlign.Unspecified, cifras: Boolean = false, alto: Float = 1.4f, juntar: Float = 0f) =
    TextStyle(color, tamano, FontWeight(peso), fontFamily = familia, letterSpacing = juntar.em, textAlign = alinear, lineHeight = alto.em, fontFeatureSettings = if (cifras) "tnum" else null)

@Composable
fun Texto(
    texto: String, modifier: Modifier = Modifier, tamano: TextUnit = 16.sp, color: Color = LocalPaleta.current.texto, peso: Int = 400, familia: FontFamily = Archivo,
    alinear: TextAlign = TextAlign.Unspecified, lineas: Int = Int.MAX_VALUE, cifras: Boolean = false, alto: Float = 1.4f, juntar: Float = 0f, alMedir: ((TextLayoutResult) -> Unit)? = null,
) = BasicText(texto, modifier, estiloDe(tamano, color, peso, familia, alinear, cifras, alto, juntar), alMedir, overflow = TextOverflow.Ellipsis, maxLines = lineas)

@Composable
fun Suave(texto: String, modifier: Modifier = Modifier, tamano: TextUnit = 13.sp, alinear: TextAlign = TextAlign.Unspecified, cifras: Boolean = false) = Texto(texto, modifier, tamano, LocalPaleta.current.textoSuave, alinear = alinear, cifras = cifras)

@Composable
fun Titulo(texto: String, modifier: Modifier = Modifier) = Texto(texto, modifier.semantics { heading() }, 18.sp, peso = 700, alto = 1.3f)

/** Se puede tocar, y mientras se toca se atenúa. */
@Composable
fun Modifier.tocable(etiqueta: String? = null, rol: Role = Role.Button, puede: Boolean = true, alTocar: () -> Unit): Modifier {
    val toques = remember { MutableInteractionSource() }; val pulsado by toques.collectIsPressedAsState()
    return clickable(toques, null, puede, onClickLabel = etiqueta, role = rol, onClick = alTocar).graphicsLayer { alpha = if (pulsado) .6f else 1f }
}

/** Botón pequeño y redondeado. */
@Composable
fun Boton(texto: String, modifier: Modifier = Modifier, fondo: Color = LocalPaleta.current.superficie, tinta: Color = LocalPaleta.current.texto, puede: Boolean = true, alTocar: () -> Unit) =
    Box(modifier.alpha(if (puede) 1f else .5f).tocable(puede = puede, alTocar = alTocar).clip(CONTROL).background(fondo).heightIn(min = 44.dp).padding(horizontal = 16.dp), Alignment.Center) { Texto(texto, tamano = 14.sp, color = tinta, peso = 600, lineas = 1) }

/** El botón grande que cierra una pantalla. */
@Composable
fun Principal(texto: String, modifier: Modifier = Modifier, puede: Boolean = true, alTocar: () -> Unit) = LocalPaleta.current.let { color ->
    Box(modifier.alpha(if (puede) 1f else .5f).tocable(puede = puede, alTocar = alTocar).clip(CONTROL).background(color.texto).heightIn(min = 54.dp).padding(horizontal = 24.dp), Alignment.Center) { Texto(texto, color = color.fondo, peso = 700) }
}
@Composable
fun Problema(texto: String, alTocar: (() -> Unit)? = null) = LocalPaleta.current.let { color -> Texto(texto, Modifier.fillMaxWidth().then(if (alTocar != null) Modifier.tocable(alTocar = alTocar) else Modifier).clip(CONTROL).background(lerp(color.tarjeta, color.mal, .14f)).padding(16.dp, 12.dp).semantics { liveRegion = LiveRegionMode.Assertive }, 14.sp) }

@Composable
fun Raya() = Box(Modifier.fillMaxWidth().height(1.dp).background(LocalPaleta.current.linea))

/** Un texto subrayado que se toca. */
@Composable
fun Enlace(texto: String, modifier: Modifier = Modifier, puede: Boolean = true, alTocar: () -> Unit) =
    BasicText(texto, modifier.alpha(if (puede) 1f else .5f).tocable(puede = puede, alTocar = alTocar).padding(vertical = 12.dp), estiloDe(14.sp, LocalPaleta.current.textoSuave).copy(textDecoration = TextDecoration.Underline))

/** Se acerca a lo de arriba y a lo de abajo, como un margen negativo. */
fun Modifier.acercar(arriba: Dp = 0.dp, abajo: Dp = 0.dp) = layout { medible, limites ->
    val p = medible.measure(limites); val a = arriba.roundToPx()
    layout(p.width, (p.height - a - abajo.roundToPx()).coerceAtLeast(0)) { p.place(0, -a) }
}
