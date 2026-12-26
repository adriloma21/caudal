package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.altoDelMapa
import com.suscripciones.calendario.cobros.conLetras
import com.suscripciones.calendario.cobros.cuando
import com.suscripciones.calendario.cobros.repartir
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Parte
import com.suscripciones.calendario.patrimonio.Plazo
import com.suscripciones.calendario.patrimonio.cambioEnPlazo
import com.suscripciones.calendario.patrimonio.Posicion
import com.suscripciones.calendario.patrimonio.Resumen
import com.suscripciones.calendario.patrimonio.clave
import com.suscripciones.calendario.patrimonio.dividendos
import com.suscripciones.calendario.patrimonio.gananciaConDividendos
import com.suscripciones.calendario.patrimonio.rentabilidadConDividendos
import com.suscripciones.calendario.patrimonio.evolucion
import com.suscripciones.calendario.patrimonio.resumenDe
import com.suscripciones.calendario.patrimonio.netoDe
import com.suscripciones.calendario.patrimonio.tieneDe
import com.suscripciones.calendario.ui.LocalHitos
import com.suscripciones.calendario.ui.hito
import com.suscripciones.calendario.ui.AlVolver
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Opciones
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Enlace
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.salida
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.tocable
import java.time.Instant
import kotlin.math.min
import com.suscripciones.calendario.ui.APARATO

/** Los tres apartados de la pestaña: así cada uno cabe en poco más de una pantalla. */
private enum class Apartado(val nombre: String) { RESUMEN("Resumen"), TENGO("Lo que tengo"), ANALIZAR("Analizar") }

/** La pestaña. Va dentro de la columna que ya se desplaza. */
@Composable
fun PestanaPatrimonio(m: Mesa, rollo: ScrollState) {
    if (m.patrimonio.vacio) return Vacia(m)
    val r = remember(m.patrimonio, m.mercado, m.cambios, m.hoy) { resumenDe(m.patrimonio, m.mercado, m.cambios, m.hoy) }
    var apartado by rememberSaveable { mutableStateOf(Apartado.RESUMEN) }
    val delTour = LocalHitos.current?.dentro
    // al cambiar de apartado lo de arriba no se mueve: si el otro es más corto, se le deja justo el hueco que falta para no saltar
    var alto by remember { mutableIntStateOf(0) }; var minimo by rememberSaveable { mutableIntStateOf(0) }
    fun ir(a: Apartado) { minimo = if (rollo.value == 0) 0 else alto - (rollo.maxValue - rollo.value); apartado = a }
    LaunchedEffect(delTour) { delTour?.let { ir(Apartado.entries[it]) } }
    // «atrás» vuelve primero al resumen
    AlVolver(apartado != Apartado.RESUMEN) { ir(Apartado.RESUMEN) }
    Column(Modifier.fillMaxWidth().heightIn(min = with(LocalDensity.current) { minimo.toDp() }).onSizeChanged { alto = it.height }, Arrangement.spacedBy(20.dp)) {
        Cabecera(r, m)
        Apartados(apartado, ::ir)
        when (apartado) {
            Apartado.RESUMEN -> ApartadoResumen(r, m)
            Apartado.TENGO -> ApartadoTengo(r, m)
            Apartado.ANALIZAR -> ApartadoAnalizar(r, m)
        }
    }
}

@Composable
private fun Apartados(elegido: Apartado, alElegir: (Apartado) -> Unit) {
    val opciones = Apartado.entries.map { it to it.nombre }
    if (letraGrande()) return Opciones(opciones, elegido, alElegir)
    val color = LocalPaleta.current
    Row(Modifier.fillMaxWidth().clip(CONTROL).background(color.superficie).padding(4.dp), Arrangement.spacedBy(4.dp)) {
        for ((a, nombre) in opciones) { val si = a == elegido
            Box(Modifier.weight(1f).tocable(rol = Role.Tab) { alElegir(a) }.semantics { selected = si }.clip(CONTROL).background(if (si) color.marcador else color.superficie).heightIn(min = 46.dp).padding(horizontal = 2.dp), Alignment.Center) {
                Texto(nombre, tamano = 14.sp, color = if (si) color.sobreMarcador else color.texto, peso = 600, lineas = 1)
            }
        }
    }
}

