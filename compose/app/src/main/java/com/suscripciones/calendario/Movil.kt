package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Respuesta

/** Lo que la pantalla le pide a Android. */
interface Movil {
    fun pedirPermiso()
    /** Si lo que hay debajo de cada barra del sistema es oscuro. */
    fun pintarBarras(arriba: Boolean, abajo: Boolean)
    /** Pide la huella, la cara o el PIN del móvil. */
    fun pedirLlave(titulo: String, alResponder: (Respuesta) -> Unit)
    /** Que la vista de apps recientes no enseñe lo que había en pantalla. */
    fun ocultar(si: Boolean)
    fun guardarExcel()
    fun compartirExcel()
    /** Deja elegir la cuenta de Google; la respuesta llega a `Modelo.alConectar`. */
    fun pedirGoogle()
    fun irse()
}
