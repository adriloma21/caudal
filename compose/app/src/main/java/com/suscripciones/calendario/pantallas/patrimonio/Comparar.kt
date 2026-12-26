package com.suscripciones.calendario.pantallas.patrimonio

import com.suscripciones.calendario.ui.hito
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.patrimonio.Comparacion
import com.suscripciones.calendario.patrimonio.FrenteAlIndice
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Resumen
import com.suscripciones.calendario.patrimonio.frenteAlIndice
import com.suscripciones.calendario.patrimonio.resumenDe
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.estiloDe

@Composable
internal fun HojaComparar(m: Mesa) {
    val f = remember(m.patrimonio, m.mercado, m.cambios, m.hoy) { frenteAlIndice(resumenDe(m.patrimonio, m.mercado, m.cambios, m.hoy), m.mercado, m.hoy) }
    val c = f.comparacion
    Column(Modifier.hito("comparar"), Arrangement.spacedBy(24.dp)) {
        Suave("Lo que tendrías hoy si el mismo dinero, los mismos días, lo hubieras metido en el índice mundial.", tamano = 16.sp)
        if (c != null) Cuanto(c, m.tapado)
    }
    if (c != null) Resultado(c, m.tapado) else SinComparacion(f, m)
    Fuera(f, m)
    Indice()
}

@Composable
private fun Cuanto(c: Comparacion, tapado: Boolean) {
    val color = LocalPaleta.current; val d = c.diferencia; val letra = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(2.dp)) {
        BasicText(
            if (d == 0L) "Igual" else euros(kotlin.math.abs(d), tapado), Modifier.fillMaxWidth(), estiloDe(48.sp, if (d < 0) color.mal else color.texto, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.03f),
            maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased((18 / letra).sp, 48.sp, 1.sp),
        )
        Suave(if (d > 0) "más de lo que tendrías con el índice" else if (d < 0) "menos de lo que tendrías con el índice" else "que con el índice", tamano = 16.sp)
    }
}

@Composable
private fun Resultado(c: Comparacion, tapado: Boolean) {
    val color = LocalPaleta.current
    val mayor = maxOf(c.tuyo, c.indice, 1)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
        Lado("Lo tuyo", c.tuyo, c.rentabilidadTuya, c.tuyo.toFloat() / mayor, color.marcador, tapado)
        Lado("En el índice mundial", maxOf(c.indice, 0), c.rentabilidadIndice, c.indice.toFloat() / mayor, color.textoSuave, tapado)
        if (c.indice < 0) Suave("Con el índice no habrías podido sacar tanto dinero: te habrían faltado ${euros(-c.indice, tapado)}.", tamano = 14.sp, cifras = true)
    }
    Column {
        Dato("Dinero metido", euros(c.metido, tapado), "Desde el ${fechaCompleta(c.desde)}")
        if (c.sacado > 0) Dato("Sacado al vender", euros(c.sacado, tapado), "Se saca lo mismo del índice, el mismo día")
        if (c.dividendos > 0) Dato("Dividendos cobrados", euros(c.dividendos, tapado), "Sumados a lo tuyo")
        if (c.regalos) Suave("Los regalos cuentan en los dos lados: como si lo que valían al llegar lo hubieras metido en el índice.", Modifier.padding(top = 12.dp), 14.sp)
    }
}

/** Un lado de la comparación, con una barra según lo que vale. */
@Composable
private fun Lado(nombre: String, valor: Long, rentabilidad: Double, ancho: Float, tono: Color, tapado: Boolean) = Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, Arrangement.spacedBy(5.dp)) {
    Suave(nombre, tamano = 15.sp)
    Texto(euros(valor, tapado), tamano = 24.sp, peso = 700, familia = Ancha, cifras = true, alto = 1.2f)
    Variacion(null, rentabilidad, tapado, cuando = "sobre lo metido")
    Box(Modifier.fillMaxWidth(ancho.coerceIn(0f, 1f)).widthIn(min = 6.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).background(tono))
}

@Composable
private fun SinComparacion(f: FrenteAlIndice, m: Mesa) {
    if (m.actualizando) Suave("Buscando los precios del índice…", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 16.sp)
    else if (f.preciosDesde == null) {
        Fallo("No se han podido traer los precios del índice. Comprueba la conexión.")
        Boton("Volver a intentarlo") { m.actualizar() }
    } else Suave("No hay ninguna inversión que se pueda comparar.", tamano = 16.sp)
}

/** Lo que no entra en la cuenta. */
@Composable
private fun Fuera(f: FrenteAlIndice, m: Mesa) {
    if (f.sinPrecio > 0) Suave("No cuenta ${inversiones(f.sinPrecio)} sin precio.", tamano = 14.sp)
    if (f.antiguas > 0 && !m.actualizando) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Suave("No cuenta ${inversiones(f.antiguas)} con compras anteriores al ${fechaCompleta(f.preciosDesde!!)}, que es desde cuando hay precios del índice.", tamano = 14.sp)
        Boton("Volver a pedir los precios") { m.actualizar() }
    }
}

@Composable
private fun Indice() = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Titulo("Con qué se compara")
    Texto("El índice MSCI World: más de mil empresas grandes de 23 países desarrollados. No incluye países emergentes, como China o India.", tamano = 15.sp)
    Suave("Se toma el fondo cotizado que lo copia, iShares Core MSCI World (IWDA), en euros: reinvierte los dividendos y ya lleva descontada su comisión. Hay precios desde octubre de 2009. En compras antiguas puede usarse el precio de unos días antes.", tamano = 14.sp)
    Suave("No cuentan el dinero de los bancos ni los impuestos. Lo que hizo el índice no dice lo que hará.", tamano = 14.sp)
}

@Composable
internal fun AccesoComparar(r: Resumen, m: Mesa) {
    if (r.abiertas.any { it.valor != null } || r.cerradas.isNotEmpty()) Ir("barras", "Comparar con el mundo", "Qué tendrías metiendo lo mismo en el índice mundial") { m.abrir(HojaPatrimonio.Comparar) }
}
