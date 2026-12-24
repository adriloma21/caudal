package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.datos.Caja

/** Cifra con una clave que no sale de este móvil. */
interface Cifrador { fun cifrar(claro: ByteArray): ByteArray; fun descifrar(cifrado: ByteArray): ByteArray }

/** `ilegible`: hay algo guardado que no se puede abrir; no se debe guardar encima. */
class LecturaBoveda(val patrimonio: Patrimonio, val ilegible: Boolean)

/** Donde vive el patrimonio en el móvil: siempre cifrado, también los precios, porque dicen qué se tiene. */
class Boveda(private val caja: Caja, private val cifrador: Cifrador) {
    fun leer(): LecturaBoveda = TODO()
    fun guardar(p: Patrimonio): Boolean = TODO()
    fun leerMercado(): Mercado = TODO()
    fun guardarMercado(m: Mercado): Boolean = TODO()
    /** Lo que este móvil recuerda de la copia de Drive, con la clave ya derivada de la contraseña. null: no hay copia. */
    fun leerEnlace(): String? = TODO()
    fun guardarEnlace(texto: String?): Boolean = TODO()
}
