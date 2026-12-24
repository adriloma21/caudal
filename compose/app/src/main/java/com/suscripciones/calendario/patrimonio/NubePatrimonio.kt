package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.Version
import kotlinx.coroutines.CoroutineScope
import kotlin.coroutines.CoroutineContext

/** Lo que la copia del patrimonio necesita del resto. Todo se llama desde el hilo de la pantalla. */
interface AquiPatrimonio {
    val patrimonio: Patrimonio
    /** Lo cambia y espera a que esté guardado; falla si no se puede. */
    suspend fun poner(p: Patrimonio)
    /** El texto que hay que recordar cifrado en la Boveda; null si ya no hay copia. */
    fun recordar(enlace: String?)
    /** La carpeta de Drive de la cuenta conectada; null si no hay cuenta. Sin preguntar nada. */
    fun drive(): Drive?
}

/** NO_ES: la contraseña no abre la copia que hay en Drive. */
enum class Contrasena { BIEN, CORTA, NO_ES }

/**
 * La copia del patrimonio en Drive, en su propio archivo y cifrada con una contraseña que solo sabe la persona.
 * Sin contraseña puesta no se sube nada. `iteraciones`: menos en los tests, para que no tarden.
 */
class NubePatrimonio(private val aqui: AquiPatrimonio, inicial: String?, private val ambito: CoroutineScope, private val red: CoroutineContext, private val iteraciones: Int = 600_000) {
    /** Hay contraseña puesta en este móvil. */
    val puesta: Boolean get() = TODO()
    val ocupada: Boolean get() = TODO()
    val problema: Motivo? get() = TODO()
    /** Los dos lados han cambiado y hay que elegir. Es lo que hay en Drive. */
    val choque: Patrimonio? get() = TODO()
    /** En Drive hay una copia que este móvil aún no sabe abrir: hay que pedir la contraseña que se puso. null: no se ha mirado. */
    val hayEnDrive: Boolean? get() = TODO()
    /** Cuándo se guardó la última copia (ISO). */
    val guardada: String? get() = TODO()

    /** Mira si hay algo en Drive, sin contraseña. */
    fun mirar(): Unit = TODO()
    /** Pone la contraseña: abre la copia que haya o crea la primera. */
    suspend fun poner(contrasena: String): Contrasena = TODO()
    suspend fun cambiar(nueva: String): Contrasena = TODO()
    fun sincronizar(): Unit = TODO()
    /** Tras un cambio; espera un poco para no subir una copia por toque. */
    fun alCambiar(): Unit = TODO()
    fun conservar(laDeDrive: Boolean): Unit = TODO()
    /** Este móvil deja de copiar. Lo que hay en Drive se queda. */
    fun quitar(): Unit = TODO()
    /** Borra también lo de Drive, por si se ha olvidado la contraseña y se quiere empezar otra vez. */
    suspend fun borrarDeDrive(): Boolean = TODO()
    suspend fun versiones(): List<Version> = TODO()
    suspend fun abrir(v: Version): Patrimonio = TODO()
    suspend fun recuperar(p: Patrimonio): Boolean = TODO()
}
