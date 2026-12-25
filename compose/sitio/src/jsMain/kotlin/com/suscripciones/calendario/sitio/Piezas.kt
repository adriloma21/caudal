package com.suscripciones.calendario.sitio

import com.suscripciones.calendario.pantallas.patrimonio.Banco
import com.suscripciones.calendario.pantallas.patrimonio.Logotipo
import com.suscripciones.calendario.pantallas.patrimonio.colorNumero
import com.suscripciones.calendario.pantallas.patrimonio.logoDe
import com.suscripciones.calendario.pantallas.patrimonio.selloDe
import com.suscripciones.calendario.patrimonio.Activo
import kotlinx.browser.document
import org.w3c.dom.HTMLElement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.ui.ICONOS
import com.suscripciones.calendario.ui.MARCAS
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Img
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/* Los colores de una suscripción: los mismos que en el móvil. */

private fun viveza(c: Long): Int { val p = listOf(16, 8, 0).map { (c shr it and 0xFF).toInt() }; return p.max() - p.min() }
private fun masVivo(vararg colores: Long): Long? = colores.maxBy(::viveza).takeIf { viveza(it) >= 45 }
private fun hex(c: Long) = "#" + (c and 0xFFFFFF).toString(16).padStart(6, '0')
private fun canal(v: Int): Double { val x = v / 255.0; return if (x <= 0.04045) x / 12.92 else kotlin.math.exp(2.4 * kotlin.math.ln((x + 0.055) / 1.055)) }
private fun luz(c: Long) = 0.2126 * canal((c shr 16 and 0xFF).toInt()) + 0.7152 * canal((c shr 8 and 0xFF).toInt()) + 0.0722 * canal((c and 0xFF).toInt())

/** El color que llena lo de una suscripción y lo que se lee encima. Las marcas en blanco y negro usan los del texto. */
class Tono(val fondo: String, val tinta: String)
fun tonoDe(a: Aspecto): Tono {
    val marca = MARCAS[a.marca]
    val c = if (a.marca == "synergym") 0x1FB5A8L else if (marca != null) masVivo(marca.fondo and 0xFFFFFF, marca.tinta and 0xFFFFFF)
    else masVivo(a.color.removePrefix("#").toLongOrNull(16) ?: 0x2A2826L)
    // blanco si contrasta bastante; si no, casi negro
    return if (c == null) Tono("var(--tinta)", "var(--fondo)") else Tono(hex(c), tintaSobre(c))
}
fun tintaSobre(c: Long) = if (1.05 / (luz(c) + 0.05) >= 4.5) "#ffffff" else "#050505"
/** El color de una inversión y lo que se lee encima. */
fun tonoDe(color: Long) = Tono(hex(color), tintaSobre(color))

private fun trazos(d: String) = d.split('|').joinToString("") { "<path d=\"$it\"/>" }

/** `dibujo` solo sale de las listas del código, nunca de algo escrito por nadie. */
@Composable
private fun Dibujo(dibujo: String, clase: String) = key(dibujo) {
    Span({ classes(clase); attr("aria-hidden", "true"); ref { e -> e.innerHTML = dibujo; onDispose { } } })
}

@Composable
fun Icono(nombre: String, lado: Int = 18, grosor: Double = 2.0) {
    val d = ICONOS[nombre] ?: return
    Dibujo("<svg viewBox=\"0 0 24 24\" width=\"$lado\" height=\"$lado\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"$grosor\" stroke-linecap=\"round\" stroke-linejoin=\"round\">${trazos(d)}</svg>", "icono")
}

/** El logo suelto: el de la marca, un dibujo o la inicial. */
@Composable
fun Logo(a: Aspecto, nombre: String, lado: Int) {
    val trazo = MARCAS[a.marca]?.trazo
    when {
        a.marca == "synergym" && lado >= 18 -> Img("synergym.png", "") { classes("icono"); style { property("width", "${lado}px"); property("height", "${lado}px"); property("border-radius", "22%") } }
        trazo != null -> Dibujo("<svg viewBox=\"0 0 24 24\" width=\"$lado\" height=\"$lado\" fill=\"currentColor\">${trazos(trazo)}</svg>", "icono")
        MARCAS[a.marca] == null && a.dibujo != null && a.dibujo in ICONOS -> Icono(a.dibujo, lado)
        else -> Span({ classes("inicial"); style { property("width", "${lado}px"); property("font-size", "${lado * 4 / 5}px") } }) { Text((MARCAS[a.marca]?.nombre ?: nombre).trim().take(1).uppercase()) }
    }
}

