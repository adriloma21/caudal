package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.ui.COLORES
import com.suscripciones.calendario.Pestana
import com.suscripciones.calendario.ui.APARATO
import kotlin.math.roundToInt
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.delay
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.HTMLElement
import org.w3c.dom.asList
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent

/* El recorrido de pantallas/Tour.kt del móvil: mismas paradas y textos, salvo donde la web es distinta (ni «arriba» ni widget).
   Al cambiar uno, cambiar el otro. */

/** Los apartados del tour: cada uno se puede saltar, y desde la bienvenida se va directo a cualquiera. */
private enum class Capitulo(val nombre: String) { MES("Mes"), ANADIR("Añadir"), CUOTAS("Cuotas"), PATRIMONIO("Patrimonio"), ANALIZAR("Analizar"), AJUSTES("Ajustes") }

/**
 * Una parada. `senala`: lo que se ilumina, como selector de la página. `deVerdad`: sobre lo tuyo y no sobre el ejemplo.
 * `dentro`: el apartado de Patrimonio. `abre`: lo que tiene que estar abierto.
 */
private class Parada(
    val capitulo: Capitulo?, val pestana: Pestana, val senala: String?, val titulo: String, val texto: String,
    val deVerdad: Boolean = false, val dentro: Apartado? = null, val abre: Modelo.() -> Unit = {},
)

private val MES = Pestana.CALENDARIO; private val CUOTAS = Pestana.LISTA; private val TIENES = Pestana.PATRIMONIO; private val AJUSTES = Pestana.AJUSTES

