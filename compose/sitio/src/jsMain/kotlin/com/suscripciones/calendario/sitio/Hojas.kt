package com.suscripciones.calendario.sitio

import com.suscripciones.calendario.ui.Opciones
import com.suscripciones.calendario.ui.Pista
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.pantallas.patrimonio.AVISO_IRPF
import com.suscripciones.calendario.pantallas.patrimonio.nombreDe
import org.jetbrains.compose.web.attributes.type
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.ModeloPatrimonio
import com.suscripciones.calendario.cobros.DIAS_POSIBLES
import com.suscripciones.calendario.cobros.diaYMes
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.cobros.leerImporte
import com.suscripciones.calendario.pantallas.patrimonio.Banco
import com.suscripciones.calendario.pantallas.patrimonio.OTRA
import com.suscripciones.calendario.pantallas.patrimonio.PLAZOS
import com.suscripciones.calendario.pantallas.patrimonio.RENTABILIDADES
import com.suscripciones.calendario.pantallas.patrimonio.alMesEscrito
import com.suscripciones.calendario.pantallas.patrimonio.anosDeVentas
import com.suscripciones.calendario.pantallas.patrimonio.bancoDe
import com.suscripciones.calendario.pantallas.patrimonio.cantidadDe
import com.suscripciones.calendario.pantallas.patrimonio.comoSeEscribe
import com.suscripciones.calendario.pantallas.patrimonio.comoSeLlama
import com.suscripciones.calendario.pantallas.patrimonio.cuandoSeLlega
import com.suscripciones.calendario.pantallas.patrimonio.dentroDe
import com.suscripciones.calendario.pantallas.patrimonio.enCifra
import com.suscripciones.calendario.pantallas.patrimonio.escrita
import com.suscripciones.calendario.pantallas.patrimonio.estadoDelReparto
import com.suscripciones.calendario.pantallas.patrimonio.euros
import com.suscripciones.calendario.pantallas.patrimonio.eurosConSigno
import com.suscripciones.calendario.pantallas.patrimonio.falloTapado
import com.suscripciones.calendario.pantallas.patrimonio.hasta
import com.suscripciones.calendario.pantallas.patrimonio.inversiones
import com.suscripciones.calendario.pantallas.patrimonio.origenDe
import com.suscripciones.calendario.pantallas.patrimonio.paraLlegar
import com.suscripciones.calendario.pantallas.patrimonio.peso
import com.suscripciones.calendario.pantallas.patrimonio.precioDe
import com.suscripciones.calendario.pantallas.patrimonio.tanto
import com.suscripciones.calendario.pantallas.patrimonio.textoDelPrecio
import com.suscripciones.calendario.pantallas.patrimonio.textoDesvio
import com.suscripciones.calendario.pantallas.patrimonio.textoSuma
import com.suscripciones.calendario.pantallas.patrimonio.yaEsteAno
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.ClaseDeSitio
import com.suscripciones.calendario.patrimonio.Comparacion
import com.suscripciones.calendario.patrimonio.DeDonde
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.IPC_CONOCIDO
import com.suscripciones.calendario.patrimonio.Lugar
import com.suscripciones.calendario.patrimonio.Meta
import com.suscripciones.calendario.patrimonio.Movimiento
import com.suscripciones.calendario.patrimonio.Plan
import com.suscripciones.calendario.patrimonio.RENTABILIDAD_MAXIMA
import com.suscripciones.calendario.patrimonio.Sitio
import com.suscripciones.calendario.patrimonio.SitioEscrito
import com.suscripciones.calendario.patrimonio.aporteDe
import com.suscripciones.calendario.patrimonio.avanceDe
import com.suscripciones.calendario.patrimonio.cantidadPara
import com.suscripciones.calendario.patrimonio.compraDentroDe
import com.suscripciones.calendario.patrimonio.conAportacion
import com.suscripciones.calendario.patrimonio.conDividendo
import com.suscripciones.calendario.patrimonio.conMudanza
import com.suscripciones.calendario.patrimonio.conPlan
import com.suscripciones.calendario.patrimonio.clave
import com.suscripciones.calendario.patrimonio.dividendosDe
import com.suscripciones.calendario.patrimonio.dividendosEsteAno
import com.suscripciones.calendario.patrimonio.dondeMeter
import com.suscripciones.calendario.patrimonio.enCentimos
import com.suscripciones.calendario.patrimonio.formularioDeMudanza
import com.suscripciones.calendario.patrimonio.frenteAlIndice
import com.suscripciones.calendario.patrimonio.ganadoEsteAno
import com.suscripciones.calendario.patrimonio.haraFalta
import com.suscripciones.calendario.patrimonio.interesAlAno
import com.suscripciones.calendario.patrimonio.interesAlMes
import com.suscripciones.calendario.patrimonio.irpfDeLaVenta
import com.suscripciones.calendario.patrimonio.leerInflacion
import com.suscripciones.calendario.patrimonio.leerPorcentaje
import com.suscripciones.calendario.patrimonio.leerRentabilidad
import com.suscripciones.calendario.patrimonio.leerSaldo
import com.suscripciones.calendario.patrimonio.leerTae
import com.suscripciones.calendario.patrimonio.nombreDe
import com.suscripciones.calendario.patrimonio.ponerObjetivos
import com.suscripciones.calendario.patrimonio.porLugar
import com.suscripciones.calendario.patrimonio.porcentajesDe
import com.suscripciones.calendario.patrimonio.posicionDe
import com.suscripciones.calendario.patrimonio.primerAnoConDividendos
import com.suscripciones.calendario.patrimonio.proyectar
import com.suscripciones.calendario.patrimonio.regalosDe
import com.suscripciones.calendario.patrimonio.repartoObjetivo
import com.suscripciones.calendario.patrimonio.resumenDe
import com.suscripciones.calendario.patrimonio.ritmoDeAhorro
import com.suscripciones.calendario.patrimonio.simularVenta
import com.suscripciones.calendario.patrimonio.sinDividendo
import com.suscripciones.calendario.patrimonio.textoCantidad
import com.suscripciones.calendario.patrimonio.ventasDe
import com.suscripciones.calendario.patrimonio.vistaDeMudanza
import com.suscripciones.calendario.patrimonio.vistaDividendo
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import kotlin.math.abs
import kotlin.random.Random
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.onSubmit
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** Lo de dentro de cada hoja de Patrimonio, salvo la ficha de una inversión, que va al lado. */
@Composable
fun HojaDe(p: ModeloPatrimonio, h: HojaPatrimonio) {
    fun activo(id: String) = p.patrimonio.activos.find { it.id == id }
    when (h) {
        is HojaPatrimonio.Inversion -> Unit
        HojaPatrimonio.Buscar -> BuscarInversion(p)
        is HojaPatrimonio.Apuntar -> ApuntarInversion(p)
        is HojaPatrimonio.Precio -> activo(h.id)?.let { PonerPrecio(p, it) }
        HojaPatrimonio.Ventas -> VentasPorAno(p)
        HojaPatrimonio.Traspaso -> ElegirDestino(p)
        HojaPatrimonio.Bancos -> ElegirBanco(p)
        is HojaPatrimonio.Saldo -> PonerSaldo(p, h)
        is HojaPatrimonio.Deuda -> HojaDeuda(p, h)
        is HojaPatrimonio.Dividendo -> activo(h.activo)?.let { HojaDividendo(p, it, h.id) }
        is HojaPatrimonio.Mudanza -> activo(h.activo)?.let { HojaMudanza(p, it, h.id) }
        is HojaPatrimonio.Plan -> activo(h.activo)?.let { HojaPlan(p, it) }
        HojaPatrimonio.Objetivo -> HojaObjetivo(p)
        HojaPatrimonio.Meta -> HojaMeta(p)
        HojaPatrimonio.Comparar -> HojaComparar(p)
        HojaPatrimonio.Proyeccion -> HojaProyeccion(p)
        is HojaPatrimonio.Simular -> activo(h.activo)?.let { HojaSimular(p, it) }
        HojaPatrimonio.Inflacion -> HojaInflacion(p)
        HojaPatrimonio.Saldos -> PonerSaldos(p)
    }
}

