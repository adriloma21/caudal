package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Barra
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.estadisticasDe
import com.suscripciones.calendario.cobros.lineasDeCambios
import com.suscripciones.calendario.ui.Enlace
import com.suscripciones.calendario.ui.Geist
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.tocable
import java.time.LocalDate

/** Las estadísticas: lo pagado cada mes de un año, en qué y qué ha cambiado de precio. */
@Composable
fun Pagado(subs: List<Suscripcion>, hoy: LocalDate, alAbrir: (Suscripcion) -> Unit) {
    var ano by rememberSaveable { mutableIntStateOf(hoy.year) }; var mes by rememberSaveable { mutableStateOf<Int?>(null) }
    val e = remember(subs, ano, mes, hoy) { estadisticasDe(subs, ano, mes, hoy) }; val cambios = remember(subs, hoy) { lineasDeCambios(subs, hoy) }
    Column {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Flecha("volver", "Año anterior", e.hayAntes) { ano--; mes = null }
            Titulo("$ano")
            Flecha("seguir", "Año siguiente", e.hayDespues) { ano++; mes = null }
        }
        Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 20.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
            Texto(e.total, tamano = 40.sp, peso = 500, familia = Geist, cifras = true, alto = 1.1f, juntar = -.03f); Suave(e.rotulo, tamano = 14.sp)
        }
        if (e.barras.isNotEmpty()) {
            Suave(e.maximo, Modifier.clearAndSetSemantics { }, 12.sp, cifras = true); Raya()
            Row(Modifier.fillMaxWidth()) { for (b in e.barras) Mes(b, mes, Modifier.weight(1f)) { mes = if (mes == b.mes) null else b.mes } }
            // guarda su sitio aunque no haga falta, para que nada salte al elegir un mes
            if (mes != null) Enlace("Ver todo el año", Modifier.padding(top = 8.dp)) { mes = null } else Texto("", Modifier.padding(top = 8.dp).padding(vertical = 12.dp), 14.sp)
        }
    }
    if (e.vacio != null) Suave(e.vacio, tamano = 16.sp)
    else {
        Column { Titulo("Por categoría", Modifier.padding(bottom = 8.dp)); Desglose(e.categorias) }
        Column {
            Titulo("Por suscripción", Modifier.padding(bottom = 8.dp))
            e.subs.forEachIndexed { i, (sub, cuanto) -> if (i > 0) Raya(); FilaDe(sub, emptyList(), cuanto) { alAbrir(sub) } }
        }
    }
    Column {
        Titulo("Cambios de precio", Modifier.padding(bottom = 8.dp))
        if (cambios.isEmpty()) Suave("Ninguna ha cambiado de precio. Cuando una suba, edita su importe y quedará apuntado aquí.", tamano = 14.sp)
        cambios.forEachIndexed { i, c -> if (i > 0) Raya(); FilaDe(c.sub, listOf(c.precios, c.desde), c.sentido, c.porcentaje) { alAbrir(c.sub) } }
    }
}

@Composable
private fun Flecha(icono: String, nombre: String, puede: Boolean, alTocar: () -> Unit) = LocalPaleta.current.let { color ->
    Box(Modifier.alpha(if (puede) 1f else .35f).tocable(puede = puede, alTocar = alTocar).size(44.dp).clip(CircleShape).background(color.superficie).semantics { contentDescription = nombre }, Alignment.Center) { Icono(icono, color.texto) }
}

@Composable
private fun Mes(b: Barra, elegido: Int?, modifier: Modifier, alTocar: () -> Unit) {
    val color = LocalPaleta.current; val si = elegido == b.mes
    val tono = if (elegido == null || si) color.texto else lerp(color.tarjeta, color.textoSuave, .62f)
    Column(modifier.alpha(if (b.llego) 1f else .45f).tocable(puede = b.llego, alTocar = alTocar).clearAndSetSemantics { contentDescription = b.texto; selected = si }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(131.dp), Alignment.BottomCenter) {
            if (b.lleno > 0) Box(Modifier.fillMaxWidth(.62f).widthIn(max = 20.dp).fillMaxHeight(b.lleno).heightIn(min = 3.dp).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(tono))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(color.borde))
        Texto(b.letra, Modifier.padding(top = 6.dp, bottom = 6.dp), 13.sp, if (si) color.texto else color.textoSuave, if (si) 600 else 400)
    }
}
