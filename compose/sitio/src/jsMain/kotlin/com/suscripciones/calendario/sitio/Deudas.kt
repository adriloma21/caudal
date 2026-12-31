package com.suscripciones.calendario.sitio

import com.suscripciones.calendario.ui.Opciones
import com.suscripciones.calendario.ui.Pista
import com.suscripciones.calendario.ui.Fallo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.ModeloPatrimonio
import com.suscripciones.calendario.pantallas.patrimonio.cuandoEs
import com.suscripciones.calendario.pantallas.patrimonio.euros
import com.suscripciones.calendario.pantallas.patrimonio.nombreDe
import com.suscripciones.calendario.patrimonio.Deuda
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.TipoDeuda
import com.suscripciones.calendario.patrimonio.leerSaldo
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/* Como pantallas/patrimonio/Deudas.kt del móvil: al cambiar una, cambiar la otra. */

private fun dibujoDe(t: TipoDeuda) = when (t) { TipoDeuda.HIPOTECA -> "home"; TipoDeuda.PRESTAMO -> "card"; TipoDeuda.OTRA -> "moneda" }

/** Una deuda en «Lo que tengo». */
@Composable
internal fun FilaDeuda(p: ModeloPatrimonio, d: Deuda) = Boton("renglon", alTocar = { p.abrir(HojaPatrimonio.Deuda(d.id)) }) {
    Span({ classes("insignia", "negra", "chica") }) { Icono(dibujoDe(d.tipo), 18) }
    Span({ classes("renglon-texto") }) {
        Span({ classes("nombre") }) { Text(nombreDe(d)) }
        Span({ classes("suave", "menor") }) { Text(listOfNotNull(d.tipo.nombre.takeIf { d.nombre != null }, "Anotado ${cuandoEs(d.dia, p.hoy).removePrefix("de ").removePrefix("del ")}").joinToString(" · ")) }
    }
    Span({ classes("monto") }) { Text(if (d.pendiente == 0L) "Pagada" else euros(d.pendiente, p.tapado)) }
}

/** Apuntar una deuda o poner al día lo que queda. */
@Composable
internal fun HojaDeuda(p: ModeloPatrimonio, h: HojaPatrimonio.Deuda) {
    val d = p.patrimonio.deudas.find { it.id == h.id }
    if (d != null && p.tapado) {
        ImporteOculto("lo que te queda por pagar")
        MostrarImportes(p)
        return
    }
    var tipo by remember(h) { mutableStateOf(d?.tipo ?: TipoDeuda.HIPOTECA) }
    var nombre by remember(h) { mutableStateOf(d?.nombre.orEmpty()) }
    var escrito by remember(h) { mutableStateOf(d?.let { saldoEscrito(it.pendiente) }.orEmpty()) }
    var probado by remember(h) { mutableStateOf(false) }
    Formu({
        probado = true
        // se lee al momento: la pantalla puede ir un paso por detrás de lo escrito
        leerSaldo(escrito)?.let { p.ponerDeuda(d?.id, tipo, nombre, it) }
    }) {
        Opciones(TipoDeuda.entries.map { it to it.nombre }, tipo) { tipo = it }
        val pendiente = leerSaldo(escrito)
        ImporteGrande(escrito, "Lo que queda por pagar, en euros", probado && pendiente == null, { escrito = it })
        Div({ classes("suave") }) { Text("lo que te queda por pagar") }
        if (probado && pendiente == null) Fallo("Escribe la cantidad, por ejemplo 85.000")
        Campo("Nombre", nombre, "Opcional: piso, coche…") { nombre = it }
        Pista("Se resta de tu total. Vuelve a escribirlo cuando vayas pagando: lo de antes se recuerda. Cuando la termines, pon 0.")
        Button({ classes("boton", "negro", "guardar"); type(ButtonType.Submit) }) { Text(if (d == null) "Añadir" else "Guardar") }
        if (d != null) Borrable("Quitar", "Se quitará ${nombreDe(d)} también de la gráfica de antes, como si nunca la hubieras debido. Si ya la has pagado, mejor pon 0.") { p.borrar(d) }
    }
}