/** Abre la compra con lo de la aportación ya escrito. */
internal fun apuntarAportacion(p: ModeloPatrimonio, a: Activo, plan: Plan, toca: LocalDate) {
    p.apuntarEn(a, Movimiento.COMPRA)
    p.formulario?.let { p.escribir(it.conAportacion(plan.euros, toca, a.clave?.let { c -> p.mercado.series[c] })) }
}

/** La cifra grande que contesta a lo que se ha venido a preguntar. */
@Composable
private fun Respuesta(cifra: String, debajo: String, mal: Boolean = false) = Div({ classes("respuesta"); attr("aria-live", "polite") }) {
    Span({ classes("cifra", "grande"); if (mal) classes("mal") }) { Text(cifra) }
    Span({ classes("suave") }) { Text(debajo) }
}

/** Un formulario que se manda con Intro. */
@Composable
internal fun Formu(alMandar: () -> Unit, contenido: @Composable () -> Unit) = Form(attrs = { classes("formulario"); attr("novalidate", ""); onSubmit { it.preventDefault(); alMandar() } }) { contenido() }

@Composable
private fun Mandar(texto: String, puede: Boolean = true) = Button({ classes("boton", "negro", "guardar"); type(ButtonType.Submit); if (!puede) attr("disabled", "") }) { Text(texto) }

internal fun saldoEscrito(centimos: Long) = if (centimos % 100 == 0L) "${centimos / 100}" else "${BigDecimal.valueOf(centimos, 2)}".replace('.', ',')

/* ── los bancos ── */

@Composable
private fun Elegible(nombre: String, detalle: String?, b: Banco?, alTocar: () -> Unit) = Boton("renglon", alTocar = alTocar) {
    InsigniaBanco(b, nombre)
    Span({ classes("renglon-texto") }) { Span({ classes("fuerte") }) { Text(nombre) }; if (detalle != null) Span({ classes("suave", "menor") }) { Text(detalle) } }
}

@Composable
private fun ElegirBanco(p: ModeloPatrimonio) {
    Pista("El saldo lo escribes tú. La app no se conecta con tu banco ni te pide sus claves.")
    Div({ classes("rejilla") }) {
        for (b in Banco.entries) key(b) { Elegible(b.nombre, null, b) { p.abrir(HojaPatrimonio.Saldo(b.clave)) } }
        Elegible("Otro banco", "O dinero en efectivo", null) { p.abrir(HojaPatrimonio.Saldo(null)) }
    }
}

@Composable
private fun PonerSaldo(p: ModeloPatrimonio, h: HojaPatrimonio.Saldo) {
    val c = p.patrimonio.cuentas.find { it.id == h.id }; val b = bancoDe(h.banco)
    if (c != null && p.tapado) {
        val suyo = b?.nombre ?: c.nombre.orEmpty().ifBlank { "Otro banco" }
        Div({ classes("fila") }) { InsigniaBanco(b, suyo, 40); Span({ classes("fuerte") }) { Text(suyo) } }
        ImporteOculto("lo que hay ahora")
        MostrarImportes(p)
        return
    }
    var nombre by remember(h) { mutableStateOf(c?.nombre.orEmpty()) }
    var escrito by remember(h) { mutableStateOf(if (c == null) "" else saldoEscrito(c.saldo)) }
    var probado by remember(h) { mutableStateOf(false) }
    var interes by remember(h) { mutableStateOf(c?.tae?.let(::escrita).orEmpty()) }
    val titulo = b?.nombre ?: nombre.ifBlank { "Otro banco" }
    Formu({
        probado = true
        // se lee al momento: la pantalla puede ir un paso por detrás de lo escrito
        val saldo = leerSaldo(escrito); val tae = leerTae(interes)
        if (saldo != null && !(b == null && nombre.isBlank()) && (interes.isBlank() || tae != null)) p.ponerSaldo(c?.id, h.banco, nombre, saldo, tae?.takeIf { it.signum() > 0 })
    }) {
        Div({ classes("fila") }) { InsigniaBanco(b, titulo, 40); Span({ classes("fuerte") }) { Text(titulo) } }
        val saldo = leerSaldo(escrito); val tae = leerTae(interes)
        ImporteGrande(escrito, "Saldo en euros", probado && saldo == null, { escrito = it }, foco = true)
        Div({ classes("suave") }) { Text("lo que hay ahora") }
        if (probado && saldo == null) Fallo("Escribe el saldo, por ejemplo 1.250,30")
        Campo("Nombre", nombre, if (b == null) "Mi banco" else "Opcional: nómina, ahorro…") { nombre = it }
        if (probado && b == null && nombre.isBlank()) Fallo("Ponle un nombre")
        Campo("Interés (TAE %)", interes, "Si da: 2,02", maximo = 8, teclado = "decimal") { interes = it }
        if (interes.isNotBlank() && tae == null) Fallo("Escribe la TAE de 0 a 20, por ejemplo 2,02")
        interesAlMes(saldo ?: 0, tae)?.let { Pista("Da unos ${euros(it, p.tapado)} al mes, antes de impuestos. El saldo no cambia solo.") }
        Mandar(if (c == null) "Añadir" else "Guardar saldo")
        if (c != null) Borrable("Quitar", "Se quitará ${nombreDe(c)}${c.nombre?.takeIf { b != null }?.let { " ($it)" }.orEmpty()} de tu patrimonio. No se puede deshacer.") { p.borrar(c) }
    }
}

