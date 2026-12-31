package com.suscripciones.calendario.fuera

import com.suscripciones.calendario.cobros.avisosPorDar
import com.suscripciones.calendario.cobros.planearAvisos
import com.suscripciones.calendario.cobros.proximoAvisoDeRepaso
import com.suscripciones.calendario.cobros.tocaRepaso
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Datos
import com.suscripciones.calendario.patrimonio.Boveda
import com.suscripciones.calendario.patrimonio.Cifrador
import com.suscripciones.calendario.patrimonio.proximoAvisoDeSaldos
import com.suscripciones.calendario.patrimonio.sobraElAvisoDeSaldos
import java.time.LocalDate
import java.time.LocalDateTime

/** PREGUNTAR: todavía se puede pedir. NO: el sistema ya no deja preguntar, solo cambiarlo en sus ajustes. */
enum class Permiso { SI, NO, PREGUNTAR }

/** Lo que se toca fuera de la app: un aviso, su botón «Pagado» o un cobro del widget. */
sealed interface Toque {
    /** `pagado`: el aviso cuyo botón «Pagado» se ha tocado. */
    data class UnCobro(val sub: String, val dia: LocalDate, val pagado: Int? = null) : Toque
    data object Saldos : Toque
    data object Repaso : Toque
}

/** Donde el móvil o el navegador enseñan los avisos. `sePaga`: lleva el botón «Pagado». */
interface Bandeja { fun dar(id: Int, titulo: String, texto: String, lleva: Toque, sePaga: Boolean = false); fun quitar(id: Int) }

// los de los cobros empiezan en 1000
private const val ID_SALDOS = 1; private const val ID_REPASO = 2
private const val VISTO = "avisos-visto"; private const val SALDOS_AVISADO = "saldos-avisado"; private const val REPASO_AVISADO = "repaso-avisado"

/**
 * Da los avisos que han tocado desde la última vez y dice cuándo volver a mirar. Se puede llamar siempre que algo cambie.
 * `apuntes`: donde se lleva la cuenta de lo dado. `bandeja`: null si no hay permiso.
 */
fun darAvisos(caja: Caja, cifrador: Cifrador, apuntes: Caja, bandeja: Bandeja?, ahora: LocalDateTime): LocalDateTime? {
    if (bandeja == null) { if (apuntes.leer(VISTO) != null) apuntes.escribir(VISTO, null); return null }
    // quien solo usa Patrimonio puede no haber guardado nada de lo demás
    val datos = Almacen(caja).mirar() ?: Datos(); val a = datos.ajustes; val hoy = ahora.toLocalDate()
    fun dia(clave: String) = apuntes.leer(clave)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    /** El día que toca y, mientras no se haga, cada cierto tiempo. `sobra`: ya hecho, aplazado o apagado, así que el que estuviera a la vista se quita. */
    fun recordar(id: Int, clave: String, sobra: Boolean, titulo: String, texto: String, lleva: Toque, proximo: (avisado: LocalDate?) -> LocalDateTime?): LocalDateTime? {
        if (sobra) bandeja.quitar(id)
        val toca = proximo(dia(clave)) ?: return null
        if (toca > ahora) return toca
        bandeja.dar(id, titulo, texto, lleva); apuntes.escribir(clave, "$hoy")
        return proximo(hoy)
    }
    // si se atrasa el reloj, lo visto no puede quedar en el futuro
    val visto = apuntes.leer(VISTO)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }?.let { minOf(it, ahora) } ?: ahora
    for (x in avisosPorDar(datos.subs, visto, ahora, a.hora)) bandeja.dar(x.id, x.titulo, x.texto, Toque.UnCobro(x.sub, x.dia), x.cobro)
    apuntes.escribir(VISTO, "$ahora")
    // el patrimonio se abre solo para saber de cuándo es cada saldo: en los avisos no sale ninguna cantidad ni ningún nombre
    val cuentas = if (a.avisarSaldos) Boveda(caja, cifrador).leer().patrimonio.cuentas else emptyList()
    val saldos = recordar(ID_SALDOS, SALDOS_AVISADO, sobraElAvisoDeSaldos(cuentas, datos.saldosAplazados, hoy), "Actualiza tus saldos", "Hace un mes o más que no los pones al día.", Toque.Saldos) {
        proximoAvisoDeSaldos(cuentas, a.hora, hoy, it, datos.saldosAplazados)
    }
    val toca = tocaRepaso(datos.subs, a.repasoCada, datos.repasoDesde, datos.repasoAplazado)
    val repaso = recordar(ID_REPASO, REPASO_AVISADO, toca == null || toca > hoy, "¿Las sigues usando todas?", "Toca repasar tus suscripciones.", Toque.Repaso) { avisado ->
        toca?.let { proximoAvisoDeRepaso(it, a.repasoCada, a.hora, hoy, avisado, listOfNotNull(dia(SALDOS_AVISADO), saldos?.toLocalDate())) }
    }
    return listOfNotNull(planearAvisos(datos.subs, hoy, ahora, a.hora).firstOrNull()?.cuando, saldos, repaso).minOrNull()
}
