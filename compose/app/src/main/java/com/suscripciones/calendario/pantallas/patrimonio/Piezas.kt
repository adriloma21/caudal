package com.suscripciones.calendario.pantallas.patrimonio

import com.suscripciones.calendario.ui.Principal
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Posicion
import com.suscripciones.calendario.patrimonio.clave
import com.suscripciones.calendario.patrimonio.dividendos
import com.suscripciones.calendario.patrimonio.rentabilidadConDividendos
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.ESQUINA_ICONO
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Salida
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.salida
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.tocable
import kotlin.math.min

/** Con la letra del móvil grande, lo que iba al lado va debajo. */
@Composable
internal fun letraGrande() = LocalDensity.current.fontScale > 1.3f

/** El logo o, si no se conoce, la sigla, del tamaño que quepa: hace de dibujo, así que no crece con la letra del móvil ni se lee en voz alta. */
@Composable
internal fun Sello(logo: Dibujado?, texto: String, lado: Dp, tinta: Color, modifier: Modifier = Modifier) = Box(modifier.size(lado).clearAndSetSemantics { }, Alignment.Center) {
    if (logo != null) return@Box Box(Modifier.fillMaxSize().drawBehind {
        val b = logo.dibujo.getBounds(); val e = size.width * logo.ocupa / maxOf(b.width, b.height)
        withTransform({ translate(center.x, center.y); scale(e, e, Offset.Zero); translate(-b.center.x, -b.center.y) }) { drawPath(logo.dibujo, tinta) }
    })
    val letra = lado * when (texto.length) { 1 -> .8f; 2 -> .55f; 3 -> .4f; 4 -> .31f; else -> .25f }
    BasicText(texto, Modifier.wrapContentSize(unbounded = true), TextStyle(tinta, with(LocalDensity.current) { letra.toSp() }, FontWeight(700), fontFamily = Ancha, lineHeight = 1.em), softWrap = false, maxLines = 1)
}
@Composable
internal fun Insignia(logo: Dibujado?, texto: String, fondo: Color, lado: Dp = 44.dp, salida: Salida? = null, tinta: Color = tintaSobre(fondo)) =
    Box((salida?.hueco ?: Modifier).size(lado).clip(ESQUINA_ICONO).background(fondo), Alignment.Center) { Sello(logo, texto, lado * .84f, tinta, salida?.parte?.invoke("logo") ?: Modifier) }

/** Lo que se gana o se pierde, con su flecha y su signo: el color solo no basta. `tinta`: sobre un color vivo, todo va con ella. */
@Composable
internal fun Variacion(centimos: Long?, parte: Double?, tapado: Boolean, modifier: Modifier = Modifier, cuando: String = "", tamano: TextUnit = 14.sp, peso: Int = 600, tinta: Color? = null) {
    val color = LocalPaleta.current; val s = sentido(centimos, parte); val tono = tinta ?: if (s < 0) color.mal else color.texto
    val leida = AnnotatedString("${variacionLeida(centimos, parte, tapado)} $cuando".trim())
    Row(modifier.clearAndSetSemantics { text = leida }, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        if (s != 0) Icono(if (s > 0) "sube" else "cae", tono, lado = with(LocalDensity.current) { tamano.toDp() }, grosor = 2.5f)
        Texto("${textoVariacion(centimos, parte, tapado)} $cuando".trim(), Modifier.weight(1f, false), tamano, tono, peso, cifras = true, alto = 1.3f)
    }
}

