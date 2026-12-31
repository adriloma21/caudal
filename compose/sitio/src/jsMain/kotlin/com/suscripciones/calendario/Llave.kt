package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.datos.Caja
import kotlin.js.Promise
import kotlinx.coroutines.await

/*
 * El bloqueo de la web usa la huella, la cara o el PIN del aparato (Face ID, Touch ID, Windows Hello) con WebAuthn:
 * la primera vez se crea una llave en él y después se pide que la use. Como en el móvil, solo tapa la pantalla.
 */

private fun hayHello(): Promise<String> = js("(window.PublicKeyCredential ? PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable() : Promise.resolve(false)).then(function (v) { return v ? 'si' : 'no'; })")
private fun crearLlave(): Promise<String> = js(
    """navigator.credentials.create({ publicKey: {
        challenge: crypto.getRandomValues(new Uint8Array(32)), rp: { name: 'Caudal' },
        user: { id: crypto.getRandomValues(new Uint8Array(16)), name: 'Caudal', displayName: 'Caudal' },
        pubKeyCredParams: [{ type: 'public-key', alg: -7 }, { type: 'public-key', alg: -257 }],
        authenticatorSelection: { authenticatorAttachment: 'platform', userVerification: 'required', residentKey: 'discouraged' }, timeout: 60000
    } }).then(function (c) { return btoa(String.fromCharCode.apply(null, new Uint8Array(c.rawId))); })""",
)
/** Un gestor de contraseñas que se pone en medio (1Password) contesta null al cerrarlo, en vez de fallar: eso no abre nada. */
private fun usarLlave(id: String): Promise<String> = js(
    """navigator.credentials.get({ publicKey: {
        challenge: crypto.getRandomValues(new Uint8Array(32)), userVerification: 'required', timeout: 60000,
        allowCredentials: [{ type: 'public-key', id: Uint8Array.from(atob(id), function (c) { return c.charCodeAt(0); }), transports: ['internal'] }]
    } }).then(function (c) { if (!c) throw new Error('cancelado'); return 'si'; })""",
)

private const val LLAVE = "llave-bloqueo"

private suspend fun contesta(p: Promise<String>): String = p.await()

private var fallos = 0

internal suspend fun llaveDelAparato(caja: Caja): Respuesta {
    try {
        if (contesta(hayHello()) != "si") return Respuesta.SIN_LLAVE
        val hecha = caja.leer(LLAVE)
        if (hecha == null) caja.escribir(LLAVE, contesta(crearLlave())) else contesta(usarLlave(hecha))
        fallos = 0
        return Respuesta.SI
    } catch (_: Throwable) {
        // Si la llave se ha borrado (al restablecer el PIN de Windows, o en otro navegador), no se distingue de cancelar:
        // al segundo intento fallido se olvida y el siguiente crea otra, que Windows Hello también comprueba.
        if (++fallos >= 2) { fallos = 0; caja.escribir(LLAVE, null) }
        return Respuesta.NO
    }
}