/** La primera es la bienvenida: no señala nada. */
private val PARADAS: List<Parada> = listOf(
    Parada(null, MES, null, "Te enseño Caudal", "Un paseo por toda la app, por apartados: puedes saltarte cualquiera. Lo que verás son datos inventados."),

    Parada(Capitulo.MES, MES, ".mes .proximo", "Lo próximo", "El siguiente cobro y cuándo llega. Con «Ya está pagado» lo apuntas de un toque."),
    Parada(Capitulo.MES, MES, ".mes .semana.nombres, .mes .calendario", "El calendario", "Cada cobro, en su día. Arrastra sobre varios días para sumarlos."),
    Parada(Capitulo.MES, MES, ".ficha .acciones", "La ficha", "Toca un cobro y se abre. Desde aquí la editas, la pausas o la das de baja.") { abrir(Abierta.Detalle("series")) },
    Parada(Capitulo.MES, MES, ".ficha .la-gente", "Si la compartes", "Di quién la paga. Si eres tú, pon nombres: verás quién te debe y le preparas el mensaje para pedírselo. Si es otra persona, solo cuenta tu parte.") { abrir(Abierta.Detalle("series")) },
    Parada(Capitulo.MES, MES, ".ficha .el-ano", "Su historial", "El año de un vistazo. También lo que llevas pagado, tus notas y cada cobro, para marcarlo o corregirlo.") { abrir(Abierta.Detalle("series")) },

    Parada(Capitulo.ANADIR, MES, ".lado .anadir, .abajo .mas", "Añadir", "Con este botón apuntas una suscripción. En Patrimonio, una compra."),
    Parada(Capitulo.ANADIR, MES, ".buscador .pide-varias", "Elige el servicio", "Búscalo o crea uno propio. Con «Añadir varias de golpe» marcas las que tengas y las rellenas juntas.") { abrir(Abierta.Buscar) },
    Parada(Capitulo.ANADIR, MES, ".formulario .muestra", "El precio", "En euros o en otra moneda. Debajo: si se renueva, es un pago único o una prueba gratis, cada cuánto y si la compartes.") { nueva(ejemploDeAlta()) },
    Parada(Capitulo.ANADIR, MES, ".formulario .los-detalles, .formulario .la-categoria", "Los detalles", "El día del cobro, cuántos días antes te avisa y la categoría. Más abajo, con qué lo pagas, tu cuenta, la web para cancelar y notas.") { nueva(ejemploDeAlta()) },

    Parada(Capitulo.CUOTAS, CUOTAS, ".cuotas .al-mes, .cuotas .en-mapa", "Cuánto pagas", "Al mes, al año y en qué se va."),
    Parada(Capitulo.CUOTAS, CUOTAS, ".cuotas .en-tope, .cuotas .en-estadisticas, .cuotas .en-prevision", "Para controlarlo", "Un tope al mes, las estadísticas y lo que te viene en los próximos 12 meses. Y todas, por fecha y por categoría."),
    Parada(Capitulo.CUOTAS, CUOTAS, ".estadisticas > :nth-child(-n+4)", "Estadísticas", "Lo que has pagado cada mes y cada año, por categoría y por suscripción, y las subidas de precio.") { abrir(Abierta.Estadisticas) },
    Parada(Capitulo.CUOTAS, CUOTAS, ".dialogo .formulario", "Tope al mes", "Di cuánto quieres gastar como mucho y verás cuánto te queda o si te has pasado.") { abrir(Abierta.Tope) },
    Parada(Capitulo.CUOTAS, CUOTAS, ".dialogo .repaso", "El repaso", "Cada pocos meses te pregunta, una a una, si las sigues usando, con lo que cuestan al año. Al acabar ves lo que ahorras con las bajas.") { abrir(Abierta.Repaso) },
    Parada(Capitulo.CUOTAS, CUOTAS, ".dialogo .pagos", "Tarjetas y cuentas", "Qué pagas con cada una y cuánto saldrá en 30 días. Si cambias de tarjeta, ya sabes qué actualizar.") { abrir(Abierta.Pagos) },

    Parada(Capitulo.PATRIMONIO, TIENES, ".patrimonio .portada", "Todo lo que tienes", "Inversiones y bancos sumados. El ojo esconde las cifras. Se abre siempre con tu huella o PIN.", dentro = Apartado.RESUMEN),
    Parada(Capitulo.PATRIMONIO, TIENES, ".patrimonio .evolucion", "Cómo ha ido", "La gráfica de todo, o solo de tus inversiones, en el plazo que elijas.", dentro = Apartado.RESUMEN),
    Parada(Capitulo.PATRIMONIO, TIENES, ".patrimonio .la-meta", "Tu meta", "Cuánto quieres tener y para cuándo. Te dice a qué ritmo vas.", dentro = Apartado.RESUMEN),
    Parada(Capitulo.PATRIMONIO, TIENES, ".patrimonio .mapa", "Lo que tengo", "Fondos, ETF, acciones y criptos: más grande cuanto más vale. Los precios se ponen al día solos.", dentro = Apartado.TENGO),
    Parada(Capitulo.PATRIMONIO, TIENES, ".ficha .acciones", "Cada inversión", "Apunta compras y ventas. Debajo: cómo va, dividendos, la aportación de cada mes y cuánto sacarías si vendes hoy.", dentro = Apartado.TENGO) { ensenar(HojaPatrimonio.Inversion("e1")) },
    Parada(Capitulo.PATRIMONIO, TIENES, ".patrimonio .los-bancos", "Bancos", "El dinero de tus cuentas. El saldo lo pones tú, y una vez al mes te lo puede recordar.", dentro = Apartado.TENGO),
    Parada(Capitulo.PATRIMONIO, TIENES, ".patrimonio .las-deudas, .patrimonio .una-deuda", "Lo que debes", "Apunta tu hipoteca o tus préstamos y se restan del total. Sin deudas, todo se queda igual.", dentro = Apartado.TENGO),

    Parada(Capitulo.ANALIZAR, TIENES, ".patrimonio .analisis", "Analizar", "Las cuentas que se miran de vez en cuando. Aquí están también las ventas por año y los traspasos entre fondos.", dentro = Apartado.ANALIZAR),
    Parada(Capitulo.ANALIZAR, TIENES, ".dialogo .objetivo", "Tu reparto", "Di cuánto quieres en cada inversión y te dice dónde meter el próximo dinero.", dentro = Apartado.ANALIZAR) { ensenar(HojaPatrimonio.Objetivo) },
    Parada(Capitulo.ANALIZAR, TIENES, ".dialogo .respuesta", "Cómo puede crecer", "Cuánto podrías tener dentro de unos años, según lo que metas y lo que ganen.", dentro = Apartado.ANALIZAR) { ensenar(HojaPatrimonio.Proyeccion) },
    Parada(Capitulo.ANALIZAR, TIENES, ".dialogo .barra", "Comparar con el mundo", "Qué tendrías si el mismo dinero lo hubieras metido en el índice mundial.", dentro = Apartado.ANALIZAR) { ensenar(HojaPatrimonio.Comparar) },
    Parada(Capitulo.ANALIZAR, TIENES, ".dialogo-cuerpo > :first-child", "La inflación", "Cuánto pierde en un año el dinero que se queda quieto en el banco.", dentro = Apartado.ANALIZAR) { ensenar(HojaPatrimonio.Inflacion) },

    Parada(Capitulo.AJUSTES, AJUSTES, ".apartado.de-aspecto, .apartado.de-avisos", "Tema y avisos", "Claro u oscuro, y a qué hora te avisa antes de cada cobro.", deVerdad = true),
    Parada(Capitulo.AJUSTES, AJUSTES, ".apartado.de-bloqueo", "Bloqueo", "Pide tu huella o PIN al abrir la app.", deVerdad = true),
    Parada(Capitulo.AJUSTES, AJUSTES, ".apartado.de-excel", "A Excel", "Llévate tus pagos, y tu patrimonio, a una hoja de cálculo.", deVerdad = true),
    Parada(Capitulo.AJUSTES, AJUSTES, ".apartado.de-copia", "Copia de seguridad", "Tus datos solo están en este $APARATO. Activa la copia para no perderlos. En Ajustes puedes repetir este tour.", deVerdad = true),
)

