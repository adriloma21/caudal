package com.suscripciones.calendario.calendario

import android.os.Build
import com.suscripciones.calendario.ui.ritmo
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.YearMonth

/** Cuánto se inclina el pliegue cuando la hoja pasa sola. */
private const val DE_SALIDA = -.24f
private const val DE_LLEGADA = -.07f

/** Android 8 y 9 no saben curvar imágenes con la tarjeta gráfica: allí el mes cambia sin pasar la hoja. */
private val DOBLA = Build.VERSION.SDK_INT >= 29

/** El bloc de hojas: qué mes enseña y cómo va la hoja que se está pasando. */
@Stable
class Bloc(inicial: YearMonth, private val scope: CoroutineScope, private val capa: GraphicsLayer) {
    var mes by mutableStateOf(inicial); private set
    var elegidos by mutableStateOf<Tramito?>(null)
    var moviendo by mutableStateOf(false); private set
    /** Foto de la hoja que se dobla, y de la que queda debajo al volver atrás. */
    var hoja by mutableStateOf<ImageBitmap?>(null); private set
    var tapa by mutableStateOf<ImageBitmap?>(null); private set
    var p by mutableFloatStateOf(0f); private set
    var inclinacion by mutableFloatStateOf(DE_SALIDA); private set
    var suelta by mutableFloatStateOf(0f); private set
    /** Alto de la hoja en dp. */
    var alto = 392f

    private var foto: ImageBitmap? = null
    private var trabajo: Job? = null
    private var pendiente: (() -> Unit)? = null

    /** Lo escrito en la hoja ha cambiado: la foto guardada ya no vale. */
    fun olvidarFoto() { foto = null }
    /** La foto se hace cuando no pasa nada, para que la hoja se mueva en cuanto se toca. */
    suspend fun retratar(): ImageBitmap = foto ?: run {
        withFrameNanos { }; withFrameNanos { }
        capa.toImageBitmap().also { foto = it }
    }

    private fun ir(destino: YearMonth) { elegidos = null; mes = destino; foto = null }
    private fun colocar(p: Float, inclinacion: Float, suelta: Float) { this.p = p; this.inclinacion = inclinacion; this.suelta = suelta }
    private fun recoger() { hoja = null; tapa = null; moviendo = false }
    /** Termina de golpe lo que estuviera a medias. */
    private fun acabar() { trabajo?.cancel(); trabajo = null; pendiente?.invoke(); pendiente = null; recoger() }
    private fun sueltaEn(p: Float) = ((p / alto - .72f) / .4f).coerceIn(0f, 1f)

    private suspend fun arrancar() {
        val fin = alto * 1.12f
        animate(0f, 1f, animationSpec = tween(620, easing = ritmo(.36f, .1f, .3f, 1f))) { q, _ ->
            val aqui = fin * q
            colocar(aqui, DE_SALIDA + (DE_LLEGADA - DE_SALIDA) * q, sueltaEn(aqui))
        }
    }

    fun pasar(meses: Int) {
        acabar()
        val destino = mes.plusMonths(meses.toLong())
        if (!DOBLA) return ir(destino)
        pendiente = { ir(destino) }
        trabajo = scope.launch {
            val actual = retratar()
            pendiente = null; moviendo = true
            if (meses > 0) {
                colocar(0f, DE_SALIDA, 0f); hoja = actual; ir(destino)
                arrancar()
            } else {
                // hacia atrás, la hoja anterior baja sobre la de ahora
                tapa = actual; ir(destino)
                val anterior = retratar(); val fin = alto * 1.12f
                colocar(fin, DE_LLEGADA, 1f); hoja = anterior
                animate(0f, 1f, animationSpec = tween(620, easing = ritmo(.3f, .1f, .2f, 1f))) { q, _ ->
                    val aqui = fin * (1 - q); colocar(aqui, DE_LLEGADA + (DE_SALIDA - DE_LLEGADA) * q, sueltaEn(aqui))
                }
            }
            recoger()
        }
    }
}
