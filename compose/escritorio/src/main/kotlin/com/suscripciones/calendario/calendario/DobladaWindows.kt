package com.suscripciones.calendario.calendario

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import com.suscripciones.calendario.ui.Paleta

// provisional: la hoja que se dobla, en compose/skia/src, está por llegar
internal val DOBLA = false

@Composable
internal fun HojaDoblada(foto: ImageBitmap, bloc: Bloc, ancho: Dp, color: Paleta, modifier: Modifier) = Unit