/* ── la aportación de cada mes ── */

private val DIAS_DEL_MES = (1..31).map { it to "El día $it" }

@Composable
private fun HojaPlan(p: ModeloPatrimonio, a: Activo) {
    val plan = a.plan
    if (plan != null && p.tapado) {
        Div({ classes("fuerte") }) { Text(a.nombre) }
        ImporteOculto("cada mes")
        MostrarImportes(p)
        return
    }
    var escrito by remember(a.id) { mutableStateOf(plan?.let { saldoEscrito(it.euros) }.orEmpty()) }
    var dia by remember(a.id) { mutableStateOf(plan?.diaDelMes ?: p.hoy.dayOfMonth) }
    var probado by remember(a.id) { mutableStateOf(false) }
    val mal = probado && leerImporte(escrito) == null
    Formu({ probado = true; leerImporte(escrito)?.let { cuanto -> cambiarActivo(p, a.id) { it.conPlan(cuanto, dia, p.hoy) }; p.cerrar() } }) {
        Div({ classes("fuerte") }) { Text(a.nombre) }
        ImporteGrande(escrito, "Cuánto quieres poner cada mes", mal, { escrito = it }, foco = true)
        Div({ classes("suave") }) { Text("cada mes") }
        if (mal) Fallo("Escribe cuánto, por ejemplo 150")
        CampoElegir("Qué día", DIAS_DEL_MES, dia) { dia = it }
        Pista("Ese día aparecerá un aviso en Patrimonio para que apuntes la compra. En los meses más cortos, el último día. La app no compra nada ni mueve tu dinero.")
        Mandar("Guardar aviso")
        if (plan != null) Boton("enlace mal centro-boton", alTocar = { cambiarActivo(p, a.id) { it.copy(plan = null) }; p.cerrar() }) { Icono("borrar", 16); Text("Quitar el aviso") }
    }
}

/* ── el reparto que se quiere ── */

@Composable
private fun HojaObjetivo(p: ModeloPatrimonio) {
    val r = remember(p.patrimonio, p.mercado, p.cambios, p.hoy) { resumenDe(p.patrimonio, p.mercado, p.cambios, p.hoy) }
    val guardados = remember(p.patrimonio) { porcentajesDe(p.patrimonio) }
    var escritos by remember { mutableStateOf(porcentajesDe(p.patrimonio).mapValues { it.value.toString() }) }
    var dinero by remember { mutableStateOf("") }
    // con el reparto ya puesto, lo que se viene a mirar es dónde meter; si no, primero se pone
    val primeroDinero = remember { porcentajesDe(p.patrimonio).values.sum() == 100 }
    fun leidos() = escritos.mapNotNull { (id, t) -> leerPorcentaje(t)?.let { id to it } }.toMap()
    val porcentajes = leidos()
    val mal = escritos.values.any { it.isNotBlank() && leerPorcentaje(it) == null }
    val o = repartoObjetivo(r, porcentajes)
    val filas = remember(r, guardados) { repartoObjetivo(r, guardados).filas }

    Pista("Di cuánto quieres que pese cada inversión en todo lo que tienes invertido. El dinero de los bancos no cuenta.")
    if (primeroDinero) DondeMeter(p, o, dinero) { dinero = it }
    H3 { Text("Tu reparto") }
    for (f in filas) key(f.activo.id) {
        val ahora = o.filas.find { it.activo.id == f.activo.id }
        Div({ classes("objetivo") }) {
            Div({ classes("fila", "entre") }) {
                Span({ classes("linea-texto") }) {
                    Span({ classes("fuerte") }) { Text(f.activo.nombre) }
                    val suPeso = f.peso
                    Span({ classes("suave", "menor") }) { Text(if (suPeso == null) "Sin precio" else "Ahora ${peso(suPeso)}" + (ahora?.puntos?.let { ", ${textoDesvio(it)}" } ?: "")) }
                }
                Span({ classes("fila", "corta") }) {
                    Input(InputType.Text) {
                        value(escritos[f.activo.id].orEmpty()); placeholder("—"); attr("inputmode", "numeric"); attr("maxlength", "3"); attr("aria-label", "Porcentaje que quieres de ${f.activo.nombre}")
                        onInput { e -> escritos = escritos + (f.activo.id to e.value.filter { c -> c in '0'..'9' }) }
                    }
                    Text("%")
                }
            }
            // lo que pesa, como barra, y lo que se quiere, como marca
            Div({ classes("barra-objetivo") }) {
                Span({ classes("tiene"); style { property("width", "${((f.peso ?: 0.0) * 100).toInt().coerceIn(0, 100)}%") } })
                ahora?.objetivo?.let { quiere -> Span({ classes("quiere"); style { property("left", "${quiere.coerceIn(0, 100)}%") } }) }
            }
        }
    }
    Div({ classes("fuerte"); if (o.suma > 100) classes("mal"); attr("aria-live", "polite") }) { Text(textoSuma(o.suma)) }
    if (mal) Fallo("Los porcentajes son números enteros de 0 a 100.")
    if (o.suma == 100 && o.filas.any { it.objetivo == null && (it.peso ?: 0.0) > 0 }) Pista("Las que dejas sin porcentaje cuentan como 0\u00a0%: no se les mete dinero.")
    if (!primeroDinero) DondeMeter(p, o, dinero) { dinero = it }
    Principal("Guardar reparto", !mal && o.suma <= 100 && (porcentajes.isNotEmpty() || guardados.isNotEmpty())) {
        val ahora = leidos(); p.guardar { ponerObjetivos(it, ahora) }; p.cerrar()
    }
    if (guardados.isNotEmpty()) Borrable("Quitar el reparto", "Se borrarán los porcentajes de todas tus inversiones.", "Quitar") { p.guardar { ponerObjetivos(it, emptyMap()) }; p.cerrar() }
    Pista("Es una cuenta hecha con tus porcentajes, no un consejo de inversión. No tiene en cuenta comisiones ni impuestos.")
}

