package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.suscripciones.calendario.comun.*
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.Plazo
import com.suscripciones.calendario.patrimonio.Posicion
import com.suscripciones.calendario.patrimonio.cambioEnPlazo
import com.suscripciones.calendario.patrimonio.evolucion
import com.suscripciones.calendario.patrimonio.gananciaConDividendos
import com.suscripciones.calendario.patrimonio.posicionDe
import com.suscripciones.calendario.patrimonio.rentabilidadConDividendos
import com.suscripciones.calendario.ui.*
import kotlin.math.max
import kotlin.math.min

/** La ficha de una inversión. Va dentro de un Pliego de `colorDe(a)`. */
@Composable
fun DetalleInversion(a: Activo, m: Mesa) {
    val color = LocalPaleta.current; val logo = remember(a) { emblemaDe(a) }; val fondo = color.fondoDe(logo)
    val p = posicionDe(a, m)
    Portada(p, m, logo, fondo, color.tintaDe(logo))
    Box(Modifier.fillMaxWidth().asomar().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(20.dp), Arrangement.spacedBy(28.dp)) {
            val acciones = @Composable { cada: Modifier -> for (x in accionesDe(p, m)) Hacer(x, cada) }
            if (letraGrande()) Column(Modifier.fillMaxWidth().hito("inversion"), Arrangement.spacedBy(8.dp)) { acciones(Modifier.fillMaxWidth()) }
            else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).hito("inversion"), Arrangement.spacedBy(8.dp)) { acciones(Modifier.weight(1f).fillMaxHeight()) }
            if (!p.cerrada) {
                var plazo by rememberSaveable(a.id) { mutableStateOf(Plazo.ANO) }
                val dias = remember(a, m.mercado, m.cambios, m.hoy, plazo) { evolucion(Patrimonio(listOf(a)), m.mercado, m.cambios, m.hoy, plazo, a.id) }
                val cambio = remember(a, dias, plazo) { cambioEnPlazo(Patrimonio(listOf(a)), m.mercado, m.cambios, m.hoy, plazo, dias) }
                Column { Titulo("Evolución", Modifier.padding(bottom = 8.dp)); Grafica(dias, plazo, m.tapado, lineaDe(fondo, color.fondo, color.texto), cambio) { plazo = it } }
            }
            ComoVa(p, m)
            LoApuntado(p, m)
        }
    }
}

@Composable
private fun Portada(p: Posicion, m: Mesa, logo: Emblema, fondo: Color, tinta: Color) {
    val a = p.activo; val nombre = remember { Medida() }; val precio = remember { Medida() }; val portada = portadaDe(p, m)
    // por delante del resto: al abrirse desde abajo, la sigla cruza la pantalla
    Box(Modifier.zIndex(1f).fillMaxWidth().background(fondo).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp)) {
            Box(Modifier.asomar().offset(x = (-12).dp).tocable(alTocar = m::cerrar).size(48.dp).semantics { contentDescription = "Volver" }, Alignment.Center) { Icono("volver", tinta, lado = 26.dp, grosor = 2.25f) }
            Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Sello(logo, 42.dp, Modifier.viajar("logo"), tinta)
                Texto(a.nombre, Modifier.weight(1f).viajar("nombre", nombre).semantics { heading() }, 24.sp, tinta, peso = 700, familia = Ancha, lineas = 5, alto = 1.15f, juntar = -.02f, alMedir = nombre.alMedir)
            }
            CifraGrande(portada.grande, 60.sp, tinta, Modifier.padding(top = 16.dp, bottom = 4.dp).viajar("precio", precio), precio)
            Column(Modifier.asomar(tarde = true), Arrangement.spacedBy(2.dp)) {
                if (portada.nota != null) Texto(portada.nota, tamano = 17.sp, color = tinta, alto = 1.35f)
                else {
                    Variacion(p.gananciaConDividendos, p.rentabilidadConDividendos, m.tapado, cuando = "en total", tamano = 17.sp, tinta = tinta)
                    p.hoy?.let { Variacion(it, parteDeHoy(p.valor ?: 0, it), m.tapado, cuando = if (p.precio?.dia == m.hoy) "hoy" else "el último día", tamano = 15.sp, peso = 500, tinta = tinta) }
                }
            }
        }
    }
}

@Composable
private fun Hacer(a: Accion, modifier: Modifier) = LocalPaleta.current.let { color ->
    Column(modifier.tocable(alTocar = a.hacer).clip(CONTROL).background(color.superficie).heightIn(min = 68.dp).padding(4.dp), Arrangement.spacedBy(5.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Icono(a.icono, color.texto, grosor = 1.75f); Texto(a.nombre, tamano = 14.sp, peso = 600, alinear = TextAlign.Center, alto = 1.2f)
    }
}
