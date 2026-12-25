package com.suscripciones.calendario.patrimonio

import kotlin.io.encoding.Base64
import kotlin.js.Promise
import kotlinx.coroutines.await

/* El cifrado del sobre en el navegador (WebCrypto), con las mismas firmas y el mismo resultado que en el móvil. */

private fun alAzar(cuantos: Int): String = js("btoa(String.fromCharCode.apply(null, crypto.getRandomValues(new Uint8Array(cuantos))))")
private fun derivada(contrasena: String, sal: String, iteraciones: Int, bytes: Int): Promise<String> = js(
    """(function () {
        var de = function (t) { return Uint8Array.from(atob(t), function (c) { return c.charCodeAt(0); }); };
        return crypto.subtle.importKey('raw', new TextEncoder().encode(contrasena), 'PBKDF2', false, ['deriveBits'])
            .then(function (base) { return crypto.subtle.deriveBits({ name: 'PBKDF2', hash: 'SHA-256', salt: de(sal), iterations: iteraciones }, base, bytes * 8); })
            .then(function (r) { return btoa(String.fromCharCode.apply(null, new Uint8Array(r))); });
    })()""",
)
/** Cadena vacía si, al descifrar, la clave no es esa o se ha tocado algo. */
private fun gcm(cifrar: Boolean, clave: String, iv: String, autenticado: String, datos: String): Promise<String> = js(
    """(function () {
        var de = function (t) { return Uint8Array.from(atob(t), function (c) { return c.charCodeAt(0); }); };
        var a = function (t) { var s = ''; for (var i = 0; i < t.length; i += 32768) s += String.fromCharCode.apply(null, t.subarray(i, i + 32768)); return btoa(s); };
        var como = { name: 'AES-GCM', iv: de(iv), additionalData: de(autenticado), tagLength: 128 };
        return crypto.subtle.importKey('raw', de(clave), 'AES-GCM', false, [cifrar ? 'encrypt' : 'decrypt'])
            .then(function (llave) { return cifrar ? crypto.subtle.encrypt(como, llave, de(datos)) : crypto.subtle.decrypt(como, llave, de(datos)); })
            .then(function (r) { return '.' + a(new Uint8Array(r)); })
            .catch(function (e) { if (!cifrar && e.name === 'OperationError') return ''; throw e; });
    })()""",
)

private fun a(b: ByteArray) = Base64.Default.encode(b)
private suspend fun Promise<String>.texto(): String = await()

internal fun azar(cuantos: Int): ByteArray = Base64.Default.decode(alAzar(cuantos))
/** PBKDF2-HMAC-SHA256. */
internal suspend fun pbkdf2(contrasena: String, sal: ByteArray, iteraciones: Int, bytes: Int): ByteArray = Base64.Default.decode(derivada(contrasena, a(sal), iteraciones, bytes).texto())
/** AES-256-GCM, con la etiqueta de 16 bytes al final. */
internal suspend fun cifrarGcm(clave: ByteArray, iv: ByteArray, autenticado: ByteArray, claro: ByteArray): ByteArray = Base64.Default.decode(gcm(true, a(clave), a(iv), a(autenticado), a(claro)).texto().drop(1))
internal suspend fun descifrarGcm(clave: ByteArray, iv: ByteArray, autenticado: ByteArray, cifrado: ByteArray): ByteArray? =
    gcm(false, a(clave), a(iv), a(autenticado), a(cifrado)).texto().takeIf { it.isNotEmpty() }?.let { Base64.Default.decode(it.drop(1)) }