@Composable
private fun DondeMeter(p: ModeloPatrimonio, o: com.suscripciones.calendario.patrimonio.RepartoObjetivo, escrito: String, alCambiar: (String) -> Unit) {
    H3 { Text("¿Cuánto vas a meter?") }
    if (!o.sirve) {
        Pista(if (o.sinPrecio.isNotEmpty()) "Falta el precio de ${o.sinPrecio.first().nombre}: ponlo para saber dónde meter dinero." else "Cuando tus porcentajes sumen 100 verás aquí dónde meterlo.")
        return
    }
    val cuanto = leerImporte(escrito); val mal = escrito.isNotBlank() && cuanto == null
    ImporteGrande(escrito, "Dinero que vas a meter, en euros", mal, alCambiar)
    if (mal) Fallo("Escribe una cantidad, por ejemplo 300")
    val aportes = cuanto?.let { dondeMeter(o, it) }.orEmpty()
    if (aportes.isEmpty()) Pista(estadoDelReparto(o))
    else Div({ attr("aria-live", "polite") }) {
        for (a in aportes.sortedByDescending { it.meter }) key(a.activo.id) {
            val quiere = o.filas.first { it.activo.id == a.activo.id }.objetivo
            Dato(a.activo.nombre, euros(a.meter, p.tapado), "Quedaría en ${peso(a.peso)} · quieres $quiere\u00a0%")
        }
        Pista("Sin vender nada: primero a lo que más le falta.")
    }
}

/* ── la meta ── */

@Composable
private fun HojaMeta(p: ModeloPatrimonio) {
    val meta = p.patrimonio.meta
    if (meta != null) Como(p, meta)
    // cómo va se sigue viendo, en tanto por ciento
    if (meta != null && p.tapado) {
        MostrarImportes(p)
        return
    }
    var nombre by remember { mutableStateOf(meta?.nombre.orEmpty()) }
    var escrito by remember { mutableStateOf(if (meta == null) "" else saldoEscrito(meta.euros)) }
    var fecha by remember { mutableStateOf(meta?.fecha) }
    var probado by remember { mutableStateOf(false) }
    fun leido() = leerImporte(escrito)
    Formu({
        probado = true
        leido()?.let { cuanto -> val nueva = Meta(cuanto, fecha, nombre.trim().ifEmpty { null }); p.guardar { it.copy(meta = nueva) }; p.cerrar() }
    }) {
        ImporteGrande(escrito, "Cuánto quieres tener, en euros", probado && leido() == null, { escrito = it })
        Div({ classes("suave") }) { Text("lo que quieres llegar a tener") }
        if (probado && leido() == null) Fallo("Escribe la cantidad, por ejemplo 30.000")
        Campo("Nombre", nombre, "Opcional: entrada del piso…") { nombre = it }
        val dia = fecha
        // una fecha que ya pasó se sigue viendo, para cambiarla
        CampoDia("Para cuándo", dia, minOf(dia ?: p.hoy, p.hoy.plusDays(1))..maxOf(dia ?: p.hoy, p.hoy.plusYears(50))) { fecha = it }
        if (dia != null) Div { Boton("enlace", alTocar = { fecha = null }) { Text("Sin fecha") } }
        Mandar(if (meta == null) "Ponerme esta meta" else "Guardar")
        if (meta != null) Borrable("Quitar la meta", "Se quitará tu meta. Tu patrimonio no cambia.", "Quitar") { p.guardar { it.copy(meta = null) }; p.cerrar() }
    }
}

/** Cómo va la meta que ya está puesta. */
@Composable
private fun Como(p: ModeloPatrimonio, meta: Meta) {
    val r = remember(p.patrimonio, p.mercado, p.cambios, p.hoy) { resumenDe(p.patrimonio, p.mercado, p.cambios, p.hoy) }
    val ritmo = remember(p.patrimonio, p.hoy) { ritmoDeAhorro(p.patrimonio, p.hoy) }
    val a = avanceDe(meta, r.valor + p.patrimonio.enBancos, ritmo, p.hoy)
    Div({ classes("fila", "entre") }) { Span({ classes("fuerte") }) { Text(meta.nombre ?: "Tu meta") }; Span({ classes("fuerte") }) { Text("${a.tanto}\u00a0%") } }
    Medidor(a.parte)
    Div({ classes("suave", "menor") }) { Text("${euros(a.total, p.tapado)} de ${euros(meta.euros, p.tapado)}") }
    Div { Text(cuandoSeLlega(a, ritmo)) }
    paraLlegar(meta, a, p.tapado)?.let { Pista(it) }
    Div {
        if (!a.conseguida) Dato("Te falta", euros(a.falta, p.tapado))
        if (ritmo != null) Dato("Apartas de media", "${euros(ritmo.alMes, p.tapado)} al mes", "En ${if (ritmo.meses == 12) "el último año" else "los últimos ${ritmo.meses} meses"}")
    }
    Pista((if (p.patrimonio.deudas.isEmpty()) "Cuenta todo tu patrimonio." else "Cuenta lo que tienes en inversiones y bancos, sin restar lo que debes: la meta es lo que quieres juntar.") + " Lo que apartas sale de lo que has metido en inversiones y de cómo han cambiado tus bancos; lo que suban o bajen las inversiones no entra en el cálculo." + if (r.sinPrecio.isNotEmpty()) " No cuenta ${inversiones(r.sinPrecio.size)} sin precio." else "")
}

/* ── cómo puede crecer ── */

private fun porCiento(n: Double) = "${escrita(BigDecimal.valueOf(n))}\u00a0%"