/** El logo sobre su color. */
@Composable
fun Insignia(a: Aspecto, nombre: String, lado: Int = 34) {
    val tono = tonoDe(a)
    Span({
        classes("insignia"); attr("aria-hidden", "true")
        style { property("width", "${lado}px"); property("height", "${lado}px"); property("border-radius", "${lado * 3 / 10}px"); property("background", tono.fondo); property("color", tono.tinta) }
    }) { Logo(a, nombre, if (a.marca == "synergym") lado else lado * 55 / 100) }
}

@Composable
fun Boton(clases: String = "boton", titulo: String? = null, alTocar: () -> Unit, contenido: @Composable () -> Unit) {
    Button({
        classes(*clases.split(' ').toTypedArray()); type(ButtonType.Button)
        if (titulo != null) { attr("title", titulo); attr("aria-label", titulo) }
        onClick { it.stopPropagation(); alTocar() }
    }) { contenido() }
}

/** La barra que dice cuánto del tope se gasta. */
@Composable
fun Medidor(lleno: Float, pasado: Boolean = false) =
    Div({ classes("medidor") }) { Div({ if (pasado) classes("pasado"); style { property("width", "${(lleno * 100).toInt()}%") } }) }

/** El recorte de cada logo: el cuadrado que lo encierra, medido una vez. */
private val recortes = mutableMapOf<String, String>()
private fun recorteDe(trazo: String, ocupa: Float): String = recortes.getOrPut(trazo) {
    val caja = document.createElement("div") as HTMLElement
    caja.setAttribute("style", "position:absolute;left:-9999px;top:0")
    // se miden juntos: un logo puede ser varios trazos
    caja.innerHTML = "<svg width=\"10\" height=\"10\"><g>${trazos(trazo)}</g></svg>"
    document.body!!.appendChild(caja)
    val b = caja.asDynamic().firstChild.firstChild.getBBox()
    val ancho = b.width as Double; val alto = b.height as Double; val lado = maxOf(ancho, alto) / ocupa
    val vista = "${(b.x as Double) + ancho / 2 - lado / 2} ${(b.y as Double) + alto / 2 - lado / 2} $lado $lado"
    document.body!!.removeChild(caja)
    vista
}

/** El logo de una inversión o, si no se conoce, su sigla, del tamaño que quepa. */
@Composable
internal fun Sello(logo: Logotipo?, texto: String, lado: Int) {
    if (logo != null) Dibujo("<svg viewBox=\"${recorteDe(logo.trazo, logo.ocupa)}\" width=\"$lado\" height=\"$lado\" fill=\"currentColor\">${trazos(logo.trazo)}</svg>", "icono")
    else {
        val letra = lado * when (texto.length) { 1 -> 80; 2 -> 55; 3 -> 40; 4 -> 31; else -> 25 } / 100
        Span({ classes("sigla"); attr("aria-hidden", "true"); style { property("width", "${lado}px"); property("font-size", "${letra}px") } }) { Text(texto) }
    }
}

@Composable
internal fun InsigniaDe(logo: Logotipo?, texto: String, color: Long, lado: Int = 34) {
    val tono = tonoDe(color)
    Span({
        classes("insignia"); attr("aria-hidden", "true")
        style { property("width", "${lado}px"); property("height", "${lado}px"); property("border-radius", "${lado * 3 / 10}px"); property("background", tono.fondo); property("color", tono.tinta) }
    }) { Sello(logo, texto, lado * 76 / 100) }
}

@Composable
fun InsigniaActivo(a: Activo, lado: Int = 34) = InsigniaDe(logoDe(a), selloDe(a.sigla, a.nombre), colorNumero(a), lado)

/** El banco o, si no es de la lista, sus iniciales sobre el color del texto. */
@Composable
internal fun InsigniaBanco(b: Banco?, nombre: String, lado: Int = 34) {
    // el león de ING es blanco sobre naranja: con tinta negra no parecería el suyo
    val fondo = if (b == null) "var(--tinta)" else hex(b.color); val tinta = if (b == null) "var(--fondo)" else if (b == Banco.ING) "#ffffff" else tintaSobre(b.color)
    Span({
        classes("insignia", "banco"); attr("aria-hidden", "true")
        style { property("width", "${lado}px"); property("height", "${lado}px"); property("border-radius", "${lado * 3 / 10}px"); property("background", fondo); property("color", tinta) }
    }) {
        val trazo = b?.takeIf { it.conLogo }?.trazo
        if (trazo != null) Dibujo("<svg viewBox=\"${recorteDe(trazo, b.ocupa)}\" width=\"${lado * 76 / 100}\" height=\"${lado * 76 / 100}\" fill=\"currentColor\">${trazos(trazo)}</svg>", "icono")
        else Sello(null, b?.iniciales ?: selloDe(null, nombre), lado * 76 / 100)
    }
}
