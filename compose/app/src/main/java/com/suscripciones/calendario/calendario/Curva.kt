package com.suscripciones.calendario.calendario

import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * La geometría de la hoja que se dobla, tomada de Curve UI (MIT, https://curveui.com/components/payment-calendar).
 * La versión web la dibuja en 36 tiras sueltas; aquí son franjas unidas que curva la tarjeta gráfica. Todo va en dp.
 */

/** Lo más que se inclina el pliegue, en radianes. Negativo levanta la esquina derecha. */
const val INCLINACION = .34f
/** Lo que gira el papel antes de seguir recto: un poco menos que plegarse del todo. */
const val GIRO = 2.7f
private const val PERSPECTIVA = 1900f

fun radio(p: Float) = 20 + p * .12f

/** Dónde queda, a lo largo del bloc, el papel que estaba a `s` de la esquina cuando se han levantado `p`. */
fun avance(s: Float, p: Float): Float {
    val a = p - s; val r = radio(p)
    return when {
        a <= 0 -> s
        a < r * GIRO -> p - r * sin(a / r)
        else -> p - r * sin(GIRO) - (a - r * GIRO) * cos(GIRO)
    }
}

/** Y a qué altura sobre él. */
fun altura(s: Float, p: Float): Float {
    val a = p - s; val r = radio(p)
    return when {
        a <= 0 -> 0f
        a < r * GIRO -> r * (1 - cos(a / r))
        else -> r * (1 - cos(GIRO)) + (a - r * GIRO) * sin(GIRO)
    }
}

class Tiron(val p: Float, val inclinacion: Float)

/** Cuánto papel hay que levantar para que la esquina siga al dedo. */
fun tirar(dx: Float, dy: Float, alto: Float): Tiron {
    val inclinacion = atan2(dx, max(1f, -dy)).coerceIn(-INCLINACION, -.05f)
    val lejos = max(0f, dx * sin(inclinacion) - dy * cos(inclinacion))
    if (lejos == 0f) return Tiron(0f, inclinacion)
    val meta = lejos * 1.07f + min(16f, lejos * .3f) // la esquina redonda y la perspectiva la retrasan esto
    var bajo = 0f; var arriba = alto
    repeat(18) { val medio = (bajo + arriba) / 2; if (avance(0f, medio) < meta) bajo = medio else arriba = medio }
    return Tiron(bajo, inclinacion)
}

/** Color plano para la malla, sin crear objetos en cada fotograma. */
class Tono(val r: Float, val g: Float, val b: Float)
class Luces(val papel: Tono, val reverso: Tono, val sombra: Tono, val fuerzaSombra: Float, val fuerzaBrillo: Float)

/** Una cara de la hoja: una cinta de triángulos con dos puntos por fila, uno a cada lado. */
class Cinta(val filas: Int) {
    /** Dónde se dibuja, desde el centro de la hoja, y qué punto de la hoja plana es. */
    val puntos = FloatArray(filas * 4)
    val origen = FloatArray(filas * 4)
    val colores = IntArray(filas * 2)
}

/**
 * La hoja de `ancho` x `alto`, partida en franjas paralelas al pliegue: así cada franja es recta y el borde del doblez, exacto.
 * Lo que asoma fuera de la hoja es transparente. Los colores multiplican la foto en el anverso, y en el reverso son ya los finales.
 */
class Hoja(val ancho: Float, val alto: Float) {
    val anverso = Cinta(1 + PLANAS + 1 + RODANTES)
    val reverso = Cinta(1 + VUELTAS + RECTAS)
    private val medio = hypot(ancho, alto) / 2 + MARGEN_FRANJA

    /** De la esquina más baja al centro, a lo largo del pliegue. */
    fun bajo(inclinacion: Float) = ancho / 2 * abs(sin(inclinacion)) + alto / 2 * cos(inclinacion)

    /** `suelta`: de 0 a 1, cuánto se ha separado ya del bloc. */
    fun curvar(p: Float, inclinacion: Float, suelta: Float, luces: Luces) {
        val c = cos(inclinacion); val n = sin(inclinacion); val bajo = bajo(inclinacion); val r = radio(p); val sube = suelta * suelta
        val ojoX = (-.2f + sube * .5f) * alto * n; val ojoY = (-.2f + sube * .5f) * alto * c
        val vuelo = max(p, avance(0f, p)); val arriba = 2 * bajo + MARGEN_FRANJA

        fun fila(cinta: Cinta, i: Int, donde: Float, color: Int) {
            val s = donde.coerceIn(-MARGEN_FRANJA, arriba); val v = bajo - s
            val k = PERSPECTIVA / (PERSPECTIVA - altura(s, p) - sube * 60)
            val v2 = ojoY + (bajo - avance(s, p) - ojoY) * k
            for (lado in 0..1) {
                val u = if (lado == 0) -medio else medio; val u2 = ojoX + (u - ojoX) * k; val j = i * 4 + lado * 2
                cinta.origen[j] = u * c - v * n; cinta.origen[j + 1] = u * n + v * c
                cinta.puntos[j] = u2 * c - v2 * n; cinta.puntos[j + 1] = u2 * n + v2 * c - sube * alto * .5f
                cinta.colores[i * 2 + lado] = color
            }
        }
        fun luz(angulo: Float) = .55f * sin(angulo) + .84f * cos(angulo)
        fun delante(oscuro: Float): Int {
            val a = min(.92f, oscuro * luces.fuerzaSombra); val s = luces.sombra; val t = luces.papel
            return opaco(1 - a + a * s.r / t.r, 1 - a + a * s.g / t.g, 1 - a + a * s.b / t.b)
        }
        fun detras(angulo: Float): Int {
            val penumbra = .61f + luz(angulo); val t = luces.reverso; val s = luces.sombra
            if (penumbra > 0) { val a = min(.92f, min(.52f, penumbra * .4f) * luces.fuerzaSombra); return opaco(mezcla(t.r, s.r, a), mezcla(t.g, s.g, a), mezcla(t.b, s.b, a)) }
            val a = min(.5f, -penumbra * .8f) * luces.fuerzaBrillo; return opaco(mezcla(t.r, 1f, a), mezcla(t.g, 1f, a), mezcla(t.b, 1f, a))
        }
        // lo que sigue plano recibe la sombra de lo que tiene encima
        fun bajoElVuelo(s: Float) = if (p <= 1) 0f else .168f * min(1f, p / 80) * exp(-max(0f, s - vuelo) / (r * .7f))

        var i = 0
        fila(anverso, i++, arriba, delante(bajoElVuelo(arriba)))
        val alcance = max(r * 7, 0f)
        for (j in PLANAS downTo 0) { val s = p + alcance * j / PLANAS; fila(anverso, i++, s, delante(bajoElVuelo(s))) }
        for (j in 1..RODANTES) { val g = CANTO * j / RODANTES; fila(anverso, i++, p - r * g, delante(((.84f - luz(g)) * .4f).coerceIn(0f, .52f))) }
        i = 0
        for (j in 0..VUELTAS) { val g = CANTO + (GIRO - CANTO) * j / VUELTAS; fila(reverso, i++, p - r * g, detras(g)) }
        val recta = max(0f, p - r * GIRO + MARGEN_FRANJA)
        for (j in 1..RECTAS) fila(reverso, i++, p - r * GIRO - recta * j / RECTAS, detras(GIRO))
    }

    private companion object { const val PLANAS = 14; const val RODANTES = 18; const val VUELTAS = 14; const val RECTAS = 12; const val MARGEN_FRANJA = 4f; const val CANTO = (PI / 2).toFloat() }
}

private fun mezcla(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun canal(v: Float) = (v.coerceIn(0f, 1f) * 255 + .5f).toInt()
private fun opaco(r: Float, g: Float, b: Float) = (255 shl 24) or (canal(r) shl 16) or (canal(g) shl 8) or canal(b)