@Composable
private fun HojaProyeccion(p: ModeloPatrimonio) {
    val r = remember(p.patrimonio, p.mercado, p.cambios, p.hoy) { resumenDe(p.patrimonio, p.mercado, p.cambios, p.hoy) }
    val aporte = remember(p.patrimonio, p.hoy) { aporteDe(p.patrimonio, p.hoy) }
    var plazo by remember { mutableStateOf(10) }
    var elegida by remember { mutableStateOf(5) }
    var otra by remember { mutableStateOf("") }
    // con los importes tapados no se enseña lo que se propone: si no se escribe nada, se cuenta con ello
    var escrito by remember { mutableStateOf(if (p.tapado) "" else alMesEscrito(aporte.alMes)) }

    val alAno = if (elegida == OTRA) leerRentabilidad(otra) else elegida.toDouble()
    val leido = leerImporte(escrito)
    val alMes = leido ?: if (escrito.isBlank() && p.tapado) aporte.alMes else 0L
    val anos = remember(p.patrimonio, r, alMes, alAno, plazo) { alAno?.let { proyectar(r.valor, p.patrimonio.cuentas, alMes, it, plazo) } }
    val fin = anos?.last()

    Div({ classes("respuesta") }) {
        Span({ classes("suave") }) { Text(if (alAno == null) "Escribe cuánto crees que ganarán al año para verlo." else "Si tus inversiones ganaran un ${porCiento(alAno)} cada año, ${dentroDe(plazo)} podrías tener") }
        Span({ classes("cifra", "grande") }) { Text(fin?.let { euros(it.total, p.tapado) } ?: "—") }
        Span({ classes("suave", "menor") }) { Text("Es un supuesto, no una promesa: pueden ganar menos, o perder.") }
    }
    H3 { Text("Dentro de") }
    Opciones(PLAZOS.map { it to "$it años" }, plazo) { plazo = it }
    H3 { Text("Ganando al año") }
    Opciones(RENTABILIDADES.map { it to "$it\u00a0%" } + (OTRA to "Otro"), elegida) { elegida = it }
    Div({ classes("formulario") }) {
        if (elegida == OTRA) {
            Campo("Al año, en %", otra, "4,5", maximo = 6, teclado = "decimal") { otra = it }
            if (otra.isNotBlank() && alAno == null) Fallo("Pon un número de 0 a $RENTABILIDAD_MAXIMA, por ejemplo 4,5")
        }
        Campo("Metes cada mes, en €", escrito, if (p.tapado && aporte.alMes > 0) euros(aporte.alMes, true) else "0", maximo = 12, teclado = "decimal") { escrito = it }
        if (escrito.isNotBlank() && leido == null && escrito.any { it != '0' && it != ',' && it != '.' }) Fallo("Escribe la cantidad, por ejemplo 150")
        // si se cambia la cantidad, ya no viene de donde decía
        if (aporte.de == DeDonde.NADA || alMes == aporte.alMes) Pista(origenDe(aporte))
    }
    if (anos != null && fin != null) {
        Curva(anos, p.hoy, p.tapado)
        val hoy = anos.first()
        Div {
            Dato("Tienes hoy", euros(hoy.total, p.tapado))
            Dato("Meterías tú", euros(fin.puesto - hoy.puesto, p.tapado), "${euros(alMes, p.tapado)} al mes durante $plazo años")
            Dato("Crecería solo", euros(fin.crecido, p.tapado))
            Dato("En total", euros(fin.total, p.tapado))
        }
    }
    Pista(
        "Se supone que ganan lo mismo todos los años, y eso no pasa: unos serán mejores y otros peores. Lo que tienes en bancos no se invierte; solo suma su interés, si lo tiene. " +
            (if (p.patrimonio.deudas.isEmpty()) "" else "Tampoco resta lo que debes: no se sabe a qué ritmo lo pagarás. ") +
            "No cuenta impuestos ni la subida de los precios, así que con ese dinero se comprará menos que hoy." +
            if (r.sinPrecio.isNotEmpty()) " No cuenta ${inversiones(r.sinPrecio.size)} sin precio." else "",
    )
}

/* ── comparar con el mundo ── */

@Composable
private fun HojaComparar(p: ModeloPatrimonio) {
    val f = remember(p.patrimonio, p.mercado, p.cambios, p.hoy) { frenteAlIndice(resumenDe(p.patrimonio, p.mercado, p.cambios, p.hoy), p.mercado, p.hoy) }
    Div { Text("Lo que tendrías hoy si el mismo dinero, los mismos días, lo hubieras metido en el índice mundial.") }
    val c = f.comparacion
    if (c != null) Resultado(c, p.tapado)
    else if (p.actualizando) Div({ classes("suave"); attr("aria-live", "polite") }) { Text("Buscando los precios del índice…") }
    else if (f.preciosDesde == null) {
        Fallo("No se han podido traer los precios del índice. Comprueba la conexión.")
        Div { Boton(alTocar = p::actualizar) { Text("Volver a intentarlo") } }
    } else Pista("No hay ninguna inversión que se pueda comparar.")
    if (f.sinPrecio > 0) Pista("No cuenta ${inversiones(f.sinPrecio)} sin precio.")
    if (f.antiguas > 0 && !p.actualizando) {
        Pista("No cuenta ${inversiones(f.antiguas)} con compras anteriores al ${fechaCompleta(f.preciosDesde!!)}, que es desde cuando hay precios del índice.")
        Div { Boton(alTocar = p::actualizar) { Text("Volver a pedir los precios") } }
    }
    H3 { Text("Con qué se compara") }
    Div { Text("El índice MSCI World: más de mil empresas grandes de 23 países desarrollados. No incluye países emergentes, como China o India.") }
    Pista("Se toma el fondo cotizado que lo copia, iShares Core MSCI World (IWDA), en euros: reinvierte los dividendos y ya lleva descontada su comisión. Hay precios desde octubre de 2009. En compras antiguas puede usarse el precio de unos días antes.")
    Pista("No cuentan el dinero de los bancos ni los impuestos. Lo que hizo el índice no dice lo que hará.")
}

@Composable
private fun Resultado(c: Comparacion, tapado: Boolean) {
    val d = c.diferencia
    Respuesta(if (d == 0L) "Igual" else euros(abs(d), tapado), if (d > 0) "más de lo que tendrías con el índice" else if (d < 0) "menos de lo que tendrías con el índice" else "que con el índice", d < 0)
    val mayor = maxOf(c.tuyo, c.indice, 1)
    Lado("Lo tuyo", c.tuyo, c.rentabilidadTuya, c.tuyo.toDouble() / mayor, false, tapado)
    Lado("En el índice mundial", maxOf(c.indice, 0), c.rentabilidadIndice, c.indice.toDouble() / mayor, true, tapado)
    if (c.indice < 0) Pista("Con el índice no habrías podido sacar tanto dinero: te habrían faltado ${euros(-c.indice, tapado)}.")
    Div {
        Dato("Dinero metido", euros(c.metido, tapado), "Desde el ${fechaCompleta(c.desde)}")
        if (c.sacado > 0) Dato("Sacado al vender", euros(c.sacado, tapado), "Se saca lo mismo del índice, el mismo día")
        if (c.dividendos > 0) Dato("Dividendos cobrados", euros(c.dividendos, tapado), "Sumados a lo tuyo")
        if (c.regalos) Pista("Los regalos cuentan en los dos lados: como si lo que valían al llegar lo hubieras metido en el índice.")
    }
}

