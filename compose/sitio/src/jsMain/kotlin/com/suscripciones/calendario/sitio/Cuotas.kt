package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.cobros.Fila
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.alMes
import com.suscripciones.calendario.cobros.caducidad
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.listadoDe
import com.suscripciones.calendario.cobros.proximoCobro
import com.suscripciones.calendario.ui.simple
import java.time.LocalDate
import kotlin.math.roundToLong
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.placeholder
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

private fun siguiente(s: Suscripcion, hoy: LocalDate) = proximoCobro(s, hoy)?.dia ?: caducidad(s) ?: LocalDate.MAX

private fun ordenadas(filas: List<Fila>, v: Vista, hoy: LocalDate): List<Fila> {
    val suyas = filas.filter { (v.categoria == null || it.sub.categoria == v.categoria) && simple(v.filtro) in simple(it.sub.nombre) }
    val l = when (v.orden) {
        Orden.NOMBRE -> suyas.sortedBy { simple(it.sub.nombre) }
        Orden.PROXIMO -> suyas.sortedBy { siguiente(it.sub, hoy) }
        Orden.CATEGORIA -> suyas.sortedBy { simple(it.sub.categoria.nombre) }
        Orden.IMPORTE -> suyas.sortedBy { alMes(it.sub.tramo) }
    }
    return if (v.alReves) l.reversed() else l
}

@Composable
fun Cuotas(m: Modelo, movil: Movil, v: Vista) {
    val subs = m.datos.subs; val hoy = m.hoy
    val l = remember(subs, hoy, m.datos.tope) { listadoDe(subs, hoy, m.datos.tope) }
    Div({ classes("cuotas") }) {
        Section({ classes("hoja") }) {
            Div({ classes("cabecera") }) {
                H1 { Text("Cuotas") }
                Div({ classes("filtro") }) {
                    Icono("buscar", 16)
                    Input(InputType.Search) { value(v.filtro); placeholder("Filtrar por nombre"); attr("aria-label", "Filtrar por nombre"); onInput { v.filtro = it.value } }
                }
                if (subs.isNotEmpty()) Boton(alTocar = { m.abrir(Abierta.Estadisticas) }) { Icono("barras", 16); Text("Estadísticas") }
                if (subs.isNotEmpty()) Boton(alTocar = { m.elegirExcel(false); movil.guardarExcel() }) { Text("Exportar a Excel") }
            }
            if (subs.isEmpty()) Div({ classes("vacio") }) {
                H2 { Text("Todavía no hay nada apuntado") }
                Div({ classes("suave") }) { Text("Aquí verás todas tus cuotas en una tabla.") }
                Boton("boton negro", alTocar = { m.abrir(Abierta.Buscar) }) { Icono("mas", 18, 2.5); Text("Añadir") }
            } else {
                val categorias = subs.map { it.categoria }.distinct().sortedBy { it.ordinal }
                if (categorias.size > 1) Div({ classes("chips") }) {
                    Boton(if (v.categoria == null) "chip si" else "chip", alTocar = { v.categoria = null }) { Text("Todas") }
                    for (c in categorias) Boton(if (v.categoria == c) "chip si" else "chip", alTocar = { v.categoria = c }) { Text(c.nombre) }
                }
                Table({ classes("tabla") }) {
                    Thead { Tr {
                        Columna(v, Orden.NOMBRE, "Nombre"); Columna(v, Orden.PROXIMO, "Próximo"); Th({ classes("ancho") }) { Text("Se cobra") }
                        Columna(v, Orden.CATEGORIA, "Categoría", "ancho"); Columna(v, Orden.IMPORTE, "Al mes", "n")
                    } }
                    Tbody {
                        Grupo(m, null, ordenadas(l.activas, v, hoy))
                        Grupo(m, "Caducadas", ordenadas(l.caducadas, v, hoy))
                        Grupo(m, "En pausa o canceladas", ordenadas(l.paradas, v, hoy))
                    }
                }
                if (ordenadas(l.activas + l.caducadas + l.paradas, v, hoy).isEmpty()) Div({ classes("suave", "nada") }) { Text("Nada coincide con ese filtro.") }
            }
        }
        Section({ classes("margen") }) {
            Div({ classes("tandas") }) {
                Div({ classes("bloque") }) {
                    H2 { Text("Al mes") }
                    Div({ classes("cifra", "media") }) { Text(l.alMes) }
                    Div({ classes("suave", "menor") }) { Text("${l.alAno} al año") }
                    l.tope?.let { t -> Medidor(t.lleno, t.pasado); Div({ classes("menor", "suave") }) { Text("${t.titular}. ${t.detalle}.") }; t.aviso?.let { Div({ classes("menor", "mal") }) { Text(it) } } }
                    Boton("enlace", alTocar = { m.abrir(Abierta.Tope) }) { Text(if (m.datos.tope == null) "Poner un tope" else "Cambiar el tope") }
                }
                Div({ classes("bloque") }) { Mapa(m) }
                Prevision(subs, hoy)
                if (l.categorias.isNotEmpty()) Div({ classes("bloque") }) {
                    H2 { Text("Por categoría, al mes") }
                    for ((c, cuanto, lleno) in l.categorias) Boton(if (v.categoria == c) "barra si" else "barra", alTocar = { v.categoria = if (v.categoria == c) null else c }) {
                        Span({ classes("fila", "entre") }) { Span { Text(c.nombre) }; Span { Text(cuanto) } }
                        Span({ classes("raya"); style { property("width", "${(lleno * 100).toInt()}%") } })
                    }
                }
            }
        }
    }
}

@Composable
private fun Columna(v: Vista, orden: Orden, nombre: String, clase: String? = null) = Th({
    if (clase != null) classes(clase)
    if (v.orden == orden) attr("aria-sort", if (v.alReves) "descending" else "ascending")
}) {
    Boton("orden", alTocar = { v.ordenar(orden) }) { Text(nombre + if (v.orden != orden) "" else if (v.alReves) " ↓" else " ↑") }
}

@Composable
private fun Grupo(m: Modelo, titulo: String?, filas: List<Fila>) {
    if (filas.isEmpty()) return
    if (titulo != null) Tr({ classes("grupo") }) { Td({ attr("colspan", "5") }) { Text(titulo) } }
    val elegida = (m.pila.firstOrNull() as? Abierta.Detalle)?.id
    for (f in filas) Tr({ classes("fila-tabla"); if (f.apagada) classes("apagada"); if (f.sub.id == elegida) classes("si"); onClick { m.abrir(Abierta.Detalle(f.sub.id)) } }) {
        Td { Boton("nombre-tabla", "Ver ${f.sub.nombre}", { m.abrir(Abierta.Detalle(f.sub.id)) }) { Insignia(f.sub.aspecto, f.sub.nombre, 28); Span { Text(f.sub.nombre) } } }
        Td { Text(f.cuando) }
        Td({ classes("ancho", "suave") }) { Text((if (f.sub.tramo.divisa == null) "${f.precio} " else "") + f.detalle) }
        Td({ classes("ancho", "suave") }) { Text(f.sub.categoria.nombre) }
        Td({ classes("n") }) { Text(dinero(alMes(f.sub.tramo).roundToLong())) }
    }
}
