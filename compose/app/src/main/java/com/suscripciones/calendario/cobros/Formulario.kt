package com.suscripciones.calendario.cobros

import java.time.LocalDate

/** Lo que se sabe al empezar una nueva: sale del buscador. */
data class Inicio(val nombre: String, val categoria: Categoria, val aspecto: Aspecto)

/** Las opciones de «¿La compartes?», en orden. Sin `personas`, o no se comparte o se escribe la parte a mano. */
enum class Comparte(val nombre: String, val personas: Int? = null) { NO("No"), ENTRE2("Entre 2", 2), ENTRE3("Entre 3", 3), ENTRE4("Entre 4", 4), ENTRE5("Entre 5", 5), ENTRE6("Entre 6", 6), OTRA("Otra parte") }

val AVISOS: List<Pair<Int?, String>> = listOf(null to "Sin aviso", 0 to "El mismo día", 1 to "1 día antes", 2 to "2 días antes", 3 to "3 días antes", 7 to "1 semana antes", 14 to "2 semanas antes", 30 to "1 mes antes")
val TIPOS = listOf(Tipo.RENUEVA to "Se renueva", Tipo.UNICO to "Pago único", Tipo.PRUEBA to "Prueba gratis")
const val EURO = "EUR"
val DIAS_POSIBLES: ClosedRange<LocalDate> = LocalDate.of(2000, 1, 1)..LocalDate.of(2100, 12, 31)

/** Las que se pueden elegir, y la que ya tenía si no está entre ellas. */
fun monedasDe(f: Formulario): List<Pair<String, String>> =
    listOf(EURO to "Euros (€)") + MONEDAS.map { (clave, m) -> clave to "${m.first} (${m.second})" } + listOf(f.moneda to f.moneda).filter { f.moneda != EURO && f.moneda !in MONEDAS }

internal fun escrito(centimos: Long) = "${centimos / 100},${"%02d".format(centimos % 100)}"

/** Lo escrito en el formulario, tal cual. `habitual` es null con una frecuencia personalizada. */
data class Formulario(
    val sub: Suscripcion?, val renueva: Boolean, val nombre: String, val categoria: Categoria, val aspecto: Aspecto,
    val importe: String, val moneda: String, val comparte: Comparte, val parte: String, val tipo: Tipo, val habitual: Habitual?, val cantidad: String, val unidad: Unidad,
    val dia: LocalDate, val aviso: Int?, val cuenta: String, val web: String, val notas: String,
    /** Si la fecha o el aviso ya se han elegido a mano: entonces cambiar de tipo no los toca. */
    val diaTocado: Boolean = false, val avisoTocado: Boolean = false,
    /** Cuántas veces se ha intentado guardar: los errores salen a partir de la primera. */
    val intentos: Int = 0,
    /** Con quién se comparte; opcional. */
    val gente: List<Nombrada> = emptyList(),
    val pago: String = "",
    /** Quién paga una compartida. Null: sin contestar. */
    val paga: QuienPaga? = null,
) {
    /** Cada tipo pregunta por una fecha distinta: propone la suya mientras no se haya tocado. */
    fun con(tipo: Tipo, hoy: LocalDate) = copy(
        tipo = tipo,
        dia = when {
            diaTocado -> dia
            tipo == Tipo.PRUEBA -> hoy.plusDays(14)
            sub == null || renueva -> hoy
            tipo == sub.tipo -> proximoDia(sub, hoy)
            tipo == Tipo.UNICO -> ultimoCobrado(sub, hoy) ?: proximoDia(sub, hoy)
            else -> caducidad(sub) ?: proximoDia(sub, hoy)
        },
        aviso = if (sub != null || avisoTocado) aviso else when (tipo) { Tipo.UNICO -> 7; Tipo.PRUEBA -> 2; Tipo.RENUEVA -> 1 },
    )
}

fun formularioNuevo(i: Inicio, hoy: LocalDate) = Formulario(null, false, i.nombre, i.categoria, i.aspecto, "", EURO, Comparte.NO, "", Tipo.RENUEVA, Habitual.MES, "2", Unidad.ANOS, hoy, 1, "", "", "")

