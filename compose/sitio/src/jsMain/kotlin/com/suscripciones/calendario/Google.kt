package com.suscripciones.calendario

import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import kotlinx.browser.document
import org.w3c.dom.HTMLMetaElement

/*
 * El permiso de Drive en la web, con la biblioteca de Google. Dura una hora, se guarda solo en la memoria
 * de la página y, al caducar, hay que volver a pulsar. Solo llega a la carpeta propia de Caudal en Drive.
 */

private fun cargarBiblioteca(listo: () -> Unit, fallo: () -> Unit) {
    js(
        """if (window.google && google.accounts && google.accounts.oauth2) listo();
           else { var s = document.createElement('script'); s.src = 'https://accounts.google.com/gsi/client';
                  s.onload = function () { listo(); }; s.onerror = function () { s.remove(); fallo(); }; document.head.appendChild(s); }""",
    )
}

private fun pedirTestigo(cliente: String, cuenta: String?, bien: (String, Int) -> Unit, mal: (String) -> Unit) {
    js(
        """google.accounts.oauth2.initTokenClient({
               client_id: cliente, scope: 'https://www.googleapis.com/auth/drive.appdata', login_hint: cuenta || undefined,
               callback: function (r) { if (r.access_token) bien(r.access_token, Number(r.expires_in) || 3600); else mal(r.error || ''); },
               error_callback: function (e) { mal((e && e.type) || ''); }
           }).requestAccessToken();""",
    )
}

/** `cliente`: el identificador de la web en Google Cloud, escrito en `index.html`. Vacío mientras no lo haya. */
class Google(private val ahora: () -> Long) {
    private val cliente = (document.querySelector("meta[name=google-cliente]") as? HTMLMetaElement)?.content?.trim().orEmpty()
    val disponible get() = cliente.isNotEmpty()
    private var testigo: String? = null
    private var caduca = 0L

    /** Antes de que se pulse: si hubiera que descargarla al pulsar, el navegador podría no dejar abrir la ventana. */
    fun preparar() { if (disponible) cargarBiblioteca({}, {}) }

    fun pedir(cuenta: String?, alAcabar: (Result<String>) -> Unit) {
        fun falla(motivo: Motivo, detalle: String = "") = alAcabar(Result.failure(FalloNube(motivo, detalle)))
        if (!disponible) return falla(Motivo.SIN_ALTA)
        cargarBiblioteca({
            try {
                pedirTestigo(cliente, cuenta, { nuevo, segundos ->
                    testigo = nuevo; caduca = ahora() + (segundos - 60) * 1000L
                    alAcabar(Result.success(nuevo))
                }) { error -> falla(when (error) { "popup_closed" -> Motivo.CANCELADO; "access_denied" -> Motivo.RECHAZADO; else -> Motivo.OTRO }, error) }
            } catch (e: Throwable) { falla(Motivo.OTRO, "$e") }
        }) { falla(Motivo.SIN_RED) }
    }

    /** El que hay, si aún vale y no es el que Google acaba de rechazar. */
    fun vigente(caducado: String?): String {
        if (caducado != null && caducado == testigo) testigo = null
        return testigo?.takeIf { ahora() < caduca } ?: throw FalloNube(Motivo.SIN_PERMISO)
    }
    fun olvidar() { testigo = null }
}