/** Lo de un vistazo: lo que toca hacer, cómo va y la meta. */
@Composable
private fun ApartadoResumen(r: Resumen, m: Mesa) {
    AvisoSaldos(m)
    AvisoAportaciones(m)
    Evolucion(r, m)
    Box(Modifier.hito("meta")) { TarjetaMeta(r, m) }
    if (m.sinPrecios && !m.actualizando) Fallo("No se han podido actualizar los precios. Se usan los últimos que se saben.")
}

/** Una sola gráfica: todo el patrimonio o solo las inversiones. Sin bancos ni deudas son lo mismo, y no hay que elegir. */
@Composable
private fun Evolucion(r: Resumen, m: Mesa) {
    val hayTotal = m.patrimonio.cuentas.isNotEmpty() || m.patrimonio.deudas.isNotEmpty(); val hayInversiones = r.abiertas.any { (it.valor ?: 0) > 0 }
    if (!hayTotal && !hayInversiones) return
    var soloInversiones by rememberSaveable { mutableStateOf(false) }
    var plazo by rememberSaveable { mutableStateOf(Plazo.ANO) }
    Column(Modifier.fillMaxWidth().hito("evolucion"), Arrangement.spacedBy(12.dp)) {
        if (hayTotal && hayInversiones) Opciones(listOf(false to "Todo", true to "Solo inversiones"), soloInversiones, { soloInversiones = it })
        else Titulo("Evolución")
        if (hayInversiones && (soloInversiones || !hayTotal)) {
            val dias = remember(m.patrimonio, m.mercado, m.cambios, m.hoy, plazo) { evolucion(m.patrimonio, m.mercado, m.cambios, m.hoy, plazo) }
            val cambio = remember(m.patrimonio, dias, plazo) { cambioEnPlazo(m.patrimonio, m.mercado, m.cambios, m.hoy, plazo, dias) }
            Grafica(dias, plazo, m.tapado, LocalPaleta.current.texto, cambio, 130.dp) { plazo = it }
            Suave("Has puesto ${euros(r.puesto, m.tapado)}" + (if (r.dividendos > 0) " y cobrado ${euros(r.dividendos, m.tapado)} en dividendos" else "") + (r.alAno?.let { ". Al año, ${tanto(it, 1)}" } ?: ""), tamano = 14.sp, cifras = true)
        } else TotalEnElTiempo(m, plazo, hayInversiones) { plazo = it }
    }
}

/** Cada inversión y cada banco. */
@Composable
private fun ApartadoTengo(r: Resumen, m: Mesa) {
    val bancos = m.patrimonio.enBancos; val cuentas = m.patrimonio.cuentas; val todo = r.valor + bancos
    val valoradas = remember(r) { r.abiertas.filter { (it.valor ?: 0) > 0 } }
    var vendidas by rememberSaveable { mutableStateOf(false) }
    if (r.abiertas.isNotEmpty()) Column {
        Titulo("Inversiones", Modifier.padding(bottom = 8.dp))
        // el mapa se ve de un golpe cuánto pesa cada una; debajo, todas con sus cifras
        if (valoradas.isNotEmpty()) Box(Modifier.padding(bottom = 12.dp).hito("mapa")) { Mapa(valoradas, todo, m) }
        for (p in r.abiertas) key(p.activo.id) { FilaInversion(p, p.valor?.takeIf { todo > 0 }?.let { it.toDouble() / todo }, m) }
    }
    if (cuentas.isEmpty()) Ir("banco", "Añadir un banco", "El dinero que tienes en cuentas") { m.abrir(HojaPatrimonio.Bancos) }
    else Column(Modifier.hito("bancos")) {
        Encabezado("Bancos") {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                // con uno solo basta con tocarlo
                if (cuentas.size > 1) Enlace("Actualizar saldos") { m.abrir(HojaPatrimonio.Saldos) }
                Enlace("Añadir banco") { m.abrir(HojaPatrimonio.Bancos) }
            }
        }
        for (c in cuentas.sortedByDescending { it.saldo }) key(c.id) { FilaCuenta(c, if (todo > 0) c.saldo.toDouble() / todo else null, m) }
    }
    val deudas = m.patrimonio.deudas
    if (deudas.isEmpty()) Ir("moneda", "Añadir una deuda", "Hipoteca o préstamo: se resta de tu total") { m.abrir(HojaPatrimonio.Deuda()) }
    else Column(Modifier.hito("deudas")) {
        Encabezado("Lo que debes") { Enlace("Añadir deuda") { m.abrir(HojaPatrimonio.Deuda()) } }
        for (d in deudas.sortedByDescending { it.pendiente }) key(d.id) { FilaDeuda(d, m) }
    }
    if (r.cerradas.isNotEmpty()) Column {
        val nombre = if (r.cerradas.any { soloTraspasada(it.activo) }) "ya vendidas o traspasadas" else "ya vendidas"
        Enlace(if (vendidas) "Ocultar las $nombre" else "Ver las $nombre (${r.cerradas.size})") { vendidas = !vendidas }
        if (vendidas) { Suave("Lo que ganaste o perdiste con cada una.", Modifier.padding(bottom = 4.dp), 14.sp); for (p in r.cerradas) key(p.activo.id) { FilaInversion(p, null, m) } }
    }
    if (m.patrimonio.activos.any { it.clave != null }) Precios(r, m)
}

