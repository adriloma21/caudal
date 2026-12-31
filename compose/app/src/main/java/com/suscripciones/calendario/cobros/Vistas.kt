package com.suscripciones.calendario.cobros

import com.suscripciones.calendario.ui.simple
import java.time.LocalDate
import java.time.Month

/*
 * Lo que dicen la lista y el detalle. Aparte de las pantallas, para comparar cada palabra con la app web.
 */

private fun corto(dia: LocalDate, hoy: LocalDate) = if (dia.year == hoy.year) diaCorto(dia) else "${diaCorto(dia)} ${dia.year}"
internal fun largo(dia: LocalDate, hoy: LocalDate) = if (dia.year == hoy.year) diaYMes(dia) else "${diaYMes(dia)} de ${dia.year}"

/** `apagada`: ya no se cobra. */
data class Fila(val sub: Suscripcion, val cuando: String, val precio: String, val detalle: String, val apagada: Boolean)
fun filaDe(sub: Suscripcion, hoy: LocalDate): Fila {
    val t = sub.tramo; val fin = caducidad(sub); val siguiente = proximoCobro(sub, hoy)?.dia
    val cuando = when {
        sub.situacion == Situacion.PAUSADA -> "En pausa"
        sub.situacion == Situacion.CANCELADA -> "Cancelada"
        enPrueba(sub, hoy) -> "Prueba gratis hasta el ${corto(t.ancla, hoy)}"
        siguiente != null -> if (siguiente == hoy) "Hoy" else corto(siguiente, hoy)
        fin != null -> "${if (fin > hoy) "Caduca el" else "Caducó el"} ${corto(fin, hoy)}"
        else -> ""
    }
    return Fila(sub, cuando, dinero(t.centimos), (if (t.divisa != null) "${precio(t)} " else "") + if (fin != null) textoDuracion(t.cada) else textoFrecuencia(t.cada), sub.situacion != Situacion.ACTIVA || caducada(sub, hoy))
}

/** `lleno`: qué parte del tope se gasta, de 0 a 1. */
data class Tope(val titular: String, val detalle: String, val aviso: String?, val lleno: Float, val pasado: Boolean)
fun topeDe(subs: List<Suscripcion>, tope: Long, hoy: LocalDate): Tope {
    val a = ajusteAl(subs, tope, hoy)
    return Tope(
        if (a.pasado > 0) "Te pasas ${dinero(a.pasado)}" else if (a.queda > 0) "Te quedan ${dinero(a.queda)}" else "Estás justo en el tope", "Tope: ${dinero(tope)} al mes",
        if (a.luego > 0) "Cuando acaben tus pruebas gratis te pasarás ${dinero(a.luego)}." else null, (a.gastado.toFloat() / tope).coerceIn(0f, 1f), a.pasado > 0,
    )
}

data class Listado(val alMes: String, val alAno: String, val tope: Tope?, val categorias: List<Triple<Categoria, String, Float>>, val activas: List<Fila>, val caducadas: List<Fila>, val paradas: List<Fila>)
fun listadoDe(subs: List<Suscripcion>, hoy: LocalDate, tope: Long?): Listado {
    val (enMarcha, paradas) = subs.partition { it.situacion == Situacion.ACTIVA }
    val (caducadas, activas) = enMarcha.partition { caducada(it, hoy) }
    // una prueba no cuesta nada hasta su primer cobro
    val pagan = activas.filter { !enPrueba(it, hoy) }
    val partes = Categoria.entries.map { c -> c to pagan.filter { it.categoria == c }.sumOf { alMes(it.tramo) } }.filter { it.second > 0 }.sortedByDescending { it.second }
    return Listado(
        dinero(gastoMensual(subs, hoy)), dinero(Math.round(pagan.sumOf { alAno(it.tramo) })), tope?.let { topeDe(subs, it, hoy) },
        partes.map { (c, n) -> Triple(c, dinero(Math.round(n)), (n / partes[0].second).toFloat()) },
        activas.map { it to (proximoCobro(it, hoy)?.dia ?: caducidad(it) ?: LocalDate.MAX) }.sortedBy { it.second }.map { filaDe(it.first, hoy) }, caducadas.map { filaDe(it, hoy) }, paradas.map { filaDe(it, hoy) },
    )
}

