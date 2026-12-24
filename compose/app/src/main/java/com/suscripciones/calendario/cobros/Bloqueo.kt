package com.suscripciones.calendario.cobros

/** Cuánto se puede estar fuera sin que vuelva a pedir la huella. */
const val GRACIA = 60_000L
sealed interface Puerta {
    data object Abierta : Puerta
    data object Cerrada : Puerta
    /** Se salió de la app a esa hora. */
    data class Fuera(val desde: Long) : Puerta
}
fun salir(p: Puerta, ahora: Long): Puerta = if (p == Puerta.Abierta) Puerta.Fuera(ahora) else p
fun entrar(p: Puerta, ahora: Long): Puerta = if (p !is Puerta.Fuera) p else if (ahora >= p.desde && ahora - p.desde < GRACIA) Puerta.Abierta else Puerta.Cerrada
/** SIN_LLAVE: el móvil no tiene huella, PIN ni patrón. */
enum class Respuesta { SI, NO, SIN_LLAVE }
/** Sin PIN ni huella en el móvil no hay con qué cerrar: mejor abrir que dejar fuera a su dueño. */
fun abre(r: Respuesta) = r != Respuesta.NO
