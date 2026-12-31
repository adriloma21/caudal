package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.AlAno
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.alAno
import com.suscripciones.calendario.cobros.bajas
import com.suscripciones.calendario.cobros.coste
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.enPrueba
import com.suscripciones.calendario.cobros.fichaDe
import com.suscripciones.calendario.cobros.largo
import com.suscripciones.calendario.cobros.loPagadoDe
import com.suscripciones.calendario.cobros.porDarDeBaja
import com.suscripciones.calendario.cobros.porRepasar
import com.suscripciones.calendario.cobros.repasables
import com.suscripciones.calendario.cobros.textoFrecuencia
import com.suscripciones.calendario.cobros.textoReparto
import com.suscripciones.calendario.cobros.tocaRepaso
import com.suscripciones.calendario.web.abrirFuera
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/* Como pantallas/Repaso.kt del móvil: al cambiar una, cambiar la otra. */

/** El repaso: una pregunta por suscripción y, al acabar, lo que se ahorra con las bajas. */
@Composable
fun RepasoDeSubs(m: Modelo) = Div({ classes("repaso") }) {
    val subs = m.datos.subs; val hoy = m.hoy
    // las ya vistas en esta vuelta, contestadas o saltadas
    var vistas by remember { mutableStateOf(emptyList<String>()) }
    var otraVez by remember { mutableStateOf(false) }
    var noLaUso by remember { mutableStateOf<String?>(null) }
    val cola = (if (otraVez) repasables(subs) else porRepasar(subs, hoy)).filter { it.id !in vistas }
    val sub = cola.firstOrNull()
    fun visto(s: Suscripcion) { vistas = vistas + s.id; noLaUso = null }
    fun contestar(s: Suscripcion, usa: Boolean, baja: Boolean = false) { visto(s); m.repasar(s.id, usa, baja) }
    LaunchedEffect(sub == null) { if (sub == null && vistas.isNotEmpty()) m.acabarRepaso() }
    when {
        sub == null -> Resumen(m, vistas.isNotEmpty()) { vistas = emptyList(); otraVez = true }
        noLaUso == sub.id -> Baja(m, sub, { contestar(sub, false, true) }, { contestar(sub, false) }) { noLaUso = null }
        else -> {
            Div({ classes("suave", "menor") }) { Text("${vistas.size + 1} de ${vistas.size + cola.size}") }
            Pregunta(m, sub)
            Div({ classes("apilado") }) {
                Boton("boton negro", alTocar = { contestar(sub, true) }) { Text("Sí, la uso") }
                Boton(alTocar = { noLaUso = sub.id }) { Text("No la uso") }
                Boton("enlace centro-boton", alTocar = { visto(sub) }) { Text("No lo sé: pasar a la siguiente") }
            }
        }
    }
}

/** La suscripción por la que se pregunta, con lo que cuesta al año. */
@Composable
private fun Pregunta(m: Modelo, sub: Suscripcion) {
    val t = sub.tramo; val anual = AlAno(listOf(sub to kotlin.math.round(alAno(t)).toLong()))
    Div({ classes("pregunta"); attr("aria-live", "polite") }) {
        Div({ classes("fila") }) { Insignia(sub.aspecto, sub.nombre, 52); H2 { Text("¿Sigues usando ${sub.nombre}?") } }
        Div({ classes("cifra", "grande") }) { Text("${anual.texto} al año") }
        Div({ classes("suave") }) { Text(listOfNotNull("${coste(t)} ${textoFrecuencia(t.cada)}", t.reparto?.let { textoReparto(it, t.divisa) }).joinToString(", ")) }
        if (enPrueba(sub, m.hoy)) Div({ classes("suave", "menor") }) { Text("Está en prueba hasta el ${largo(t.ancla, m.hoy)}: si la cancelas antes, no pagas nada.") }
        else loPagadoDe(sub, m.hoy).total?.let { Div({ classes("suave", "menor") }) { Text("Llevas pagados $it.") } }
    }
}

