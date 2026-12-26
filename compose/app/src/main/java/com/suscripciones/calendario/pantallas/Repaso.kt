package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.Enlace
import com.suscripciones.calendario.ui.Ficha
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.hito
import com.suscripciones.calendario.ui.salida
import com.suscripciones.calendario.ui.sistema
import com.suscripciones.calendario.ui.tocable
import java.time.LocalDate

/**
 * El repaso: una pregunta por suscripción y, al acabar, lo que se ahorra con las bajas.
 * `cada`: meses entre repasos, 0 si no se pregunta solo. `proximo`: cuándo se volverá a preguntar, si se sabe.
 */
@Composable
fun RepasoDeSubs(
    subs: List<Suscripcion>, hoy: LocalDate, cada: Int, proximo: LocalDate?,
    alContestar: (id: String, usa: Boolean, baja: Boolean) -> Unit, alAcabar: () -> Unit, alAbrir: (Suscripcion) -> Unit,
) = Column(Modifier.fillMaxWidth().hito("repaso"), Arrangement.spacedBy(20.dp)) {
    // las ya vistas en esta vuelta, contestadas o saltadas
    var vistas by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var otraVez by rememberSaveable { mutableStateOf(false) }
    var noLaUso by rememberSaveable { mutableStateOf<String?>(null) }
    val cola = (if (otraVez) repasables(subs) else porRepasar(subs, hoy)).filter { it.id !in vistas }
    val sub = cola.firstOrNull()
    fun visto(s: Suscripcion) { vistas = vistas + s.id; noLaUso = null }
    fun contestar(s: Suscripcion, usa: Boolean, baja: Boolean = false) { visto(s); alContestar(s.id, usa, baja) }
    LaunchedEffect(sub == null) { if (sub == null && vistas.isNotEmpty()) alAcabar() }
    when {
        sub == null -> Resumen(subs, hoy, cada, proximo, vistas.isNotEmpty(), alAbrir) { vistas = emptyList(); otraVez = true }
        noLaUso == sub.id -> Baja(sub, hoy, { contestar(sub, false, true) }, { contestar(sub, false) }) { noLaUso = null }
        else -> {
            Suave("${vistas.size + 1} de ${vistas.size + cola.size}", tamano = 14.sp, cifras = true)
            Pregunta(sub, hoy)
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                Principal("Sí, la uso", Modifier.fillMaxWidth()) { contestar(sub, true) }
                Boton("No la uso", Modifier.fillMaxWidth()) { noLaUso = sub.id }
                Enlace("No lo sé: pasar a la siguiente") { visto(sub) }
            }
        }
    }
}

/** La suscripción por la que se pregunta, con lo que cuesta al año. */
@Composable
private fun Pregunta(sub: Suscripcion, hoy: LocalDate) {
    val t = sub.tramo; val anual = AlAno(listOf(sub to Math.round(alAno(t))))
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Ficha(sub, 52.dp, salida())
            Texto("¿Sigues usando ${sub.nombre}?", Modifier.weight(1f).semantics { heading() }, 22.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
        }
        BasicText("${anual.texto} al año", Modifier.fillMaxWidth().padding(top = 8.dp), estiloDe(40.sp, peso = 700, familia = Ancha, cifras = true, alto = 1.15f, juntar = -.03f), maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(20.sp, 40.sp, 1.sp))
        Suave(listOfNotNull("${coste(t)} ${textoFrecuencia(t.cada)}", t.reparto?.let { textoReparto(it, t.divisa) }).joinToString(", "), tamano = 16.sp, cifras = true)
        if (enPrueba(sub, hoy)) Suave("Está en prueba hasta el ${largo(t.ancla, hoy)}: si la cancelas antes, no pagas nada.", tamano = 14.sp)
        else loPagadoDe(sub, hoy).total?.let { Suave("Llevas pagados $it.", tamano = 14.sp, cifras = true) }
    }
}

/** «No la uso»: la baja hay que hacerla en el servicio, y aquí solo se apunta. */
@Composable
private fun Baja(sub: Suscripcion, hoy: LocalDate, alHecha: () -> Unit, alLuego: () -> Unit, alVolver: () -> Unit) {
    val color = LocalPaleta.current; val sistema = sistema()
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(8.dp)) {
        Texto("Dala de baja en ${sub.nombre}", Modifier.semantics { heading() }, 22.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
        Texto("Caudal no puede hacerlo por ti: no se conecta con ${sub.nombre} ni con ningún servicio. La baja la haces tú en su web o con la empresa, y aquí solo se apunta.", tamano = 16.sp)
        sub.cuenta?.let { Suave("La tienes con la cuenta $it.", tamano = 14.sp) }
    }
    fichaDe(sub, null, hoy).enlace?.let { (texto, web) ->
        Row(Modifier.fillMaxWidth().tocable { sistema.abrirWeb(web) }.clip(RoundedCornerShape(14.dp)).background(color.superficie).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Texto(texto, Modifier.weight(1f), 15.sp, peso = 600); Icono("fuera", color.textoSuave, lado = 18.dp)
        }
    }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        Principal("Ya la he dado de baja", Modifier.fillMaxWidth(), alTocar = alHecha)
        Boton("Todavía no", Modifier.fillMaxWidth(), alTocar = alLuego)
        Enlace("Volver a la pregunta", alTocar = alVolver)
    }
}

