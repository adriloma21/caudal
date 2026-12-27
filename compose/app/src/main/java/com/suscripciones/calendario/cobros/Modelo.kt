package com.suscripciones.calendario.cobros

import java.time.LocalDate

/** Cada cuánto se cobra. Una habitual ("month") o una propia: "3y" es cada 3 años, "18m" cada 18 meses, "2w" cada 2 semanas. */
data class Periodo(val texto: String) {
    val habitual = Habitual.entries.find { it.clave == texto }
    private val igual = habitual?.igual ?: texto
    val numero = igual.dropLast(1).toInt()
    val unidad = Unidad.entries.first { it.clave == igual.last() }
    /** Lo que dura: en semanas o en meses, nunca las dos. */
    val semanas = if (unidad == Unidad.SEMANAS) numero else 0
    val meses = when (unidad) { Unidad.SEMANAS -> 0; Unidad.MESES -> numero; Unidad.ANOS -> numero * 12 }

    companion object {
        private val PROPIA = Regex("[1-9][0-9]?[wmy]")
        /** null si no se entiende. */
        fun leer(texto: String?): Periodo? = texto?.takeIf { t -> Habitual.entries.any { it.clave == t } || PROPIA.matches(t) }?.let(::Periodo)
        fun de(texto: String): Periodo = requireNotNull(leer(texto)) { "periodo $texto" }
        /** De lo escrito en el formulario; null si el número no vale. Si equivale a una habitual, da esa. */
        fun propio(numero: String, unidad: Unidad): Periodo? {
            val p = leer("${numero.trim()}${unidad.clave}") ?: return null
            return Habitual.entries.map { Periodo(it.clave) }.find { it.semanas == p.semanas && it.meses == p.meses } ?: p
        }
    }
}
enum class Habitual(val clave: String, val nombre: String, val igual: String) {
    SEMANA("week", "semana", "1w"), MES("month", "mes", "1m"), TRIMESTRE("quarter", "trimestre", "3m"), SEMESTRE("half", "semestre", "6m"), ANO("year", "año", "1y")
}
enum class Unidad(val clave: Char, val plural: String) { SEMANAS('w', "semanas"), MESES('m', "meses"), ANOS('y', "años") }

enum class Categoria(val clave: String, val nombre: String) {
    VIDEO("video", "Series y vídeo"), MUSICA("music", "Música"), DEPORTE("sport", "Deporte"), APPS("software", "Apps y nube"),
    JUEGOS("games", "Juegos"), CASA("home", "Casa"), OTROS("other", "Otros"),
}

/** RENUEVA; UNICO: un solo pago en `ancla` que dura `cada` y caduca; PRUEBA: gratis hasta `ancla`, que es el primer cobro. */
enum class Tipo { RENUEVA, UNICO, PRUEBA }

/** Si se comparte, el precio completo. Sin `personas`, el reparto no es a partes iguales. */
data class Reparto(val total: Long, val personas: Int? = null)
/** Lo que dice el recibo en otra moneda: tu parte, el precio completo si se comparte, y las unidades por euro que se usaron ese `dia`. */
data class Divisa(val codigo: String, val centimos: Long, val total: Long? = null, val cambio: Double, val dia: LocalDate)

/** Condiciones de cobro que valen desde un día hasta que empiezan las siguientes. Los importes, en céntimos de euro; si se comparte, los de tu parte. */
data class Tramo(
    val desde: LocalDate, val ancla: LocalDate, val cada: Periodo, val centimos: Long, val tipo: Tipo = Tipo.RENUEVA,
    val reparto: Reparto? = null, val divisa: Divisa? = null,
)

enum class Situacion(val clave: String) { ACTIVA("active"), PAUSADA("paused"), CANCELADA("cancelled") }
/** Tiempo sin cobros. `hasta` es el primer día en que vuelve a cobrarse. */
data class Pausa(val desde: LocalDate, val hasta: LocalDate?, val tipo: Situacion = Situacion.PAUSADA)

/** CADUCA no es un cobro: marca el día en que deja de valer un pago único. */
enum class Estado { PAGADO, PENDIENTE, FALLIDO, CADUCA }

/** Un logo conocido, un dibujo o la inicial sobre un color "#b3372b". */
data class Aspecto(val marca: String? = null, val dibujo: String? = null, val color: String = "#2a2826")

/** La respuesta a «¿la sigues usando?» y el día en que se dio. */
data class Repaso(val dia: LocalDate, val usa: Boolean)
/** Alguien con quien se comparte. `desde`: el primer cobro que se le cuenta. `pagados`: los días de cobro que ya ha devuelto. */
data class Persona(val nombre: String, val desde: LocalDate, val pagados: Set<LocalDate> = emptySet())
/** Alguien que ya no está: en los cobros desde `desde` y antes de `hasta` se repartía con los demás. Sin nombre: solo hace falta contarlo. */
data class Ido(val desde: LocalDate, val hasta: LocalDate)

data class Suscripcion(
    val id: String, val nombre: String, val aspecto: Aspecto, val tramos: List<Tramo>,
    val pausas: List<Pausa> = emptyList(), val marcas: Map<LocalDate, Estado> = emptyMap(), val categoria: Categoria = Categoria.OTROS,
    /** Días de antelación del aviso, o null si no se quiere. */
    val aviso: Int? = null,
    /** Con qué correo o usuario se contrató, la web para cancelarla y lo que se quiera recordar. */
    val cuenta: String? = null, val web: String? = null, val notas: String? = null,
    /** De qué tarjeta o cuenta sale: un nombre puesto a mano. */
    val pago: String? = null,
    /** Lo último que se contestó en el repaso. */
    val repaso: Repaso? = null,
    /** Si se comparte, quiénes te devuelven su parte. */
    val gente: List<Persona> = emptyList(),
    /** En una compartida, si la pagas tú a la empresa. Null: no se comparte o no se ha dicho. */
    val laPago: Boolean? = null,
    /** Quienes se quitaron, para que lo que ya debían los demás no suba. */
    val idos: List<Ido> = emptyList(),
) {
    val tramo get() = tramos.last()
    val tipo get() = tramo.tipo
    val situacion get() = pausas.find { it.hasta == null }?.tipo ?: Situacion.ACTIVA
}

data class Cobro(val clave: String, val dia: LocalDate, val centimos: Long, val estado: Estado, val sub: Suscripcion)
