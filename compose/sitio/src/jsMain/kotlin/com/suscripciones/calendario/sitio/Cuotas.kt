package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.Fila
import com.suscripciones.calendario.cobros.Listado
import com.suscripciones.calendario.cobros.Tope
import com.suscripciones.calendario.cobros.bajas
import com.suscripciones.calendario.cobros.repasables
import com.suscripciones.calendario.cobros.listadoDe
import com.suscripciones.calendario.ui.simple
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Table
import org.jetbrains.compose.web.dom.Tbody
import org.jetbrains.compose.web.dom.Td
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Th
import org.jetbrains.compose.web.dom.Thead
import org.jetbrains.compose.web.dom.Tr

/* Lo mismo que la pestaña del móvil (pantallas/Lista.kt), con sus nombres; la lista a la izquierda y las cifras a la derecha. */

/** Con menos, se ven de un vistazo y el buscador estorbaría. */
private const val CON_BUSCADOR = 8

/** Las que llevan en el nombre todo lo escrito, en cualquier orden y sin mirar tildes ni mayúsculas. */
private fun filtrar(filas: List<Fila>, texto: String): List<Fila> {
    val palabras = simple(texto).split(" ")
    return filas.filter { f -> simple(f.sub.nombre).let { nombre -> palabras.all { it in nombre } } }
}

@Composable
fun Cuotas(m: Modelo, v: Vista) {
    val subs = m.datos.subs; val hoy = m.hoy
    val l = remember(subs, hoy, m.datos.ajustes.tope) { listadoDe(subs, hoy, m.datos.ajustes.tope) }
    val busca = if (subs.size >= CON_BUSCADOR && v.filtro.isNotBlank()) v.filtro else ""
    val grupos = listOf("Por fecha de cobro" to l.activas, "Caducadas" to l.caducadas, "En pausa o canceladas" to l.paradas)
        .map { (titulo, filas) -> titulo to if (busca.isEmpty()) filas else filtrar(filas, busca) }.filter { it.second.isNotEmpty() }
    Div({ classes("cuotas"); if (busca.isNotEmpty()) classes("buscando") }) {
        Section({ classes("hoja") }) {
            Div({ classes("cabecera") }) {
                H1 { Text("Cuotas") }
                if (subs.size >= CON_BUSCADOR) Div({ classes("filtro") }) {
                    Icono("buscar", 16)
                    Input(InputType.Search) { value(v.filtro); placeholder("Busca una suscripción"); attr("aria-label", "Busca una suscripción"); onInput { v.filtro = it.value } }
                }
            }
            if (subs.isEmpty()) Div({ classes("vacio") }) {
                Div({ classes("suave") }) { Text("Todavía no hay ninguna. Pulsa + para añadir la primera.") }
                if (!m.ejemplo) VerUnEjemplo(m)
            }
            else if (grupos.isEmpty()) Div({ classes("suave", "nada"); attr("role", "status") }) { Text("No tienes ninguna con ese nombre.") }
            else Table({ classes("tabla", "tabla-cuotas") }) {
                Thead { Tr { Th { Text("Nombre") }; Th { Text("Cobro") }; Th({ classes("ancho") }) { Text("Se cobra") }; Th({ classes("n") }) { Text("Importe") } } }
                Tbody { for ((titulo, filas) in grupos) Grupo(m, titulo, filas) }
            }
        }
        if (subs.isNotEmpty()) Section({ classes("margen") }) { Resumen(m, l) }
    }
}

