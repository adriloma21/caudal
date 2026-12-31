package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.comun.ApartadoDeAjustes
import com.suscripciones.calendario.comun.HojaDe
import com.suscripciones.calendario.comun.LoAbierto
import com.suscripciones.calendario.pantallas.patrimonio.tituloDe
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import kotlinx.browser.document
import kotlinx.browser.window
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.HTMLElement
import org.w3c.dom.asList

/** Lo abierto encima, de abajo arriba. */
@Composable
fun Capas(m: Modelo, movil: Movil) {
    // el modelo espera a que la hoja baje; aquí no baja nada
    if (m.cerrando) LaunchedEffect(m.pila) { m.cerrada() }
    m.pila.forEachIndexed { i, que ->
        key(i, que) {
            // lo que enseña el patrimonio no se ve con él bloqueado
            when (que) {
                is Abierta.Detalle -> SiEsta(m.datos.subs.find { it.id == que.id }, m) { sub -> Ventana(sub.nombre, "ficha", m::cerrar) { FichaDe(m, sub, que.dia) } }
                is Abierta.DePatrimonio -> SiEsta(m.patrimonio, m) { mesa ->
                    val hoja = que.hoja
                    if (m.tapada) Unit
                    else if (hoja is HojaPatrimonio.Inversion) SiEsta(mesa.patrimonio.activos.find { it.id == hoja.id }, m) { a -> Ventana(a.nombre, "ficha", m::cerrar) { FichaInversion(mesa, a) } }
                    else Dialogo(tituloDe(hoja, mesa), m) { HojaDe(hoja, mesa) }
                }
                is Abierta.DeAjustes -> Dialogo(que.titulo, m) { ApartadoDeAjustes(que, m, movil) }
                is Abierta.Comun -> if (!m.tapada || que !is Abierta.Hoja || !que.privada) Dialogo(que.titulo, m) { LoAbierto(que, m, movil) }
            }
        }
    }
}

/** Si ya no está, se cierra lo que lo enseñaba. */
@Composable
private fun <T : Any> SiEsta(que: T?, m: Modelo, contenido: @Composable (T) -> Unit) = if (que == null) LaunchedEffect(Unit) { m.cerrada() } else contenido(que)

@Composable
private fun Dialogo(titulo: String, m: Modelo, contenido: @Composable () -> Unit) = Ventana(titulo, "dialogo", m::cerrar) {
    Div({ classes("dialogo-cabeza") }) {
        H2 { Text(titulo) }
        Boton("icono-boton", "Cerrar", m::cerrar) { Icono("cerrar", 20, 2.25) }
    }
    Div({ classes("dialogo-cuerpo") }) { contenido() }
}

private const val ENFOCABLES = "button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), a[href]"

/** Una ventana en el centro. El foco entra en ella, no se sale con el tabulador y al cerrarla vuelve a donde estaba. */
@Composable
private fun Ventana(titulo: String, clase: String, alCerrar: () -> Unit, contenido: @Composable () -> Unit) {
    // se mira antes de pintarla: después, el foco ya puede estar dentro
    val antes = remember { document.activeElement as? HTMLElement }
    Div({
        classes("velo")
        // solo al pulsar fuera: soltar ahí tras seleccionar un texto no debe cerrar
        onMouseDown { if (it.target === it.currentTarget) { it.preventDefault(); alCerrar() } }
    }) {
        Div({
            classes(clase); attr("role", "dialog"); attr("aria-modal", "true"); attr("aria-label", titulo); attr("tabindex", "-1")
            onKeyDown { e ->
                if (e.key != "Tab") return@onKeyDown
                val ventana = e.currentTarget as HTMLElement
                val dentro = ventana.querySelectorAll(ENFOCABLES).asList().filterIsInstance<HTMLElement>().filter { it.offsetParent != null }
                val primero = dentro.firstOrNull() ?: return@onKeyDown
                val ahora = document.activeElement
                if (e.shiftKey && (ahora == primero || ahora == ventana)) { e.preventDefault(); dentro.last().focus() }
                else if (!e.shiftKey && ahora == dentro.last()) { e.preventDefault(); primero.focus() }
            }
            ref { ventana ->
                if (!ventana.contains(document.activeElement)) ventana.focus()
                onDispose { window.setTimeout({ antes?.takeIf { it.isConnected }?.focus() }, 0) }
            }
        }) { contenido() }
    }
}