/** La que se enseña a medio rellenar: inventada, como todo el ejemplo. */
private fun ejemploDeAlta() = Inicio("Revista", Categoria.OTROS, Aspecto(dibujo = "news", color = COLORES[0]))

/** El apartado de Patrimonio que quiere a la vista una parada. */
internal fun apartadoDelTour(paso: Int): Apartado? = PARADAS.getOrNull(paso)?.dentro

/** La primera parada del apartado que sigue al de `paso`, o null si era el último. */
private fun siguienteCapitulo(paso: Int): Int? = (paso + 1..PARADAS.lastIndex).firstOrNull { PARADAS[it].capitulo != PARADAS[paso].capitulo }

/** Un rectángulo de la pantalla. */
private data class Zona(val x: Int, val y: Int, val ancho: Int, val alto: Int) {
    val derecha get() = x + ancho; val abajo get() = y + alto
}
/** Dónde va cada cosa: lo señalado, la pestaña en la que se está, el globo y su pico (hacia qué lado mira). */
private data class Plano(val senalado: Zona?, val pestana: Zona?, val x: Int, val y: Int, val ancho: Int, val pico: String, val picoEn: Int, val pantalla: Pair<Int, Int>)

private fun visibles(selector: String): List<HTMLElement> = document.querySelectorAll(selector).asList().filterIsInstance<HTMLElement>()
    .filter { val r = it.getBoundingClientRect(); r.width > 0 && r.height > 0 }

private fun zonaDe(elementos: List<HTMLElement>, margen: Int = 6): Zona? {
    val rs = elementos.map { it.getBoundingClientRect() }.ifEmpty { return null }
    val x = rs.minOf { it.left }.roundToInt() - margen; val y = rs.minOf { it.top }.roundToInt() - margen
    return Zona(x, y, rs.maxOf { it.right }.roundToInt() + margen - x, rs.maxOf { it.bottom }.roundToInt() + margen - y)
}

/** A la vista, en el centro; en el móvil, si así el globo lo taparía, arriba para dejarle sitio debajo. */
private fun traer(elementos: List<HTMLElement>, altoDelGlobo: Int) {
    val primero = elementos.first(); val zona = zonaDe(elementos) ?: return
    val arriba = window.innerWidth <= 760 && (window.innerHeight - zona.alto) / 2 < altoDelGlobo + 30
    // que no quede detrás de la cinta del ejemplo
    primero.asDynamic().style.scrollMarginTop = "72px"
    primero.asDynamic().scrollIntoView(if (arriba) js("({ block: 'start' })") else js("({ block: 'center' })"))
}

