package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.pantallas.ImporteGrande
import com.suscripciones.calendario.pantallas.Signo
import com.suscripciones.calendario.patrimonio.Cuenta
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.interesAlMes
import com.suscripciones.calendario.patrimonio.leerSaldo
import com.suscripciones.calendario.patrimonio.leerTae
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.CampoTexto
import com.suscripciones.calendario.ui.DECIMAL
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.contraste
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.tocable
import java.math.BigDecimal


private val logos = mutableMapOf<Banco, Dibujado>()
/** El logo del banco como dibujo del móvil; se lee una vez. */
private val Banco.logo: Dibujado
    get() = logos.getOrPut(this) {
        val banco = this
        object : Dibujado {
            override val dibujo: Path by lazy { PathParser().parsePathString(banco.trazo.orEmpty()).toPath() }
            override val ocupa = banco.ocupa
        }
    }

/** El de la marca; si no se distingue del fondo, como el negro en el tema oscuro, el del texto. */
internal fun colorDelBanco(b: Banco?, fondo: Color, texto: Color): Color = b?.let { Color(it.color) }?.takeIf { contraste(it, fondo) >= 1.3f } ?: texto

/** Lo que va encima. El león de ING es blanco sobre naranja: con tinta negra no parecería el suyo. */
internal fun tintaDelBanco(b: Banco?, fondo: Color): Color = if (b == Banco.ING) Color.White else tintaSobre(fondo)

@Composable
internal fun InsigniaBanco(b: Banco?, nombre: String) = LocalPaleta.current.let { Insignia(b?.takeIf { x -> x.conLogo }?.logo, b?.iniciales ?: selloDe(null, nombre), colorDelBanco(b, it.fondo, it.texto), tinta = tintaDelBanco(b, colorDelBanco(b, it.fondo, it.texto))) }

