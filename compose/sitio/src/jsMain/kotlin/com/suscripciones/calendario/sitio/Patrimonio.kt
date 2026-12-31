package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.ModeloPatrimonio
import com.suscripciones.calendario.cobros.cuando
import com.suscripciones.calendario.comun.*
import com.suscripciones.calendario.comun.AvisoSinPrecios
import com.suscripciones.calendario.comun.DondeEsta
import com.suscripciones.calendario.comun.Evolucion
import com.suscripciones.calendario.comun.LoQueTengo
import com.suscripciones.calendario.comun.PatrimonioVacio
import com.suscripciones.calendario.comun.Realce
import com.suscripciones.calendario.comun.resumenDe
import com.suscripciones.calendario.comun.totalDe
import com.suscripciones.calendario.pantallas.patrimonio.*
import com.suscripciones.calendario.patrimonio.*
import com.suscripciones.calendario.patrimonio.Apartado
import com.suscripciones.calendario.ui.*
import com.suscripciones.calendario.ui.Pista
import com.suscripciones.calendario.ui.Segmentos
import com.suscripciones.calendario.ui.Variacion
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** La página de Patrimonio. */
@Composable
fun Patrimonio(m: Modelo) {
    val p = m.patrimonio
    when {
        m.patrimonioIlegible -> Div({ classes("pronto") }) {
            H1 { Text("Patrimonio") }
            Div { Text("No se puede abrir el patrimonio guardado en este navegador.") }
            Div({ classes("suave") }) { Text("Si tenías copia en Drive, empieza de nuevo y recupérala. Lo de antes se guarda aparte.") }
            Div { Boton("boton negro", alTocar = m::empezarPatrimonio) { Text("Empezar de nuevo") } }
        }
        p == null -> Div({ classes("pronto") }) { H1 { Text("Patrimonio") }; Div({ classes("suave") }) { Text("Abriendo…") } }
        p.patrimonio.vacio -> Div({ classes("vacia-patrimonio") }) { PatrimonioVacio(m, p) }
        else -> Lleno(m, p)
    }
}

@Composable
private fun Lleno(m: Modelo, p: ModeloPatrimonio) {
    val r = resumenDe(p); val v = p.vista
    Div({ classes("patrimonio") }) {
        Section({ classes("hoja") }) {
            if (m.sinLlave) Div({ classes("suave", "menor") }) { Text("Tu $APARATO no tiene PIN ni huella, así que cualquiera que lo coja puede ver esto.") }
            // como en el móvil: el total arriba, los tres apartados y lo de cada uno. En ancho, los apartados van al lado del total
            Div({ classes("portada") }) {
                Div({ classes("cabecera") }) {
                    H1 { Text("Patrimonio") }
                    Div({ classes("cabecera-fin") }) {
                        Boton("boton cuadrado", if (p.tapado) "Mostrar los importes" else "Ocultar los importes", { p.tapar(!p.tapado) }) { Icono(if (p.tapado) "ocultar" else "ver") }
                    }
                }
                Div({ classes("cifras") }) { Cifra(r, p) }
                Div({ classes("tres-apartados") }) { Segmentos(Apartado.entries.map { it to it.nombre }, v.apartado, "Apartado") { v.apartado = it } }
            }
            when (v.apartado) {
                // en el orden del móvil; en ancho, la gráfica a un lado y el aviso y la meta al otro
                Apartado.RESUMEN -> Div({ classes("resumen") }) {
                    Div({ classes("avisos-resumen") }) { AvisoSaldos(p); AvisoAportaciones(p) }
                    Evolucion(r, p)
                    Div({ classes("bloque", "la-meta") }) { TarjetaMeta(r, p) }
                    AvisoSinPrecios(p)
                }
                Apartado.TENGO -> Div({ classes("tengo") }) { LoQueTengo(r, p) }
                Apartado.ANALIZAR -> { Div({ classes("analisis") }) { Analizar(r, p) }; DondeEsta(r, p) }
            }
        }
    }
}

/** El total, en grande, con cómo va. En ancho, los cambios se ponen al lado. */
@Composable
private fun Cifra(r: Resumen, p: ModeloPatrimonio) = totalDe(r, p).let { t ->
    Div({ classes("total") }) {
        if (t.cifra != null) Span({ classes("cifra", "enorme") }) { Text(t.cifra) }
        if (t.deudas != null || t.bancos != null) Div({ classes("desglose") }) { if (t.deudas != null) Div({ classes("fuerte") }) { Text(t.deudas) }; if (t.bancos != null) Div({ classes("suave") }) { Text(t.bancos) } }
        if (t.cambios.isNotEmpty()) Div({ classes("total-cambios") }) { t.cambios.forEachIndexed { i, c -> Div { Variacion(c.centimos, c.parte, p.tapado, c.cuando, if (i == 0) Realce.FUERTE else Realce.FLOJO) } } }
    }
    Pista(t.nota)
}
