package com.suscripciones.calendario.pantallas.patrimonio

import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.cobros.nombreMes
import com.suscripciones.calendario.patrimonio.AlMes
import com.suscripciones.calendario.patrimonio.Avance
import com.suscripciones.calendario.patrimonio.DeDonde
import com.suscripciones.calendario.patrimonio.Dia
import com.suscripciones.calendario.patrimonio.DiaTotal
import com.suscripciones.calendario.patrimonio.FormularioInversion
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Ipc
import com.suscripciones.calendario.patrimonio.Lugar
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Meta
import com.suscripciones.calendario.patrimonio.Movimiento
import com.suscripciones.calendario.patrimonio.Mudanza
import com.suscripciones.calendario.patrimonio.Parte
import com.suscripciones.calendario.patrimonio.Plan
import com.suscripciones.calendario.patrimonio.RepartoObjetivo
import com.suscripciones.calendario.patrimonio.Ritmo
import com.suscripciones.calendario.patrimonio.nombreDe
import com.suscripciones.calendario.patrimonio.siguienteDe
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/* Lo que dicen y calculan las pantallas de Patrimonio. Sin nada de Android: lo usan también las de la web. */

/** Cuánto se aparta de lo que se quiere, en puntos de porcentaje. */
internal fun textoDesvio(puntos: Double): String =
    if (abs(puntos) < .05) "justo lo que quieres" else "${tanto(abs(puntos) / 100, 1, signo = false).removeSuffix("\u00a0%")} puntos de ${if (puntos > 0) "más" else "menos"}"

internal fun textoSuma(suma: Int): String = "Suman $suma\u00a0%" + when {
    suma < 100 -> ": falta un ${100 - suma}\u00a0% por repartir."
    suma > 100 -> ": sobra un ${suma - 100}\u00a0%. Baja alguno para poder guardar."
    else -> "."
}

/** Una frase con lo que toca ahora. */
internal fun estadoDelReparto(o: RepartoObjetivo): String = when {
    o.suma != 100 -> "Tus porcentajes suman ${o.suma}\u00a0%. Tienen que sumar 100 para saber dónde meter dinero."
    o.sinPrecio.isNotEmpty() -> "Falta el precio de ${o.sinPrecio.first().nombre} para saber dónde meter dinero."
    o.total <= 0 -> "Cuando tengas algo invertido verás cuánto se desvía."
    o.cuadrado -> "Ahora mismo está como querías."
    else -> siguienteDe(o)?.let { "Lo próximo que metas, mejor a ${it.activo.nombre} para acercarte." } ?: "Ahora mismo está como querías."
}

/** «marzo de 2029» */
internal fun mesDe(dia: LocalDate) = "${nombreMes(dia)} de ${dia.year}"

/** Cuándo se llegaría al ritmo de ahora, y si eso cumple con la fecha puesta. */
internal fun cuandoSeLlega(a: Avance, ritmo: Ritmo?): String {
    val prevista = a.prevista
    return when {
        a.conseguida -> "¡Conseguida!"
        prevista != null -> "A tu ritmo llegas hacia ${mesDe(prevista)}" + if (a.tarde) ", más tarde de lo que quieres." else "."
        a.muyLejos -> "Al ritmo de ahora tardarías más de 50 años."
        ritmo == null -> "Aún no se puede saber cuándo llegarás: hacen falta dos meses de datos."
        else -> "Al ritmo de ahora no hay fecha: lo que tienes apartado no está subiendo."
    }
}

/** Lo que haría falta para llegar a tiempo; null si no se ha puesto fecha o ya está conseguida. */
internal fun paraLlegar(meta: Meta, a: Avance, tapado: Boolean): String? {
    val fecha = meta.fecha?.takeUnless { a.conseguida } ?: return null
    val falta = a.hacenFalta ?: return "La fecha que pusiste ya ha pasado."
    return "Para llegar el ${fechaCompleta(fecha)}: ${euros(falta, tapado)} al mes."
}

internal const val OTRA = -1

internal val PLAZOS = listOf(5, 10, 20, 30)

