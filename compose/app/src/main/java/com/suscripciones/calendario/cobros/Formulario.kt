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

private fun escrito(centimos: Long) = "${centimos / 100},${"%02d".format(centimos % 100)}"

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
    return Formulario(
        sub, renueva, sub.nombre, sub.categoria, sub.aspecto,
        escrito(t.divisa?.let { it.total ?: it.centimos } ?: t.reparto?.total ?: t.centimos), t.divisa?.codigo ?: EURO,
        t.reparto?.let { r -> Comparte.entries.find { it.personas != null && it.personas == r.personas } ?: Comparte.OTRA } ?: Comparte.NO,
        if (t.reparto != null && Comparte.entries.none { it.personas != null && it.personas == t.reparto.personas }) escrito(t.divisa?.centimos ?: t.centimos) else "",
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

fun vistaDe(f: Formulario, subs: List<Suscripcion>, tope: Long?, cambios: Cambios?, hoy: LocalDate): VistaFormulario {
    val sub = f.sub; val divisaVieja = sub?.tramo?.divisa?.takeIf { it.codigo == f.moneda }
    val enEuros = f.moneda == EURO
    val cambio = if (enEuros) null else cambios?.porEuro?.get(f.moneda)?.let { it to cambios.dia } ?: divisaVieja?.let { it.cambio to it.dia }
    val cada = f.habitual?.let { Periodo(it.clave) } ?: Periodo.propio(f.cantidad, f.unidad)
    val web = leerEnlace(f.web)

    // el importe grande es siempre el precio completo; `centimos`, lo que pagas tú
    val total = leerImporte(f.importe); val parte = leerImporte(f.parte)
    val malaParte = f.comparte == Comparte.OTRA && (parte == null || (total != null && parte > total))
    // en la moneda elegida; a euros se pasa justo después
    val tuyo = if (total == null || malaParte) null else when (f.comparte) { Comparte.NO -> total; Comparte.OTRA -> parte; else -> parteDe(total, f.comparte.personas!!) }
    val repartido = if (total == null || f.comparte == Comparte.NO || tuyo == total) null else Reparto(total, f.comparte.personas)
    val convertido = if (tuyo != null && cambio != null) convertir(tuyo, repartido, f.moneda, cambio.first, cambio.second) else null
    val centimos = if (enEuros) tuyo else convertido?.centimos; val reparto = if (enEuros) repartido else convertido?.reparto

    val borrador = cada?.let { Borrador(f.nombre.trim(), f.categoria, f.aspecto, f.aviso, centimos ?: 0, it, f.dia, f.tipo, reparto, convertido?.divisa, f.cuenta.trim().ifEmpty { null }, web, f.notas.trim().ifEmpty { null }, f.pago.trim().ifEmpty { null }) }
    val nueva = borrador?.let { crear(sub?.id ?: "", it) }
    // a quien se apunta ahora se le cuenta desde el último cobro que ya ha pasado
    val desde = (sub ?: nueva)?.let { ultimoCobrado(it, hoy) } ?: hoy
    val tarde = f.tipo == Tipo.PRUEBA && f.dia < hoy
    val exceso = if (nueva == null || centimos == null || tarde) 0 else excesoCon(subs, if (sub != null) nueva.copy(pausas = sub.pausas) else nueva, tope, hoy)

    val fallos = buildMap {
        if (total == null) put(Fallo.IMPORTE, "Escribe un importe, por ejemplo 12,99")
        if (cada == null) put(Fallo.PERIODO, "Escribe un número del 1 al 99")
        if (malaParte) put(Fallo.PARTE, if (parte == null) "Escribe cuánto pagas tú" else "Tu parte no puede ser mayor que el precio")
        if (f.nombre.isBlank()) put(Fallo.NOMBRE, "Ponle un nombre")
        if (tarde) put(Fallo.DIA, "Elige una fecha que no haya pasado")
        if (f.web.isNotBlank() && web == null) put(Fallo.WEB, "Escribe una web, por ejemplo netflix.com, o déjalo vacío")
    }
    return VistaFormulario(
        signo = if (enEuros) "€" else MONEDAS[f.moneda]?.second ?: f.moneda,
        etiquetaPeriodo = when (f.tipo) { Tipo.RENUEVA -> "Se cobra cada"; Tipo.UNICO -> "Dura"; Tipo.PRUEBA -> "Después se cobra cada" },
        etiquetaDia = if (f.tipo == Tipo.PRUEBA) "La prueba acaba el" else if (f.tipo == Tipo.UNICO || sub == null) "Fecha de pago" else "Próximo cobro",
        cambio = if (cambio != null && centimos != null) "${if (reparto != null) "Tu parte: unos" else "Unos"} ${dinero(centimos)}, al cambio del ${largo(cambio.second, hoy)}" else null,
        faltaCambio = !enEuros && cambio == null,
        tuParte = if (f.comparte.personas != null && tuyo != null) "Tu parte: ${if (enEuros) dinero(tuyo) else enDivisa(tuyo, f.moneda)}. Es lo que cuenta en la app." else null,
        pistaDia = when {
            f.tipo == Tipo.PRUEBA -> "Ese día será el primer cobro si no la cancelas antes."
            f.tipo == Tipo.UNICO -> nueva?.let(::caducidad)?.let { "${if (it > hoy) "Caduca" else "Caducó"} el ${largo(it, hoy)}." }
            sub != null -> null
            nueva != null && f.dia < hoy -> "El siguiente será el ${largo(proximoDia(nueva, hoy), hoy)}."
            else -> "Si ya lo pagaste, pon el día en que lo compraste."
        },
        nota = if (sub != null && !f.renueva && f.tipo == Tipo.RENUEVA) "Si cambias el precio, la frecuencia o la fecha, los cobros anteriores se quedan como estaban." else null,
        exceso = if (exceso > 0) "Con esto te pasarás ${dinero(exceso)} al mes de tu tope de ${dinero(tope!!)}." else null,
        boton = if (f.renueva) "Guardar renovación" else if (sub != null) "Guardar cambios" else "Añadir suscripción",
        fallos = fallos, borrador = borrador?.takeIf { fallos.isEmpty() && centimos != null }?.copy(gente = genteDe(f, desde), laPago = laPagoDe(f), idos = idosDe(f, desde)),
    )
}
