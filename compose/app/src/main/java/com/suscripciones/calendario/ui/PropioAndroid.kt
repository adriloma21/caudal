package com.suscripciones.calendario.ui

import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.suscripciones.calendario.R
import java.time.LocalTime

/*
 * Lo que las pantallas le piden a Android directamente. La web tiene este mismo archivo,
 * con las mismas firmas.
 */

/* Cómo llaman los textos a este aparato y a lo que en cada sistema es distinto. */
const val APARATO = "móvil"
const val COMO_SE_GUARDA = "Se guarda cifrado en este móvil."
/** Lo que se dice del widget en el tour. */
const val HAY_WIDGET = " Además hay un widget para la pantalla de inicio."
/** Cómo se mira un punto de una gráfica. */
const val COMO_SE_SENALA = "Desliza el dedo"
const val OTRO_APARATO = "otro móvil"
const val OTROS_APARATOS = "otros móviles"
const val AVISOS_CUANDO = "Android puede retrasarlos hasta una hora para ahorrar batería."
const val AVISO_DE_SALDOS = "Cuando algún saldo lleve un mes sin tocar, sale un recordatorio arriba de Patrimonio y un aviso en el móvil, como mucho una vez al mes."
const val AVISO_DE_REPASO = "Cuando toque, sale un recordatorio arriba de Cuotas y un aviso en el móvil, para preguntarte si las sigues usando."
const val AVISOS_BLOQUEADOS = "Android los tiene bloqueados. Actívalos en los ajustes del móvil."
/** Por qué aquí no puede haber avisos, si no puede. */
val SIN_AVISOS: String? = null
const val SIN_LLAVE = "Tu móvil no tiene huella, PIN ni patrón. Ponlo primero en los ajustes del móvil."
@Composable
fun DesbloquearAvisos() = Boton("Abrir ajustes del móvil", alTocar = sistema()::ajustesDeAvisos)
const val LO_DE_FUERA = "Los avisos y el widget"
const val TEXTO_SIN_ALTA = "Google todavía no reconoce esta app. Revisa el paquete, la huella SHA-1 y que la API de Drive esté activada en Google Cloud."

const val AL_BUSCAR = "Al buscar se envía ese texto a Yahoo Finance y CoinGecko, nunca lo que tienes."

/** El gesto o el botón de volver. */
@Composable
fun AlVolver(activo: Boolean = true, hacer: () -> Unit) = BackHandler(activo, hacer)

@Composable
fun anchoDePantalla(): Int = LocalConfiguration.current.screenWidthDp

internal fun familia(ancho: Float) = FontFamily(listOf(400, 500, 600, 700).map { Font(R.font.archivo, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it), FontVariation.width(ancho))) })

@Composable
fun logoSynergym(): Painter = painterResource(R.drawable.synergym)

interface Sistema {
    fun abrirWeb(web: String)
    /** false si no se ha podido. */
    fun copiar(texto: String): Boolean
    /** Para que lo envíe quien usa la app. `alDecir`: lo que hay que contarle si no se ha abierto el menú de compartir. */
    fun compartir(texto: String, alDecir: (String) -> Unit)
    fun ajustesDeAvisos()
}

@Composable
fun sistema(): Sistema {
    val contexto = LocalContext.current
    return remember(contexto) { SistemaAndroid(contexto) }
}

private class SistemaAndroid(private val contexto: Context) : Sistema {
    override fun abrirWeb(web: String) {
        try { contexto.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web)).addCategory(Intent.CATEGORY_BROWSABLE)) }
        catch (_: ActivityNotFoundException) { Toast.makeText(contexto, "No hay ningún navegador para abrirla", Toast.LENGTH_LONG).show() }
    }
    override fun copiar(texto: String) = try { contexto.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Cuenta", texto)); true } catch (_: RuntimeException) { false }
    override fun compartir(texto: String, alDecir: (String) -> Unit) = try { contexto.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), null)) }
        catch (_: ActivityNotFoundException) { alDecir("No se ha podido") }
    override fun ajustesDeAvisos() = contexto.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, contexto.packageName))
}

@Composable
fun RelojDeHora(hora: LocalTime, alElegir: (LocalTime) -> Unit, alCerrar: () -> Unit) {
    val contexto = LocalContext.current; val oscura = LocalPaleta.current.oscura
    DisposableEffect(Unit) {
        val reloj = TimePickerDialog(contexto, if (oscura) android.R.style.Theme_DeviceDefault_Dialog_Alert else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert, { _, h, m -> alElegir(LocalTime.of(h, m)) }, hora.hour, hora.minute, true)
        reloj.setOnDismissListener { alCerrar() }; reloj.show()
        onDispose { reloj.dismiss() }
    }
}
