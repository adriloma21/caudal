package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.suscripciones.calendario.comun.*
import com.suscripciones.calendario.comun.AltoGrafica
import com.suscripciones.calendario.comun.GraficaInversiones
import com.suscripciones.calendario.comun.Realce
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
import com.suscripciones.calendario.ui.Acciones
import com.suscripciones.calendario.ui.Hito
import com.suscripciones.calendario.ui.Seccion
import kotlin.math.max

/** La ficha de una inversión. Va dentro de un Pliego de `colorDe(a)`. */
@Composable
fun DetalleInversion(a: Activo, m: Mesa) {
    val color = LocalPaleta.current; val logo = remember(a) { emblemaDe(a) }; val fondo = color.fondoDe(logo)
    val p = posicionDe(a, m)
    Portada(p, m, logo, fondo, color.tintaDe(logo))
    Box(Modifier.fillMaxWidth().asomar().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(20.dp), Arrangement.spacedBy(28.dp)) {
            Hito("inversion") { Acciones(accionesDe(p, m)) }
            if (!p.cerrada) {
                var plazo by rememberSaveable(a.id) { mutableStateOf(Plazo.ANO) }
                val dias = remember(a, m.mercado, m.cambios, m.hoy, plazo) { evolucion(Patrimonio(listOf(a)), m.mercado, m.cambios, m.hoy, plazo, a.id) }
                val cambio = remember(a, dias, plazo) { cambioEnPlazo(Patrimonio(listOf(a)), m.mercado, m.cambios, m.hoy, plazo, dias) }
                Seccion("Evolución") { GraficaInversiones(dias, plazo, m.tapado, cambio, AltoGrafica.HOJA, logo) { plazo = it } }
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
                    Variacion(p.gananciaConDividendos, p.rentabilidadConDividendos, m.tapado, "en total", Realce.FUERTE, tinta = tinta)
                    p.hoy?.let { Variacion(it, parteDeHoy(p.valor ?: 0, it), m.tapado, if (p.precio?.dia == m.hoy) "hoy" else "el último día", Realce.FLOJO, tinta = tinta) }
                }
            }
        }
    }
}
