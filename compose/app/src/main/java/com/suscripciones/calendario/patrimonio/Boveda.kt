package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.datos.Caja
import java.util.Base64

/** Cifra con una clave que no sale de este móvil. */
interface Cifrador { fun cifrar(claro: ByteArray): ByteArray; fun descifrar(cifrado: ByteArray): ByteArray }

/** `ilegible`: hay algo guardado que no se puede abrir; no se debe guardar encima. */
class LecturaBoveda(val patrimonio: Patrimonio, val ilegible: Boolean)

/** Donde vive el patrimonio en el móvil: siempre cifrado, también los precios, porque dicen qué se tiene. */
class Boveda(private val caja: Caja, private val cifrador: Cifrador) {
    private fun guardado(clave: String) = caja.leer(clave)?.takeIf { it.isNotEmpty() }
    private fun abrir(clave: String): String? = guardado(clave)?.let { t -> runCatching { String(cifrador.descifrar(Base64.getDecoder().decode(t))) }.getOrNull() }
    /**
     * Con el patrimonio ilegible no se cifra nada, tampoco lo demás: puede que la clave solo falle de momento,
     * y cifrar crearía otra.
     */
    private fun meter(clave: String, claro: String): Boolean =
        !leer().ilegible && runCatching { caja.escribir(clave, Base64.getEncoder().encodeToString(cifrador.cifrar(claro.toByteArray()))) }.getOrDefault(false)

    fun leer(): LecturaBoveda {
        if (guardado(PATRIMONIO) == null) return LecturaBoveda(Patrimonio(), false)
        val p = leerPatrimonio(abrir(PATRIMONIO))
        return LecturaBoveda(p ?: Patrimonio(), p == null)
    }
    /** false si no se ha guardado: no hay sitio, lo de antes no se puede abrir o esto no se podría volver a leer. */
    fun guardar(p: Patrimonio): Boolean { val texto = escribirPatrimonio(p); return leerPatrimonio(texto) != null && meter(PATRIMONIO, texto) }
    /** Vacío si no se entiende: los precios se pueden volver a pedir. */
    fun leerMercado(): Mercado = leerMercado(abrir(MERCADO)) ?: Mercado()
    fun guardarMercado(m: Mercado): Boolean = meter(MERCADO, escribirMercado(m))
    /** El patrimonio que tenía la copia de Drive la última vez, para saber quién ha cambiado desde entonces. */
    fun leerBase(): Patrimonio? = leerPatrimonio(abrir(BASE))
    fun guardarBase(p: Patrimonio?): Boolean = if (p == null) caja.escribir(BASE, null) else meter(BASE, escribirPatrimonio(p))
    /** Lo que recordaban hasta la 4.0 de la copia del patrimonio, con su llave. null: no había. */
    fun leerEnlace(): String? = abrir(ENLACE)
    fun guardarEnlace(texto: String?): Boolean = if (texto == null) caja.escribir(ENLACE, null) else meter(ENLACE, texto)

    /** El ojo: si los importes están tapados. Es de este aparato y no dice nada, así que va sin cifrar. */
    fun leerTapado(): Boolean = caja.leer(TAPADOS) == "1"
    fun guardarTapado(si: Boolean): Boolean = caja.escribir(TAPADOS, if (si) "1" else null)

    /**
     * Para empezar de nuevo cuando lo guardado no se puede abrir: lo deja aparte, cifrado como estaba, y vacía lo demás.
     * false si no se ha podido, o si al final sí se podía abrir; entonces no se quita nada.
     */
    fun apartar(): Boolean {
        val texto = guardado(PATRIMONIO) ?: return true
        if (!leer().ilegible) return false
        var ms = System.currentTimeMillis(); while (caja.leer("$PATRIMONIO-damaged-$ms") != null) ms++
        // el enlace antes que el patrimonio: si se corta a medias, no parecerá que se ha borrado todo a propósito y hay que subirlo
        return caja.escribir("$PATRIMONIO-damaged-$ms", texto) && caja.escribir(ENLACE, null) && caja.escribir(BASE, null) && caja.escribir(MERCADO, null) && caja.escribir(PATRIMONIO, null)
    }

    private companion object { const val PATRIMONIO = "wealth"; const val MERCADO = "wealth-market"; const val ENLACE = "wealth-cloud"; const val BASE = "wealth-base"; const val TAPADOS = "wealth-hidden" }
}