/** Un lado de la comparación, con una barra según lo que vale. */
@Composable
private fun Lado(nombre: String, valor: Long, rentabilidad: Double, ancho: Double, flojo: Boolean, tapado: Boolean) = Div({ classes("barra") }) {
    Span({ classes("fila", "entre") }) { Span { Text(nombre) }; Span({ classes("fuerte") }) { Text(euros(valor, tapado)) } }
    Variacion(null, rentabilidad, tapado, "sobre lo metido", "menor")
    Span({ classes("raya"); if (flojo) classes("floja"); style { property("width", "${(ancho.coerceIn(0.0, 1.0) * 100).toInt()}%") } })
}

/* ── contra la inflación ── */

@Composable
private fun HojaInflacion(p: ModeloPatrimonio) {
    val bancos = p.patrimonio.enBancos
    val enCuentas = if (bancos <= 0) "" else saldoEscrito(bancos)
    // null: lo que hay en los bancos
    var puesta by remember { mutableStateOf<String?>(null) }
    val oculta = p.tapado && bancos > 0; val cantidad = puesta ?: enCuentas
    var suya by remember { mutableStateOf<String?>(null) }
    val ipc = p.ipc ?: IPC_CONOCIDO; val delIne = enCifra(ipc.tasa)
    val escrita = suya ?: delIne; val tasa = leerInflacion(escrita)
    val dinero = if (bancos > 0 && (oculta || cantidad == enCuentas)) bancos else leerSaldo(cantidad)

    Div { Text("El dinero quieto en el banco vale cada año un poco menos, porque las cosas suben de precio.") }
    if (oculta) {
        ImporteOculto("lo que tienes en tus bancos")
        MostrarImportes(p)
    } else {
        ImporteGrande(cantidad, "Dinero quieto en euros", cantidad.isNotBlank() && dinero == null, { puesta = it })
        Div({ classes("suave") }) { Text(if (bancos > 0 && dinero == bancos) "lo que tienes en tus bancos" else "dinero quieto") }
        if (cantidad.isNotBlank() && dinero == null) Fallo("Escribe la cantidad, por ejemplo 5.000")
    }
    Div({ classes("formulario") }) {
        Campo("Inflación al año (%)", escrita, "3,5", tasa == null, 6, "decimal") { suya = it }
        if (tasa == null) Fallo("Escribe la inflación, por ejemplo 3,5")
        val dato = "los precios en España subieron un $delIne % en los doce meses hasta ${hasta(ipc)}"
        if (suya == null || suya == delIne) Pista("Dato del INE: $dato." + if (p.ipc == null) " Es el último que conoce la app." else "")
        else {
            Pista("La cifra la has puesto tú. Según el INE, $dato.")
            Div { Boton("enlace", alTocar = { suya = null }) { Text("Volver al dato del INE") } }
        }
    }
    if (dinero == null || dinero <= 0 || tasa == null) return

    val queda = compraDentroDe(dinero, tasa); val pierde = dinero - queda
    Respuesta(if (pierde == 0L) "Nada" else euros(abs(pierde), p.tapado), if (pierde >= 0) "pierdes en un año, aunque tu saldo no baje" else "ganas en un año, porque los precios bajan", pierde > 0)
    Div { Text("Dentro de un año, con ${euros(dinero, p.tapado)} comprarás lo que hoy cuesta ${euros(queda, p.tapado)}. Para comprar lo mismo que hoy te harán falta ${euros(haraFalta(dinero, tasa), p.tapado)}.") }
    // lo que pagan las cuentas solo se sabe de lo que hay en ellas
    val interes = if (dinero == bancos) interesAlAno(p.patrimonio.cuentas) else 0L
    if (interes > 0) Div {
        val deVerdad = dinero - compraDentroDe(dinero + interes, tasa)
        H3 { Text("Con lo que te pagan tus cuentas") }
        Dato("Intereses en un año", euros(interes, p.tapado), "Antes de impuestos")
        Dato(if (deVerdad > 0) "Pierdes de verdad" else "Ganas de verdad", euros(abs(deVerdad), p.tapado), "Contando los intereses y la subida de los precios")
    }
    Div {
        H3 { Text("Si sigue así") }
        for (anos in listOf(5, 10)) Dato("En $anos años", euros(compraDentroDe(dinero, tasa, anos), p.tapado), "Lo que podrás comprar, en euros de hoy")
    }
    Pista("Supone que la inflación no cambia, y cambia cada mes. Las cifras a 5 y 10 años no cuentan intereses.")
}

/* ── lo vendido cada año ── */

@Composable
private fun VentasPorAno(p: ModeloPatrimonio) {
    val anos = remember(p.patrimonio, p.hoy) { anosDeVentas(p.patrimonio, p.hoy).let { minOf(it.first, primerAnoConDividendos(p.patrimonio) ?: it.first)..it.last } }
    var ano by remember { mutableStateOf(p.hoy.year) }
    val ventas = remember(p.patrimonio, ano) { ventasDe(p.patrimonio, ano).sortedByDescending { it.dia } }; val total = ventas.sumOf { it.ganancia }
    val regalos = remember(p.patrimonio, ano) { regalosDe(p.patrimonio, ano).sortedByDescending { it.dia } }
    Div({ classes("fila") }) {
        Span({ classes("cifra", "media", "ano") }) { Text("$ano") }
        Boton("boton cuadrado", "Año anterior", { if (ano > anos.first) ano-- }) { Span({ if (ano <= anos.first) classes("apagado") }) { Icono("volver") } }
        Boton("boton cuadrado", "Año siguiente", { if (ano < anos.last) ano++ }) { Span({ if (ano >= anos.last) classes("apagado") }) { Icono("seguir") } }
    }
    if (ventas.isEmpty()) Div({ classes("suave") }) { Text("No has apuntado ninguna venta en $ano.") }
    else {
        Respuesta(eurosConSigno(total, p.tapado), if (total < 0) "perdidos al vender" else "ganados al vender", total < 0)
        Div { Dato("Cobrado", euros(ventas.sumOf { it.cobrado }, p.tapado)); Dato("Lo que te costó", euros(ventas.sumOf { it.coste }, p.tapado)) }
        H3 { Text("Ventas") }
        for (v in ventas) Div({ classes("linea", "operacion") }) {
            Span({ classes("linea-texto") }) {
                Span({ classes("fuerte") }) { Text(v.activo.nombre) }
                Span({ classes("suave", "menor") }) { Text("${diaYMes(v.dia).replaceFirstChar(Char::uppercase)}, ${cantidadDe(v.cantidad, p.tapado)}") }
                Span({ classes("suave", "menor") }) { Text("Cobrado ${euros(v.cobrado, p.tapado)}, costó ${euros(v.coste, p.tapado)}") }
                Variacion(v.ganancia, if (v.coste > 0) v.ganancia.toDouble() / v.coste else null, p.tapado)
            }
        }
    }
    if (regalos.isNotEmpty()) Div {
        H3 { Text("Regalos") }
        for (r in regalos) Dato(r.activo.nombre, euros(r.valor, p.tapado), "${diaYMes(r.dia).replaceFirstChar(Char::uppercase)}, ${cantidadDe(r.cantidad, p.tapado)}")
        Pista("Es lo que valían el día que llegaron, y no se suma a las ventas. Si vendes criptos regaladas, aquí salen con coste cero. En la declaración, lo recibido puede contar ya el año en que llega: consúltalo para no contarlo dos veces.")
    }
    val cobrado = remember(p.patrimonio, ano) { dividendosDe(p.patrimonio, ano) }
    if (cobrado.isNotEmpty()) Div {
        val neto = cobrado.sumOf { it.neto }; val retenido = cobrado.sumOf { it.retencion }
        H3 { Text("Dividendos e intereses") }
        Dato("Te ha llegado", euros(neto, p.tapado))
        if (retenido > 0) { Dato("Retención", euros(retenido, p.tapado)); Dato("Antes de la retención", euros(neto + retenido, p.tapado)) }
        H3 { Text("De dónde") }
        for (c in cobrado) Dato(c.activo.nombre, euros(c.neto, p.tapado), if (c.cobros == 1) "1 cobro" else "${c.cobros} cobros")
    }
    Pista("Orientativo: cuenta como vendido primero lo más antiguo (FIFO). No es asesoramiento fiscal; compruébalo con los datos de tu entidad.")
}

