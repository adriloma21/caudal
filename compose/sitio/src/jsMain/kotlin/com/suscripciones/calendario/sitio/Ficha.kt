package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.comun.ComoVa
import com.suscripciones.calendario.comun.SusCobros
import com.suscripciones.calendario.comun.cabeceraDe
import java.time.LocalDate
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

@Composable
fun FichaDe(m: Modelo, sub: Suscripcion, dia: LocalDate?) {
    val c = cabeceraDe(m, sub, dia); val f = c.ficha; val tono = tonoDe(sub.aspecto)
    Div({ classes("ficha-cabeza"); style { property("background", tono.fondo); property("color", tono.tinta) } }) {
        Div({ classes("fila", "entre") }) {
            Span({ classes("fila", "titulo-ficha") }) { Logo(sub.aspecto, sub.nombre, 22); H2 { Text(sub.nombre) } }
            Boton("icono-boton", "Cerrar", m::cerrar) { Icono("cerrar", 20, 2.25) }
        }
        Div({ classes("precio-ficha") }) { Span({ classes("cifra") }) { Text(f.precio) }; Span { Text(f.cadencia) } }
        for (linea in f.lineas) Div { Text(linea) }
        c.aviso?.let { Div({ if (c.fallo) classes("fuerte") }) { Text(it) } }
        c.pagar?.let { Boton(if (it.fuerte) "boton pagar" else "boton hueco", alTocar = it.alTocar) { Span({ if (it.fuerte) style { property("color", tono.fondo) } }) { Text(it.texto) } } }
    }
    Div({ classes("ficha-cuerpo") }) {
        MediaFicha { ComoVa(m, sub, c) }
        MediaFicha { SusCobros(m, sub, c) }
    }
}

/** Media ficha. En el ordenador van una junto a otra; en el móvil, una debajo de otra. */
@Composable
fun MediaFicha(contenido: @Composable () -> Unit) = Div({ classes("media-ficha") }) { contenido() }
