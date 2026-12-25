package com.suscripciones.calendario.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser

/** Lo que redondea un móvil el icono de una app. */
val ESQUINA_ICONO = RoundedCornerShape(27)

/** De «#rrggbb» o «#aarrggbb»; si no, el gris de siempre. */
internal fun colorDe(texto: String): Color {
    val cifras = texto.removePrefix("#")
    if (!texto.startsWith("#") || (cifras.length != 6 && cifras.length != 8) || cifras.any { it.digitToIntOrNull(16) == null }) return Color(0xFF2A2826)
    return Color(cifras.toLong(16) or if (cifras.length == 6) 0xFF000000 else 0L)
}

internal fun trazoDe(marca: Marca?): Path? = marca?.trazo?.let { PathParser().parsePathString(it).toPath() }
internal fun inicial(nombre: String) = nombre.trim().take(1).uppercase().ifEmpty { "?" }