/** Debajo de lo señalado; si no cabe, encima o a un lado; y si tampoco, al fondo de la pantalla. */
private fun planoDe(senalado: Zona?, pestana: Zona?, altoDelGlobo: Int): Plano {
    val w = window.innerWidth; val h = window.innerHeight; val ancho = minOf(420, w - 32); val pantalla = w to h
    fun enX(x: Int) = x.coerceIn(16, maxOf(16, w - 16 - ancho))
    fun enY(y: Int) = y.coerceIn(16, maxOf(16, h - 16 - altoDelGlobo))
    val t = senalado ?: return Plano(null, pestana, enX((w - ancho) / 2), enY((h - altoDelGlobo) / 2), ancho, "", 0, pantalla)
    fun picoX(x: Int) = (t.x + t.ancho / 2 - x).coerceIn(24, ancho - 24)
    fun picoY(y: Int) = (t.y + t.alto / 2 - y).coerceIn(24, maxOf(24, altoDelGlobo - 24))
    val bajoElCentro = enX(t.x + t.ancho / 2 - ancho / 2)
    // lo del menú lateral, con el globo al lado: debajo taparía el resto del menú
    val alLado = t.derecha <= 280 && t.derecha + 14 + ancho <= w - 16
    return when {
        !alLado && t.abajo + 14 + altoDelGlobo <= h - 16 -> Plano(t, pestana, bajoElCentro, t.abajo + 14, ancho, "arriba", picoX(bajoElCentro), pantalla)
        !alLado && t.y - 14 - altoDelGlobo >= 16 -> Plano(t, pestana, bajoElCentro, t.y - 14 - altoDelGlobo, ancho, "abajo", picoX(bajoElCentro), pantalla)
        t.derecha + 14 + ancho <= w - 16 -> enY(t.y + t.alto / 2 - altoDelGlobo / 2).let { y -> Plano(t, pestana, t.derecha + 14, y, ancho, "izquierda", picoY(y), pantalla) }
        t.x - 14 - ancho >= 16 -> enY(t.y + t.alto / 2 - altoDelGlobo / 2).let { y -> Plano(t, pestana, t.x - 14 - ancho, y, ancho, "derecha", picoY(y), pantalla) }
        // al lado, algo más estrecho, antes que encima de lo señalado
        w - 16 - (t.derecha + 14) >= 300 -> enY(t.y + t.alto / 2 - altoDelGlobo / 2).let { y -> Plano(t, pestana, t.derecha + 14, y, minOf(ancho, w - 16 - (t.derecha + 14)), "izquierda", picoY(y), pantalla) }
        else -> Plano(t, pestana, enX((w - ancho) / 2), enY(h), ancho, "", 0, pantalla)
    }
}

/** El velo, con agujeros en lo señalado. */
private fun velo(p: Plano, tenue: Boolean): String {
    fun hueco(z: Zona, color: String) = "<rect x=\"${z.x}\" y=\"${z.y}\" width=\"${z.ancho}\" height=\"${z.alto}\" rx=\"16\" fill=\"$color\"/>"
    val (w, h) = p.pantalla
    return "<svg width=\"$w\" height=\"$h\" viewBox=\"0 0 $w $h\"><defs><mask id=\"huecos\"><rect width=\"$w\" height=\"$h\" fill=\"white\"/>" +
        listOfNotNull(p.senalado, p.pestana).joinToString("") { hueco(it, "black") } +
        "</mask></defs><rect width=\"$w\" height=\"$h\" fill=\"rgba(0,0,0,${if (tenue) ".5" else ".72"})\" mask=\"url(#huecos)\"/>" +
        (p.senalado?.let { "<rect x=\"${it.x}\" y=\"${it.y}\" width=\"${it.ancho}\" height=\"${it.alto}\" rx=\"16\" fill=\"none\" stroke=\"white\" stroke-width=\"2\"/>" } ?: "") + "</svg>"
}

