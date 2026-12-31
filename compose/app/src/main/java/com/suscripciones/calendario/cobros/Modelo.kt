@file:UseSerializers(EnDia::class)

package com.suscripciones.calendario.cobros

import com.suscripciones.calendario.datos.EnDia
import com.suscripciones.calendario.datos.EnPeriodo
import kotlinx.serialization.Required
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate

/** Cada cuánto se cobra. Una habitual ("month") o una propia: "3y" es cada 3 años, "18m" cada 18 meses, "2w" cada 2 semanas. */
@Serializable(EnPeriodo::class)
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

@Serializable
enum class Categoria(val nombre: String) {
    @SerialName("video") VIDEO("Series y vídeo"), @SerialName("music") MUSICA("Música"), @SerialName("sport") DEPORTE("Deporte"),
    @SerialName("software") APPS("Apps y nube"), @SerialName("games") JUEGOS("Juegos"), @SerialName("home") CASA("Casa"), @SerialName("other") OTROS("Otros"),
}

/** RENUEVA; UNICO: un solo pago en `ancla` que dura `cada` y caduca; PRUEBA: gratis hasta `ancla`, que es el primer cobro. */
@Serializable
enum class Tipo { @SerialName("renews") RENUEVA, @SerialName("once") UNICO, @SerialName("trial") PRUEBA }

/** Si se comparte, el precio completo. Sin `personas`, el reparto no es a partes iguales. */
@Serializable
data class Reparto(val total: Long, @SerialName("people") val personas: Int? = null)
/** Lo que dice el recibo en otra moneda: tu parte, el precio completo si se comparte, y las unidades por euro que se usaron ese `dia`. */
@Serializable
data class Divisa(@SerialName("code") val codigo: String, @SerialName("cents") val centimos: Long, val total: Long? = null, @SerialName("rate") val cambio: Double, @SerialName("day") val dia: LocalDate)

/** Condiciones de cobro que valen desde un día hasta que empiezan las siguientes. Los importes, en céntimos de euro; si se comparte, los de tu parte. */
@Serializable
data class Tramo(
    @SerialName("from") val desde: LocalDate, @SerialName("anchor") val ancla: LocalDate, @SerialName("every") val cada: Periodo,
    @SerialName("cents") val centimos: Long, @SerialName("kind") val tipo: Tipo = Tipo.RENUEVA,
    @SerialName("split") val reparto: Reparto? = null, @SerialName("fx") val divisa: Divisa? = null,
)

@Serializable
enum class Situacion { @SerialName("active") ACTIVA, @SerialName("paused") PAUSADA, @SerialName("cancelled") CANCELADA }
/** Tiempo sin cobros. `hasta` es el primer día en que vuelve a cobrarse. */
@Serializable
data class Pausa(@SerialName("from") val desde: LocalDate, @SerialName("to") val hasta: LocalDate?, @SerialName("kind") val tipo: Situacion = Situacion.PAUSADA)

/** CADUCA no es un cobro: marca el día en que deja de valer un pago único. */
@Serializable
enum class Estado { @SerialName("paid") PAGADO, @SerialName("pending") PENDIENTE, @SerialName("failed") FALLIDO, @SerialName("expires") CADUCA }

/** Un logo conocido, un dibujo o la inicial sobre un color "#b3372b". */
@Serializable
data class Aspecto(@SerialName("brand") val marca: String? = null, @SerialName("glyph") val dibujo: String? = null, @Required val color: String = "#2a2826")

/** La respuesta a «¿la sigues usando?» y el día en que se dio. */
@Serializable
data class Repaso(@SerialName("day") val dia: LocalDate, @SerialName("used") val usa: Boolean)
/** Alguien con quien se comparte. `desde`: el primer cobro que se le cuenta. `pagados`: los días de cobro que ya ha devuelto. */
@Serializable
data class Persona(@SerialName("name") val nombre: String, @SerialName("from") val desde: LocalDate, @Required @SerialName("paid") val pagados: Set<LocalDate> = emptySet())
/** Alguien que ya no está: en los cobros desde `desde` y antes de `hasta` se repartía con los demás. Sin nombre: solo hace falta contarlo. */
@Serializable
data class Ido(@SerialName("from") val desde: LocalDate, @SerialName("to") val hasta: LocalDate)

@Serializable
data class Suscripcion(
    val id: String, @SerialName("name") val nombre: String, @SerialName("look") val aspecto: Aspecto, @SerialName("terms") val tramos: List<Tramo>,
    @Required @SerialName("gaps") val pausas: List<Pausa> = emptyList(), @Required @SerialName("marks") val marcas: Map<LocalDate, Estado> = emptyMap(),
    @Required @SerialName("category") val categoria: Categoria = Categoria.OTROS,
    /** Días de antelación del aviso, o null si no se quiere. */
    @Required @SerialName("remind") val aviso: Int? = null,
    /** Con qué correo o usuario se contrató, la web para cancelarla y lo que se quiera recordar. */
    @SerialName("account") val cuenta: String? = null, @SerialName("link") val web: String? = null, @SerialName("note") val notas: String? = null,
    /** De qué tarjeta o cuenta sale: un nombre puesto a mano. */
    @SerialName("paidWith") val pago: String? = null,
    /** Lo último que se contestó en el repaso. */
    @SerialName("review") val repaso: Repaso? = null,
    /** Si se comparte, quiénes te devuelven su parte. */
    @SerialName("friends") val gente: List<Persona> = emptyList(),
    /** En una compartida, si la pagas tú a la empresa. Null: no se comparte o no se ha dicho. */
    @SerialName("mine") val laPago: Boolean? = null,
    /** Quienes se quitaron, para que lo que ya debían los demás no suba. */
    @SerialName("left") val idos: List<Ido> = emptyList(),
) {
    init { require(tramos.isNotEmpty()) }
    val tramo get() = tramos.last()
    val tipo get() = tramo.tipo
    val situacion get() = pausas.find { it.hasta == null }?.tipo ?: Situacion.ACTIVA
}

data class Cobro(val clave: String, val dia: LocalDate, val centimos: Long, val estado: Estado, val sub: Suscripcion)
