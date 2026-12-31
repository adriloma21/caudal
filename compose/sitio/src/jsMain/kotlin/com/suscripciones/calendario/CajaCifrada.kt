package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.analizar
import com.suscripciones.calendario.datos.objeto
import com.suscripciones.calendario.datos.texto
import kotlin.js.Promise
import kotlinx.coroutines.await

/*
 * Lo que se guarda en el navegador va cifrado (resources/arca.js) con una llave que ni esta página puede sacar.
 * No protege de quien ya puede abrir Caudal en este navegador; para eso está el bloqueo.
 *
 * El navegador cifra sin prisa y la app guarda en el acto, así que todo se descifra al abrir, se trabaja en memoria
 * y cada cambio se cifra y se escribe detrás, en orden.
 */

private fun abrirArca(prefijo: String): Promise<dynamic> = js("window.caudalArca.abrir(prefijo)")
private fun meterEn(arca: dynamic, clave: String, valor: String?, alFallar: () -> Unit) { js("window.caudalArca.meter(arca, clave, valor === undefined ? null : valor, alFallar)") }

/** Se ha abierto Caudal en otra pestaña: esta ya no guarda nada, para no pisar lo de la otra. */
internal fun relevada(): Boolean = js("window.caudalRelevada === true") as Boolean

class CajaCifrada private constructor(private val prefijo: String, private val arca: dynamic) : Caja {
    private val valores: MutableMap<String, String> = analizar(arca.valores as String).objeto()?.mapNotNull { (k, v) -> v.texto()?.let { k to it } }?.toMap().orEmpty().toMutableMap()
    /** El navegador no ha dejado escribir, casi siempre por falta de sitio. */
    var alFallar: () -> Unit = {}

    override fun leer(clave: String): String? = valores[clave]
    /** false si manda otra pestaña. Si luego no cabe, avisa con `alFallar`. */
    override fun escribir(clave: String, valor: String?): Boolean {
        if (relevada()) return false
        if (valores[clave] == valor) return true
        if (valor == null) valores.remove(clave) else valores[clave] = valor
        meterEn(arca, prefijo + clave, valor) { alFallar() }
        return true
    }

    companion object { suspend fun abrir(prefijo: String): CajaCifrada { val arca: dynamic = abrirArca(prefijo).await(); return CajaCifrada(prefijo, arca) } }
}