internal val RENTABILIDADES = listOf(0, 3, 5, 7)

internal fun dentroDe(anos: Int) = "dentro de $anos ${if (anos == 1) "año" else "años"}"

/** El año de la gráfica que queda bajo el dedo: `parte`, de 0 a 1 a lo ancho. */
internal fun anoBajo(parte: Float, ultimo: Int): Int = (parte.coerceIn(0f, 1f) * ultimo).roundToInt()

internal fun momentoDe(ano: Int, hoy: LocalDate): String = if (ano == 0) "Hoy" else "D${dentroDe(ano).drop(1)}, en ${hoy.year + ano}"

internal fun alMesEscrito(centimos: Long) = if (centimos == 0L) "" else if (centimos % 100 == 0L) "${centimos / 100}" else "${BigDecimal.valueOf(centimos, 2)}".replace('.', ',')

/** De dónde ha salido la cantidad que viene puesta. */
internal fun origenDe(a: AlMes) = when (a.de) {
    DeDonde.PLAN -> "Viene de tus aportaciones de cada mes."
    DeDonde.MEDIA -> "Es lo que has invertido de media en ${if (a.meses == 12) "el último año" else "los últimos ${a.meses} meses"}."
    DeDonde.NADA -> "Escribe cuánto piensas meter cada mes."
}

/** 4.0 → «4,0»; 2.25 → «2,25». */
internal fun enCifra(tasa: Double) = tasa.toString().removeSuffix(".0").let { if ('.' in it) it else "$it.0" }.replace('.', ',')

internal fun hasta(i: Ipc) = "${nombreMes(LocalDate.of(i.anio, i.mes, 1)).lowercase()} de ${i.anio}"

/** Con qué se ha contado de este año, porque cambia el tramo en el que cae la venta. */
internal fun yaEsteAno(ganado: Long, dividendos: Long, tapado: Boolean): String? {
    val partes = listOfNotNull(
        "${euros(abs(ganado), tapado)} ${if (ganado < 0) "perdidos" else "ganados"} al vender".takeIf { ganado != 0L },
        "${euros(dividendos, tapado)} de dividendos e intereses".takeIf { dividendos > 0 },
    )
    return if (partes.isEmpty()) null else "He contado lo que llevas este año: ${partes.joinToString(" y ")}."
}

/** Una parte de todo el patrimonio, con su nombre. */
internal data class Trozo(val nombre: String, val valor: Long, val peso: Double)

internal fun repartoCon(partes: List<Parte>, bancos: Long): List<Trozo> {
    val todo = partes.sumOf { it.valor } + bancos; if (todo <= 0) return emptyList()
    return (partes.map { it.clase.plural to it.valor } + listOf("Bancos" to bancos).filter { it.second > 0 }).sortedByDescending { it.second }.map { (nombre, v) -> Trozo(nombre, v, v.toDouble() / todo) }
}

/** Entre qué valores va la gráfica. No empieza en cero, para que los cambios se vean; por eso debajo se dice entre qué valores se mueve. */
class Escala(val abajo: Long, val arriba: Long) {
    /** 0 arriba del todo y 1 abajo, como se dibuja. */
    fun y(valor: Long): Float = ((arriba - valor).toDouble() / (arriba - abajo)).toFloat()
}

fun escalaDe(dias: List<Dia>): Escala {
    val menor = dias.minOf { minOf(it.valor, it.puesto) }; val mayor = dias.maxOf { maxOf(it.valor, it.puesto) }
    // con todo igual, la línea va por el medio y no se divide entre cero
    val aire = maxOf((mayor - menor) / 12, maxOf(mayor, -mayor) / 200, 1L)
    // solo el total con deudas puede quedar por debajo de cero
    return Escala(if (menor >= 0) maxOf(0L, menor - aire) else menor - aire, mayor + aire)
}

/** Dónde cae un día, de 0 a 1. Por fecha y no por orden: puede faltar alguno. */
fun lugarDe(dia: LocalDate, dias: List<Dia>): Float {
    val desde = dias.first().dia.toEpochDay(); val total = dias.last().dia.toEpochDay() - desde
    return if (total <= 0) 0f else ((dia.toEpochDay() - desde).toDouble() / total).toFloat()
}