/** Una cuenta en el resumen. */
@Composable
internal fun FilaCuenta(c: Cuenta, parte: Double?, m: Mesa) {
    val b = bancoDe(c.banco); val nombre = nombreDe(c); val grande = letraGrande()
    Row(Modifier.fillMaxWidth().tocable { m.abrir(HojaPatrimonio.Saldo(c.banco, c.id)) }.heightIn(min = 68.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        InsigniaBanco(b, nombre)
        Column(Modifier.weight(1f)) {
            Texto(nombre, peso = 600, lineas = 2, alto = 1.3f)
            Suave(listOfNotNull(c.nombre?.takeIf { b != null }, "Saldo ${cuandoEs(c.dia, m.hoy)}", parte?.let(::peso)).joinToString(" · "), tamano = 14.sp, cifras = true)
            interesAlMes(c.saldo, c.tae)?.let { Suave("Te da unos ${euros(it, m.tapado)} al mes", tamano = 14.sp, cifras = true) }
            if (grande) Texto(euros(c.saldo, m.tapado), peso = 600, cifras = true, alto = 1.3f)
        }
        if (!grande) Texto(euros(c.saldo, m.tapado), peso = 600, cifras = true, alto = 1.3f)
    }
}

/** Una fila que lleva a otra hoja, con su insignia. */
@Composable
private fun Elegible(nombre: String, detalle: String?, b: Banco?, alTocar: () -> Unit) =
    Row(Modifier.fillMaxWidth().tocable(alTocar = alTocar).heightIn(min = 60.dp).padding(vertical = 6.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        InsigniaBanco(b, nombre); Column(Modifier.weight(1f)) { Texto(nombre, peso = 600, alto = 1.3f); if (detalle != null) Suave(detalle, tamano = 14.sp) }
        Icono("seguir", LocalPaleta.current.textoSuave)
    }

/** El primer paso: en qué banco está. */
@Composable
internal fun ElegirBanco(m: Mesa) {
    Suave("El saldo lo escribes tú. La app no se conecta con tu banco ni te pide sus claves.", tamano = 14.sp)
    Column {
        for (b in Banco.entries) Elegible(b.nombre, null, b) { m.abrir(HojaPatrimonio.Saldo(b.clave)) }
        Elegible("Otro banco", "O dinero en efectivo", null) { m.abrir(HojaPatrimonio.Saldo(null)) }
    }
}

@Composable
private fun CabeceraDelBanco(b: Banco?, nombre: String) {
    val color = LocalPaleta.current
    val fondo = colorDelBanco(b, color.tarjeta, color.texto); val tinta = tintaDelBanco(b, fondo); val titulo = b?.nombre ?: nombre.ifBlank { "Otro banco" }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(fondo).padding(20.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Sello(b?.takeIf { it.conLogo }?.logo, b?.iniciales ?: selloDe(null, titulo), 42.dp, tinta)
        Texto(titulo, Modifier.weight(1f), 20.sp, tinta, peso = 700, familia = Ancha, lineas = 2, alto = 1.2f)
    }
}

/** Un saldo guardado, como se escribiría. */
internal fun escritoDelSaldo(centimos: Long) = if (centimos % 100 == 0L) "${centimos / 100}" else "${BigDecimal.valueOf(centimos, 2)}".replace('.', ',')

/** Escribir cuánto hay, o ponerlo al día. */
@Composable
internal fun PonerSaldo(h: HojaPatrimonio.Saldo, m: Mesa) {
    val c = m.patrimonio.cuentas.find { it.id == h.id }; val b = bancoDe(h.banco); val color = LocalPaleta.current
    if (c != null && m.tapado) {
        CabeceraDelBanco(b, c.nombre.orEmpty())
        ImporteOculto("lo que hay ahora")
        MostrarImportes(m)
        return
    }
    var nombre by rememberSaveable(h) { mutableStateOf(c?.nombre.orEmpty()) }
    var escrito by rememberSaveable(h) { mutableStateOf(c?.let { escritoDelSaldo(it.saldo) }.orEmpty()) }
    var probado by rememberSaveable(h) { mutableStateOf(false) }
    val saldo = remember(escrito) { leerSaldo(escrito) }; val sinNombre = b == null && nombre.isBlank()
    var interes by rememberSaveable(h) { mutableStateOf(c?.tae?.let(::escrita).orEmpty()) }
    val tae = leerTae(interes); val taeMal = interes.isNotBlank() && tae == null
    CabeceraDelBanco(b, nombre)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        ImporteGrande(escrito, "Saldo en euros", probado && saldo == null, { escrito = it }) { Signo("€") }
        Suave("lo que hay ahora", tamano = 16.sp)
        if (probado && saldo == null) Fallo("Escribe el saldo, por ejemplo 1.250,30")
    }
    Column {
        CampoTexto("Nombre", nombre, ejemplo = if (b == null) "Mi banco" else "Opcional: nómina, ahorro…") { nombre = it }
        if (probado && sinNombre) Fallo("Ponle un nombre")
        CampoTexto("Interés (TAE %)", interes, ejemplo = "Si da: 2,02", teclado = DECIMAL, maximo = 8) { interes = it }
        if (taeMal) Fallo("Escribe la TAE de 0 a 20, por ejemplo 2,02")
        interesAlMes(saldo ?: 0, tae)?.let { Suave("Da unos ${euros(it, m.tapado)} al mes, antes de impuestos. El saldo no cambia solo.", Modifier.padding(top = 8.dp), 14.sp, cifras = true) }
    }
    Principal(if (c == null) "Añadir" else "Guardar saldo", Modifier.fillMaxWidth()) { probado = true; if (saldo != null && !sinNombre && !taeMal) m.ponerSaldo(c?.id, h.banco, nombre, saldo, tae?.takeIf { it.signum() > 0 }) }
    if (c != null) {
        var seguro by remember { mutableStateOf(false) }
        if (seguro) Confirmar("Se quitará ${nombreDe(c)}${c.nombre?.takeIf { b != null }?.let { " ($it)" }.orEmpty()} de tu patrimonio. No se puede deshacer.", "Quitar", alNo = { seguro = false }) { m.borrar(c) }
        else Peligro("Quitar") { seguro = true }
    }
}
