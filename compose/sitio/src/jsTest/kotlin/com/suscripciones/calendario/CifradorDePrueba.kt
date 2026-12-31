package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.Cifrador

/** De juguete: en el navegador la caja ya lo cifra todo, y aquí basta con notar que se ha tocado algo. */
internal class CifradorDePrueba : Cifrador {
    var clave = nueva(); var roto = false
    private fun nueva() = kotlin.random.Random.nextBytes(32)
    fun otraClave() { clave = nueva() }
    private fun mezcla(iv: ByteArray, b: ByteArray) = ByteArray(b.size) { (b[it].toInt() xor clave[it % 32].toInt() xor iv[it % 12].toInt()).toByte() }
    private fun sello(b: ByteArray): ByteArray { var h = -3750763034362895579L; for (x in clave + b) h = (h xor x.toLong()) * 1099511628211L; return ByteArray(8) { (h shr (8 * it)).toByte() } }
    override fun cifrar(claro: ByteArray): ByteArray { check(!roto); val iv = kotlin.random.Random.nextBytes(12); val c = mezcla(iv, claro); return iv + c + sello(iv + c) }
    override fun descifrar(cifrado: ByteArray): ByteArray {
        check(!roto); val corte = cifrado.size - 8; require(corte >= 12)
        check(sello(cifrado.copyOf(corte)).contentEquals(cifrado.copyOfRange(corte, cifrado.size)))
        return mezcla(cifrado.copyOf(12), cifrado.copyOfRange(12, corte))
    }
}