@Composable
private fun Resumen(m: Modelo, l: Listado) = Div({ classes("tandas") }) {
    val hayActivas = l.activas.isNotEmpty()
    if (hayActivas) {
        Div({ classes("bloque", "al-mes") }) {
            H2({ classes("cifra", "media") }) { Text("${l.alMes} al mes") }
            Div({ classes("suave") }) { Text("${l.alAno} al año") }
        }
        if (m.tocaRepaso) Div({ classes("bloque", "en-aviso-repaso") }) { AvisoRepaso(m) }
        Div({ classes("bloque", "en-mapa") }) { Mapa(m) }
        Div({ classes("bloque", "en-tope") }) {
            val t = l.tope
            if (t != null) Limite(t) { m.abrir(Abierta.Tope) }
            else Boton("enlace", alTocar = { m.abrir(Abierta.Tope) }) { Text("Poner un tope al mes") }
        }
    }
    Div({ classes("bloque", "en-estadisticas") }) { Entrada("barras", "Estadísticas", "Lo que has pagado cada mes") { m.abrir(Abierta.Estadisticas) } }
    val hechas = bajas(m.datos.subs)
    if (hechas.subs.isNotEmpty() || repasables(m.datos.subs).isNotEmpty()) Div({ classes("bloque", "en-repaso") }) {
        Entrada("actualizar", "Repaso", if (hechas.subs.isEmpty()) "¿Las sigues usando todas?" else "Con las bajas te ahorras ${hechas.texto} al año") { m.abrir(Abierta.Repaso) }
    }
    if (hayActivas) Div({ classes("bloque", "en-pagos") }) { Entrada("card", "Tarjetas y cuentas", "Lo que sale de cada una en 30 días") { m.abrir(Abierta.Pagos) } }
    if (hayActivas) Prevision(m.datos.subs, m.hoy)
    if (l.categorias.isNotEmpty()) Div({ classes("bloque", "en-categorias") }) {
        H2 { Text("Al mes, por categoría") }
        for ((c, cuanto, lleno) in l.categorias) Div({ classes("barra") }) {
            Span({ classes("fila", "entre") }) { Span { Text(c.nombre) }; Span { Text(cuanto) } }
            Span({ classes("raya"); style { property("width", "${(lleno * 100).toInt()}%") } })
        }
    }
}

/** Lo que se abre desde las cifras. */
@Composable
private fun Entrada(icono: String, titulo: String, detalle: String, alTocar: () -> Unit) = Boton("plegable", alTocar = alTocar) {
    Icono(icono, 22)
    Span({ classes("linea-texto") }) { Span({ classes("fuerte") }) { Text(titulo) }; Span({ classes("suave", "menor") }) { Text(detalle) } }
    Icono("seguir", 16)
}

/** Cuánto queda hasta el tope. Se cambia tocándolo. */
@Composable
private fun Limite(t: Tope, alTocar: () -> Unit) = Button({
    classes("limite"); type(ButtonType.Button); attr("title", "Cambiar el tope"); onClick { alTocar() }
}) {
    Span({ classes("fila", "entre") }) { Span({ classes("fuerte"); if (t.pasado) classes("mal") }) { Text(t.titular) }; Span({ classes("suave", "menor") }) { Text(t.detalle) } }
    Medidor(t.lleno, t.pasado)
    t.aviso?.let { Span({ classes("suave", "menor") }) { Text(it) } }
}

@Composable
private fun Grupo(m: Modelo, titulo: String, filas: List<Fila>) {
    Tr({ classes("grupo") }) { Td({ attr("colspan", "4") }) { Text(titulo) } }
    val elegida = (m.pila.firstOrNull() as? Abierta.Detalle)?.id
    for (f in filas) Tr({ classes("fila-tabla"); if (f.apagada) classes("apagada"); if (f.sub.id == elegida) classes("si"); onClick { m.abrir(Abierta.Detalle(f.sub.id)) } }) {
        Td { Boton("nombre-tabla", "Ver ${f.sub.nombre}", { m.abrir(Abierta.Detalle(f.sub.id)) }) { Insignia(f.sub.aspecto, f.sub.nombre, 28); Span { Text(f.sub.nombre) } } }
        Td { Text(f.cuando) }
        Td({ classes("ancho", "suave") }) { Text(f.detalle) }
        Td({ classes("n") }) { Text(f.precio); Span({ classes("estrecho", "suave") }) { Text(f.detalle) } }
    }
}