/** «No la uso»: la baja hay que hacerla en el servicio, y aquí solo se apunta. */
@Composable
private fun Baja(m: Modelo, sub: Suscripcion, alHecha: () -> Unit, alLuego: () -> Unit, alVolver: () -> Unit) {
    Div({ classes("pregunta"); attr("aria-live", "polite") }) {
        H2 { Text("Dala de baja en ${sub.nombre}") }
        Div { Text("Caudal no puede hacerlo por ti: no se conecta con ${sub.nombre} ni con ningún servicio. La baja la haces tú en su web o con la empresa, y aquí solo se apunta.") }
        sub.cuenta?.let { Div({ classes("suave", "menor") }) { Text("La tienes con la cuenta $it.") } }
    }
    fichaDe(sub, null, m.hoy).enlace?.let { (texto, web) -> Boton("boton entre", alTocar = { abrirFuera(web) }) { Span { Text(texto) }; Icono("fuera", 16) } }
    Div({ classes("apilado") }) {
        Boton("boton negro", alTocar = alHecha) { Text("Ya la he dado de baja") }
        Boton(alTocar = alLuego) { Text("Todavía no") }
        Boton("enlace centro-boton", alTocar = alVolver) { Text("Volver a la pregunta") }
    }
}

/** Lo ahorrado con las bajas y lo que falta por dar de baja. */
@Composable
private fun Resumen(m: Modelo, recienHecho: Boolean, alRepetir: () -> Unit) {
    val subs = m.datos.subs; val hoy = m.hoy; val cada = m.datos.ajustes.repasoCada
    val hechas = bajas(subs); val pendientes = porDarDeBaja(subs)
    val proximo = tocaRepaso(subs, cada, m.datos.repasoDesde, m.datos.repasoAplazado)
    if (recienHecho) H2({ attr("aria-live", "polite") }) { Text("Repaso hecho") }
    if (hechas.subs.isEmpty()) Div({ classes("suave") }) { Text("Todavía no has dado ninguna de baja. Cuando lo hagas, aquí verás cuánto te ahorras.") }
    else Div({ classes("ahorro") }) {
        Div({ classes("suave", "menor") }) { Text("Con ${if (hechas.subs.size == 1) "la que diste" else "las ${hechas.subs.size} que diste"} de baja te ahorras") }
        Div({ classes("cifra", "media") }) { Text("${hechas.texto} al año") }
    }
    if (pendientes.subs.isNotEmpty()) Div {
        H3 { Text("Te faltan por dar de baja") }
        Div({ classes("suave", "menor") }) { Text("Se siguen cobrando. Si las das de baja, te ahorras ${pendientes.texto} al año.") }
        for ((s, n) in pendientes.subs) RenglonDeSub(s, "Dijiste que no la usas", dinero(n), "al año") { m.encima(Abierta.Detalle(s.id)) }
    }
    if (hechas.subs.isNotEmpty()) Div {
        H3 { Text("Dadas de baja") }
        for ((s, n) in hechas.subs) RenglonDeSub(s, s.pausas.lastOrNull { it.hasta == null }?.let { "Desde el ${largo(it.desde, hoy)}" }, dinero(n), "al año") { m.encima(Abierta.Detalle(s.id)) }
    }
    if (cada == 0) Div({ classes("suave", "menor") }) { Text("No se te pregunta solo. Puedes repasarlas desde Cuotas cuando quieras.") }
    else if (proximo != null && proximo > hoy) Div({ classes("suave", "menor") }) { Text("Se te volverá a preguntar hacia el ${largo(proximo, hoy)}. Se cambia en Ajustes, en Avisos.") }
    if (repasables(subs).isNotEmpty()) Div { Boton(alTocar = alRepetir) { Text("Repasarlas otra vez") } }
}

/** Arriba de Cuotas, cuando toca. */
@Composable
fun AvisoRepaso(m: Modelo) {
    val n = porRepasar(m.datos.subs, m.hoy).size
    Div({ classes("aviso-aporte") }) {
        Div({ classes("linea-texto") }) {
            Span({ classes("fuerte") }) { Text("Toca repasar tus suscripciones") }
            Span({ classes("suave", "menor") }) { Text(if (n == 1) "¿Sigues usando la que tienes?" else "¿Sigues usando las $n? Es una pregunta por cada una.") }
        }
        Div({ classes("fila") }) {
            Boton("boton negro", alTocar = { m.abrir(Abierta.Repaso) }) { Text("Repasar") }
            Boton("boton claro", alTocar = m::aplazarRepaso) { Text("Ahora no") }
        }
    }
}