/** El velo y el globo. Lo de detrás queda quieto: ni se pulsa ni recibe el foco. `detras`: lo que se está enseñando. */
@Composable
internal fun Tour(m: Modelo, paso: Int, detras: Modelo) {
    val parada = PARADAS[paso]; val ultimo = paso == PARADAS.lastIndex; val tenue = detras.abierta != null
    var plano by remember { mutableStateOf<Plano?>(null) }
    var globo by remember { mutableStateOf<HTMLElement?>(null) }
    fun ir(i: Int) = with(PARADAS[i]) { m.irEnElTour(i, pestana, deVerdad, abre) }
    // se mide una y otra vez: la pantalla de detrás se va pintando, se desplaza y cambia de tamaño
    LaunchedEffect(paso, detras) {
        var traido = false; var enfocado = false; var vueltas = 0
        while (true) {
            delay(if (vueltas++ < 20) 50 else 200)
            val g = globo ?: continue
            val elementos = parada.senala?.let(::visibles).orEmpty()
            if (!traido && elementos.isNotEmpty()) { traido = true; traer(elementos, g.offsetHeight); continue }
            // si algo no llegara a aparecer, el globo sale igual
            if (parada.senala != null && elementos.isEmpty() && vueltas < 14) continue
            val pestana = if (paso > 0 && !tenue && "anadir" !in parada.senala.orEmpty()) zonaDe(visibles(".lado nav button.si, .abajo button.pestana.si"), 2) else null
            val nuevo = planoDe(zonaDe(elementos), pestana, g.offsetHeight)
            if (nuevo != plano) plano = nuevo
            else if (!enfocado) { enfocado = true; (g.querySelector(".boton.negro") as? HTMLElement)?.focus() }
        }
    }
    DisposableEffect(paso) {
        val tecla: (Event) -> Unit = { e -> if ((e as KeyboardEvent).key == "Escape") { if (paso > 0) ir(paso - 1) else m.acabarTour() } }
        window.addEventListener("keydown", tecla)
        onDispose { window.removeEventListener("keydown", tecla) }
    }
    val p = plano
    Div({ classes("tour") }) {
        val dibujo = p?.let { velo(it, tenue) } ?: ""
        key(dibujo) { Div({ classes("tour-velo"); if (dibujo.isEmpty()) { classes("entero"); if (tenue) classes("tenue") }; attr("aria-hidden", "true"); ref { e -> e.innerHTML = dibujo; onDispose { } } }) }
        Div({
            classes("tour-globo"); attr("role", "dialog"); attr("aria-modal", "true"); attr("aria-label", "Tour por la app")
            if (paso == 0) classes("de-bienvenida")
            if (p == null) classes("midiendo") else style { property("left", "${p.x}px"); property("top", "${p.y}px"); property("width", "${p.ancho}px") }
            ref { e -> globo = e; onDispose { globo = null } }
        }) {
            if (p != null && p.pico.isNotEmpty()) Span({
                classes("tour-pico", p.pico); attr("aria-hidden", "true")
                style { property(if (p.pico == "arriba" || p.pico == "abajo") "left" else "top", "${p.picoEn - 8}px") }
            })
            key(paso) {
                parada.capitulo?.let { c ->
                    val suyas = PARADAS.indices.filter { PARADAS[it].capitulo == c }
                    Div({ classes("tour-cabeza") }) {
                        Span({ classes("suave", "menor") }) { Text("${c.nombre} · ${suyas.indexOf(paso) + 1} de ${suyas.size}") }
                        if (!ultimo) Boton("enlace", alTocar = m::acabarTour) { Text("Salir") }
                    }
                }
                Div({ classes("tour-texto"); attr("aria-live", "polite") }) {
                    H2 { Text(parada.titulo) }
                    Div { Text(parada.texto) }
                }
                if (paso == 0) Div({ classes("tour-bienvenida") }) {
                    Boton("boton negro", alTocar = { ir(1) }) { Text("Empezar") }
                    Div({ classes("suave", "menor") }) { Text("O ve directo a:") }
                    Div({ classes("tour-directo") }) {
                        for (c in Capitulo.entries) Boton(alTocar = { ir(PARADAS.indexOfFirst { it.capitulo == c }) }) { Text(c.nombre) }
                    }
                    Boton(alTocar = {
                        m.acabarTour(); m.pestana = Pestana.AJUSTES
                        window.setTimeout({ (document.querySelector(".apartado.de-copia") as? HTMLElement)?.asDynamic()?.scrollIntoView(js("({ block: 'center' })")) }, 200)
                    }) { Text("Ya tengo una copia de seguridad") }
                    Boton("enlace centro-boton", alTocar = m::acabarTour) { Text("Ahora no") }
                } else Div({ classes("tour-botones") }) {
                    siguienteCapitulo(paso)?.let { sig -> Boton("enlace", alTocar = { ir(sig) }) { Text("Saltar apartado") } } ?: Span()
                    Boton("boton negro", alTocar = { if (ultimo) m.acabarTour() else ir(paso + 1) }) { Text(if (ultimo) "Terminar" else "Siguiente") }
                }
            }
        }
    }
}
