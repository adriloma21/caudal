package com.suscripciones.calendario.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.diaYMes
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.cobros.leerImporte
import com.suscripciones.calendario.pantallas.patrimonio.*
import com.suscripciones.calendario.patrimonio.*
import com.suscripciones.calendario.ui.*
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import kotlin.math.abs

/* Las cuentas de «Analizar»: el reparto, cómo puede crecer, frente al mundo y a la inflación, lo vendido y si se vende hoy. */

/** Lo que se mira de vez en cuando, cada cosa en una línea. */
@Composable
fun Analizar(r: Resumen, m: Mesa) {
    val p = m.patrimonio; val quiere = porcentajesDe(p)
    // con una sola inversión no hay nada que repartir
    if (quiere.isNotEmpty() || r.abiertas.size >= 2) Ir("barras", "Tu reparto", if (quiere.isEmpty()) "Di cuánto quieres en cada inversión" else estadoDelReparto(repartoObjetivo(r, quiere))) { m.abrir(HojaPatrimonio.Objetivo) }
    if (r.valor + p.enBancos > 0) Ir("sube", "Cómo puede crecer", "Cuánto podrías tener dentro de unos años") { m.abrir(HojaPatrimonio.Proyeccion) }
    if (r.abiertas.any { it.valor != null } || r.cerradas.isNotEmpty()) Ir("barras", "Comparar con el mundo", "Qué tendrías metiendo lo mismo en el índice mundial") { m.abrir(HojaPatrimonio.Comparar) }
    Ir("cae", "Comparar con la inflación", "Cuánto pierde al año el dinero quieto en el banco") { m.abrir(HojaPatrimonio.Inflacion) }
    if (p.activos.isNotEmpty()) Ir("nota", "Ventas por año", "Lo ganado al vender y los dividendos") { m.abrir(HojaPatrimonio.Ventas) }
    Ir("renovar", "Apuntar un traspaso", "De un fondo a otro, con su fecha y su coste") { if (p.activos.any { it.clase == Clase.FONDO }) m.abrir(HojaPatrimonio.Traspaso) else m.traspasarA(null) }
}

/* ── el reparto que se quiere ── */

/** Poner los porcentajes y ver cómo repartir el próximo dinero. */
@Composable
internal fun HojaObjetivo(m: Mesa) {
    val r = resumenDe(m); val guardados = remember(m.patrimonio) { porcentajesDe(m.patrimonio) }
    var escritos by rememberSaveable { mutableStateOf(guardados.mapValues { it.value.toString() }) }
    var dinero by rememberSaveable { mutableStateOf("") }
    // con el reparto ya puesto, lo que se viene a mirar es dónde meter; si no, primero se pone
    val primeroDinero = rememberSaveable { guardados.values.sum() == 100 }
    fun leidos() = escritos.mapNotNull { (id, t) -> leerPorcentaje(t)?.let { id to it } }.toMap()
    val porcentajes = leidos(); val o = repartoObjetivo(r, porcentajes)
    val mal = escritos.values.any { it.isNotBlank() && leerPorcentaje(it) == null }

    Pista("Di cuánto quieres que pese cada inversión en todo lo que tienes invertido. El dinero de los bancos no cuenta.")
    if (primeroDinero) Hito("reparto") { DondeMeter(o, dinero, m.tapado) { dinero = it } }
    Seccion("Tu reparto") {
        for (f in remember(r, guardados) { repartoObjetivo(r, guardados).filas }) key(f.activo.id) {
            val ahora = o.filas.find { it.activo.id == f.activo.id }; val suPeso = f.peso
            Dentro(
                null, f.activo.nombre, listOf(if (suPeso == null) "Sin precio" else "Ahora ${peso(suPeso)}" + ahora?.puntos?.let { ", ${textoDesvio(it)}" }.orEmpty()),
                { BarraDeReparto(suPeso ?: 0.0, ahora?.objetivo) },
            ) { Casilla(escritos[f.activo.id].orEmpty(), "Porcentaje que quieres de ${f.activo.nombre}", "—", "%", TipoCasilla.PORCENTAJE) { escritos = escritos + (f.activo.id to it) } }
        }
        Fuerte(textoSuma(o.suma), vivo = true, mal = o.suma > 100)
        if (mal) Fallo("Los porcentajes son números enteros de 0 a 100.")
        if (o.suma == 100 && o.filas.any { it.objetivo == null && (it.peso ?: 0.0) > 0 }) Nota("Las que dejas sin porcentaje cuentan como 0\u00a0%: no se les mete dinero.")
    }
    if (!primeroDinero) Hito("reparto") { DondeMeter(o, dinero, m.tapado) { dinero = it } }
    Principal("Guardar reparto", puede = !mal && o.suma <= 100 && (porcentajes.isNotEmpty() || guardados.isNotEmpty())) { val nuevos = leidos(); m.guardar { ponerObjetivos(it, nuevos) }; m.cerrar() }
    if (guardados.isNotEmpty()) Borrable("Quitar el reparto", "Se borrarán los porcentajes de todas tus inversiones.", "Quitar") { m.guardar { ponerObjetivos(it, emptyMap()) }; m.cerrar() }
    Pista("Es una cuenta hecha con tus porcentajes, no un consejo de inversión. No tiene en cuenta comisiones ni impuestos.")
}