/** El día más cercano a un punto de la gráfica, de 0 a 1. */
fun masCerca(dias: List<Dia>, x: Float): Int = dias.indices.minBy { abs(lugarDe(dias[it].dia, dias) - x) }

fun gananciaDe(d: Dia): Double? = if (d.puesto > 0) (d.valor - d.puesto).toDouble() / d.puesto else null

fun tituloDe(h: HojaPatrimonio, m: Mesa): String = when (h) {
    is HojaPatrimonio.Inversion -> m.patrimonio.activos.find { it.id == h.id }?.nombre.orEmpty()
    HojaPatrimonio.Buscar -> "Nueva inversión"
    is HojaPatrimonio.Apuntar -> tituloDelFormulario(h.titulo, m.formulario)
    is HojaPatrimonio.Precio -> "Poner precio"
    HojaPatrimonio.Ventas -> "Ventas por año"
    HojaPatrimonio.Traspaso -> "¿A qué fondo llegó?"
    HojaPatrimonio.Bancos -> "Elige tu banco"
    is HojaPatrimonio.Saldo -> if (h.id == null) "Dinero en un banco" else "Tu saldo"
    is HojaPatrimonio.Dividendo -> "Dividendo"
    is HojaPatrimonio.Mudanza -> "Mover de sitio"
    is HojaPatrimonio.Plan -> "Aportación cada mes"
    HojaPatrimonio.Objetivo -> "Reparto que quieres"
    HojaPatrimonio.Meta -> "Tu meta"
    HojaPatrimonio.Comparar -> "Comparar con el mundo"
    HojaPatrimonio.Proyeccion -> "Cómo puede crecer"
    is HojaPatrimonio.Simular -> "Si vendes hoy"
    HojaPatrimonio.Inflacion -> "Comparar con la inflación"
    HojaPatrimonio.Saldos -> "Actualizar saldos"
    is HojaPatrimonio.Deuda -> if (h.id == null) "Una deuda" else "Tu deuda"
}

/** Al cambiar el tipo dentro del formulario, el título le sigue; al corregir se queda como estaba. */
internal fun tituloDelFormulario(alAbrir: String, f: FormularioInversion?): String = if (f == null || f.corrige != null) alAbrir else when (f.tipo) {
    Movimiento.COMPRA -> if (f.activo == null) "Nueva compra" else "Comprar más"
    Movimiento.VENTA -> "Vender"
    Movimiento.ENTRADA, Movimiento.SALIDA -> "Nuevo traspaso"
    Movimiento.REGALO -> "Nuevo regalo"
}

internal fun comoSeLlama(l: Lugar?) = l?.let(::nombreDe) ?: "Sin indicar"

internal fun comoSeEscribe(centimos: Long) = "${centimos / 100}" + (centimos % 100).let { if (it == 0L) "" else ",${it.toString().padStart(2, '0')}" }

internal fun cuandoToca(toca: LocalDate, hoy: LocalDate) = if (toca == hoy) "Es hoy" else "Tocaba el ${diaCorto(toca)}"

internal fun parteDe(d: DiaTotal, tapado: Boolean): String =
    if (d.deudas == 0L) "${euros(d.invertido, tapado)} invertidos y ${euros(d.bancos, tapado)} en bancos"
    else "${euros(d.invertido, tapado)} invertidos, ${euros(d.bancos, tapado)} en bancos y ${euros(d.deudas, tapado)} de deuda"

internal const val AVISO_IRPF = "Orientativo: no sirve para la declaración. Usa los tramos del ahorro (19\u00a0% hasta 6.000 €, 21\u00a0% hasta 50.000 €, 23\u00a0% hasta 200.000 €, 27\u00a0% hasta 300.000 € y 30\u00a0% desde ahí), que no valen en el País Vasco ni en Navarra. No cuenta la comisión por vender, las pérdidas de otros años ni lo que no esté apuntado aquí, como los intereses de tus cuentas."
