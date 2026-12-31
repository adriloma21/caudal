package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.cuando
import com.suscripciones.calendario.comun.*
import com.suscripciones.calendario.comun.AvisoSinPrecios
import com.suscripciones.calendario.comun.DondeEsta
import com.suscripciones.calendario.comun.Evolucion
import com.suscripciones.calendario.comun.LoQueTengo
import com.suscripciones.calendario.comun.PatrimonioVacio
import com.suscripciones.calendario.comun.Realce
import com.suscripciones.calendario.comun.totalDe
import com.suscripciones.calendario.patrimonio.Apartado
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Resumen
import com.suscripciones.calendario.patrimonio.resumenDe
import com.suscripciones.calendario.ui.*
import com.suscripciones.calendario.ui.Segmentos
import kotlin.math.min

/** La pestaña. Va dentro de la columna que ya se desplaza. */
@Composable
fun PestanaPatrimonio(m: Modelo, p: Mesa, rollo: ScrollState) {
    if (p.patrimonio.vacio) return PatrimonioVacio(m, p)
    val r = resumenDe(p); val v = p.vista
    // al cambiar de apartado lo de arriba no se mueve: si el otro es más corto, se le deja justo el hueco que falta para no saltar
    var alto by remember { mutableIntStateOf(0) }; var minimo by rememberSaveable { mutableIntStateOf(0) }
    fun ir(a: Apartado) { minimo = if (rollo.value == 0) 0 else alto - (rollo.maxValue - rollo.value); v.apartado = a }
    // «atrás» vuelve primero al resumen
    AlVolver(v.apartado != Apartado.RESUMEN) { ir(Apartado.RESUMEN) }
    Column(Modifier.fillMaxWidth().heightIn(min = with(LocalDensity.current) { minimo.toDp() }).onSizeChanged { alto = it.height }, Arrangement.spacedBy(20.dp)) {
        Cabecera(r, p)
        Segmentos(Apartado.entries.map { it to it.nombre }, v.apartado, "Apartado", ::ir)
        when (v.apartado) {
            // lo de un vistazo: lo que toca hacer, cómo va y la meta
            Apartado.RESUMEN -> { AvisoSaldos(p); AvisoAportaciones(p); Evolucion(r, p); Box(Modifier.hito("meta")) { TarjetaMeta(r, p) }; AvisoSinPrecios(p) }
            Apartado.TENGO -> LoQueTengo(r, p)
            // las cuentas que se miran de vez en cuando, cada una en una línea
            Apartado.ANALIZAR -> { Column(Modifier.hito("analizar"), Arrangement.spacedBy(6.dp)) { Analizar(r, p) }; DondeEsta(r, p) }
        }
    }
}

@Composable
private fun Cabecera(r: Resumen, m: Mesa) = Column(Modifier.hito("patrimonio"), Arrangement.spacedBy(4.dp)) {
    val color = LocalPaleta.current; val total = totalDe(r, m)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Texto("Patrimonio", Modifier.weight(1f).semantics { heading() }, 18.sp, peso = 700, alto = 1.3f)
        Box(Modifier.tocable { m.tapar(!m.tapado) }.size(48.dp).clip(CONTROL).background(color.superficie).semantics { contentDescription = if (m.tapado) "Mostrar los importes" else "Ocultar los importes" }, Alignment.Center) { Icono(if (m.tapado) "ocultar" else "ver", color.texto, lado = 22.dp) }
    }
    if (total.cifra != null) CifraGrande(total.cifra, 52.sp)
    if (total.deudas != null) Texto(total.deudas, tamano = 15.sp, peso = 600, cifras = true)
    if (total.bancos != null) Suave(total.bancos, tamano = 15.sp, cifras = true)
    total.cambios.forEachIndexed { i, c -> Variacion(c.centimos, c.parte, m.tapado, c.cuando, if (i == 0) Realce.FUERTE else Realce.FLOJO) }
    if (total.nota != null) Suave(total.nota, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 15.sp)
}