/** Cuánto se va a meter y a qué inversiones, para acercarse al reparto sin vender. */
@Composable
private fun DondeMeter(o: RepartoObjetivo, escrito: String, tapado: Boolean, alCambiar: (String) -> Unit) = Seccion("¿Cuánto vas a meter?") {
    if (!o.sirve) return@Seccion Pista(o.sinPrecio.firstOrNull()?.let { "Falta el precio de ${it.nombre}: ponlo para saber dónde meter dinero." } ?: "Cuando tus porcentajes sumen 100 verás aquí dónde meterlo.")
    val cuanto = leerImporte(escrito); val aportes = cuanto?.let { dondeMeter(o, it) }.orEmpty()
    Importe(escrito, "Dinero que vas a meter, en euros", null, "Escribe una cantidad, por ejemplo 300".takeIf { escrito.isNotBlank() && cuanto == null }, alCambiar)
    for (a in aportes.sortedByDescending { it.meter }) key(a.activo.id) {
        Dato(a.activo.nombre, euros(a.meter, tapado), "Quedaría en ${peso(a.peso)} · quieres ${o.filas.first { it.activo.id == a.activo.id }.objetivo}\u00a0%")
    }
    Nota(if (aportes.isEmpty()) estadoDelReparto(o) else "Sin vender nada: primero a lo que más le falta.", vivo = true)
}

/* ── cómo puede crecer ── */

@Composable
internal fun HojaProyeccion(m: Mesa) {
    val r = resumenDe(m); val aporte = remember(m.patrimonio, m.hoy) { aporteDe(m.patrimonio, m.hoy) }
    var plazo by rememberSaveable { mutableStateOf(10) }
    var elegida by rememberSaveable { mutableStateOf(5) }
    var otra by rememberSaveable { mutableStateOf("") }
    // con los importes tapados no se enseña lo que se propone: si no se escribe nada, se cuenta con ello
    var escrito by rememberSaveable { mutableStateOf(if (m.tapado || aporte.alMes == 0L) "" else comoSeEscribe(aporte.alMes)) }

    val alAno = if (elegida == OTRA) leerRentabilidad(otra) else elegida.toDouble()
    val leido = leerImporte(escrito)
    val alMes = leido ?: if (escrito.isBlank() && m.tapado) aporte.alMes else 0L
    val anos = remember(m.patrimonio, r, alMes, alAno, plazo) { alAno?.let { proyectar(r.valor, m.patrimonio.cuentas, alMes, it, plazo) } }

    Hito("proyeccion") {
        Respuesta(
            anos?.let { euros(it.last().total, m.tapado) } ?: "—", "Es un supuesto, no una promesa: pueden ganar menos, o perder.",
            encima = if (alAno == null) "Escribe cuánto crees que ganarán al año para verlo." else "Si tus inversiones ganaran un ${escrita(BigDecimal.valueOf(alAno))}\u00a0% cada año, ${dentroDe(plazo)} podrías tener",
        )
    }
    Seccion("Dentro de") { Opciones(PLAZOS.map { it to "$it años" }, plazo) { plazo = it } }
    Seccion("Ganando al año") {
        Opciones(RENTABILIDADES.map { it to "$it\u00a0%" } + (OTRA to "Otro"), elegida) { elegida = it }
        if (elegida == OTRA) Campo("Al año, en %", otra, "4,5", "Pon un número de 0 a $RENTABILIDAD_MAXIMA, por ejemplo 4,5".takeIf { otra.isNotBlank() && alAno == null }, 6, teclado = Teclado.DECIMAL) { otra = it }
    }
    Bloque {
        Campo(
            "Metes cada mes, en €", escrito, if (m.tapado && aporte.alMes > 0) euros(aporte.alMes, true) else "0",
            "Escribe la cantidad, por ejemplo 150".takeIf { leido == null && escrito.any { it !in "0,. " } }, 12, teclado = Teclado.DECIMAL,
        ) { escrito = it }
        // si se cambia la cantidad, ya no viene de donde decía
        if (aporte.de == DeDonde.NADA || alMes == aporte.alMes) Nota(origenDe(aporte))
    }
    if (anos != null) {
        val hoy = anos.first(); val fin = anos.last()
        CurvaDeFuturo(anos, m.hoy, m.tapado)
        Bloque {
            Dato("Tienes hoy", euros(hoy.total, m.tapado))
            Dato("Meterías tú", euros(fin.puesto - hoy.puesto, m.tapado), "${euros(alMes, m.tapado)} al mes durante $plazo años")
            Dato("Crecería solo", euros(fin.crecido, m.tapado))
            Dato("En total", euros(fin.total, m.tapado))
        }
    }
    Pista(
        "Se supone que ganan lo mismo todos los años, y eso no pasa: unos serán mejores y otros peores. Lo que tienes en bancos no se invierte; solo suma su interés, si lo tiene. " +
            "No cuenta impuestos ni la subida de los precios, así que con ese dinero se comprará menos que hoy." +
            (if (m.patrimonio.deudas.isEmpty()) "" else " Tampoco resta lo que debes: no se sabe a qué ritmo lo pagarás.") + sinPrecio(r),
    )
}