/** `renueva`: es la renovación de un pago único, no una corrección. */
fun formularioDe(sub: Suscripcion, renueva: Boolean, hoy: LocalDate): Formulario {
    val t = sub.tramo; val propio = t.cada.habitual == null
    val comparte = t.reparto?.let { r -> Comparte.entries.find { it.personas != null && it.personas == r.personas } ?: Comparte.OTRA } ?: Comparte.NO
    return Formulario(
        sub, renueva, sub.nombre, sub.categoria, sub.aspecto,
        escrito(t.divisa?.let { it.total ?: it.centimos } ?: t.reparto?.total ?: t.centimos), t.divisa?.codigo ?: EURO,
        comparte, if (comparte == Comparte.OTRA) escrito(t.divisa?.centimos ?: t.centimos) else "",
        if (sub.tipo != Tipo.PRUEBA || enPrueba(sub, hoy)) sub.tipo else Tipo.RENUEVA,
        t.cada.habitual, if (propio) "${t.cada.numero}" else "2", if (propio) t.cada.unidad else Unidad.ANOS,
        if (renueva) hoy else proximoDia(sub, hoy), sub.aviso, sub.cuenta ?: "", sub.web ?: "", sub.notas ?: "", pago = sub.pago ?: "",
        gente = sub.gente.map { Nombrada(it.nombre, it) },
        paga = (sub.laPago ?: true.takeIf { sub.gente.isNotEmpty() })?.let { if (it) QuienPaga.YO else QuienPaga.OTRO },
    )
}

enum class Fallo { IMPORTE, PERIODO, PARTE, NOMBRE, DIA, WEB }

/** Todo lo que se lee en el formulario además de lo escrito. */
class VistaFormulario(
    val signo: String, val etiquetaPeriodo: String, val etiquetaDia: String,
    /** El importe pasado a euros, o qué pasa con el cambio. */
    val cambio: String?, val faltaCambio: Boolean,
    val tuParte: String?, val pistaDia: String?, val nota: String?, val exceso: String?, val boton: String,
    /** Lo que está mal, haya o no que enseñarlo todavía. */
    val fallos: Map<Fallo, String>,
    /** Lo que se guardaría; null si falta algo. */
    val borrador: Borrador?,
)

/** Un euro en esa moneda, y de qué día es. Si hoy no se sabe, vale el que ya tenía guardado. */
private class Cambio(val porEuro: Double, val dia: LocalDate)
private fun cambioDe(f: Formulario, cambios: Cambios?): Cambio? = cambios?.porEuro?.get(f.moneda)?.let { Cambio(it, cambios.dia) }
    ?: f.sub?.tramo?.divisa?.takeIf { it.codigo == f.moneda }?.let { Cambio(it.cambio, it.dia) }

/** Lo que pagas tú, en la moneda elegida. El importe grande es siempre el precio completo. */
private class TuParte(val tuyo: Long, val reparto: Reparto?)
private fun tuParteDe(f: Formulario): TuParte? {
    val total = leerImporte(f.importe) ?: return null
    val tuyo = when (f.comparte) {
        Comparte.NO -> return TuParte(total, null)
        Comparte.OTRA -> leerImporte(f.parte)?.takeIf { it <= total }
        Comparte.ENTRE2, Comparte.ENTRE3, Comparte.ENTRE4, Comparte.ENTRE5, Comparte.ENTRE6 -> f.comparte.personas?.let { parteDe(total, it) }
    } ?: return null
    return TuParte(tuyo, if (tuyo == total) null else Reparto(total, f.comparte.personas))
}

private fun periodoDe(f: Formulario) = f.habitual?.let { Periodo(it.clave) } ?: Periodo.propio(f.cantidad, f.unidad)
private fun String.oNada() = trim().ifEmpty { null }