/* ── si vendes hoy ── */

/** Las compras que se enseñan una a una. */
private const val COMPRAS = 8

@Composable
private fun HojaSimular(p: ModeloPatrimonio, a: Activo) {
    val pos = remember(a, p.mercado, p.cambios, p.hoy) { posicionDe(a, p.mercado, p.cambios, p.hoy) }
    val precio = pos.precio
    var parte by remember(a.id) { mutableStateOf(false) }
    var escrito by remember(a.id) { mutableStateOf("") }
    Div({ classes("fuerte") }) { Text(a.nombre) }
    if (pos.cerrada) Pista("Ya no te queda nada que vender.")
    else if (precio == null) {
        Div({ classes("suave") }) { Text(if (p.actualizando && a.clave != null) "Buscando su precio…" else "Para hacer la cuenta hace falta saber cuánto vale.") }
        Principal("Poner precio") { p.abrir(HojaPatrimonio.Precio(a.id)) }
    } else {
        Opciones(listOf(false to "Todo", true to "Una parte"), parte) { parte = it }
        val pedido = leerImporte(escrito)
        if (parte) {
            val mal = escrito.isNotBlank() && pedido == null
            ImporteGrande(escrito, "Cuánto quieres sacar", mal, { escrito = it })
            if (mal) Fallo("Escribe cuánto, por ejemplo 500")
            else if (pedido == null) Pista("Cuánto quieres sacar, antes de impuestos")
            else if (pos.valor != null && pedido > pos.valor!!) Pista("No tienes tanto: se calcula vendiéndolo todo.")
        }
        val cantidad = if (!parte) pos.cantidad else pedido?.let { cantidadPara(it, pos.cantidad, precio.precio) }
        val venta = cantidad?.let { simularVenta(a, it, precio.precio, p.hoy) } ?: return
        val ganado = ganadoEsteAno(p.patrimonio, p.hoy); val dividendos = dividendosEsteAno(p.patrimonio, p.hoy)
        val irpf = irpfDeLaVenta(venta.ganancia, ganado, dividendos); val pierde = venta.ganancia < 0
        Respuesta(eurosConSigno(venta.ganancia, p.tapado), if (pierde) "perderías vendiendo hoy" else "ganarías vendiendo hoy", pierde)
        Div {
            Dato("Cobrarías", euros(venta.cobrado, p.tapado), "A ${precioDe(precio.precio, p.tapado)} cada una\n${textoDelPrecio(precio, p.hoy)}")
            Dato("Te costó", euros(venta.coste, p.tapado), "Con la comisión de compra")
            if (irpf < 0) Dato("IRPF que te ahorrarías", euros(-irpf, p.tapado), "De lo que pagarías por este año")
            else Dato("IRPF aproximado", euros(irpf, p.tapado), if (irpf > 0 && venta.ganancia > 0) "El ${tanto(irpf.toDouble() / venta.ganancia, 1, signo = false)} de la ganancia" else "Por esta venta")
            if (irpf > 0) Dato("Te quedaría", euros(venta.cobrado - irpf, p.tapado), "Lo cobrado menos el IRPF")
        }
        val avisos = listOfNotNull(
            yaEsteAno(ganado, dividendos, p.tapado),
            "Como este año llevas pérdidas, esta ganancia no paga, o paga menos.".takeIf { ganado < 0 && venta.ganancia > 0 },
            "La pérdida que no puedas restar este año se puede restar en los cuatro siguientes.".takeIf { pierde && ganado + venta.ganancia < 0 },
            (if (a.clase == Clase.CRIPTO) "Ojo: si vuelves a comprar la misma cripto en el año siguiente, puede que la pérdida no se pueda restar todavía."
            else "Ojo: si compras lo mismo en los dos meses de antes o de después de vender (un año si no cotiza en bolsa), la pérdida no se puede restar todavía.").takeIf { pierde },
            "Si en vez de vender lo traspasas a otro fondo, ahora no pagas IRPF.".takeIf { a.clase == Clase.FONDO && venta.ganancia > 0 },
            "Incluye criptos regaladas, que aquí cuentan con coste cero. En la declaración, lo recibido puede contar ya el año en que llegó: consúltalo.".takeIf { venta.conRegalos },
        )
        for (t in avisos) Pista(t)
        H3 { Text("Qué compras salen") }
        Pista("Primero lo más antiguo. Lo que llegó por un traspaso cuenta desde que se compró.")
        Div {
            for (c in venta.compras.take(COMPRAS)) Dato(fechaCompleta(c.dia), euros(enCentimos(c.coste), p.tapado), cantidadDe(c.cantidad.setScale(8, RoundingMode.HALF_UP).stripTrailingZeros(), p.tapado))
        }
        val resto = venta.compras.size - COMPRAS
        if (resto > 0) Pista(if (resto == 1) "Y una compra más, del ${fechaCompleta(venta.compras.last().dia)}." else "Y $resto compras más, hasta la del ${fechaCompleta(venta.compras.last().dia)}.")
        Pista(AVISO_IRPF)
    }
}