/** El título de una lista con su control al lado o, si no cabe, debajo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Encabezado(titulo: String, control: @Composable () -> Unit) =
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Titulo(titulo, Modifier.align(Alignment.CenterVertically).padding(end = 12.dp))
        control()
    }

/** Las cuentas que se miran de vez en cuando, cada una en una línea. */
@Composable
private fun ApartadoAnalizar(r: Resumen, m: Mesa) {
    val bancos = m.patrimonio.enBancos; val partes = remember(r, bancos) { repartoCon(r.reparto, bancos) }
    Column(Modifier.hito("analizar"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AccesoObjetivo(r, m)
        AccesoProyeccion(r, m)
        AccesoComparar(r, m)
        AccesoInflacion(m)
        if (m.patrimonio.activos.isNotEmpty()) Ir("nota", "Ventas por año", "Lo ganado al vender y los dividendos") { m.abrir(HojaPatrimonio.Ventas) }
        Ir("renovar", "Apuntar un traspaso", "De un fondo a otro, con su fecha y su coste") { if (m.patrimonio.activos.any { it.clase == Clase.FONDO }) m.abrir(HojaPatrimonio.Traspaso) else m.traspasarA(null) }
    }
    if (partes.size > 1) Column { Titulo(if (bancos > 0) "Dónde está" else "Por clase", Modifier.padding(bottom = 8.dp)); Reparto(partes, m.tapado) }
}

@Composable
private fun Vacia(m: Mesa) {
    Texto("Patrimonio", Modifier.semantics { heading() }, 30.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
    Texto("Apunta tus fondos, ETF, acciones y criptos: cuándo compraste y a qué precio. Aquí verás cuánto valen ahora y cómo van. También el dinero que tengas en el banco.", tamano = 17.sp)
    Principal("Apunta tu primera compra", Modifier.fillMaxWidth()) { m.abrir(HojaPatrimonio.Buscar) }
    Ir("banco", "Añadir un banco", "El dinero que tienes en cuentas") { m.abrir(HojaPatrimonio.Bancos) }
    if (m.cuenta != null && m.copiaPorRecuperar) Enlace("Recuperar la copia de mi Drive", alTocar = m::recuperarCopia)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icono("candado", LocalPaleta.current.textoSuave, Modifier.padding(top = 1.dp), 18.dp)
        Suave("Se guarda cifrado en este ${APARATO}. Para saber los precios se pregunta por cada producto, nunca se dice cuánto tienes.", Modifier.weight(1f), 14.sp)
    }
}

@Composable
private fun Cabecera(r: Resumen, m: Mesa) = Column(Modifier.hito("patrimonio")) {
    val color = LocalPaleta.current; val conPrecio = r.abiertas.any { it.valor != null }; val cuentas = m.patrimonio.cuentas; val bancos = m.patrimonio.enBancos; val hayDeudas = m.patrimonio.deudas.isNotEmpty()
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Texto("Patrimonio", Modifier.weight(1f).semantics { heading() }, 18.sp, peso = 700, alto = 1.3f)
        Box(Modifier.tocable { m.tapar(!m.tapado) }.size(48.dp).clip(CONTROL).background(color.superficie).semantics { contentDescription = if (m.tapado) "Mostrar los importes" else "Ocultar los importes" }, Alignment.Center) { Icono(if (m.tapado) "ocultar" else "ver", color.texto, lado = 22.dp) }
    }
    if (conPrecio || cuentas.isNotEmpty() || hayDeudas) BasicText(
            euros(netoDe(r, m.patrimonio), m.tapado), Modifier.fillMaxWidth().padding(top = 4.dp), estiloDe(52.sp, peso = 700, familia = Ancha, cifras = true, alto = 1.1f, juntar = -.04f),
            // con la letra del móvil grande, el mínimo también tiene que caber
            maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased((18 / LocalDensity.current.fontScale.coerceAtLeast(1f)).sp, 52.sp, 1.sp),
        )
    // con deudas, lo de arriba es el resultado: aquí, de dónde sale
    if (hayDeudas) Texto("Tienes ${euros(tieneDe(r, m.patrimonio), m.tapado)} y debes ${euros(m.patrimonio.debe, m.tapado)}", Modifier.padding(top = 4.dp), 15.sp, peso = 600, cifras = true)
    if (cuentas.isNotEmpty()) Suave((if (conPrecio) "${euros(r.valor, m.tapado)} invertidos y " else "") + "${euros(bancos, m.tapado)} en bancos", Modifier.padding(top = 4.dp), 15.sp, cifras = true)
    if (conPrecio) {
        Variacion(r.gananciaConDividendos, r.rentabilidadConDividendos, m.tapado, Modifier.padding(top = 6.dp), if (cuentas.isEmpty() && !hayDeudas) "en total" else "invirtiendo", 17.sp)
        // un sábado, el último cambio es el del viernes
        r.hoy?.let { Variacion(it, parteDeHoy(r.valor, it), m.tapado, Modifier.padding(top = 2.dp), if (r.abiertas.any { p -> p.hoy != null && p.precio?.dia == m.hoy }) "hoy" else "el último día", 15.sp, 500) }
        if (r.sinPrecio.isNotEmpty()) Suave("No cuenta ${inversiones(r.sinPrecio.size)} sin precio.", tamano = 15.sp)
    } else if (m.patrimonio.activos.isNotEmpty()) Suave(if (r.abiertas.isEmpty()) "Ahora mismo no tienes nada invertido." else if (m.actualizando) "Buscando los precios…" else "Todavía no se sabe el precio de lo que tienes. Actualiza o ponlo tú.", Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, 16.sp)
}

