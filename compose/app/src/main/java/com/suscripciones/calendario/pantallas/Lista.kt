package com.suscripciones.calendario.pantallas

import com.suscripciones.calendario.cobros.CON_BUSCADOR
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Fila
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.Tope
import com.suscripciones.calendario.cobros.altoDelMapa
import com.suscripciones.calendario.cobros.conLetras
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.gastosAlMes
import com.suscripciones.calendario.cobros.listadoDe
import com.suscripciones.calendario.cobros.repartir
import com.suscripciones.calendario.ui.hito
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.Enlace
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Logo
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.salida
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.vivo
import java.time.LocalDate

@Composable
fun Lista(subs: List<Suscripcion>, hoy: LocalDate, tope: Long?, alAbrir: (Suscripcion) -> Unit, alTope: () -> Unit, alEstadisticas: () -> Unit, alPagos: () -> Unit, alEjemplo: (() -> Unit)? = null, alRepasar: () -> Unit = {}, alAplazarRepaso: (() -> Unit)? = null) {
    val l = remember(subs, hoy, tope) { listadoDe(subs, hoy, tope) }; val gastos = remember(subs, hoy) { gastosAlMes(subs, hoy) }
    if (l.activas.isEmpty()) Texto("Suscripciones", Modifier.semantics { heading() }, 30.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
    if (subs.isEmpty()) {
        Suave("Todavía no hay ninguna. Pulsa + para añadir la primera.", tamano = 16.sp)
        if (alEjemplo != null) Boton("Ver un ejemplo", alTocar = alEjemplo)
        return
    }
    if (l.activas.isNotEmpty()) Column(Modifier.hito("cuotas").semantics(mergeDescendants = true) { heading() }) {
        BasicText("${l.alMes} al mes", Modifier.fillMaxWidth(), estiloDe(34.sp, peso = 700, familia = Ancha, cifras = true, alto = 1.2f, juntar = -.03f), maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(18.sp, 34.sp, 1.sp))
        Suave("${l.alAno} al año", tamano = 16.sp, cifras = true)
    }
    // solo llega cuando toca el repaso
    if (alAplazarRepaso != null) AvisoRepaso(subs, hoy, alRepasar, alAplazarRepaso)
    val busca = rememberSaveable { mutableStateOf("") }
    if (subs.size >= CON_BUSCADOR) {
        CampoBuscar(busca)
        if (busca.value.isNotBlank()) return Hallazgos(l, busca.value, alAbrir)
    }
    if (l.activas.isNotEmpty()) {
        if (gastos.isNotEmpty()) Mapa(gastos, alAbrir)
        Column(Modifier.hito("cuotas-mas"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (l.tope != null) Limite(l.tope, alTope) else Enlace("Poner un tope al mes", alTocar = alTope)
            Estadisticas(alEstadisticas)
            EntradaRepaso(subs, alRepasar)
            Acceso("card", "Tarjetas y cuentas", "Lo que sale de cada una en 30 días", alPagos)
            PrevisionDelAno(subs, hoy)
        }
        Grupo("Por fecha de cobro", l.activas, alAbrir)
    } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { Estadisticas(alEstadisticas); EntradaRepaso(subs, alRepasar) }
    if (l.caducadas.isNotEmpty()) Grupo("Caducadas", l.caducadas, alAbrir)
    if (l.paradas.isNotEmpty()) Grupo("En pausa o canceladas", l.paradas, alAbrir)
    if (l.categorias.isNotEmpty()) Column { Titulo("Al mes, por categoría", Modifier.padding(bottom = 8.dp)); Desglose(l.categorias) }
}

private const val HUECO = 4f
/** En qué se va el dinero cada mes: cada suscripción ocupa según lo que cuesta. */
@Composable
private fun Mapa(gastos: List<Pair<Suscripcion, Double>>, alAbrir: (Suscripcion) -> Unit) {
    val color = LocalPaleta.current; val alto = altoDelMapa(gastos.size); val densidad = LocalDensity.current; val letra = densidad.fontScale; val medidor = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth().height(alto.dp).hito("cuotas-mapa")) {
        val ancho = maxWidth.value
        val parcelas = remember(gastos, ancho, letra) { repartir(gastos.map { it.second }, ancho + HUECO, alto + HUECO, letra) }; val escritas = conLetras(parcelas, letra)
        // el importe en grande, solo mientras quepa en todas las que valen más
        val grandes = parcelas.takeWhile { it.alto - HUECO >= 110 * letra }.size
        for (p in parcelas) {
            val (sub, centimos) = gastos[p.i]; val fondo = color.vivo(sub.aspecto); val tinta = tintaSobre(fondo); val importe = dinero(Math.round(centimos))
            val w = p.ancho - HUECO; val h = p.alto - HUECO; val escrito = p.i < escritas
            val salida = salida()
            // un nombre que no cabe en una línea ocupa dos, si la casilla da para ello y ninguna palabra quedaría partida
            val estilo = estiloDe(14.sp, tinta, 600, alto = 1.15f)
            val dos = escrito && h >= 20 + 63 * letra && with(densidad) {
                val hueco = (w - 20).dp.toPx(); fun largo(t: String) = medidor.measure(t, estilo, softWrap = false).size.width
                largo(sub.nombre) > hueco && sub.nombre.split(' ').all { largo(it) <= hueco }
            }
            Box(
                Modifier.offset(p.x.dp, p.y.dp).size(w.dp, h.dp).then(salida.hueco).then(salida.toque).tocable { alAbrir(sub) }.clip(RoundedCornerShape(12.dp)).background(fondo)
                    .clearAndSetSemantics { contentDescription = "${sub.nombre}, $importe al mes"; role = Role.Button; onClick { alAbrir(sub); true } }.padding(if (escrito) 10.dp else 0.dp),
                if (escrito) Alignment.TopStart else Alignment.Center,
            ) {
                // el logo, si cabe encima de las letras
                val logo = if (escrito) minOf(38f, h - 28 - 46 * letra - if (dos) 17 * letra - 4 else 0f) else minOf(26f, w * .55f, h * .55f)
                if (logo >= 15) Logo(sub, logo.dp, tinta, salida.parte("logo"))
                if (escrito) Column(Modifier.align(Alignment.BottomStart)) {
                    Texto(sub.nombre, salida.parte("nombre"), 14.sp, tinta, peso = 600, lineas = if (dos) 2 else 1, alto = 1.15f, alMedir = salida.nombre.alMedir)
                    BasicText(importe, salida.parte("precio"), style = estiloDe(28.sp, tinta, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.03f), onTextLayout = salida.precio.alMedir, maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(12.sp, if (p.i < grandes) 28.sp else 20.sp, 1.sp))
                }
            }
        }
    }
}

@Composable
private fun Limite(t: Tope, alTocar: () -> Unit) {
    val color = LocalPaleta.current
    Column(Modifier.fillMaxWidth().tocable("Cambiar el tope", alTocar = alTocar).heightIn(min = 48.dp), Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            Texto(t.titular, Modifier.weight(1f).alignByBaseline(), color = if (t.pasado) color.mal else color.texto, peso = 600, cifras = true)
            Suave(t.detalle, Modifier.alignByBaseline(), 14.sp, cifras = true)
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(color.superficie)) { Box(Modifier.fillMaxWidth(t.lleno).height(8.dp).clip(CircleShape).background(if (t.pasado) color.mal else color.texto)) }
        t.aviso?.let { Suave(it, tamano = 14.sp) }
    }
}

@Composable
private fun Estadisticas(alTocar: () -> Unit) = Acceso("barras", "Estadísticas", "Lo que has pagado cada mes", alTocar)

/** Una línea que abre otra pantalla. */
@Composable
internal fun Acceso(icono: String, titulo: String, debajo: String, alTocar: () -> Unit) {
    val color = LocalPaleta.current
    Row(Modifier.fillMaxWidth().tocable(alTocar = alTocar).heightIn(min = 56.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Icono(icono, color.texto, lado = 24.dp)
        Column(Modifier.weight(1f)) { Texto(titulo, peso = 600, alto = 1.3f); Suave(debajo, tamano = 14.sp) }
        Icono("seguir", color.textoSuave)
    }
}

@Composable
internal fun Grupo(titulo: String, filas: List<Fila>, alAbrir: (Suscripcion) -> Unit) = Column {
    Titulo(titulo, Modifier.padding(bottom = 4.dp))
    for (f in filas) FilaDe(f.sub, listOf(f.cuando), f.precio, f.detalle, apagada = f.apagada) { alAbrir(f.sub) }
}
