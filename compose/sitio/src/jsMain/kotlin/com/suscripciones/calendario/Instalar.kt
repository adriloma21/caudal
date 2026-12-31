package com.suscripciones.calendario

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.browser.window

/* Ponerla en la pantalla de inicio y que abra sin internet. */

private fun escuchar(alOfrecer: (Any) -> Unit, alInstalar: () -> Unit) {
    js(
        """window.addEventListener('beforeinstallprompt', function (e) { e.preventDefault(); alOfrecer(e); });
           window.addEventListener('appinstalled', function () { alInstalar(); });
           if ('serviceWorker' in navigator && window.isSecureContext) navigator.serviceWorker.register('sw.js').catch(function () {});""",
    )
}

object Instalar {
    /** Lo que da el navegador cuando deja instalarla con un botón. Safari no lo da. */
    private var oferta by mutableStateOf<Any?>(null)
    /** Ya se ha abierto como una app. */
    var puesta by mutableStateOf(false); private set
    val conBoton get() = oferta != null
    val apple: Boolean by lazy {
        val n = window.navigator.asDynamic()
        Regex("iPhone|iPad|iPod").containsMatchIn(window.navigator.userAgent) || (n.platform == "MacIntel" && (n.maxTouchPoints as Int) > 1)
    }

    fun preparar() {
        puesta = window.matchMedia("(display-mode: standalone)").matches || window.navigator.asDynamic().standalone == true
        escuchar({ oferta = it }) { puesta = true; oferta = null }
    }

    fun pedir() {
        oferta?.asDynamic()?.prompt()
        oferta = null // solo se puede usar una vez
    }
}