/* ── comparar con el mundo ── */

@Composable
internal fun HojaComparar(m: Mesa) {
    val r = resumenDe(m); val f = remember(r, m.mercado) { frenteAlIndice(r, m.mercado, m.hoy) }; val c = f.comparacion; val desde = f.preciosDesde
    Hito("comparar") {
        Parrafo("Lo que tendrías hoy si el mismo dinero, los mismos días, lo hubieras metido en el índice mundial.")
        if (c != null) Respuesta(
            if (c.diferencia == 0L) "Igual" else euros(abs(c.diferencia), m.tapado),
            if (c.diferencia > 0) "más de lo que tendrías con el índice" else if (c.diferencia < 0) "menos de lo que tendrías con el índice" else "que con el índice", c.diferencia < 0,
        )
    }
    if (c != null) Resultado(c, m.tapado)
    else if (m.actualizando) Pista("Buscando los precios del índice…", vivo = true)
    else if (desde != null) Pista("No hay ninguna inversión que se pueda comparar.")
    else Bloque { Fallo("No se han podido traer los precios del índice. Comprueba la conexión."); Botones { Boton("Volver a intentarlo") { m.actualizar() } } }
    if (f.sinPrecio > 0) Pista("No cuenta ${inversiones(f.sinPrecio)} sin precio.")
    if (f.antiguas > 0 && desde != null && !m.actualizando) Bloque {
        Pista("No cuenta ${inversiones(f.antiguas)} con compras anteriores al ${fechaCompleta(desde)}, que es desde cuando hay precios del índice.")
        Botones { Boton("Volver a pedir los precios") { m.actualizar() } }
    }
    Seccion("Con qué se compara") {
        Normal("El índice MSCI World: más de mil empresas grandes de 23 países desarrollados. No incluye países emergentes, como China o India.")
        Nota("Se toma el fondo cotizado que lo copia, iShares Core MSCI World (IWDA), en euros: reinvierte los dividendos y ya lleva descontada su comisión. Hay precios desde octubre de 2009. En compras antiguas puede usarse el precio de unos días antes.")
        Nota("No cuentan el dinero de los bancos ni los impuestos. Lo que hizo el índice no dice lo que hará.")
    }
}

@Composable
private fun Resultado(c: Comparacion, tapado: Boolean) {
    val mayor = maxOf(c.tuyo, c.indice, 1).toFloat()
    BarraComparada("Lo tuyo", euros(c.tuyo, tapado), c.rentabilidadTuya, c.tuyo / mayor, true)
    BarraComparada("En el índice mundial", euros(maxOf(c.indice, 0), tapado), c.rentabilidadIndice, c.indice / mayor, false)
    if (c.indice < 0) Pista("Con el índice no habrías podido sacar tanto dinero: te habrían faltado ${euros(-c.indice, tapado)}.")
    Bloque {
        Dato("Dinero metido", euros(c.metido, tapado), "Desde el ${fechaCompleta(c.desde)}")
        if (c.sacado > 0) Dato("Sacado al vender", euros(c.sacado, tapado), "Se saca lo mismo del índice, el mismo día")
        if (c.dividendos > 0) Dato("Dividendos cobrados", euros(c.dividendos, tapado), "Sumados a lo tuyo")
        if (c.regalos) Nota("Los regalos cuentan en los dos lados: como si lo que valían al llegar lo hubieras metido en el índice.")
    }
}

