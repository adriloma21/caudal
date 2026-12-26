package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.DIAS_POSIBLES
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.ClaseDeSitio
import com.suscripciones.calendario.patrimonio.FormularioMudanza
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Lugar
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Mudanza
import com.suscripciones.calendario.patrimonio.Sitio
import com.suscripciones.calendario.patrimonio.SitioEscrito
import com.suscripciones.calendario.patrimonio.conMudanza
import com.suscripciones.calendario.patrimonio.formularioDeMudanza
import com.suscripciones.calendario.patrimonio.nombreDe
import com.suscripciones.calendario.patrimonio.porLugar
import com.suscripciones.calendario.patrimonio.sinMudanza
import com.suscripciones.calendario.patrimonio.textoCantidad
import com.suscripciones.calendario.patrimonio.vistaDeMudanza
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CampoDia
import com.suscripciones.calendario.ui.CampoElegir
import com.suscripciones.calendario.ui.CampoTexto
import com.suscripciones.calendario.ui.DECIMAL
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Opciones
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.tocable
import java.time.LocalDate
import kotlin.random.Random

private val DESTINOS = ClaseDeSitio.entries.map { it to it.nombre }
private fun comoSeLlama(l: Lugar?) = l?.let(::nombreDe) ?: "Sin indicar"

/** Para que lo escrito no se pierda al girar el móvil. */
private val GUARDADO = listSaver<FormularioMudanza, String?>(
    save = { f -> listOf("${f.dia}", f.cantidad, f.de?.clave, f.de?.nombre, f.a.clase?.name, f.a.cual, f.a.nombre, f.a.era?.clave, f.a.era?.nombre, f.comision) },
    restore = { l ->
        FormularioMudanza(
            LocalDate.parse(l[0]!!), l[1]!!, l[2]?.let { Lugar(it, l[3]) },
            SitioEscrito(l[4]?.let(ClaseDeSitio::valueOf), l[5], l[6]!!, l[7]?.let { Lugar(it, l[8]) }), l[9]!!,
        )
    },
)

/** Pasar criptos de un sitio a otro: nueva o, con `id`, corregida. */
@Composable
internal fun HojaMudanza(a: Activo, id: String?, m: Mesa) {
    if (m.tapado && a.mudanzas.any { it.id == id }) {
        Texto(a.nombre, tamano = 17.sp, peso = 600)
        ImporteOculto("las que moviste")
        MostrarImportes(m)
        return
    }
    var f by rememberSaveable(a.id, id, stateSaver = GUARDADO) { mutableStateOf(formularioDeMudanza(a, m.hoy, a.mudanzas.find { it.id == id })) }
    val suyo = rememberSaveable(a.id, id) { id ?: "m${Random.nextLong().toULong().toString(36)}" }
    var intentos by rememberSaveable(a.id, id) { mutableIntStateOf(0) }
    val v = remember(a, f, m.hoy, suyo) { vistaDeMudanza(a, f, m.hoy, suyo) }; val probado = intentos > 0
    val fallos = listOf(v.falloDia, falloTapado(v.falloCantidad, m.tapado), v.falloDestino, v.falloComision)
    // al guardar con algo mal, lleva hasta lo primero que haya que corregir
    val sitios = remember { List(fallos.size) { BringIntoViewRequester() } }
    LaunchedEffect(intentos) { if (probado) fallos.indexOfFirst { it != null }.takeIf { it >= 0 }?.let { sitios[it].bringIntoView() } }
    @Composable fun fallo(i: Int) = Fallo(fallos[i].takeIf { probado })

    Texto(a.nombre, tamano = 17.sp, peso = 600)
    Suave("Para cuando pasas criptos de un exchange a tu wallet, o al revés. No es una venta: no ganas ni pierdes nada.", tamano = 14.sp)
    Column(Modifier.bringIntoViewRequester(sitios[0])) {
        CampoDia("Día", f.dia, m.hoy, DIAS_POSIBLES.start..m.hoy) { f = f.copy(dia = it) }
        fallo(0)
    }
    Column(Modifier.bringIntoViewRequester(sitios[1])) {
        val salen = remember(a, f.de, suyo) { (porLugar(a.copy(mudanzas = a.mudanzas.filter { it.id != suyo })).partes.map { it.first } + f.de).distinct() }
        CampoElegir("Salen de", salen.map { it to comoSeLlama(it) }, f.de) { f = f.copy(de = it) }
        CampoTexto("Cuántas salen", f.cantidad, Modifier.padding(top = 8.dp), "0", DECIMAL, 24) { f = f.copy(cantidad = it) }
        fallo(1)
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Suave("Ese día tenías ${cantidadDe(v.disponible, m.tapado)} allí", Modifier.weight(1f), 14.sp, cifras = true)
            if (v.disponible.signum() > 0 && !m.tapado) Boton("Todas") { f = f.copy(cantidad = escrita(v.disponible)) }
        }
    }
    Column(Modifier.bringIntoViewRequester(sitios[2])) {
        val s = f.a; val clase = s.clase
        Titulo("Van a", Modifier.padding(bottom = 8.dp))
        Opciones(DESTINOS, clase) { if (it != clase) f = f.copy(a = SitioEscrito(it)) }
        if (clase != null) {
            val cuales = remember(clase) { Sitio.entries.filter { it.clase == clase }.map<Sitio, Pair<String?, String>> { it.clave to it.nombre } + (clase.clave to clase.otro) }
            CampoElegir(if (clase == ClaseDeSitio.WALLET) "Wallet" else "Exchange", cuales, s.cual, Modifier.padding(top = 8.dp), "Elegir") { f = f.copy(a = s.copy(cual = it)) }
            if (s.esOtro) CampoTexto("Nombre", s.nombre, ejemplo = if (clase == ClaseDeSitio.WALLET) "Mi wallet" else "Mi exchange") { f = f.copy(a = s.copy(nombre = it)) }
        }
        fallo(2)
    }
    Column(Modifier.bringIntoViewRequester(sitios[3])) {
        CampoTexto("Comisión de red", f.comision, Modifier, "Opcional", DECIMAL, 24) { f = f.copy(comision = it) }
        fallo(3)
        Suave("Lo que se queda por el camino, en ${a.sigla ?: "la propia cripto"} y contado dentro de las que salen.", Modifier.padding(top = 8.dp), 14.sp)
        val mudanza = v.mudanza
        if (mudanza != null && v.llegan != null) Texto("Llegan ${textoCantidad(v.llegan)} a ${comoSeLlama(mudanza.a)}", Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, peso = 600, cifras = true)
    }
    Principal(if (id == null) "Guardar cambio de sitio" else "Guardar cambios", Modifier.fillMaxWidth()) {
        intentos++
        v.mudanza?.let { nueva -> m.guardar { p -> conMudanza(p, a.id, nueva) }; m.cerrar() }
    }
}

