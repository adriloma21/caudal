package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.ui.graphics.Color
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Hallazgo

internal val VARIADOS = NUMEROS_VARIADOS.map { Color(it) }

/** El color de una inversión, igual en los dos temas; encima, `tintaSobre`. */
fun colorDe(a: Activo): Color = Color(colorNumero(a))
internal fun colorDe(h: Hallazgo): Color = Color(colorNumero(h))