/* ── contra la inflación ── */

/** Lo que pierde en un año el dinero que se queda quieto, porque las cosas suben. */
@Composable
internal fun HojaInflacion(m: Mesa) {
    val bancos = m.patrimonio.enBancos; val enCuentas = if (bancos <= 0) "" else comoSeEscribe(bancos)
    // null: lo que hay en los bancos
    var puesta by rememberSaveable { mutableStateOf<String?>(null) }
    val oculta = m.tapado && bancos > 0; val cantidad = puesta ?: enCuentas
    var suya by rememberSaveable { mutableStateOf<String?>(null) }
    val ipc = m.ipc ?: IPC_CONOCIDO; val delIne = enCifra(ipc.tasa)
    val escrita = suya ?: delIne; val tasa = leerInflacion(escrita)
    val dinero = if (bancos > 0 && (oculta || cantidad == enCuentas)) bancos else leerSaldo(cantidad)

    Hito("inflacion") { Parrafo("El dinero quieto en el banco vale cada año un poco menos, porque las cosas suben de precio.") }
    if (oculta) Tapado("lo que tienes en tus bancos", m)
    else Importe(
        cantidad, "Dinero quieto en euros", if (bancos > 0 && dinero == bancos) "lo que tienes en tus bancos" else "dinero quieto",
        "Escribe la cantidad, por ejemplo 5.000".takeIf { cantidad.isNotBlank() && dinero == null },
    ) { puesta = it }
    Bloque {
        Campo("Inflación al año (%)", escrita, "3,5", "Escribe la inflación, por ejemplo 3,5".takeIf { tasa == null }, 6, teclado = Teclado.DECIMAL) { suya = it }
        val dato = "los precios en España subieron un $delIne % en los doce meses hasta ${hasta(ipc)}"
        if (escrita == delIne) Nota("Dato del INE: $dato." + if (m.ipc == null) " Es el último que conoce la app." else "")
        else {
            Nota("La cifra la has puesto tú. Según el INE, $dato.")
            Enlace("Volver al dato del INE") { suya = null }
        }
    }
    if (dinero == null || dinero <= 0 || tasa == null) return

    val queda = compraDentroDe(dinero, tasa); val pierde = dinero - queda
    Respuesta(if (pierde == 0L) "Nada" else euros(abs(pierde), m.tapado), if (pierde >= 0) "pierdes en un año, aunque tu saldo no baje" else "ganas en un año, porque los precios bajan", pierde > 0)
    Normal("Dentro de un año, con ${euros(dinero, m.tapado)} comprarás lo que hoy cuesta ${euros(queda, m.tapado)}. Para comprar lo mismo que hoy te harán falta ${euros(haraFalta(dinero, tasa), m.tapado)}.")
    // lo que pagan las cuentas solo se sabe de lo que hay en ellas
    val interes = if (dinero == bancos) interesAlAno(m.patrimonio.cuentas) else 0L
    if (interes > 0) Seccion("Con lo que te pagan tus cuentas") {
        val deVerdad = dinero - compraDentroDe(dinero + interes, tasa)
        Dato("Intereses en un año", euros(interes, m.tapado), "Antes de impuestos")
        Dato(if (deVerdad > 0) "Pierdes de verdad" else "Ganas de verdad", euros(abs(deVerdad), m.tapado), "Contando los intereses y la subida de los precios")
    }
    Seccion("Si sigue así") { for (anos in listOf(5, 10)) Dato("En $anos años", euros(compraDentroDe(dinero, tasa, anos), m.tapado), "Lo que podrás comprar, en euros de hoy") }
    Pista("Supone que la inflación no cambia, y cambia cada mes. Las cifras a 5 y 10 años no cuentan intereses.")
}

/* ── lo vendido cada año ── */

