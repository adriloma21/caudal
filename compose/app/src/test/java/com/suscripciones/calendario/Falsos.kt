package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.patrimonio.Cifrador
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/* Lo que rodea a la app, de mentira. Un solo sitio para todos los tests. */

/** Lo guardado, en memoria. `llena`: las claves en las que ya no cabe nada. */
internal class CajaFalsa(vararg de: Pair<String, String>) : Caja {
    val cosas = linkedMapOf(*de); var escrituras = 0; var llena: (String) -> Boolean = { false }
    override fun leer(clave: String) = cosas[clave]
    override fun escribir(clave: String, valor: String?): Boolean {
        escrituras++; if (llena(clave)) return false
        if (valor == null) cosas.remove(clave) else cosas[clave] = valor
        return true
    }
}

/** Todo en el acto y en el mismo hilo. */
internal open class AparatoFalso(override val caja: CajaFalsa = CajaFalsa(), private val cifra: Cifrador = CifradorDePrueba(), override val version: String = "0", var publicada: String? = null) : Aparato {
    var fuera = 0; var drives = 0; var preguntas = 0; var cerrado = false; var hora = 0L
    override val prueba = false
    override fun cifrador(nombre: String) = cifra
    override fun enDisco(hacer: () -> Unit) = hacer()
    override fun enPantalla(hacer: () -> Unit) = hacer()
    override val disco: CoroutineContext = Dispatchers.Unconfined
    override val red: CoroutineContext = Dispatchers.Unconfined
    override fun reloj() = hora
    override fun ponerFuera(): String? { fuera++; return null }
    override fun quitarAviso(id: Int) {}
    override fun permisoDrive(correo: String): suspend (caducado: String?) -> String = { "" }
    override fun drive(permiso: suspend (caducado: String?) -> String): Drive { drives++; error("sin Drive") }
    override fun alVolverLaRed(hacer: () -> Unit) {}
    override suspend fun versionPublicada(): String? { preguntas++; return publicada }
    override fun notas() = "[]"
    override fun cerrar() { cerrado = true }
}
internal fun modeloFalso(aparato: Aparato = AparatoFalso()) = Modelo(aparato, CoroutineScope(Dispatchers.Unconfined))

/** Al pedir la llave contesta lo que se le diga. */
internal class MovilFalso(var respuesta: Respuesta = Respuesta.SI) : Movil {
    var veces = 0
    override fun pedirLlave(titulo: String, alResponder: (Respuesta) -> Unit) { veces++; alResponder(respuesta) }
    override fun pedirPermiso() {}
    override fun pintarBarras(arriba: Boolean, abajo: Boolean) {}
    override fun ocultar(si: Boolean) {}
    override fun guardarExcel() {}
    override fun compartirExcel() {}
    override fun guardarCopia() {}
    override fun compartirCopia() {}
    override fun abrirCopia() {}
    override fun pedirGoogle() {}
    override fun irse() {}
}
