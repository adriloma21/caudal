package com.suscripciones.calendario.ui

import androidx.compose.runtime.Composable
import com.suscripciones.calendario.Instalar
import com.suscripciones.calendario.web.compartirTexto
import com.suscripciones.calendario.web.copiarTexto
import kotlinx.browser.window

/* Las palabras que cambian según dónde corre Caudal. En la web vale para cualquier ordenador o teléfono. */
const val APARATO = "dispositivo"
const val COMO_SE_GUARDA = "Se guarda cifrado en este navegador. Si borras sus datos se pierde: haz una copia desde Ajustes."
const val HAY_WIDGET = ""
const val COMO_SE_SENALA = "Pasa el ratón o el dedo"
const val OTRO_APARATO = "otro aparato"
const val OTROS_APARATOS = "otros aparatos"
const val AVISOS_CUANDO = "Llegan mientras Caudal esté abierto en el navegador."
/** El navegador no tiene avisos, o es de móvil o tableta, donde una página no puede sacarlos como los saca Caudal. */
val SIN_AVISOS: String? =
    if (js("!('Notification' in window)") as Boolean || Instalar.apple || "Android" in window.navigator.userAgent) "Este navegador no puede avisarte antes de cada cobro." else null
val AVISO_DE_SALDOS = if (SIN_AVISOS == null) "Cuando algún saldo lleve un mes sin tocar, sale un recordatorio arriba de Patrimonio y, con Caudal abierto y los avisos activados, un aviso del navegador, como mucho una vez al mes."
    else "Cuando algún saldo lleve un mes sin tocar, sale un recordatorio arriba de Patrimonio."
val AVISO_DE_REPASO = if (SIN_AVISOS == null) "Cuando toque, sale un recordatorio arriba de Cuotas y, con Caudal abierto y los avisos activados, un aviso del navegador, para preguntarte si las sigues usando."
    else "Cuando toque, sale un recordatorio arriba de Cuotas para preguntarte si las sigues usando."
const val LO_DE_FUERA = "Los avisos"
const val AVISOS_BLOQUEADOS = "El navegador los tiene bloqueados. Actívalos en el candado que hay junto a la dirección."
const val TEXTO_SIN_ALTA = "La copia en Google Drive todavía no está disponible en la web. Mientras tanto, puedes guardarla en un archivo."
const val SIN_LLAVE = "Este dispositivo o su navegador no tienen huella, cara ni PIN que pedir."
const val AL_BUSCAR = "Al buscar se envía ese texto a Yahoo Finance (a través del intermediario de Caudal) y a CoinGecko, nunca cuánto tienes."
/** Los avisos bloqueados solo se cambian en el propio navegador. */
@Composable
fun DesbloquearAvisos() {}

/** Lo que las pantallas le piden al navegador. */
object Sistema {
    /** false si no se ha podido. */
    fun copiar(texto: String): Boolean = copiarTexto(texto)
    /** Para que lo envíe quien usa la app. `alDecir`: lo que hay que contarle si no se ha abierto el menú de compartir. */
    fun compartir(texto: String, alDecir: (String) -> Unit) = compartirTexto(texto) { alDecir("Copiado") }
}
fun sistema() = Sistema