/** En la ficha de una cripto: los cambios de sitio apuntados y el botón para apuntar otro. */
@Composable
internal fun SeccionMudanzas(a: Activo, m: Mesa) {
    val hay = remember(a) { porLugar(a).partes.isNotEmpty() }
    if (!hay && a.mudanzas.isEmpty()) return
    val lista = remember(a.mudanzas) { a.mudanzas.sortedByDescending { it.dia } }
    var aBorrar by remember(a.id) { mutableStateOf<String?>(null) }
    Column {
        Titulo("Cambios de sitio", Modifier.padding(bottom = 4.dp))
        if (lista.isNotEmpty()) Suave("Toca uno para corregirlo.", Modifier.padding(bottom = 4.dp), 14.sp)
        for (t in lista) key(t.id) {
            UnCambio(t, m, { m.abrir(HojaPatrimonio.Mudanza(a.id, t.id)) }) { aBorrar = t.id }
            if (aBorrar == t.id) Column(Modifier.padding(bottom = 12.dp)) {
                Confirmar("¿Borrar este cambio de sitio? Las criptos vuelven a donde estaban.", "Borrar", alNo = { aBorrar = null }) { m.guardar { p -> sinMudanza(p, a.id, t.id) }; aBorrar = null }
            }
            Raya()
        }
        if (hay) Ir("renovar", "Mover de sitio", "De un exchange a tu wallet, o al revés") { m.abrir(HojaPatrimonio.Mudanza(a.id)) }
    }
}

@Composable
private fun UnCambio(t: Mudanza, m: Mesa, corregir: () -> Unit, borrar: () -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f).tocable("Corregir", alTocar = corregir).heightIn(min = 64.dp).padding(vertical = 10.dp), Arrangement.Center) {
        Texto("De ${comoSeLlama(t.de)} a ${comoSeLlama(t.a)}", peso = 600, alto = 1.3f)
        Suave(fechaCompleta(t.dia), tamano = 14.sp)
        Suave(if (m.tapado) TAPADO else textoCantidad(t.cantidad) + if (t.comision.signum() > 0) ", comisión de red ${textoCantidad(t.comision)}" else "", tamano = 14.sp, cifras = true)
    }
    Box(Modifier.tocable(alTocar = borrar).size(48.dp).semantics { contentDescription = "Borrar el cambio de sitio del ${fechaCompleta(t.dia)}" }, Alignment.Center) { Icono("borrar", LocalPaleta.current.textoSuave, lado = 19.dp) }
}