/** Lo vendido y lo regalado cada año, con lo que se ganó o se perdió. */
@Composable
internal fun VentasPorAno(m: Mesa) {
    val p = m.patrimonio; val anos = remember(p, m.hoy) { anosDeVentas(p, m.hoy).let { minOf(it.first, primerAnoConDividendos(p) ?: it.first)..it.last } }
    var ano by rememberSaveable { mutableStateOf(m.hoy.year) }
    val ventas = remember(p, ano) { ventasDe(p, ano).sortedByDescending { it.dia } }; val total = ventas.sumOf { it.ganancia }
    val regalos = remember(p, ano) { regalosDe(p, ano).sortedByDescending { it.dia } }; val cobrado = remember(p, ano) { dividendosDe(p, ano) }
    fun cuando(dia: LocalDate, cantidad: BigDecimal) = "${diaYMes(dia).replaceFirstChar(Char::uppercase)}, ${cantidadDe(cantidad, m.tapado)}"
    PasarAno(ano, anos) { ano = it }
    if (ventas.isEmpty()) Parrafo("No has apuntado ninguna venta en $ano.", vivo = true)
    else {
        Respuesta(eurosConSigno(total, m.tapado), if (total < 0) "perdidos al vender" else "ganados al vender", total < 0)
        Bloque { Dato("Cobrado", euros(ventas.sumOf { it.cobrado }, m.tapado)); Dato("Lo que te costó", euros(ventas.sumOf { it.coste }, m.tapado)) }
        Seccion("Ventas") {
            for (v in ventas) Apunte(v.activo.nombre, listOf(cuando(v.dia, v.cantidad), "Cobrado ${euros(v.cobrado, m.tapado)}, costó ${euros(v.coste, m.tapado)}")) {
                Variacion(v.ganancia, if (v.coste > 0) v.ganancia.toDouble() / v.coste else null, m.tapado)
            }
        }
    }
    if (regalos.isNotEmpty()) Seccion("Regalos") {
        for (r in regalos) Dato(r.activo.nombre, euros(r.valor, m.tapado), cuando(r.dia, r.cantidad))
        Nota("Es lo que valían el día que llegaron, y no se suma a las ventas. Si vendes criptos regaladas, aquí salen con coste cero. En la declaración, lo recibido puede contar ya el año en que llega: consúltalo para no contarlo dos veces.")
    }
    if (cobrado.isNotEmpty()) {
        val neto = cobrado.sumOf { it.neto }; val retenido = cobrado.sumOf { it.retencion }
        Seccion("Dividendos e intereses") {
            Dato("Te ha llegado", euros(neto, m.tapado))
            if (retenido > 0) { Dato("Retención", euros(retenido, m.tapado)); Dato("Antes de la retención", euros(neto + retenido, m.tapado)) }
        }
        Seccion("De dónde") { for (c in cobrado) Dato(c.activo.nombre, euros(c.neto, m.tapado), if (c.cobros == 1) "1 cobro" else "${c.cobros} cobros") }
    }
    Pista("Orientativo: cuenta como vendido primero lo más antiguo (FIFO). No es asesoramiento fiscal; compruébalo con los datos de tu entidad.")
}

/* ── si se vende hoy ── */

/** Las compras que se enseñan una a una. */
private const val COMPRAS = 8

private fun irpfDe(v: SimulacionVenta, m: Mesa) = irpfDeLaVenta(v.ganancia, ganadoEsteAno(m.patrimonio, m.hoy), dividendosEsteAno(m.patrimonio, m.hoy))

/** Cuánto se ganaría y se pagaría vendiendo hoy, todo o una parte. No apunta nada. */
@Composable
internal fun HojaSimular(a: Activo, m: Mesa) {
    val p = posicionDe(a, m); val precio = p.precio; val valor = p.valor
    var parte by rememberSaveable(a.id) { mutableStateOf(false) }
    var escrito by rememberSaveable(a.id) { mutableStateOf("") }
    Fuerte(a.nombre)
    if (p.cerrada) return Pista("Ya no te queda nada que vender.")
    if (precio == null) {
        Pista(if (m.actualizando && a.clave != null) "Buscando su precio…" else "Para hacer la cuenta hace falta saber cuánto vale.")
        return Principal("Poner precio") { m.abrir(HojaPatrimonio.Precio(a.id)) }
    }
    Opciones(listOf(false to "Todo", true to "Una parte"), parte) { parte = it }
    val pedido = leerImporte(escrito)
    if (parte) Importe(
        escrito, "Cuánto quieres sacar",
        if (pedido == null) "cuánto quieres sacar, antes de impuestos" else if (valor != null && pedido > valor) "No tienes tanto: se calcula vendiéndolo todo." else null,
        "Escribe cuánto, por ejemplo 500".takeIf { escrito.isNotBlank() && pedido == null },
    ) { escrito = it }
    val cantidad = if (parte) pedido?.let { cantidadPara(it, p.cantidad, precio.precio) } else p.cantidad
    cantidad?.let { simularVenta(a, it, precio.precio, m.hoy) }?.let { Vendiendo(a, it, precio, m) }
}

