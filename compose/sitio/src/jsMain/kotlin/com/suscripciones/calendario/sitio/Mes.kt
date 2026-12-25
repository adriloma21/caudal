package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.Cobro
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.cobrosDelMes
import com.suscripciones.calendario.cobros.cuandoSeCobra
import com.suscripciones.calendario.cobros.desmarcar
import com.suscripciones.calendario.cobros.diaFila
import com.suscripciones.calendario.cobros.diaLargo
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.gastoMensual
import com.suscripciones.calendario.cobros.marcar
import com.suscripciones.calendario.cobros.nombreMes
import com.suscripciones.calendario.cobros.proximoDeTodas
import com.suscripciones.calendario.cobros.semanasDe
import com.suscripciones.calendario.cobros.tandasDelMes
import com.suscripciones.calendario.cobros.topeDe
import java.time.YearMonth
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

private val DIAS = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")

/** Marca un cobro como pagado y deja a mano el deshacer. */
fun pagar(m: Modelo, v: Vista, c: Cobro) {
    val antes = c.estado
    m.cambiarSub(c.sub.id) { marcar(it, c.dia, Estado.PAGADO) }
    v.hecho = Hecho("${c.sub.nombre}: pagado") { m.cambiarSub(c.sub.id) { if (antes == Estado.FALLIDO) marcar(it, c.dia, Estado.FALLIDO) else desmarcar(it, c.dia) } }
}

fun importe(c: Cobro, m: Modelo) = if (c.estado != Estado.CADUCA) dinero(c.centimos) else if (c.dia > m.hoy) "Caduca" else if (c.dia == m.hoy) "Caduca hoy" else "Caducó"
private fun abrir(m: Modelo, c: Cobro) = m.abrir(Abierta.Detalle(c.sub.id, c.dia))
private fun clase(c: Cobro) = when (c.estado) { Estado.PAGADO -> "pagado"; Estado.FALLIDO -> "fallido"; Estado.CADUCA -> "caduca"; Estado.PENDIENTE -> "pendiente" }