/** Una inversión en una lista. `parte`: lo que pesa en el total, de 0 a 1. */
@Composable
internal fun FilaInversion(p: Posicion, parte: Double?, m: Mesa) {
    val salida = salida(); val a = p.activo; val grande = letraGrande(); val precio = p.precio
    val cuanto = @Composable { alinear: Alignment.Horizontal ->
        Column(horizontalAlignment = alinear) {
            if (precio == null && !p.cerrada) Boton("Poner precio", Modifier.semantics { contentDescription = "Poner precio a ${a.nombre}" }) { m.abrir(HojaPatrimonio.Precio(a.id)) }
            else if (p.cerrada && soloTraspasada(a)) Suave("Traspasado", tamano = 14.sp)
            else if (p.cerrada) Variacion(p.realizado + p.dividendos, null, m.tapado, tamano = 16.sp)
            else p.valor?.let { Texto(euros(it, m.tapado), peso = 600, cifras = true, alto = 1.3f); if (p.rentabilidadConDividendos != null) Variacion(null, p.rentabilidadConDividendos, m.tapado) }
        }
    }
    val debajo = when {
        p.cerrada -> a.clase.nombre
        precio == null -> if (m.actualizando && a.clave != null) "Buscando su precio…" else "Sin precio"
        else -> listOfNotNull(a.clase.nombre, parte?.let(::peso)).joinToString(" · ")
    }
    Row(Modifier.fillMaxWidth().then(salida.toque).tocable { m.abrir(HojaPatrimonio.Inversion(a.id)) }.heightIn(min = 68.dp).padding(vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Insignia(remember(a) { logoDe(a)?.dibujado }, remember(a.sigla, a.nombre) { selloDe(a.sigla, a.nombre) }, colorDe(a), salida = salida)
        Column(Modifier.weight(1f)) {
            Texto(a.nombre, peso = 600, lineas = 4, alto = 1.3f); Suave(debajo, tamano = 14.sp, cifras = true)
            if (precio != null && !p.cerrada && atrasado(precio.dia, m.hoy)) Suave(textoDelPrecio(precio, m.hoy), tamano = 14.sp)
            if (grande) cuanto(Alignment.Start)
        }
        if (!grande) cuanto(Alignment.End)
    }
}

/** Un nombre y su valor en una línea o, si no caben, en dos. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Dato(nombre: String, valor: String, detalle: String? = null) = Column {
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) { }, Arrangement.SpaceBetween) {
        Column(Modifier.padding(end = 16.dp)) { Suave(nombre, tamano = 15.sp); if (detalle != null) Suave(detalle) }
        Texto(valor, tamano = 15.sp, peso = 600, cifras = true)
    }
    Raya()
}

/** Pregunta en el sitio antes de algo que no se puede deshacer, y se asegura de que se vea. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Confirmar(texto: String, si: String, no: String = "Conservar", puede: Boolean = true, alNo: () -> Unit, alSi: () -> Unit) {
    val color = LocalPaleta.current; val aLaVista = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) { aLaVista.bringIntoView() }
    Column(Modifier.bringIntoViewRequester(aLaVista).fillMaxWidth().clip(CONTROL).background(lerp(color.tarjeta, color.mal, .1f)).padding(16.dp).semantics { liveRegion = LiveRegionMode.Assertive }, Arrangement.spacedBy(12.dp)) {
        Texto(texto)
        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End), Arrangement.spacedBy(8.dp)) { Boton(no, puede = puede, alTocar = alNo); Boton(si, fondo = color.mal, tinta = color.tarjeta, puede = puede, alTocar = alSi) }
    }
}
@Composable
internal fun Peligro(texto: String, puede: Boolean = true, alTocar: () -> Unit) = LocalPaleta.current.let { color ->
    Row(Modifier.fillMaxWidth().tocable(puede = puede, alTocar = alTocar).heightIn(min = 48.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) { Icono("borrar", color.mal, lado = 18.dp); Texto(texto, color = color.mal) }
}

/** El dibujo de una acción, en un recuadro del tamaño de las insignias: así empiezan todas las filas en el mismo sitio. */
@Composable
internal fun InsigniaAccion(icono: String) = LocalPaleta.current.let { color ->
    Box(Modifier.size(44.dp).clip(ESQUINA_ICONO).background(color.texto), Alignment.Center) { Icono(icono, color.fondo, lado = 22.dp) }
}

/** Una línea que lleva a otro sitio. */
@Composable
internal fun Ir(icono: String, titulo: String, detalle: String, alTocar: () -> Unit) =
    Row(Modifier.fillMaxWidth().tocable(alTocar = alTocar).heightIn(min = 68.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        InsigniaAccion(icono)
        Column(Modifier.weight(1f)) { Texto(titulo, peso = 600, alto = 1.3f); Suave(detalle, tamano = 14.sp) }
        Icono("seguir", LocalPaleta.current.textoSuave)
    }

/*
 * Con los importes ocultos, lo que hay guardado no se enseña ni se cambia: una casilla vacía parecería un cero.
 * En su sitio van los puntos y el botón para volver a mostrarlos.
 */
@Composable
internal fun ImporteOculto(debajo: String) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
    Texto(TAPADO, Modifier.clearAndSetSemantics { contentDescription = "Importe oculto" }, 44.sp, peso = 700, familia = Ancha, alto = 1.1f)
    Suave(debajo, tamano = 16.sp)
}

@Composable
internal fun MostrarImportes(m: Mesa) = Principal("Mostrar los importes", Modifier.fillMaxWidth()) { m.tapar(false) }