enum class Marca(val texto: String) { FALLIDO("Marcar fallido"), PAGADO("Marcar pagado"), DESHACER("Deshacer") }
data class Movimiento(val cobro: Cobro, val dia: String, val estado: String, val marcas: List<Marca>)
private val ESTADOS = mapOf(Estado.PAGADO to "Pagado", Estado.PENDIENTE to "Pendiente", Estado.FALLIDO to "Falló", Estado.CADUCA to "Caduca")
private fun movimiento(c: Cobro, hoy: LocalDate) = Movimiento(c, largo(c.dia, hoy), "${ESTADOS[c.estado]} · ${dinero(c.centimos)}", listOfNotNull(
    Marca.FALLIDO.takeIf { c.dia <= hoy && c.estado != Estado.FALLIDO }, Marca.PAGADO.takeIf { c.dia <= hoy && c.estado != Estado.PAGADO }, Marca.DESHACER.takeIf { c.dia > hoy && c.estado == Estado.PAGADO }))

enum class Accion(val texto: String, val icono: String) { EDITAR("Editar", "editar"), RENOVAR("Renovar", "renovar"), PAUSAR("Pausar", "pausar"), REACTIVAR("Reactivar", "reactivar"), BAJA("Dar de baja", "baja") }
/** `elegido`: el cobro que se tocó para llegar aquí. */
data class Ficha(
    val precio: String, val cadencia: String, val lineas: List<String>, val elegido: Movimiento?, val acciones: List<Accion>, val nota: String?,
    val enlace: Pair<String, String>?, val titulo: String, val cobros: List<Movimiento>,
)
fun fichaDe(sub: Suscripcion, dia: LocalDate?, hoy: LocalDate): Ficha {
    val t = sub.tramo; val fin = caducidad(sub); val siguiente = proximoCobro(sub, hoy)?.dia; val prueba = enPrueba(sub, hoy); val s = sub.situacion
    val elegido = dia?.let { cobrosEntre(sub, it, it, hoy).firstOrNull() }
    val pasados = cobrosEntre(sub, sub.tramos[0].desde, hoy, hoy).asReversed().filter { it.clave != elegido?.clave }.take(12)
    val estado = when {
        s == Situacion.PAUSADA -> "En pausa"
        s == Situacion.CANCELADA -> "Cancelada"
        prueba -> "Prueba gratis hasta el ${largo(t.ancla, hoy)}"
        siguiente != null -> when (siguiente) { hoy -> "Se cobra hoy"; hoy.plusDays(1) -> "Se cobra mañana"; else -> "Próximo cobro: ${largo(siguiente, hoy)}" }
        fin != null -> if (fin < hoy) "Caducó el ${largo(fin, hoy)}" else if (fin == hoy) "Caduca hoy" else "Caduca el ${largo(fin, hoy)}"
        else -> null
    }
    val web = sub.web?.let(::leerEnlace)
    return Ficha(
        precio(t), if (fin != null) textoDuracion(t.cada) else "/ ${textoPeriodo(t.cada)}",
        listOfNotNull(t.divisa?.let { "Unos ${dinero(t.centimos)}, al cambio del ${largo(it.dia, hoy)}" }, t.reparto?.let { textoReparto(it, t.divisa).replaceFirstChar(Char::uppercase) }, estado),
        elegido?.let { movimiento(it, hoy) },
        listOfNotNull(Accion.EDITAR.takeIf { s != Situacion.CANCELADA }, if (s != Situacion.ACTIVA) Accion.REACTIVAR else if (fin != null) Accion.RENOVAR else Accion.PAUSAR, Accion.BAJA.takeIf { s != Situacion.CANCELADA && fin == null }),
        if (fin != null) null else (if (prueba) "Si no la cancelas antes, ese día se cobrarán ${coste(t)}. " else "") + "Aquí solo llevas la cuenta: para darte de baja de verdad, hazlo también en su web o con la empresa.",
        if (web != null) "Abrir la web para cancelar" to web else if (fin == null && s != Situacion.CANCELADA) "Buscar cómo cancelarla" to buscarComoCancelar(sub.nombre) else null,
        if (elegido != null) "Otros cobros" else "Últimos cobros", pasados.map { movimiento(it, hoy) },
    )
}

