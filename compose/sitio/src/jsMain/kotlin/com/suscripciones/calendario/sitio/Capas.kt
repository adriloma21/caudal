package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.cobros.gastoMensual
import com.suscripciones.calendario.cobros.leerImporte
import com.suscripciones.calendario.cobros.notaDelTope
import com.suscripciones.calendario.cobros.topeEscrito
import com.suscripciones.calendario.comun.ContrasenaDeCopias
import com.suscripciones.calendario.comun.GuardarCopia
import com.suscripciones.calendario.comun.HojaDe
import com.suscripciones.calendario.comun.RestaurarCopia
import com.suscripciones.calendario.comun.Versiones
import com.suscripciones.calendario.pantallas.patrimonio.tituloDe
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import kotlinx.browser.document
import kotlinx.browser.window
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.onSubmit
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Span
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
            when (que) {
                is Abierta.Detalle -> {
                    val sub = m.datos.subs.find { it.id == que.id }
                    if (sub == null) LaunchedEffect(que) { m.cerrada() }
                    else Ventana(sub.nombre, "ficha", m::cerrar) { FichaDe(m, sub, que) }
                }
                Abierta.Buscar -> Dialogo("Nueva suscripción", m) { Buscador(m) }
                Abierta.Varias -> Dialogo("Varias de golpe", m) { Varias(m) }
                is Abierta.Rellenar -> Dialogo(que.titulo, m) { Rellenar(m) }
                Abierta.Tope -> Dialogo("Tope al mes", m) { Topar(m) }
                Abierta.Estadisticas -> Dialogo("Estadísticas", m) { Estadisticas(m) }
                Abierta.Repaso -> Dialogo("Repaso", m) { RepasoDeSubs(m) }
                Abierta.Pagos -> Dialogo("Tarjetas y cuentas", m) { Pagos(m) }
                is Abierta.DePatrimonio -> {
                    val p = m.patrimonio; val hoja = que.hoja
                    // sus hojas no se enseñan con Patrimonio bloqueado
                    if (p == null) LaunchedEffect(que) { m.cerrada() }
                    else if (m.tapada) Unit
                    else if (hoja is HojaPatrimonio.Inversion) {
                        val a = p.patrimonio.activos.find { it.id == hoja.id }
                        if (a == null) LaunchedEffect(que) { m.cerrada() }
                        else Ventana(a.nombre, "ficha", m::cerrar) { FichaInversion(p, a) }
                    } else Dialogo(tituloDe(hoja, p), m) { HojaDe(hoja, p) }
                }
                // las que enseñan el patrimonio tampoco se ven con él bloqueado
                Abierta.Versiones -> if (!m.tapada) Dialogo("Versiones anteriores", m) { Versiones(m) }
                Abierta.Contrasena -> Dialogo("Contraseña de la copia", m) { ContrasenaDeCopias(m) }
                Abierta.GuardarCopia -> if (!m.tapada) Dialogo("Guardar en un archivo", m) { GuardarCopia(m, movil) }
                Abierta.Restaurar -> if (!m.tapada) Dialogo("Restaurar copia", m) { RestaurarCopia(m) }
                // en la web los apartados de Ajustes están todos a la vista
                is Abierta.DeAjustes -> LaunchedEffect(que) { m.cerrada() }
                Abierta.Notas -> Dialogo("Notas de versión", m) { Notas(m.notas, m.version) }
            }
        }
    }
}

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

@Composable
private fun Topar(m: Modelo) {
    var texto by remember { mutableStateOf(topeEscrito(m.datos.ajustes.tope)) }
    var probado by remember { mutableStateOf(false) }
    // se lee al momento: la pantalla puede ir un paso por detrás de lo escrito
    fun valor() = leerImporte(texto)?.takeIf { it > 0 }
    Form(attrs = { classes("formulario"); onSubmit { it.preventDefault(); probado = true; valor()?.let(m::ponerTope) } }) {
        Div({ classes("fila", "corta") }) {
            Input(InputType.Text) { value(texto); placeholder("0,00"); attr("inputmode", "decimal"); attr("maxlength", "16"); attr("aria-label", "Tope al mes en euros"); onInput { texto = it.value }; ref { it.focus(); onDispose { } } }
            Span({ classes("suave") }) { Text("€ al mes") }
        }
        if (probado && valor() == null) Div({ classes("mal", "menor"); attr("role", "alert") }) { Text("Escribe un importe, por ejemplo 50") }
        Div({ classes("suave", "menor") }) { Text(notaDelTope(gastoMensual(m.datos.subs, m.hoy))) }
        Button({ classes("boton", "negro", "guardar"); type(ButtonType.Submit) }) { Text("Guardar tope") }
        if (m.datos.ajustes.tope != null) Boton(alTocar = { m.ponerTope(null) }) { Text("Quitar tope") }
    }
}