/** Lo ahorrado con las bajas y lo que falta por dar de baja. */
@Composable
private fun Resumen(subs: List<Suscripcion>, hoy: LocalDate, cada: Int, proximo: LocalDate?, recienHecho: Boolean, alAbrir: (Suscripcion) -> Unit, alRepetir: () -> Unit) {
    val color = LocalPaleta.current; val hechas = bajas(subs); val pendientes = porDarDeBaja(subs)
    if (recienHecho) Texto("Repaso hecho", Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite }, 22.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
    if (hechas.subs.isEmpty()) Suave("Todavía no has dado ninguna de baja. Cuando lo hagas, aquí verás cuánto te ahorras.", tamano = 16.sp)
    else Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(color.superficie).padding(16.dp).semantics(mergeDescendants = true) { }) {
        Suave("Con ${if (hechas.subs.size == 1) "la que diste" else "las ${hechas.subs.size} que diste"} de baja te ahorras", tamano = 14.sp)
        BasicText("${hechas.texto} al año", Modifier.fillMaxWidth(), estiloDe(34.sp, peso = 700, familia = Ancha, cifras = true, alto = 1.2f, juntar = -.03f), maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(18.sp, 34.sp, 1.sp))
    }
    if (pendientes.subs.isNotEmpty()) Column {
        Titulo("Te faltan por dar de baja")
        Suave("Se siguen cobrando. Si las das de baja, te ahorras ${pendientes.texto} al año.", Modifier.padding(top = 4.dp, bottom = 4.dp), 14.sp)
        for ((s, n) in pendientes.subs) FilaDe(s, listOf("Dijiste que no la usas"), dinero(n), "al año") { alAbrir(s) }
    }
    if (hechas.subs.isNotEmpty()) Column {
        Titulo("Dadas de baja", Modifier.padding(bottom = 4.dp))
        for ((s, n) in hechas.subs) FilaDe(s, listOfNotNull(s.pausas.lastOrNull { it.hasta == null }?.let { "Desde el ${largo(it.desde, hoy)}" }), dinero(n), "al año") { alAbrir(s) }
    }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        if (cada == 0) Suave("No se te pregunta solo. Puedes repasarlas desde Cuotas cuando quieras.", tamano = 14.sp)
        else if (proximo != null && proximo > hoy) Suave("Se te volverá a preguntar hacia el ${largo(proximo, hoy)}. Se cambia en Ajustes, en Avisos.", tamano = 14.sp)
        if (repasables(subs).isNotEmpty()) Boton("Repasarlas otra vez", alTocar = alRepetir)
    }
}

/** Arriba de Cuotas, cuando toca. */
@Composable
fun AvisoRepaso(subs: List<Suscripcion>, hoy: LocalDate, alRepasar: () -> Unit, alAplazar: () -> Unit) {
    val color = LocalPaleta.current; val n = porRepasar(subs, hoy).size
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(color.superficie).padding(14.dp), Arrangement.spacedBy(10.dp)) {
        Column(Modifier.semantics(mergeDescendants = true) { }) {
            Texto("Toca repasar tus suscripciones", peso = 600, alto = 1.3f)
            Suave(if (n == 1) "¿Sigues usando la que tienes?" else "¿Sigues usando las $n? Es una pregunta por cada una.", tamano = 14.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Boton("Repasar", fondo = color.marcador, tinta = color.sobreMarcador, alTocar = alRepasar)
            Boton("Ahora no", fondo = color.tarjeta, alTocar = alAplazar)
        }
    }
}

/** La entrada fija en Cuotas, con lo que ya se ahorra. */
@Composable
internal fun EntradaRepaso(subs: List<Suscripcion>, alTocar: () -> Unit) {
    val hechas = bajas(subs)
    if (hechas.subs.isEmpty() && repasables(subs).isEmpty()) return
    val color = LocalPaleta.current
    Row(Modifier.fillMaxWidth().tocable(alTocar = alTocar).padding(vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Icono("actualizar", color.texto, lado = 24.dp)
        Column(Modifier.weight(1f)) {
            Texto("Repaso", peso = 600, alto = 1.3f)
            Suave(if (hechas.subs.isEmpty()) "¿Las sigues usando todas?" else "Con las bajas te ahorras ${hechas.texto} al año", tamano = 14.sp, cifras = true)
        }
        Icono("seguir", color.textoSuave)
    }
}