/** `lleno`: su altura respecto a la barra más alta, de 0 a 1. `llego`: ese mes ya ha empezado. */
data class Barra(val mes: Int, val letra: String, val texto: String, val lleno: Float, val llego: Boolean)
data class LineaCambio(val sub: Suscripcion, val dia: LocalDate, val precios: String, val desde: String, val sentido: String, val porcentaje: String)
/** `barras` y `maximo` faltan si ese año no se pagó nada. `vacio`: por qué no hay desglose. */
data class Estadisticas(
    val total: String, val rotulo: String, val maximo: String, val barras: List<Barra>, val vacio: String?, val categorias: List<Triple<Categoria, String, Float>>,
    val subs: List<Pair<Suscripcion, String>>, val hayAntes: Boolean, val hayDespues: Boolean,
)
/** `mes` va de 1 a 12; sin él, el año entero. */
fun estadisticasDe(subs: List<Suscripcion>, ano: Int, mes: Int?, hoy: LocalDate): Estadisticas {
    val p = pagadoEn(subs, ano, mes, hoy); val mayor = p.meses.max(); val ultimo = if (ano == hoy.year) hoy.monthValue else 12
    return Estadisticas(
        dinero(p.total), "Pagado en ${if (mes == null) "$ano" else nombreMes(Month.of(mes))}" + if (ano == hoy.year && (mes == null || mes == ultimo)) ", hasta hoy" else "",
        dinero(mayor), if (mayor == 0L) emptyList() else p.meses.mapIndexed { i, n -> val nombre = nombreMes(Month.of(i + 1)); Barra(i + 1, nombre.take(1).uppercase(), "$nombre: ${dinero(n)}", n.toFloat() / mayor, i < ultimo) },
        if (p.total > 0) null else if (mes == null) "Este año no hay nada pagado." else "Ese mes no pagaste nada.",
        p.categorias.map { (c, n) -> Triple(c, dinero(n), n.toFloat() / p.categorias[0].second) }, p.subs.map { (s, n) -> s to dinero(n) }, ano > primerAno(subs, hoy), ano < hoy.year,
    )
}
fun lineasDeCambios(subs: List<Suscripcion>, hoy: LocalDate) = cambiosDePrecio(subs).map { c ->
    fun precio(n: Long) = if (c.moneda != null) enDivisa(n, c.moneda) else dinero(n)
    LineaCambio(c.sub, c.dia, "De ${precio(c.antes)} a ${precio(c.ahora)} ${textoFrecuencia(c.cada)}", "Desde el ${largo(c.dia, hoy)}", if (c.ahora > c.antes) "Sube" else "Baja", porcentaje(c.ahora.toDouble() / c.antes - 1))
}

/** El tope tal como se escribe: "50,00". */
fun topeEscrito(tope: Long?) = tope?.let { "${it / 100},${(it % 100).toString().padStart(2, '0')}" } ?: ""
fun notaDelTope(gastado: Long) = "Ahora gastas ${dinero(gastado)} al mes de media. Los pagos anuales o más largos se reparten entre sus meses."

/** Con menos, se ven de un vistazo y el buscador estorbaría. */
const val CON_BUSCADOR = 8

/** Las que llevan en el nombre todo lo escrito, en cualquier orden y sin mirar tildes ni mayúsculas. */
fun filtrar(filas: List<Fila>, texto: String): List<Fila> {
    val palabras = simple(texto).split(" ")
    return filas.filter { f -> simple(f.sub.nombre).let { nombre -> palabras.all { it in nombre } } }
}
