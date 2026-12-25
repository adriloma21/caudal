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
import com.suscripciones.calendario.cobros.gastoMensual
import com.suscripciones.calendario.cobros.leerImporte
import com.suscripciones.calendario.cobros.notaDelTope
import com.suscripciones.calendario.cobros.topeEscrito
import com.suscripciones.calendario.pantallas.patrimonio.tituloDe
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.onSubmit
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** Lo abierto encima, de abajo arriba: la ficha al lado y lo demás en el centro. */
@Composable
fun Capas(m: Modelo) {
    // el modelo espera a que la hoja baje; aquí no baja nada
    if (m.cerrando) LaunchedEffect(m.pila) { m.cerrada() }
    m.pila.forEachIndexed { i, que ->
        key(i, que) {
            when (que) {
                is Abierta.Detalle -> {
                    val sub = m.datos.subs.find { it.id == que.id }
                    if (sub == null) LaunchedEffect(que) { m.cerrada() }
                    else Div({ classes("cajon"); attr("role", "dialog"); attr("aria-label", sub.nombre) }) { FichaDe(m, sub, que) }
                }
                Abierta.Buscar -> Dialogo("Nueva suscripción", m) { Buscador(m::nueva) }
                is Abierta.Rellenar -> Dialogo(que.titulo, m) { Rellenar(m) }
                Abierta.Tope -> Dialogo("Tope al mes", m) { Topar(m) }
                Abierta.Estadisticas -> Dialogo("Estadísticas", m) { Estadisticas(m) }
                is Abierta.DePatrimonio -> {
                    val p = m.patrimonio; val hoja = que.hoja
                    // sus hojas no se enseñan con Patrimonio bloqueado
                    if (p == null) LaunchedEffect(que) { m.cerrada() }
                    else if (m.tapada) Unit
                    else if (hoja is HojaPatrimonio.Inversion) {
                        val a = p.patrimonio.activos.find { it.id == hoja.id }
                        if (a == null) LaunchedEffect(que) { m.cerrada() }
                        else Div({ classes("cajon"); attr("role", "dialog"); attr("aria-label", a.nombre) }) { FichaInversion(p, a) }
                    } else Dialogo(tituloDe(hoja, p), m) { HojaDe(p, hoja) }
                }
                Abierta.Versiones -> Dialogo("Versiones anteriores", m) { VersionesDeSuscripciones(m) }
                Abierta.Contrasena -> Dialogo("Contraseña de las copias", m) { ContrasenaDeSuscripciones(m) }
                Abierta.Notas -> Dialogo("Notas de versión", m) { Notas(m.notas, m.version) }
            }
        }
    }
}

@Composable
private fun Dialogo(titulo: String, m: Modelo, contenido: @Composable () -> Unit) = Div({
    classes("velo")
    // solo al pulsar fuera: soltar ahí tras seleccionar un texto no debe cerrar
    onMouseDown { if (it.target === it.currentTarget) m.cerrar() }
}) {
    Div({ classes("dialogo"); attr("role", "dialog"); attr("aria-modal", "true"); attr("aria-label", titulo) }) {
        Div({ classes("dialogo-cabeza") }) {
            H2 { Text(titulo) }
            Boton("icono-boton", "Cerrar", m::cerrar) { Icono("cerrar", 20, 2.25) }
        }
        Div({ classes("dialogo-cuerpo") }) { contenido() }
    }
}

@Composable
private fun Topar(m: Modelo) {
    var texto by remember { mutableStateOf(topeEscrito(m.datos.tope)) }
    var probado by remember { mutableStateOf(false) }
    // se lee al momento: la pantalla puede ir un paso por detrás de lo escrito
    fun valor() = leerImporte(texto)?.takeIf { it > 0 }
    Form(attrs = { classes("formulario"); onSubmit { it.preventDefault(); probado = true; valor()?.let(m::ponerTope) } }) {
        Div({ classes("fila", "corta") }) {
            Input(InputType.Text) { value(texto); placeholder("0,00"); attr("inputmode", "decimal"); attr("maxlength", "16"); attr("aria-label", "Tope al mes en euros"); onInput { texto = it.value }; ref { it.focus(); onDispose { } } }
            Span({ classes("suave") }) { Text("€ al mes") }
        }
        if (probado && valor() == null) Div({ classes("mal", "menor"); attr("role", "alert") }) { Text("Escribe un importe, por ejemplo 200") }
        Div({ classes("suave", "menor") }) { Text(notaDelTope(gastoMensual(m.datos.subs, m.hoy))) }
        Button({ classes("boton", "negro", "guardar"); type(ButtonType.Submit) }) { Text("Guardar") }
        if (m.datos.tope != null) Boton(alTocar = { m.ponerTope(null) }) { Text("Quitar el tope") }
    }
}
