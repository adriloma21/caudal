package com.suscripciones.calendario.pantallas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Cobro
import com.suscripciones.calendario.cobros.cuandoSeCobra
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.CRECE
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Logo
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.salida
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.vivo
import java.time.LocalDate
import kotlin.math.hypot

/** El próximo cobro, a todo color. Al pagarlo, el siguiente llena la pantalla desde el botón. */
@Composable
fun Proximo(cobro: Cobro, hoy: LocalDate, modifier: Modifier = Modifier, alAbrir: (Cobro) -> Unit, alPagar: (Cobro) -> Unit) {
    var visto by remember { mutableStateOf(cobro) }
    var anterior by remember { mutableStateOf<Cobro?>(null) }
    if (visto != cobro) { if (visto.clave != cobro.clave) anterior = visto; visto = cobro }
    val llena = remember(cobro.clave) { Animatable(if (anterior == null) 1f else 0f) }
    LaunchedEffect(llena) { llena.animateTo(1f, tween(600, easing = CRECE)); anterior = null }
    Box(modifier.fillMaxWidth()) {
        anterior?.let { Capa(it, hoy, Modifier.matchParentSize().clearAndSetSemantics { }, {}, {}) }
        Capa(cobro, hoy, Modifier.drawWithContent {
            if (llena.value >= 1f) return@drawWithContent drawContent()
            val centro = Offset(size.width * .78f, size.height - 44.dp.toPx())
            clipPath(Path().apply { addOval(Rect(centro, hypot(size.width, size.height) * llena.value)) }) { this@drawWithContent.drawContent() }
        }, { alAbrir(cobro) }) { if (anterior == null) alPagar(cobro) } // un doble toque no debe pagar también el siguiente
    }
}

@Composable
private fun Capa(cobro: Cobro, hoy: LocalDate, modifier: Modifier, alAbrir: () -> Unit, alPagar: () -> Unit) {
    val fondo = LocalPaleta.current.vivo(cobro.sub.aspecto); val tinta = tintaSobre(fondo)
    val salida = salida()
    Box(modifier.fillMaxWidth().then(salida.hueco).then(salida.toque).background(fondo).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(20.dp)) {
            Column(Modifier.fillMaxWidth().tocable("Ver ${cobro.sub.nombre}", alTocar = alAbrir)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Logo(cobro.sub, 30.dp, tinta, salida.parte("logo")); Texto(cobro.sub.nombre, salida.parte("nombre"), 22.sp, tinta, peso = 700, familia = Ancha, lineas = 1, alto = 1.15f, juntar = -.02f, alMedir = salida.nombre.alMedir)
                }
                BasicText(
                    dinero(cobro.centimos), Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp).then(salida.parte("precio")), estiloDe(68.sp, tinta, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.04f), salida.precio.alMedir,
                    maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(28.sp, 68.sp, 2.sp),
                )
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Texto(cuandoSeCobra(cobro.dia, hoy), Modifier.weight(1f), 17.sp, tinta, alto = 1.25f)
                Box(Modifier.then(salida.parte("boton")).tocable(alTocar = alPagar).clip(RoundedCornerShape(14.dp)).background(tinta).heightIn(min = 48.dp).padding(horizontal = 18.dp), Alignment.Center) { Texto("Ya está pagado", color = fondo, peso = 700, lineas = 1) }
            }
        }
    }
}
