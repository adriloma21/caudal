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
    /** Sin capturas ni grabaciones de pantalla, mientras se ve el patrimonio. */
    fun impedirCapturas(si: Boolean) {}
    fun guardarExcel()
    fun compartirExcel()
    /** Deja elegir dónde guardar el archivo de copia preparado en el modelo (`copiaHecha`). */
    fun guardarCopia()
    fun compartirCopia()
    /** Deja elegir un archivo de copia; lo leído llega a `Modelo.elegirCopia`. */
    fun abrirCopia()
    /** Deja elegir la cuenta de Google; la respuesta llega a `Modelo.alConectar`. */
    fun pedirGoogle()
    /** El navegador no siempre sabe compartir un archivo. */
    fun puedeCompartir(nombre: String, tipo: String): Boolean = true
    fun irse()
}
