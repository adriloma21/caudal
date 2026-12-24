package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Fila
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.Tope
import com.suscripciones.calendario.cobros.listadoDe
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Enlace
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.acercar
import com.suscripciones.calendario.ui.tocable
import java.time.LocalDate

@Composable
fun Lista(subs: List<Suscripcion>, hoy: LocalDate, tope: Long?, alAbrir: (Suscripcion) -> Unit, alTope: () -> Unit, alEstadisticas: () -> Unit) {
    val l = remember(subs, hoy, tope) { listadoDe(subs, hoy, tope) }
    Texto("Suscripciones", Modifier.semantics { heading() }, 30.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
    if (subs.isEmpty()) return Suave("Todavía no hay ninguna. Pulsa + para añadir la primera.", tamano = 16.sp)
    if (l.activas.isNotEmpty()) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) { Cifra("Al mes, de media", l.alMes, Modifier.weight(1f)); Cifra("Al año", l.alAno, Modifier.weight(1f)) }
        if (l.tope != null) Limite(l.tope, alTope)
        else Enlace("Poner un tope al mes", Modifier.acercar(24.dp, 16.dp), alTocar = alTope)
        Estadisticas(alEstadisticas)
        if (l.categorias.isNotEmpty()) Column {
            Titulo("En qué se va cada mes", Modifier.padding(bottom = 8.dp))
            Desglose(l.categorias)
        }
        Grupo("Activas", l.activas, alAbrir)
    } else Estadisticas(alEstadisticas)
    if (l.caducadas.isNotEmpty()) Grupo("Caducadas", l.caducadas, alAbrir)
    if (l.paradas.isNotEmpty()) Grupo("En pausa o canceladas", l.paradas, alAbrir)
}

@Composable
private fun Cifra(que: String, cuanto: String, modifier: Modifier) = Column(modifier.semantics(mergeDescendants = true) { }) {
    Suave(que, tamano = 14.sp)
    Texto(cuanto, tamano = 28.sp, peso = 500, familia = Ancha, cifras = true, alto = 1.2f, juntar = -.03f, lineas = 1)
}

@Composable
private fun Limite(t: Tope, alTocar: () -> Unit) {
    val color = LocalPaleta.current
    Column(Modifier.fillMaxWidth().tocable("Cambiar el tope", alTocar = alTocar), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            Texto(t.titular, Modifier.weight(1f).alignByBaseline(), color = if (t.pasado) color.mal else color.texto, peso = 500, cifras = true)
            Suave(t.detalle, Modifier.alignByBaseline(), cifras = true)
        }
        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(color.texto.copy(.12f))) { Box(Modifier.fillMaxWidth(t.lleno).height(10.dp).clip(CircleShape).background(if (t.pasado) color.mal else color.texto)) }
        t.aviso?.let { Suave(it) }
    }
}

@Composable
private fun Estadisticas(alTocar: () -> Unit) {
    val color = LocalPaleta.current
    Row(Modifier.fillMaxWidth().tocable(alTocar = alTocar).clip(CONTROL).background(color.tarjeta).border(1.dp, color.linea, CONTROL).heightIn(min = 64.dp).padding(16.dp, 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Icono("barras", color.texto)
        Column(Modifier.weight(1f)) { Texto("Estadísticas", peso = 500); Suave("Lo que has pagado cada mes") }
        Icono("seguir", color.textoSuave)
    }
}

@Composable
private fun Grupo(titulo: String, filas: List<Fila>, alAbrir: (Suscripcion) -> Unit) = Column {
    Titulo(titulo, Modifier.padding(bottom = 8.dp))
    filas.forEachIndexed { i, f ->
        if (i > 0) Raya()
        FilaDe(f.sub, listOf(f.cuando), f.precio, f.detalle, f.apagada) { alAbrir(f.sub) }
    }
}