private fun fallosDe(f: Formulario, hoy: LocalDate): Map<Fallo, String> = buildMap {
    val total = leerImporte(f.importe); val parte = leerImporte(f.parte)
    if (total == null) put(Fallo.IMPORTE, "Escribe un importe, por ejemplo 12,99")
    if (periodoDe(f) == null) put(Fallo.PERIODO, "Escribe un número del 1 al 99")
    if (f.comparte == Comparte.OTRA) {
        if (parte == null) put(Fallo.PARTE, "Escribe cuánto pagas tú") else if (total != null && parte > total) put(Fallo.PARTE, "Tu parte no puede ser mayor que el precio")
    }
    if (f.nombre.isBlank()) put(Fallo.NOMBRE, "Ponle un nombre")
    if (f.tipo == Tipo.PRUEBA && f.dia < hoy) put(Fallo.DIA, "Elige una fecha que no haya pasado")
    if (f.web.isNotBlank() && leerEnlace(f.web) == null) put(Fallo.WEB, "Escribe una web, por ejemplo netflix.com, o déjalo vacío")
}
private fun pistaDelDia(f: Formulario, nueva: Suscripcion?, hoy: LocalDate): String? = when (f.tipo) {
    Tipo.PRUEBA -> "Ese día será el primer cobro si no la cancelas antes."
    Tipo.UNICO -> nueva?.let(::caducidad)?.let { "${if (it > hoy) "Caduca" else "Caducó"} el ${largo(it, hoy)}." }
    Tipo.RENUEVA -> if (f.sub != null) null else if (nueva != null && f.dia < hoy) "El siguiente será el ${largo(proximoDia(nueva, hoy), hoy)}." else "Si ya lo pagaste, pon el día en que lo compraste."
}

fun vistaDe(f: Formulario, subs: List<Suscripcion>, tope: Long?, cambios: Cambios?, hoy: LocalDate): VistaFormulario {
    val sub = f.sub; val enEuros = f.moneda == EURO; val cambio = if (enEuros) null else cambioDe(f, cambios); val fallos = fallosDe(f, hoy)
    val parte = tuParteDe(f)
    val pagas = if (parte == null) null else if (enEuros) EnEuros(parte.tuyo, parte.reparto, null) else cambio?.let { convertir(parte.tuyo, parte.reparto, f.moneda, it.porEuro, it.dia) }
    val borrador = periodoDe(f)?.let { Borrador(f.nombre.trim(), f.categoria, f.aspecto, f.aviso, pagas?.centimos ?: 0, it, f.dia, f.tipo, pagas?.reparto, pagas?.divisa, f.cuenta.oNada(), leerEnlace(f.web), f.notas.oNada(), f.pago.oNada()) }
    val nueva = borrador?.let { crear(sub?.id ?: "", it) }
    // a quien se apunta ahora se le cuenta desde el último cobro que ya ha pasado
    val desde = (sub ?: nueva)?.let { ultimoCobrado(it, hoy) } ?: hoy
    val exceso = if (nueva == null || pagas == null || Fallo.DIA in fallos) 0 else excesoCon(subs, if (sub != null) nueva.copy(pausas = sub.pausas) else nueva, tope, hoy)
    return VistaFormulario(
        signo = if (enEuros) "€" else MONEDAS[f.moneda]?.second ?: f.moneda,
        etiquetaPeriodo = when (f.tipo) { Tipo.RENUEVA -> "Se cobra cada"; Tipo.UNICO -> "Dura"; Tipo.PRUEBA -> "Después se cobra cada" },
        etiquetaDia = when (f.tipo) { Tipo.PRUEBA -> "La prueba acaba el"; Tipo.UNICO -> "Fecha de pago"; Tipo.RENUEVA -> if (sub == null) "Fecha de pago" else "Próximo cobro" },
        cambio = if (cambio != null && pagas != null) "${if (pagas.reparto != null) "Tu parte: unos" else "Unos"} ${dinero(pagas.centimos)}, al cambio del ${largo(cambio.dia, hoy)}" else null,
        faltaCambio = !enEuros && cambio == null,
        tuParte = if (f.comparte.personas != null && parte != null) "Tu parte: ${if (enEuros) dinero(parte.tuyo) else enDivisa(parte.tuyo, f.moneda)}. Es lo que cuenta en la app." else null,
        pistaDia = pistaDelDia(f, nueva, hoy),
        nota = if (sub != null && !f.renueva && f.tipo == Tipo.RENUEVA) "Si cambias el precio, la frecuencia o la fecha, los cobros anteriores se quedan como estaban." else null,
        exceso = if (tope != null && exceso > 0) "Con esto te pasarás ${dinero(exceso)} al mes de tu tope de ${dinero(tope)}." else null,
        boton = if (f.renueva) "Guardar renovación" else if (sub != null) "Guardar cambios" else "Añadir suscripción",
        fallos = fallos, borrador = borrador?.takeIf { fallos.isEmpty() && pagas != null }?.copy(gente = genteDe(f, desde), laPago = laPagoDe(f), idos = idosDe(f, desde)),
    )
}
