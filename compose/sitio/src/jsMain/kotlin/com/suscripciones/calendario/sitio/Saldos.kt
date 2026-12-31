package com.suscripciones.calendario.sitio

import com.suscripciones.calendario.ui.Pista
import com.suscripciones.calendario.ui.Fallo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.ModeloPatrimonio
import com.suscripciones.calendario.pantallas.patrimonio.TAPADO
import com.suscripciones.calendario.pantallas.patrimonio.bancoDe
import com.suscripciones.calendario.pantallas.patrimonio.cuandoEs
import com.suscripciones.calendario.pantallas.patrimonio.nombreDe
import com.suscripciones.calendario.patrimonio.Cuenta
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.leerSaldo
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/* Las dos piezas de pantallas/patrimonio/Saldos.kt del móvil: al cambiar una, cambiar la otra. */

/** Arriba de Patrimonio, cuando algún saldo lleva un mes sin ponerse al día. */
@Composable
internal fun AvisoSaldos(p: ModeloPatrimonio) {
    if (!p.tocanSaldos) return
    val viejo = p.patrimonio.cuentas.minOf { it.dia }
    Div({ classes("aviso-aporte") }) {
        Div({ classes("fila") }) {
            Span({ classes("insignia", "negra") }) { Icono("banco", 20) }
            Span({ classes("linea-texto") }) {
                Span({ classes("fuerte") }) { Text("Toca actualizar tus saldos") }
                Span({ classes("suave", "menor") }) { Text("El más antiguo es ${cuandoEs(viejo, p.hoy)}") }
            }
        }
        Div({ classes("fila") }) {
            Boton("boton negro", alTocar = { p.abrir(HojaPatrimonio.Saldos) }) { Text("Actualizar saldos") }
            Boton("boton claro", alTocar = { p.aplazarSaldos() }) { Text("Ahora no") }
        }
    }
}

/** Todos los bancos seguidos, cada uno con lo que había escrito, para cambiar solo lo que haya cambiado. */
@Composable
internal fun PonerSaldos(p: ModeloPatrimonio) {
    val cuentas = p.patrimonio.cuentas.sortedByDescending { it.saldo }
    if (p.tapado) {
        Div({ classes("saldos") }) {
            for (c in cuentas) key(c.id) { RenglonDeSaldo(c, p) { Span({ classes("fuerte"); attr("role", "img"); attr("aria-label", "Importe oculto") }) { Text(TAPADO) } } }
        }
        MostrarImportes(p)
        return
    }
    // solo lo que se ha tocado: lo demás es lo que hay guardado
    var cambiados by remember { mutableStateOf(mapOf<String, String>()) }
    var probado by remember { mutableStateOf(false) }
    Pista("Cambia lo que haya cambiado: al guardar, quedan con la fecha de hoy. Si alguno no lo has mirado, déjalo vacío y se queda como estaba.")
    fun escrito(c: Cuenta) = cambiados[c.id] ?: saldoEscrito(c.saldo)
    Formu({
        probado = true
        val escritos = cuentas.associate { it.id to escrito(it) }.filterValues { it.isNotBlank() }
        val leidos = escritos.mapNotNull { (id, t) -> leerSaldo(t)?.let { id to it } }.toMap()
        if (leidos.size == escritos.size) p.ponerSaldos(leidos)
    }) {
        Div({ classes("saldos") }) {
            for (c in cuentas) key(c.id) {
                val valor = escrito(c); val mal = probado && valor.isNotBlank() && leerSaldo(valor) == null
                RenglonDeSaldo(c, p, if (mal) "Escribe el saldo, por ejemplo 1.250,30" else null) {
                    Span({ classes("saldo-caja") }) {
                        Input(InputType.Text) {
                            value(valor); placeholder("Sin cambiar"); attr("inputmode", "decimal"); attr("maxlength", "16"); attr("autocomplete", "off")
                            attr("aria-label", "Saldo de ${nombreDe(c)}${c.nombre?.let { " $it" }.orEmpty()}, en euros")
                            if (mal) attr("aria-invalid", "true")
                            onFocus { e -> e.target.asDynamic().select(); Unit }
                            onInput { cambiados = cambiados + (c.id to it.value) }
                        }
                        Span({ classes("suave") }) { Text("€") }
                    }
                }
            }
        }
        Button({ classes("boton", "negro", "guardar"); type(ButtonType.Submit) }) { Text("Guardar saldos") }
    }
}

/** Un banco y, a su lado, su saldo. */
@Composable
private fun RenglonDeSaldo(c: Cuenta, p: ModeloPatrimonio, fallo: String? = null, saldo: @Composable () -> Unit) {
    val b = bancoDe(c.banco)
    Div({ classes("saldo-fila") }) {
        InsigniaBanco(b, nombreDe(c))
        Span({ classes("renglon-texto") }) {
            Span({ classes("fuerte") }) { Text(nombreDe(c)) }
            c.nombre?.takeIf { b != null }?.let { Span({ classes("suave", "menor") }) { Text(it) } }
            Span({ classes("suave", "menor") }) { Text("Saldo ${cuandoEs(c.dia, p.hoy)}") }
        }
        saldo()
    }
    if (fallo != null) Fallo(fallo)
}