/** Una parte de todo el patrimonio, con su nombre. */
internal data class Trozo(val nombre: String, val valor: Long, val peso: Double)
internal fun repartoCon(partes: List<Parte>, bancos: Long): List<Trozo> {
    val todo = partes.sumOf { it.valor } + bancos; if (todo <= 0) return emptyList()
    return (partes.map { it.clase.plural to it.valor } + listOf("Bancos" to bancos).filter { it.second > 0 }).sortedByDescending { it.second }.map { (nombre, v) -> Trozo(nombre, v, v.toDouble() / todo) }
}

private const val HUECO = 4f
/** En qué está el dinero: cada inversión ocupa según lo que vale. */
@Composable
private fun Mapa(posiciones: List<Posicion>, total: Long, m: Mesa) {
    val alto = altoDelMapa(posiciones.size); val letra = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().height(alto.dp)) {
        val ancho = maxWidth.value
        val parcelas = remember(posiciones, ancho, letra) { repartir(posiciones.map { (it.valor ?: 0).toDouble() }, ancho + HUECO, alto + HUECO, letra) }; val escritas = conLetras(parcelas, letra)
        // el importe en grande, solo mientras quepa en todas las que valen más
        val grandes = parcelas.takeWhile { it.alto - HUECO >= 110 * letra }.size
        for (parcela in parcelas) key(posiciones[parcela.i].activo.id) {
            val p = posiciones[parcela.i]; val a = p.activo; val fondo = colorDe(a); val tinta = tintaSobre(fondo); val suPeso = peso((p.valor ?: 0).toDouble() / total); val importe = euros(p.valor ?: 0)
            val w = parcela.ancho - HUECO; val h = parcela.alto - HUECO; val escrito = parcela.i < escritas
            val salida = salida(); val abrir = { m.abrir(HojaPatrimonio.Inversion(a.id)) }
            Box(
                Modifier.offset(parcela.x.dp, parcela.y.dp).size(w.dp, h.dp).then(salida.hueco).then(salida.toque).tocable(alTocar = abrir).clip(RoundedCornerShape(12.dp)).background(fondo)
                    .clearAndSetSemantics { contentDescription = if (m.tapado) "${a.nombre}, $suPeso" else "${a.nombre}, $importe, $suPeso"; role = Role.Button; onClick { abrir(); true } }.padding(if (escrito) 10.dp else 0.dp),
                if (escrito) Alignment.TopStart else Alignment.Center,
            ) {
                // en una parcela sin letras, dos de la misma gestora no se distinguirían por el logo: allí va la sigla
                val suLogo = logoDe(a); val repetido = suLogo != null && posiciones.count { logoDe(it.activo) == suLogo } > 1
                // el logo, si cabe encima de las letras
                val logo = if (escrito) minOf(42f, h - 28 - 46 * letra) else minOf(34f, w * .8f, h * .8f)
                if (logo >= 15) Sello(if (escrito || !repetido) suLogo else null, remember(a.sigla, a.nombre) { selloDe(a.sigla, a.nombre) }, logo.dp, tinta, salida.parte("logo"))
                if (escrito) Column(Modifier.align(Alignment.BottomStart)) {
                    Texto(a.nombre, salida.parte("nombre"), 14.sp, tinta, peso = 600, lineas = 1 + ((h - 70 - 46 * letra) / (17 * letra)).toInt().coerceIn(0, 2), alto = 1.15f, alMedir = salida.nombre.alMedir)
                    BasicText(if (m.tapado) suPeso else importe, salida.parte("precio"), style = estiloDe(28.sp, tinta, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.03f), onTextLayout = salida.precio.alMedir, maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased((12 / letra.coerceAtLeast(1f)).sp, if (parcela.i < grandes) 28.sp else 20.sp, 1.sp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Reparto(partes: List<Trozo>, tapado: Boolean) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
    for (p in partes) Column(Modifier.semantics(mergeDescendants = true) { }, Arrangement.spacedBy(5.dp)) {
        FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Texto(p.nombre, Modifier.padding(end = 12.dp), 14.sp); Texto(if (tapado) peso(p.peso) else "${euros(p.valor)} · ${peso(p.peso)}", tamano = 14.sp, peso = 500, cifras = true) }
        Box(Modifier.fillMaxWidth(p.peso.toFloat().coerceIn(0f, 1f)).widthIn(min = 6.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(LocalPaleta.current.marcador))
    }
}

/** De cuándo son los precios, y ponerlos al día. */
@Composable
private fun Precios(r: Resumen, m: Mesa) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val consultado = m.mercado.consultado; val viejo = r.precioMasViejo
    val cuando = remember(consultado) { if (consultado > 0) "Precios consultados el ${cuando(Instant.ofEpochMilli(consultado).toString())}." else "Los precios aún no se han consultado." }
    Suave(cuando + if (viejo != null && atrasado(viejo, m.hoy)) " El más antiguo es ${cuandoEs(viejo, m.hoy)}: algunos fondos lo publican con días de retraso." else "", tamano = 14.sp)
    if (m.sinPrecios && !m.actualizando) Fallo("No se han podido actualizar. Se usan los últimos que se saben.")
    val color = LocalPaleta.current
    Row(
        Modifier.alpha(if (m.actualizando) .5f else 1f).tocable(puede = !m.actualizando, alTocar = m::actualizar).clip(CONTROL).background(color.superficie).heightIn(min = 48.dp).padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) { Icono("actualizar", color.texto, lado = 18.dp); Texto(if (m.actualizando) "Actualizando…" else "Actualizar precios", tamano = 14.sp, peso = 600, lineas = 1) }
    Suave("Son orientativos: vienen de Yahoo Finance y CoinGecko y pueden llegar con retraso.")
}