@Composable
private fun Vendiendo(a: Activo, v: SimulacionVenta, precio: EnEuros, m: Mesa) {
    val irpf = irpfDe(v, m); val ganado = ganadoEsteAno(m.patrimonio, m.hoy); val gana = v.ganancia > 0; val pierde = v.ganancia < 0
    Respuesta(eurosConSigno(v.ganancia, m.tapado), if (pierde) "perderías vendiendo hoy" else "ganarías vendiendo hoy", pierde)
    Bloque {
        Dato("Cobrarías", euros(v.cobrado, m.tapado), "A ${precioDe(precio.precio, m.tapado)} cada una\n${textoDelPrecio(precio, m.hoy)}")
        Dato("Te costó", euros(v.coste, m.tapado), "Con la comisión de compra")
        if (irpf < 0) Dato("IRPF que te ahorrarías", euros(-irpf, m.tapado), "De lo que pagarías por este año")
        else Dato("IRPF aproximado", euros(irpf, m.tapado), if (irpf > 0 && gana) "El ${tanto(irpf.toDouble() / v.ganancia, 1, signo = false)} de la ganancia" else "Por esta venta")
        if (irpf > 0) Dato("Te quedaría", euros(v.cobrado - irpf, m.tapado), "Lo cobrado menos el IRPF")
        Nota(yaEsteAno(ganado, dividendosEsteAno(m.patrimonio, m.hoy), m.tapado))
        if (gana && ganado < 0) Nota("Como este año llevas pérdidas, esta ganancia no paga, o paga menos.")
        if (pierde && ganado + v.ganancia < 0) Nota("La pérdida que no puedas restar este año se puede restar en los cuatro siguientes.")
        if (pierde) Nota(
            if (a.clase == Clase.CRIPTO) "Ojo: si vuelves a comprar la misma cripto en el año siguiente, puede que la pérdida no se pueda restar todavía."
            else "Ojo: si compras lo mismo en los dos meses de antes o de después de vender (un año si no cotiza en bolsa), la pérdida no se puede restar todavía.",
        )
        if (gana && a.clase == Clase.FONDO) Nota("Si en vez de vender lo traspasas a otro fondo, ahora no pagas IRPF.")
        if (v.conRegalos) Nota("Incluye criptos regaladas, que aquí cuentan con coste cero. En la declaración, lo recibido puede contar ya el año en que llegó: consúltalo.")
    }
    Seccion("Qué compras salen") {
        Pista("Primero lo más antiguo. Lo que llegó por un traspaso cuenta desde que se compró.")
        for (c in v.compras.take(COMPRAS)) Dato(fechaCompleta(c.dia), euros(enCentimos(c.coste), m.tapado), cantidadDe(c.cantidad.setScale(8, RoundingMode.HALF_UP).stripTrailingZeros(), m.tapado))
        val resto = v.compras.size - COMPRAS
        if (resto > 0) Nota((if (resto == 1) "Y una compra más, del " else "Y $resto compras más, hasta la del ") + "${fechaCompleta(v.compras.last().dia)}.")
    }
    Pista(AVISO_IRPF)
}

/** En la ficha de una inversión: el resumen de venderlo todo, que lleva a la cuenta entera. */
@Composable
internal fun SeccionSimular(p: Posicion, m: Mesa) {
    val v = if (m.tapado) null else p.precio?.let { simularVenta(p.activo, p.cantidad, it.precio, m.hoy) }
    val irpf = v?.let { irpfDe(it, m) } ?: 0
    if (!p.cerrada) Ir(
        "moneda", "Si vendes hoy",
        if (v == null) "Cuánto ganarías y qué pagarías de IRPF"
        else (if (v.ganancia < 0) "Perderías ${euros(-v.ganancia)}" else "Ganarías ${euros(v.ganancia)}") +
            if (irpf > 0) ", con unos ${euros(irpf)} de IRPF" else if (irpf < 0) " y ahorrarías ${euros(-irpf)} de IRPF" else ", sin IRPF",
    ) { m.abrir(HojaPatrimonio.Simular(p.activo.id)) }
}
