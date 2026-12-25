package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.Hallazgo

/** `ocupa`: cuánto llena de su hueco. */
internal interface Dibujado { val dibujo: Path; val ocupa: Float }

private val DIBUJADOS = Logotipo.entries.associateWith { l ->
    object : Dibujado {
        override val dibujo: Path by lazy { PathParser().parsePathString(l.trazo).toPath() }
        override val ocupa = l.ocupa
    }
}
/** El logo como dibujo del móvil; se lee una vez. */
internal val Logotipo.dibujado: Dibujado get() = DIBUJADOS.getValue(this)