@Composable
fun Mes(m: Modelo, v: Vista) {
    val subs = m.datos.subs; val mes = v.mes; val hoy = m.hoy
    val cobros = remember(subs, mes, hoy) { cobrosDelMes(subs, mes, hoy) }
    val proximo = remember(subs, hoy) { proximoDeTodas(subs, hoy) }
    Div({ classes("mes") }) {
        Section({ classes("hoja") }) {
            Div({ classes("cabecera") }) {
                H1 { Text("${nombreMes(mes).replaceFirstChar(Char::uppercase)} ${mes.year}") }
                Boton("boton cuadrado", "Mes anterior", { v.mes = mes.plusMonths(-1) }) { Icono("volver") }
                Boton("boton cuadrado", "Mes siguiente", { v.mes = mes.plusMonths(1) }) { Icono("seguir") }
                if (mes != YearMonth.from(hoy)) Boton(alTocar = { v.mes = YearMonth.from(hoy) }) { Text("Hoy") }
                Boton("boton buscar", alTocar = { m.abrir(Abierta.Buscar) }) { Span({ classes("fila") }) { Icono("buscar", 16); Text("Buscar o añadir") }; Span({ classes("tecla") }) { Text("Ctrl K") } }
            }
            Div({ classes("semana", "nombres") }) { for (d in DIAS) Div { Span({ classes("largo") }) { Text(d) }; Span({ classes("corto") }) { Text(d.take(1)) } } }
            Div({ classes("calendario") }) {
                for (semana in semanasDe(mes)) for (dia in semana) {
                    if (YearMonth.from(dia) != mes) Div({ classes("dia", "fuera") })
                    else {
                        val suyos = cobros.filter { it.dia == dia }
                        Div({ classes("dia"); if (dia == hoy) classes("hoy"); if (suyos.size > 2) classes("varios") }) {
                            Div({ classes("numero") }) { Text("${dia.dayOfMonth}") }
                            for (c in suyos) {
                                val tono = tonoDe(c.sub.aspecto)
                                Boton("ficha-dia ${clase(c)}", "${c.sub.nombre}, ${diaLargo(c.dia)}, ${importe(c, m)}", { abrir(m, c) }) {
                                    // el color de la marca, solo en lo que aún pide algo
                                    Span({ classes("pinta"); if (c.estado == Estado.PENDIENTE || c.estado == Estado.CADUCA) style { property("background", tono.fondo); property("color", tono.tinta) } }) {
                                        Span({ classes("que") }) { Text(c.sub.nombre) }
                                        Span({ classes("cuanto") }) { Logo(c.sub.aspecto, c.sub.nombre, 13); Span { Text(importe(c, m)) } }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (subs.isEmpty()) Div({ classes("vacio") }) {
                H2 { Text("Todavía no hay nada apuntado") }
                Div({ classes("suave") }) { Text("Añade tu primera cuota y aparecerá en su día.") }
                Boton("boton negro", alTocar = { m.abrir(Abierta.Buscar) }) { Icono("mas", 18, 2.5); Text("Añadir") }
            }
        }
        Section({ classes("margen") }) {
            proximo?.let { c ->
                val tono = tonoDe(c.sub.aspecto)
                Div({ classes("proximo"); style { property("background", tono.fondo); property("color", tono.tinta) } }) {
                    Boton("proximo-que", "Ver ${c.sub.nombre}", { abrir(m, c) }) {
                        Span({ classes("fila") }) { Logo(c.sub.aspecto, c.sub.nombre, 20); Text(c.sub.nombre) }
                        Span({ classes("cifra") }) { Text(dinero(c.centimos)) }
                        Span { Text(cuandoSeCobra(c.dia, hoy)) }
                    }
                    Boton("boton pagar", alTocar = { pagar(m, v, c) }) { Span({ style { property("color", tono.fondo) } }) { Text("Ya está pagado") } }
                }
            }
            Div({ classes("tandas") }) {
                val tandas = tandasDelMes(cobros, mes, hoy)
                if (tandas.isEmpty() && subs.isNotEmpty()) Div({ classes("suave") }) { Text("Este mes no hay cobros.") }
                for (t in tandas.filter { it.cobros.first().estado != Estado.PAGADO }) Tandita(m, t.titulo, t.cobros)
                if (subs.isNotEmpty()) Div({ classes("bloque") }) {
                    Div({ classes("fila", "entre") }) { H2 { Text("Al mes") }; Boton("enlace", alTocar = { m.abrir(Abierta.Tope) }) { Text(m.datos.tope?.let { "Tope ${dinero(it)}" } ?: "Poner un tope") } }
                    Div({ classes("cifra", "media") }) { Text(dinero(gastoMensual(subs, hoy))) }
                    val tope = m.datos.tope?.let { topeDe(subs, it, hoy) }
                    if (tope != null) { Medidor(tope.lleno, tope.pasado); Div({ classes("suave", "menor") }) { Text(tope.titular) }; tope.aviso?.let { Div({ classes("menor", "mal") }) { Text(it) } } }
                    else Div({ classes("suave", "menor") }) { Text("De media, repartiendo los pagos anuales.") }
                }
                for (t in tandas.filter { it.cobros.first().estado == Estado.PAGADO }) Tandita(m, t.titulo, t.cobros)
            }
        }
    }
}

@Composable
private fun Tandita(m: Modelo, titulo: String, cobros: List<Cobro>) = Div({ classes("bloque") }) {
    H2 { Text(titulo) }
    for (c in cobros) Boton("renglon ${clase(c)}", "Ver ${c.sub.nombre}", { abrir(m, c) }) {
        Insignia(c.sub.aspecto, c.sub.nombre)
        Span({ classes("renglon-texto") }) {
            Span({ classes("nombre") }) { Text(c.sub.nombre) }
            Span({ classes("menor", "suave") }) { Text((if (c.dia == m.hoy) "Hoy" else diaFila(c.dia)) + if (c.estado == Estado.FALLIDO) ", falló" else "") }
        }
        Span({ classes("monto") }) { Text(importe(c, m)) }
    }
}
