package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.Accion
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Marca
import com.suscripciones.calendario.cobros.Movimiento
import com.suscripciones.calendario.cobros.Situacion
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.anoDe
import com.suscripciones.calendario.cobros.cobrosEntre
import com.suscripciones.calendario.cobros.desmarcar
import com.suscripciones.calendario.cobros.diaPorPagar
import com.suscripciones.calendario.cobros.fichaDe
import com.suscripciones.calendario.cobros.largo
import com.suscripciones.calendario.cobros.loPagadoDe
import com.suscripciones.calendario.cobros.marcar
import com.suscripciones.calendario.cobros.proximoCobro
import com.suscripciones.calendario.cobros.situar
import com.suscripciones.calendario.web.abrirFuera
import com.suscripciones.calendario.web.copiar
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

private val ICONO_DE = mapOf(Accion.EDITAR to "editar", Accion.RENOVAR to "renovar", Accion.PAUSAR to "pausar", Accion.REACTIVAR to "reactivar", Accion.BAJA to "baja")

private fun hacer(m: Modelo, sub: Suscripcion, a: Accion) = when (a) {
    Accion.EDITAR -> m.corregir(sub)
    Accion.RENOVAR -> m.renovarla(sub)
    Accion.PAUSAR -> m.cambiarSub(sub.id) { situar(it, Situacion.PAUSADA, m.hoy) }
    Accion.REACTIVAR -> m.cambiarSub(sub.id) { situar(it, Situacion.ACTIVA, m.hoy) }
    Accion.BAJA -> m.cambiarSub(sub.id) { situar(it, Situacion.CANCELADA, m.hoy) }
}
private fun marcarlo(m: Modelo, sub: Suscripcion, mov: Movimiento, x: Marca) = m.cambiarSub(sub.id) {
    when (x) { Marca.PAGADO -> marcar(it, mov.cobro.dia, Estado.PAGADO); Marca.FALLIDO -> marcar(it, mov.cobro.dia, Estado.FALLIDO); Marca.DESHACER -> desmarcar(it, mov.cobro.dia) }
}

