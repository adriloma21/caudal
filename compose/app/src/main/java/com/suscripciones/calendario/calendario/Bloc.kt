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
import kotlin.math.hypot
import kotlin.math.min

/** Cuánto se inclina el pliegue cuando la hoja pasa sola. */
private const val DE_SALIDA = -.24f
private const val DE_LLEGADA = -.07f
/** Hasta dónde hay que tirar para que la hoja siga sola, respecto a su alto. */
private const val BASTANTE = .1f

/** Android 8 y 9 no saben curvar imágenes con la tarjeta gráfica: allí el mes cambia sin pasar la hoja. */
private val DOBLA = Build.VERSION.SDK_INT >= 29

/** El bloc de hojas: qué mes enseña y cómo va la hoja que se está pasando. */
@Stable
class Bloc(inicial: YearMonth, private val scope: CoroutineScope, private val capa: GraphicsLayer) {
    var mes by mutableStateOf(inicial); private set
    /** La página ya es la del mes siguiente mientras se tira de la de encima. */
    private var adelante by mutableStateOf<YearMonth?>(null)
    val visible get() = adelante ?: mes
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

    private fun ir(destino: YearMonth) { elegidos = null; adelante = null; mes = destino; foto = null }
    private fun colocar(p: Float, inclinacion: Float, suelta: Float) { this.p = p; this.inclinacion = inclinacion; this.suelta = suelta }
    private fun recoger() { hoja = null; tapa = null; adelante = null; moviendo = false }
    /** Termina de golpe lo que estuviera a medias. */
    private fun acabar() { trabajo?.cancel(); trabajo = null; pendiente?.invoke(); pendiente = null; recoger() }
    private fun sueltaEn(p: Float) = ((p / alto - .72f) / .4f).coerceIn(0f, 1f)

    private suspend fun arrancar(desde: Float, inclinada: Float) {
        val fin = alto * 1.12f
        val curva = if (desde > 0) ritmo(.3f, .15f, .3f, 1f) else ritmo(.36f, .1f, .3f, 1f)
        animate(0f, 1f, animationSpec = tween(if (desde > 0) 560 else 620, easing = curva)) { q, _ ->
            val aqui = desde + (fin - desde) * q
            colocar(aqui, inclinada + (DE_LLEGADA - inclinada) * q, sueltaEn(aqui))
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
                arrancar(0f, DE_SALIDA)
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

    /* La esquina: al arrastrarla se levanta la hoja. */
    private var preparada: Job? = null
    private var llevada = false
    fun agarrar() { acabar(); llevada = false }
    fun empezar() {
        if (!DOBLA) { llevada = true; return ir(mes.plusMonths(1)) }
        colocar(0f, DE_SALIDA, 0f)
        preparada = scope.launch { val f = retratar(); hoja = f; moviendo = true; adelante = mes.plusMonths(1); foto = null }
        trabajo = preparada
    }
    /** Devuelve true cuando la hoja ya sigue sola. */
    fun arrastrar(dx: Float, dy: Float): Boolean {
        if (llevada) return true
        val t = tirar(dx, dy, alto); colocar(t.p, t.inclinacion, 0f)
        if (hypot(min(0f, dx), min(0f, dy)) < alto * BASTANTE) return false
        llevada = true
        val destino = mes.plusMonths(1); val lista = preparada
        trabajo = scope.launch { pendiente = { ir(destino) }; lista?.join(); pendiente = null; ir(destino); arrancar(p, inclinacion); recoger() }
        return true
    }
    fun soltar() {
        if (llevada) return
        val lista = preparada; val desde = p
        trabajo = scope.launch {
            lista?.join()
            animate(0f, 1f, animationSpec = tween(260, easing = ritmo(.22f, 1f, .36f, 1f))) { q, _ -> colocar(desde * (1 - q), inclinacion, 0f) }
            foto = null; recoger()
        }
    }
}
