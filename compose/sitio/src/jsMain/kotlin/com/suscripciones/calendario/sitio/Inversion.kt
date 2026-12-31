package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.ModeloPatrimonio
import com.suscripciones.calendario.comun.*
import com.suscripciones.calendario.comun.AltoGrafica
import com.suscripciones.calendario.comun.GraficaInversiones
import com.suscripciones.calendario.comun.Realce
import com.suscripciones.calendario.pantallas.patrimonio.*
import com.suscripciones.calendario.patrimonio.*
import com.suscripciones.calendario.ui.*
import com.suscripciones.calendario.ui.Acciones
import com.suscripciones.calendario.ui.Hito
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** La ficha de una inversión. */
@Composable
fun FichaInversion(p: ModeloPatrimonio, a: Activo) {
    val pos = posicionDe(a, p)
    Cabeza(p, pos)
    Div({ classes("ficha-cuerpo") }) {
        MediaFicha {
            Hito("inversion") { Acciones(accionesDe(pos, p)) }
            if (!pos.cerrada) {
                var plazo by remember(a.id) { mutableStateOf(Plazo.ANO) }
                val dias = remember(a, p.mercado, p.cambios, p.hoy, plazo) { evolucion(Patrimonio(listOf(a)), p.mercado, p.cambios, p.hoy, plazo, a.id) }
                val cambio = remember(a, dias, plazo) { cambioEnPlazo(Patrimonio(listOf(a)), p.mercado, p.cambios, p.hoy, plazo, dias) }
                Seccion("Evolución") { GraficaInversiones(dias, plazo, p.tapado, cambio, AltoGrafica.HOJA) { plazo = it } }
            }
            ComoVa(pos, p)
        }
        MediaFicha { LoApuntado(pos, p) }
    }
}

@Composable
private fun Cabeza(p: ModeloPatrimonio, pos: Posicion) {
    val logo = emblemaDe(pos.activo); val tono = tonoDe(logo); val portada = portadaDe(pos, p)
    Div({ classes("ficha-cabeza"); style { property("background", tono.fondo); property("color", tono.tinta) } }) {
        Div({ classes("fila", "entre") }) {
            Span({ classes("fila", "titulo-ficha") }) { Sello(logo, 38); H2 { Text(pos.activo.nombre) } }
            Boton("icono-boton", "Cerrar", p::cerrar) { Icono("cerrar", 20, 2.25) }
        }
        Div({ classes("precio-ficha") }) { Span({ classes("cifra") }) { Text(portada.grande) } }
        Div({ classes("portada-nota") }) {
            if (portada.nota != null) Text(portada.nota)
            else {
                Div { Variacion(pos.gananciaConDividendos, pos.rentabilidadConDividendos, p.tapado, "en total") }
                pos.hoy?.let { Div { Variacion(it, parteDeHoy(pos.valor ?: 0, it), p.tapado, if (pos.precio?.dia == p.hoy) "hoy" else "el último día", Realce.FLOJO) } }
            }
        }
    }
}
