package com.suscripciones.calendario.datos

import com.suscripciones.calendario.cobros.Cambios
import com.suscripciones.calendario.cobros.HORA
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.patrimonio.Cifrador
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

enum class Tema(val clave: String) { SISTEMA("auto"), CLARO("light"), OSCURO("dark") }

/**
 * `hora`: la de los avisos. `tope`: al mes, en céntimos. `bloqueo`: pedir huella o PIN al abrir.
 * `avisarSaldos`: recordar cada mes que se pongan al día los bancos. `saldosAplazados`: la última vez que se dijo «ahora no».
 * `repasoCada`: meses entre repasos de las suscripciones, 0 si no se quiere. `repasoDesde`: desde cuándo se cuentan.
 * `repasoAplazado`: la última vez que se dijo «ahora no».
 */
data class Datos(
    val subs: List<Suscripcion> = emptyList(), val tema: Tema = Tema.SISTEMA, val hora: LocalTime = HORA, val tope: Long? = null, val bloqueo: Boolean = false,
    val avisarSaldos: Boolean = true, val saldosAplazados: LocalDate? = null,
    val repasoCada: Int = REPASO_CADA, val repasoDesde: LocalDate? = null, val repasoAplazado: LocalDate? = null,
)
const val REPASO_CADA = 3
/** `danados`: había algo que no se entiende y se ha dejado aparte. */
class Lectura(val datos: Datos, val danados: Boolean)

/** Lo mínimo que hace falta del almacén del móvil, para poder probarlo. */
interface Caja { fun leer(clave: String): String?; fun escribir(clave: String, valor: String?): Boolean }

/** `cifrador`: para las llaves de la copia de Drive, que no se guardan a la vista. */
class Almacen(private val caja: Caja, private val cifrador: Cifrador? = null) {
    /** Todavía no se ha guardado nada en este móvil. */
    val sinEstrenar get() = caja.leer(DATOS) == null
    /** Si algo guardado no se entiende, lo deja aparte antes de seguir, para no perderlo al guardar. */
    fun leer(ahora: Long = System.currentTimeMillis()): Lectura = entender().also { if (it.danados) caja.escribir("$DATOS-damaged-$ahora", caja.leer(DATOS)) }
    /** Para los avisos y el widget: lo que se entienda, sin apartar nada. Null si la app aún no ha guardado. */
    fun mirar(): Datos? = if (sinEstrenar) null else entender().datos
    private fun entender(): Lectura {
        val texto = caja.leer(DATOS)?.takeIf { it.isNotEmpty() } ?: return Lectura(Datos(), false)
        val o = analizar(texto).objeto(); val lista = o?.get("subs").lista(); val subs = lista.orEmpty().mapNotNull(::leerSub)
        val danados = lista == null || subs.size != lista.size
        return Lectura(
            Datos(
                subs, Tema.entries.find { it.clave == o?.get("theme").texto() } ?: Tema.SISTEMA,
                o?.get("time").texto()?.takeIf(HORA_VALIDA::matches)?.let(LocalTime::parse) ?: HORA,
                o?.get("budget").entero()?.takeIf { it > 0 }, (o?.get("lock") as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull == true,
                (o?.get("balanceReminder") as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull != false,
                o?.get("balanceSnoozed").dia(),
                o?.get("reviewEvery").entero()?.takeIf { it in 0..24 }?.toInt() ?: REPASO_CADA, o?.get("reviewSince").dia(), o?.get("reviewSnoozed").dia(),
            ), danados,
        )
    }
    fun guardar(d: Datos): Boolean = caja.escribir(DATOS, buildJsonObject {
        put("subs", escribirSubs(d.subs)); put("theme", d.tema.clave); put("time", d.hora.format(DateTimeFormatter.ofPattern("HH:mm"))); put("budget", d.tope); put("lock", d.bloqueo)
        put("balanceReminder", d.avisarSaldos); d.saldosAplazados?.let { put("balanceSnoozed", "$it") }
        put("reviewEvery", d.repasoCada); d.repasoDesde?.let { put("reviewSince", "$it") }; d.repasoAplazado?.let { put("reviewSnoozed", "$it") }
    }.toString())

    var cambios: Cambios?
        get() = leerCambios(caja.leer("rates"))
        set(c) { caja.escribir("rates", c?.let(::escribirCambios)) }
    /** Lo que este móvil recuerda de la copia de Drive. */
    var enlace: Enlace?
        get() = leerEnlaceDrive(caja.leer("backup"), cifrador) ?: leerEnlaceAntiguo(caja.leer("cloud"), cifrador)
        // lo de antes solo se quita cuando lo nuevo ya está guardado
        set(e) { if (caja.escribir("backup", e?.let { escribirEnlaceDrive(it, cifrador) })) caja.escribir("cloud", null) }

    private companion object { const val DATOS = "data"; val HORA_VALIDA = Regex("([01]\\d|2[0-3]):[0-5]\\d") }
}