@Composable
fun FichaDe(m: Modelo, sub: Suscripcion, que: Abierta.Detalle) {
    val hoy = m.hoy; val dia = que.dia
    val f = remember(sub, dia, hoy) { fichaDe(sub, dia, hoy) }
    val ano = remember(sub, hoy) { anoDe(sub, hoy) }
    val p = remember(sub, hoy) { loPagadoDe(sub, hoy) }
    // el mismo cobro mientras la ficha esté abierta: si saltase al siguiente, un doble toque pagaría dos
    val porPagar = remember(sub.id, dia) { diaPorPagar(sub, dia, hoy) }
    val cobro = remember(sub, porPagar, hoy) { porPagar?.let { cobrosEntre(sub, it, it, hoy).firstOrNull() } }
    var antes by remember(sub.id, dia) { mutableStateOf<Estado?>(null) }
    val tono = tonoDe(sub.aspecto)

    Div({ classes("ficha-cabeza"); style { property("background", tono.fondo); property("color", tono.tinta) } }) {
        Div({ classes("fila", "entre") }) {
            Span({ classes("fila", "titulo-ficha") }) { Logo(sub.aspecto, sub.nombre, 22); H2 { Text(sub.nombre) } }
            Boton("icono-boton", "Cerrar", m::cerrar) { Icono("cerrar", 20, 2.25) }
        }
        Div({ classes("precio-ficha") }) { Span({ classes("cifra") }) { Text(f.precio) }; Span { Text(f.cadencia) } }
        for (linea in f.lineas) Div { Text(linea) }
        if (cobro != null) {
            val pagado = cobro.estado == Estado.PAGADO; val previo = antes; val cual = largo(cobro.dia, hoy)
            // el botón es de este cobro: se dice cuál si no es el que ya pone arriba
            if (cobro.estado == Estado.FALLIDO) Div({ classes("fuerte") }) { Text("El cobro del $cual falló") }
            else if ((!pagado || previo != null) && cobro.dia != remember(sub, hoy) { proximoCobro(sub, hoy)?.dia }) Div { Text("Cobro del $cual") }
            if (!pagado) Boton("boton pagar", alTocar = { antes = cobro.estado; m.cambiarSub(sub.id) { marcar(it, cobro.dia, Estado.PAGADO) } }) {
                Span({ style { property("color", tono.fondo) } }) { Text(if (cobro.estado == Estado.FALLIDO) "Al final se pagó" else "Ya está pagado") }
            } else if (previo != null) Boton("boton hueco", alTocar = { antes = null; m.cambiarSub(sub.id) { if (previo == Estado.FALLIDO) marcar(it, cobro.dia, Estado.FALLIDO) else desmarcar(it, cobro.dia) } }) { Text("Pagado. Deshacer") }
        }
    }
    Div({ classes("ficha-cuerpo") }) {
        // lo que ya se puede hacer arriba no se repite
        val sinRepetir = { x: Movimiento -> if (x.cobro.dia == cobro?.dia && (x.cobro.estado != Estado.PAGADO || antes != null)) x.copy(marcas = x.marcas - Marca.PAGADO - Marca.DESHACER) else x }
        MediaFicha {
            Div({ classes("acciones") }) { for (a in f.acciones) Boton("accion", alTocar = { hacer(m, sub, a) }) { Icono(ICONO_DE.getValue(a), 18, 1.75); Span { Text(a.texto) } } }
            f.elegido?.let { Div({ classes("bloque") }) { H3 { Text("Este cobro") }; Linea(m, sub, sinRepetir(it)) } }
            LaGente(m, sub)
            Div({ classes("bloque") }) {
                H3 { Text("Lo que llevas pagado") }
                p.total?.let { Div({ classes("cifra", "media") }) { Text(it) } }
                Div({ classes("suave", "menor") }) { Text(p.detalle) }
                p.ahorro?.let { Div({ classes("menor") }) { Text(it) } }
            }
            ano?.let { a ->
                Div({ classes("bloque", "el-ano") }) {
                    H3 { Text(a.titulo) }
                    Div({ classes("doce"); attr("role", "img"); attr("aria-label", a.leido) }) {
                        for (c in a.casillas) Div {
                            Div({ classes("casilla"); if (c.estado == Estado.PAGADO) style { property("background", tonoDe(sub.aspecto).fondo) }; if (c.estado == Estado.FALLIDO) classes("fallo") })
                            Span { Text(c.letra) }
                        }
                    }
                    if (a.casillas.any { it.estado == Estado.FALLIDO }) Div({ classes("suave", "menor"); attr("aria-hidden", "true") }) { Text("Con borde rojo, los que fallaron.") }
                }
            }
            if (f.nota != null || f.enlace != null) Div({ classes("bloque") }) {
                f.nota?.let { Div({ classes("suave", "menor") }) { Text(it) } }
                f.enlace?.let { (texto, web) -> Boton("boton entre", alTocar = { abrirFuera(web) }) { Span { Text(texto) }; Icono("fuera", 16) } }
            }
            if (sub.cuenta != null || sub.pago != null || sub.notas != null) Div({ classes("bloque") }) {
                H3 { Text("Tus datos") }
                sub.cuenta?.let { cuenta ->
                    var copiado by remember(cuenta) { mutableStateOf("Copiar") }
                    Div({ classes("linea") }) {
                        Span({ classes("linea-texto") }) { Span({ classes("suave", "menor") }) { Text("Cuenta") }; Span { Text(cuenta) } }
                        Boton("boton chico", alTocar = { copiar(cuenta); copiado = "Copiado" }) { Text(copiado) }
                    }
                }
                sub.pago?.let { pago ->
                    Div({ classes("linea") }) { Span({ classes("linea-texto") }) { Span({ classes("suave", "menor") }) { Text("Se paga con") }; Span { Text(pago) } } }
                }
                sub.notas?.let { Div({ classes("suave", "menor") }) { Text("Notas") }; Div({ classes("notas") }) { Text(it) } }
            }
        }
        MediaFicha {
            if (f.cobros.isNotEmpty()) Div({ classes("bloque") }) { H3 { Text(f.titulo) }; for (x in f.cobros) Linea(m, sub, sinRepetir(x)) }
            var seguro by remember(sub.id) { mutableStateOf(false) }
            if (seguro) Div({ classes("borrar"); attr("role", "alert") }) {
                Div { Text("Se borrará ${sub.nombre} con todo su historial. No se puede deshacer.") }
                Div({ classes("fila", "fin") }) {
                    Boton(alTocar = { seguro = false }) { Text("Conservar") }
                    Boton("boton peligro", alTocar = { m.cambiar { d -> d.copy(subs = d.subs.filter { it.id != sub.id }) }; m.cerrar() }) { Text("Eliminar") }
                }
            } else Boton("enlace mal centro-boton", alTocar = { seguro = true }) { Icono("borrar", 16); Text("Eliminar") }
        }
    }
}

/** Media ficha. En el ordenador van una junto a otra; en el móvil, una debajo de otra. */
@Composable
fun MediaFicha(contenido: @Composable () -> Unit) = Div({ classes("media-ficha") }) { contenido() }

@Composable
private fun Linea(m: Modelo, sub: Suscripcion, mov: Movimiento) = Div({ classes("linea") }) {
    Span({ classes("linea-texto") }) {
        Span { Text(mov.dia) }
        Span({ classes("menor"); classes(if (mov.cobro.estado == Estado.FALLIDO) "mal" else "suave") }) { Text(mov.estado) }
    }
    for (x in mov.marcas) Boton("boton chico", alTocar = { marcarlo(m, sub, mov, x) }) { Text(x.texto) }
}