/* ── un dividendo ── */

@Composable
private fun HojaDividendo(p: ModeloPatrimonio, a: Activo, id: String?) {
    val antes = a.dividendos.find { it.id == id }
    if (antes != null && p.tapado) {
        Div({ classes("fuerte") }) { Text(a.nombre) }
        ImporteOculto("lo que te llegó el ${fechaCompleta(antes.dia)}")
        MostrarImportes(p)
        return
    }
    val suyo = remember(a.id, id) { id ?: "d${Random.nextLong().toULong().toString(36)}" }
    var neto by remember(a.id, id) { mutableStateOf(antes?.let { comoSeEscribe(it.neto) }.orEmpty()) }
    var retencion by remember(a.id, id) { mutableStateOf(antes?.takeIf { it.retencion > 0 }?.let { comoSeEscribe(it.retencion) }.orEmpty()) }
    var dia by remember(a.id, id) { mutableStateOf(antes?.dia ?: p.hoy) }
    var probado by remember(a.id, id) { mutableStateOf(false) }
    fun vista() = vistaDividendo(a, dia, neto, retencion, p.hoy, suyo, antes)
    val v = vista()
    Formu({ probado = true; vista().dividendo?.let { d -> p.guardar { conDividendo(it, a.id, d) }; p.cerrar() } }) {
        Div({ classes("fuerte") }) { Text(a.nombre) }
        CampoDia("Día en que llegó", dia, DIAS_POSIBLES.start..p.hoy) { dia = it }
        Fallo(v.falloDia)
        Campo("Lo que te llegó en euros", neto, "0,00", probado && v.falloNeto != null, 16, "decimal") { neto = it }
        Fallo(v.falloNeto.takeIf { probado })
        Campo("Retención en euros", retencion, "Opcional", probado && v.falloRetencion != null, 16, "decimal") { retencion = it }
        Fallo(v.falloRetencion.takeIf { probado })
        v.dividendo?.takeIf { it.retencion > 0 && !p.tapado }?.let { Div({ classes("fuerte") }) { Text("Antes de la retención eran ${euros(it.neto + it.retencion)}") } }
        Pista("La retención es lo que Hacienda se quedó antes de que te llegara el dinero. Si no la sabes, déjala en blanco.")
        Mandar(if (antes == null) "Guardar dividendo" else "Guardar cambios")
        if (antes != null) Borrable("Borrar", "¿Borrar este dividendo del ${fechaCompleta(antes.dia)}?") { p.guardar { sinDividendo(it, a.id, antes.id) }; p.cerrar() }
    }
}

/* ── mover criptos de sitio ── */

private val DESTINOS = ClaseDeSitio.entries.map { it to it.nombre }

@Composable
private fun HojaMudanza(p: ModeloPatrimonio, a: Activo, id: String?) {
    if (p.tapado && a.mudanzas.any { it.id == id }) {
        Div({ classes("fuerte") }) { Text(a.nombre) }
        ImporteOculto("las que moviste")
        MostrarImportes(p)
        return
    }
    var f by remember(a.id, id) { mutableStateOf(formularioDeMudanza(a, p.hoy, a.mudanzas.find { it.id == id })) }
    val suyo = remember(a.id, id) { id ?: "m${Random.nextLong().toULong().toString(36)}" }
    var probado by remember(a.id, id) { mutableStateOf(false) }
    val v = remember(a, f, p.hoy, suyo) { vistaDeMudanza(a, f, p.hoy, suyo) }
    Formu({ probado = true; vistaDeMudanza(a, f, p.hoy, suyo).mudanza?.let { nueva -> p.guardar { x -> conMudanza(x, a.id, nueva) }; p.cerrar() } }) {
        Div({ classes("fuerte") }) { Text(a.nombre) }
        Pista("Para cuando pasas criptos de un exchange a tu wallet, o al revés. No es una venta: no ganas ni pierdes nada.")
        CampoDia("Día", f.dia, DIAS_POSIBLES.start..p.hoy) { f = f.copy(dia = it) }
        Fallo(v.falloDia.takeIf { probado })
        val salen = remember(a, f.de, suyo) { (porLugar(a.copy(mudanzas = a.mudanzas.filter { it.id != suyo })).partes.map { it.first } + f.de).distinct() }
        CampoElegir("Salen de", salen.map<Lugar?, Pair<Lugar?, String>> { it to comoSeLlama(it) }, f.de) { f = f.copy(de = it) }
        Campo("Cuántas salen", f.cantidad, "0", probado && v.falloCantidad != null, 24, "decimal") { f = f.copy(cantidad = it) }
        Fallo(falloTapado(v.falloCantidad, p.tapado).takeIf { probado })
        Div({ classes("fila", "entre") }) {
            Span({ classes("suave", "menor") }) { Text("Ese día tenías ${cantidadDe(v.disponible, p.tapado)} allí") }
            if (v.disponible.signum() > 0 && !p.tapado) Boton(alTocar = { f = f.copy(cantidad = escrita(v.disponible)) }) { Text("Todas") }
        }
        val s = f.a; val clase = s.clase
        H3 { Text("Van a") }
        Opciones(DESTINOS, clase) { if (it != clase) f = f.copy(a = SitioEscrito(it)) }
        if (clase != null) {
            val cuales = Sitio.entries.filter { it.clase == clase }.map<Sitio, Pair<String?, String>> { it.clave to it.nombre } + (clase.clave to clase.otro)
            CampoElegir(if (clase == ClaseDeSitio.WALLET) "Wallet" else "Exchange", cuales, s.cual) { f = f.copy(a = f.a.copy(cual = it)) }
            if (s.esOtro) Campo("Nombre", s.nombre, if (clase == ClaseDeSitio.WALLET) "Mi wallet" else "Mi exchange") { f = f.copy(a = f.a.copy(nombre = it)) }
        }
        Fallo(v.falloDestino.takeIf { probado })
        Campo("Comisión de red", f.comision, "Opcional", probado && v.falloComision != null, 24, "decimal") { f = f.copy(comision = it) }
        Fallo(v.falloComision.takeIf { probado })
        Pista("Lo que se queda por el camino, en ${a.sigla ?: "la propia cripto"} y contado dentro de las que salen.")
        val mudanza = v.mudanza
        if (mudanza != null && v.llegan != null) Div({ classes("fuerte"); attr("aria-live", "polite") }) { Text("Llegan ${textoCantidad(v.llegan!!)} a ${comoSeLlama(mudanza.a)}") }
        Mandar(if (id == null) "Guardar cambio de sitio" else "Guardar cambios")
    }
}
