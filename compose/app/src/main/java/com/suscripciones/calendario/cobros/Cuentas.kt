package com.suscripciones.calendario.cobros

import java.time.LocalDate

/** Lo que cuestan al mes, de media. Una prueba no cuesta nada hasta su primer cobro, salvo que se pida contarla ya. */
fun gastoMensual(subs: List<Suscripcion>, hoy: LocalDate, pruebas: Boolean = false): Long = Math.round(
    subs.filter { it.situacion == Situacion.ACTIVA && !caducada(it, hoy) && (pruebas || !enPrueba(it, hoy)) }.fold(0.0) { n, s -> n + alMes(s.tramo) },
)

/** `pasado`: cuánto se pasa ya del tope. `luego`: cuánto se pasará cuando acaben las pruebas, si hoy todavía cabe. */
data class Ajuste(val gastado: Long, val queda: Long, val pasado: Long, val luego: Long)
fun ajusteAl(subs: List<Suscripcion>, tope: Long, hoy: LocalDate): Ajuste {
    val gastado = gastoMensual(subs, hoy); val pasado = maxOf(0, gastado - tope)
    return Ajuste(gastado, maxOf(0, tope - gastado), pasado, if (pasado > 0) 0 else maxOf(0, gastoMensual(subs, hoy, true) - tope))
}
/** Lo que se pasaría del tope al guardar `nueva` en lugar de lo que haya con su mismo id. 0 si cabe o si no empeora nada. */
fun excesoCon(subs: List<Suscripcion>, nueva: Suscripcion, tope: Long?, hoy: LocalDate): Long {
    if (tope == null) return 0
    val ahora = gastoMensual(subs, hoy, true); val luego = gastoMensual(subs.filter { it.id != nueva.id } + nueva, hoy, true)
    return if (luego > ahora) maxOf(0, luego - tope) else 0
}

/** Lo pagado en un año: por mes (12 importes) y, para el año o uno de sus meses, por suscripción y por categoría. */
data class Pagado(val total: Long, val meses: List<Long>, val subs: List<Pair<Suscripcion, Long>>, val categorias: List<Pair<Categoria, Long>>)
/** Solo cuenta lo ya cobrado: ni lo pendiente ni lo fallido. `mes` va de 1 a 12. */
fun pagadoEn(subs: List<Suscripcion>, ano: Int, mes: Int?, hoy: LocalDate): Pagado {
    val meses = LongArray(12)
    val porSub = subs.mapNotNull { sub ->
        val pagos = cobrosEntre(sub, LocalDate.of(ano, 1, 1), LocalDate.of(ano, 12, 31), hoy).filter { it.estado == Estado.PAGADO }
        for (c in pagos) meses[c.dia.monthValue - 1] += c.centimos
        (sub to pagos.filter { mes == null || it.dia.monthValue == mes }.sumOf { it.centimos }).takeIf { it.second > 0 }
    }
    val porCategoria = LinkedHashMap<Categoria, Long>()
    for ((sub, n) in porSub) porCategoria.merge(sub.categoria, n, Long::plus)
    return Pagado(porSub.sumOf { it.second }, meses.toList(), porSub.sortedByDescending { it.second }, porCategoria.toList().sortedByDescending { it.second })
}
/** El primer año con algo apuntado. */
fun primerAno(subs: List<Suscripcion>, hoy: LocalDate): Int = minOf(hoy.year, subs.minOfOrNull { it.tramos[0].desde.year } ?: hoy.year)

/** `moneda`: la del recibo, si no son euros. */
data class CambioPrecio(val sub: Suscripcion, val dia: LocalDate, val antes: Long, val ahora: Long, val moneda: String?, val cada: Periodo)
private fun completo(t: Tramo) = t.divisa?.let { it.total ?: it.centimos } ?: t.reparto?.total ?: t.centimos
/** Cambios del precio completo con la misma frecuencia, del más reciente al más antiguo. Repartirla de otra forma no es un cambio de precio. */
fun cambiosDePrecio(subs: List<Suscripcion>): List<CambioPrecio> = subs.flatMap { sub ->
    // unas condiciones que se corrigieron antes de cobrar nada no fueron nunca un precio
    val reales = sub.tramos.filterIndexed { i, t -> sub.tramos.getOrNull(i + 1)?.let { diasDe(t, t.desde, it.desde.minusDays(1)).isNotEmpty() } ?: true }
    reales.zipWithNext().mapNotNull { (a, b) ->
        val antes = completo(a); val ahora = completo(b); val moneda = b.divisa?.codigo
        if (antes != ahora && a.divisa?.codigo == moneda && a.cada == b.cada) CambioPrecio(sub, b.desde, antes, ahora, moneda, b.cada) else null
    }
}.sortedByDescending { it.dia }
