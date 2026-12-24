package com.suscripciones.calendario.ui

import androidx.compose.animation.core.Easing

/** Para lo que crece hasta llenar la pantalla: arranca y frena suave, y el recorrido se llega a ver. */
val CRECE = ritmo(.4f, 0f, .2f, 1f)

/**
 * La cubic-bezier de CSS. No se usa CubicBezierEasing porque lanza una excepción («has no solution at 0.99999994»)
 * con algunas curvas justo antes del final, y cierra la app. Buscar por mitades siempre encuentra un valor.
 */
fun ritmo(x1: Float, y1: Float, x2: Float, y2: Float) = Easing { avance ->
    fun punto(a: Float, b: Float, t: Float) = 3 * (1 - t) * (1 - t) * t * a + 3 * (1 - t) * t * t * b + t * t * t
    if (avance <= 0f) 0f else if (avance >= 1f) 1f else {
        var bajo = 0f; var alto = 1f
        repeat(24) { val t = (bajo + alto) / 2; if (punto(x1, x2, t) < avance) bajo = t else alto = t }
        punto(y1, y2, (bajo + alto) / 2)
    }
}
