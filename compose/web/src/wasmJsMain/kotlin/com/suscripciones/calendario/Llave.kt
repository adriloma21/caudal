package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.datos.Caja
import kotlin.js.Promise
import kotlinx.coroutines.await

/*
 * El bloqueo de la web es el de Windows Hello, con WebAuthn: la primera vez se crea una llave en este PC y después se pide que la use.
 * Como en el móvil, solo abre la pantalla: los datos ya los protege la cuenta de Windows.
 */

private fun hayHello(): Promise<JsAny> = js("(window.PublicKeyCredential ? PublicKeyCredential.isUserVerifyingPlatformAuthenticatorAvailable() : Promise.resolve(false)).then(v => v ? 'si' : 'no')")
private fun crearLlave(): Promise<JsAny> = js(
    """navigator.credentials.create({ publicKey: {
        challenge: crypto.getRandomValues(new Uint8Array(32)), rp: { name: 'Caudal' },
        user: { id: crypto.getRandomValues(new Uint8Array(16)), name: 'Caudal', displayName: 'Caudal' },
        pubKeyCredParams: [{ type: 'public-key', alg: -7 }, { type: 'public-key', alg: -257 }],
        authenticatorSelection: { authenticatorAttachment: 'platform', userVerification: 'required', residentKey: 'discouraged' }, timeout: 60000
    } }).then(c => btoa(String.fromCharCode.apply(null, new Uint8Array(c.rawId))))""",
)
private fun usarLlave(id: String): Promise<JsAny> = js(
    """navigator.credentials.get({ publicKey: {
        challenge: crypto.getRandomValues(new Uint8Array(32)), userVerification: 'required', timeout: 60000,
        allowCredentials: [{ type: 'public-key', id: Uint8Array.from(atob(id), c => c.charCodeAt(0)), transports: ['internal'] }]
    } }).then(() => 'si')""",
)

private const val LLAVE = "llave-hello"

private suspend fun contesta(p: Promise<JsAny>): String { val r: JsAny = p.await(); return r.toString() }

private var fallos = 0

internal suspend fun llaveDelPC(caja: Caja): Respuesta {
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
