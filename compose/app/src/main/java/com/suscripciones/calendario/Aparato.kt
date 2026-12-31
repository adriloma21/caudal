package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.patrimonio.Cifrador
import com.suscripciones.calendario.patrimonio.Clave
import kotlin.coroutines.CoroutineContext

/** Lo que el modelo le pide al aparato en el que corre. El móvil y la web ponen cada uno el suyo. */
interface Aparato {
    /** La app de prueba: tiene su propio almacén y empieza con datos inventados. */
    val prueba: Boolean
    /** El de «Ver un ejemplo»: nada de lo suyo se guarda ni es de nadie. */
    val ejemplo: Boolean get() = false
    /** Productos con precio inventado, por los que no se pregunta a nadie. */
    val preciosFijos: Set<Clave> get() = emptySet()
    val version: String
    val caja: Caja
    /** Cifra con una clave que no sale de este aparato. */
    fun cifrador(nombre: String): Cifrador
    /** De uno en uno y fuera de la pantalla. Lo pedido se hace aunque se cierre la app. */
    fun enDisco(hacer: () -> Unit)
    /** El mismo hilo que `enDisco`, para esperar a que acabe. */
    val disco: CoroutineContext
    fun enPantalla(hacer: () -> Unit)
    /** Donde se espera a la red. */
    val red: CoroutineContext
    /** Milisegundos desde un punto fijo, sin que los cambien los ajustes del reloj. */
    fun reloj(): Long
    /** Avisos y widget, que leen lo guardado. Se llama desde el disco; devuelve qué contar si algo falla. */
    fun ponerFuera(): String?
    fun quitarAviso(id: Int)
    /** El permiso de Drive sin preguntar nada, con la cuenta `correo`. */
    fun permisoDrive(correo: String): suspend (caducado: String?) -> String
    /** Se ha desconectado la cuenta de Google. */
    fun olvidarCuenta() {}
    fun drive(permiso: suspend (caducado: String?) -> String): Drive
    /** Cada vez que vuelva la conexión. */
    fun alVolverLaRed(hacer: () -> Unit)
    /** El contenido de `version.json`, o null si no se ha podido leer. La web no lo pide: siempre carga la última. */
    suspend fun versionPublicada(): String? = null
    /** El contenido de `notas.json`. */
    fun notas(): String
    /** Lo pendiente de guardar se guarda antes de soltar nada. */
    fun cerrar()
}
