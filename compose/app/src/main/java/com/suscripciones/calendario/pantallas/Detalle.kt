package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.comun.ComoVa
import com.suscripciones.calendario.comun.Pulsador
import com.suscripciones.calendario.comun.SusCobros
import com.suscripciones.calendario.comun.cabeceraDe
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Logo
import com.suscripciones.calendario.ui.Medida
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.asomar
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.viajar
import com.suscripciones.calendario.ui.viajarBoton
import com.suscripciones.calendario.ui.vivo
import java.time.LocalDate

/** La ficha de una suscripción. Va dentro de un Pliego de su color. */
@Composable
fun ColumnScope.Detalle(m: Modelo, sub: Suscripcion, dia: LocalDate?) {
    val color = LocalPaleta.current; val fondo = color.vivo(sub.aspecto); val tinta = tintaSobre(fondo)
    val c = cabeceraDe(m, sub, dia); val f = c.ficha
    val nombre = remember { Medida() }; val precio = remember { Medida() }
    // por delante del resto: al abrirse desde abajo, el logo cruza la pantalla
    Box(Modifier.zIndex(1f).fillMaxWidth().background(fondo).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp)) {
            Box(Modifier.asomar().offset(x = (-12).dp).tocable(alTocar = m::cerrar).size(48.dp).semantics { contentDescription = "Volver" }, Alignment.Center) { Icono("volver", tinta, lado = 26.dp, grosor = 2.25f) }
            Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Logo(sub, 36.dp, tinta, Modifier.viajar("logo")); Texto(sub.nombre, Modifier.weight(1f).viajar("nombre", nombre).semantics { heading() }, 26.sp, tinta, peso = 700, familia = Ancha, lineas = 2, alto = 1.15f, juntar = -.02f, alMedir = nombre.alMedir)
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(8.dp)) {
                BasicText(f.precio, Modifier.weight(1f, false).alignByBaseline().viajar("precio", precio), estiloDe(60.sp, tinta, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.04f), precio.alMedir, maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(26.sp, 60.sp, 2.sp))
                Texto(f.cadencia, Modifier.alignByBaseline().asomar(tarde = true), 18.sp, tinta)
            }
            for (linea in f.lineas) Texto(linea, Modifier.asomar(tarde = true), 17.sp, color = tinta, alto = 1.35f)
            c.aviso?.let { Texto(it, Modifier.asomar(tarde = true), 17.sp, color = tinta, peso = if (c.fallo) 700 else 400, alto = 1.35f) }
            c.pagar?.let { if (it.fuerte) Ancho(it, tinta, fondo) else Ancho(it, tinta.copy(alpha = .16f), tinta) }
        }
    }
    Column(Modifier.asomar().align(Alignment.CenterHorizontally).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).widthIn(max = 480.dp).fillMaxWidth().padding(20.dp), Arrangement.spacedBy(28.dp)) {
        ComoVa(m, sub, c)
        SusCobros(m, sub, c)
    }
}

@Composable
private fun Ancho(b: Pulsador, fondo: Color, tinta: Color) =
    Box(Modifier.padding(top = 20.dp).fillMaxWidth().tocable(alTocar = b.alTocar).viajarBoton("boton", fondo, 14.dp).heightIn(min = 52.dp).semantics { liveRegion = LiveRegionMode.Polite }, Alignment.Center) { Texto(b.texto, color = tinta, peso = 700, lineas = 1) }
