package com.suscripciones.calendario.pantallas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateValueAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.Pestana
import com.suscripciones.calendario.ui.APARATO
import com.suscripciones.calendario.ui.AlVolver
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.Hitos
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.tocable
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.withFrameNanos
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.ui.COLORES

/** Los apartados del tour: cada uno se puede saltar, y desde la bienvenida se va directo a cualquiera. */
enum class Capitulo(val nombre: String) { MES("Mes"), ANADIR("Añadir"), CUOTAS("Cuotas"), PATRIMONIO("Patrimonio"), ANALIZAR("Analizar"), AJUSTES("Ajustes") }

/**
 * Una parada del tour. `senala`: los hitos que se iluminan juntos. `deVerdad`: se enseña sobre la app real y no sobre el ejemplo.
 * `dentro`: el apartado de Patrimonio (Resumen, Lo que tengo, Analizar). `abre`: lo que tiene que estar abierto.
 */
class Parada(
    val capitulo: Capitulo?, val pestana: Pestana, val senala: List<String>, val titulo: String, val texto: String,
    val deVerdad: Boolean = false, val dentro: Int? = null, val abre: Modelo.() -> Unit = {},
)

private val MES = Pestana.CALENDARIO; private val CUOTAS = Pestana.LISTA; private val TIENES = Pestana.PATRIMONIO

/** La primera es la bienvenida: no señala nada. */
val PARADAS: List<Parada> = listOf(
    Parada(null, MES, emptyList(), "Te enseño Caudal", "Un paseo por toda la app, por apartados: puedes saltarte cualquiera. Lo que verás son datos inventados."),

    Parada(Capitulo.MES, MES, listOf("proximo"), "Lo próximo", "Arriba, el siguiente cobro y cuándo llega. Con «Ya está pagado» lo apuntas de un toque."),
    Parada(Capitulo.MES, MES, listOf("calendario"), "El calendario", "Cada cobro, en su día. Arrastra sobre varios días para sumarlos."),
    Parada(Capitulo.MES, MES, listOf("ficha-acciones"), "La ficha", "Toca un cobro y se abre. Desde aquí la editas, la pausas o la das de baja.") { abrir(Abierta.Detalle("series")) },
    Parada(Capitulo.MES, MES, listOf("ficha-gente"), "Si la compartes", "Di quién la paga. Si eres tú, pon nombres: verás quién te debe y le preparas el mensaje para pedírselo. Si es otra persona, solo cuenta tu parte.") { abrir(Abierta.Detalle("series")) },
    Parada(Capitulo.MES, MES, listOf("ficha-ano"), "Su historial", "El año de un vistazo. También lo que llevas pagado, tus notas y cada cobro, para marcarlo o corregirlo.") { abrir(Abierta.Detalle("series")) },

    Parada(Capitulo.ANADIR, MES, listOf("mas"), "El botón +", "Con él apuntas una suscripción. En Patrimonio, una compra."),
    Parada(Capitulo.ANADIR, MES, listOf("varias"), "Elige el servicio", "Búscalo o crea uno propio. Con «Añadir varias de golpe» marcas las que tengas y las rellenas juntas.") { abrir(Abierta.Buscar) },
    Parada(Capitulo.ANADIR, MES, listOf("formulario"), "El precio", "En euros o en otra moneda. Abajo: si se renueva, es un pago único o una prueba gratis, cada cuánto y si la compartes.") { nueva(ejemploDeAlta()) },
    Parada(Capitulo.ANADIR, MES, listOf("formulario-mas"), "Los detalles", "El día del cobro, cuántos días antes te avisa y la categoría. Más abajo, con qué lo pagas, tu cuenta, la web para cancelar y notas.") { nueva(ejemploDeAlta()) },

    Parada(Capitulo.CUOTAS, CUOTAS, listOf("cuotas", "cuotas-mapa"), "Cuánto pagas", "Al mes, al año y en qué se va."),
    Parada(Capitulo.CUOTAS, CUOTAS, listOf("cuotas-mas"), "Para controlarlo", "Un tope al mes, las estadísticas y lo que te viene en los próximos 12 meses. Debajo, todas por fecha y por categoría."),
    Parada(Capitulo.CUOTAS, CUOTAS, listOf("pagado"), "Estadísticas", "Lo que has pagado cada mes y cada año, por categoría y por suscripción, y las subidas de precio.") { abrir(Abierta.Estadisticas) },
    Parada(Capitulo.CUOTAS, CUOTAS, listOf("tope"), "Tope al mes", "Di cuánto quieres gastar como mucho y verás cuánto te queda o si te has pasado.") { abrir(Abierta.Tope) },
    Parada(Capitulo.CUOTAS, CUOTAS, listOf("repaso"), "El repaso", "Cada pocos meses te pregunta, una a una, si las sigues usando, con lo que cuestan al año. Al acabar ves lo que ahorras con las bajas.") { abrir(Abierta.Repaso) },
    Parada(Capitulo.CUOTAS, CUOTAS, listOf("pagos"), "Tarjetas y cuentas", "Qué pagas con cada una y cuánto saldrá en 30 días. Si cambias de tarjeta, ya sabes qué actualizar.") { abrir(Abierta.Pagos) },

    Parada(Capitulo.PATRIMONIO, TIENES, listOf("patrimonio"), "Todo lo que tienes", "Inversiones y bancos sumados. El ojo esconde las cifras. Se abre siempre con tu huella o PIN.", dentro = 0),
    Parada(Capitulo.PATRIMONIO, TIENES, listOf("evolucion"), "Cómo ha ido", "La gráfica de todo, o solo de tus inversiones, en el plazo que elijas.", dentro = 0),
    Parada(Capitulo.PATRIMONIO, TIENES, listOf("meta"), "Tu meta", "Cuánto quieres tener y para cuándo. Te dice a qué ritmo vas.", dentro = 0),
    Parada(Capitulo.PATRIMONIO, TIENES, listOf("mapa"), "Lo que tengo", "Fondos, ETF, acciones y criptos: más grande cuanto más vale. Los precios se ponen al día solos.", dentro = 1),
    Parada(Capitulo.PATRIMONIO, TIENES, listOf("inversion"), "Cada inversión", "Apunta compras y ventas. Debajo: cómo va, dividendos, la aportación de cada mes y cuánto sacarías si vendes hoy.", dentro = 1) { ensenar(HojaPatrimonio.Inversion("e1")) },
    Parada(Capitulo.PATRIMONIO, TIENES, listOf("bancos"), "Bancos", "El dinero de tus cuentas. El saldo lo pones tú, y una vez al mes te lo puede recordar.", dentro = 1),
    Parada(Capitulo.PATRIMONIO, TIENES, listOf("deudas"), "Lo que debes", "Apunta tu hipoteca o tus préstamos y se restan del total. Sin deudas, todo se queda igual.", dentro = 1),

    Parada(Capitulo.ANALIZAR, TIENES, listOf("analizar"), "Analizar", "Las cuentas que se miran de vez en cuando. Aquí están también las ventas por año y los traspasos entre fondos.", dentro = 2),
    Parada(Capitulo.ANALIZAR, TIENES, listOf("reparto"), "Tu reparto", "Di cuánto quieres en cada inversión y te dice dónde meter el próximo dinero.", dentro = 2) { ensenar(HojaPatrimonio.Objetivo) },
    Parada(Capitulo.ANALIZAR, TIENES, listOf("proyeccion"), "Cómo puede crecer", "Cuánto podrías tener dentro de unos años, según lo que metas y lo que ganen.", dentro = 2) { ensenar(HojaPatrimonio.Proyeccion) },
    Parada(Capitulo.ANALIZAR, TIENES, listOf("comparar"), "Comparar con el mundo", "Qué tendrías si el mismo dinero lo hubieras metido en el índice mundial.", dentro = 2) { ensenar(HojaPatrimonio.Comparar) },
    Parada(Capitulo.ANALIZAR, TIENES, listOf("inflacion"), "La inflación", "Cuánto pierde en un año el dinero que se queda quieto en el banco.", dentro = 2) { ensenar(HojaPatrimonio.Inflacion) },

    Parada(Capitulo.AJUSTES, Pestana.AJUSTES, listOf("aspecto", "avisos"), "Aspecto y avisos", "Claro u oscuro, y a qué hora te avisa antes de cada cobro. Además hay un widget para la pantalla de inicio.", deVerdad = true),
    Parada(Capitulo.AJUSTES, Pestana.AJUSTES, listOf("bloqueo"), "Bloqueo", "Pide tu huella o PIN al abrir la app.", deVerdad = true),
    Parada(Capitulo.AJUSTES, Pestana.AJUSTES, listOf("excel"), "A Excel", "Llévate tus pagos, y tu patrimonio, a una hoja de cálculo.", deVerdad = true),
    Parada(Capitulo.AJUSTES, Pestana.AJUSTES, listOf("copia"), "Copia de seguridad", "Tus datos solo están en este ${APARATO}. Activa la copia para no perderlos. En Ajustes puedes repetir este tour.", deVerdad = true),
)

/** La que se enseña a medio rellenar: inventada, como todo el ejemplo. */
private fun ejemploDeAlta() = Inicio("Revista", Categoria.OTROS, Aspecto(dibujo = "news", color = COLORES[0]))

/** La primera parada del apartado que sigue al de `paso`, o null si era el último. */
fun siguienteCapitulo(paso: Int): Int? = (paso + 1..PARADAS.lastIndex).firstOrNull { PARADAS[it].capitulo != PARADAS[paso].capitulo }

private val VELO = Color(0xC7000000)
/** Con una pantalla abierta, se oscurece menos: se viene a verla entera. */
private val VELO_TENUE = Color(0x8C000000)

/** El velo con lo señalado a la vista y un globo que sale de ello. Lo de detrás no se puede tocar. */
@Composable
/** `detras`: lo que se está enseñando; al cambiar, «atrás» tiene que volver a ser del tour. `tenue`: hay algo abierto encima. */
fun Tour(paso: Int, detras: Any, tenue: Boolean, hitos: Hitos, alIr: (Int) -> Unit, alAcabar: () -> Unit, alRestaurar: () -> Unit) {
    val color = LocalPaleta.current; val parada = PARADAS[paso]; val densidad = LocalDensity.current; val foco = LocalFocusManager.current
    LaunchedEffect(paso) { foco.clearFocus(); hitos.buscado = parada.senala }
    // lo que llega tarde (al abrir el patrimonio) también se trae a la vista
    LaunchedEffect(paso, detras) { delay(400); hitos.buscado = parada.senala }
    // las hojas suben y las fichas crecen sin volver a colocarse: mientras tanto se va midiendo
    LaunchedEffect(paso, detras) {
        val inicio = withFrameNanos { it }
        while (withFrameNanos { it } - inicio < 1_500_000_000L) hitos.medir(parada.senala)
    }
    // tras lo que haya compuesto la app al cambiar de pestaña, para que «atrás» sea del tour
    key(paso, detras) { AlVolver { if (paso > 0) alIr(paso - 1) else alAcabar() } }

    val margen = with(densidad) { 6.dp.toPx() }
    val donde = parada.senala.mapNotNull { hitos.sitios[it]?.takeIf { s -> s.width > 0f && s.height > 0f } }.takeIf { it.isNotEmpty() }?.reduce { a, b -> Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)) }?.inflate(margen)
    // la pestaña en la que se está, también iluminada: así se aprende dónde queda
    val pestana = hitos.sitios["pestana-${parada.pestana.name}"]?.takeIf { paso > 0 && !tenue && "mas" !in parada.senala }
    // si algo no llegara a aparecer, el globo sale igual
    var rendido by remember(paso) { mutableStateOf(false) }
    LaunchedEffect(paso) { delay(700); rendido = true }
    val listo = parada.senala.isEmpty() || donde != null || rendido

    val ultimo = remember { arrayOf(Rect.Zero) }
    val hueco = donde ?: ultimo[0].center.let { Rect(it.x, it.y, it.x, it.y) }
    SideEffect { if (donde != null) ultimo[0] = donde }
    val movido by animateValueAsState(hueco, Rect.VectorConverter, tween(280), label = "hueco")
    val salida = remember { Animatable(0f) }
    LaunchedEffect(paso, listo) { salida.snapTo(0f); if (listo) salida.animateTo(1f, tween(260)) }

    // acabado el tour, ya no hay globo al que dejar sitio
    DisposableEffect(hitos) { onDispose { hitos.globo = 0 } }

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
            val redondo = CornerRadius(16.dp.toPx())
            val velo = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                if (parada.senala.isNotEmpty() && movido.width > 0f) addRoundRect(RoundRect(movido, redondo))
                pestana?.let { addRoundRect(RoundRect(it, redondo)) }
            }
            drawPath(velo, if (tenue) VELO_TENUE else VELO)
            if (parada.senala.isNotEmpty() && movido.width > 0f) drawRoundRect(Color.White, movido.topLeft, movido.size, redondo, Stroke(2.dp.toPx()))
        }

        // el pico del globo: hacia dónde y en qué punto de su ancho
        var pico by remember { mutableStateOf(0f to 0f) }
        val arriba = WindowInsets.safeDrawing.getTop(densidad); val abajo = WindowInsets.safeDrawing.getBottom(densidad)
        Layout({
            Box(
                Modifier.graphicsLayer {
                    val t = salida.value; alpha = t; scaleX = .85f + .15f * t; scaleY = .85f + .15f * t
                    transformOrigin = TransformOrigin(if (size.width > 0 && pico.first != 0f) pico.second / size.width else .5f, when { pico.first < 0 -> 0f; pico.first > 0 -> 1f; else -> .5f })
                }.drawBehind {
                    val (hacia, x) = pico
                    if (hacia != 0f) {
                        val base = if (hacia < 0) 1f else size.height - 1f; val punta = if (hacia < 0) -9.dp.toPx() else size.height + 9.dp.toPx()
                        drawPath(Path().apply { moveTo(x - 11.dp.toPx(), base); lineTo(x, punta); lineTo(x + 11.dp.toPx(), base); close() }, color.tarjeta)
                    }
                },
            ) { Globo(paso, parada, alIr, alAcabar, alRestaurar) }
        }, Modifier.fillMaxSize()) { medibles, limites ->
            val lado = 16.dp.roundToPx(); val junto = 14.dp.roundToPx(); val techo = arriba + lado; val suelo = limites.maxHeight - abajo - lado
            val ancho = minOf(limites.maxWidth - 2 * lado, 420.dp.roundToPx())
            val globo = medibles.first().measure(Constraints(minWidth = ancho, maxWidth = ancho, maxHeight = (suelo - techo).coerceAtLeast(0)))
            hitos.globo = globo.height + junto + lado + margen.toInt()
            val x = (limites.maxWidth - globo.width) / 2
            val t = donde; var hacia = 0f
            val y = when {
                t == null -> (techo + suelo - globo.height) / 2
                t.bottom + junto + globo.height <= suelo -> { hacia = -1f; t.bottom.toInt() + junto }
                t.top - junto - globo.height >= techo -> { hacia = 1f; t.top.toInt() - junto - globo.height }
                // no cabe ni encima ni debajo: al fondo, pisando lo señalado
                else -> suelo - globo.height
            }
            val esquina = 34.dp.toPx()
            pico = hacia to if (t == null) 0f else (t.center.x - x).coerceIn(esquina, (globo.width - esquina).coerceAtLeast(esquina))
            layout(limites.maxWidth, limites.maxHeight) { globo.place(x, y) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Globo(paso: Int, parada: Parada, alIr: (Int) -> Unit, alAcabar: () -> Unit, alRestaurar: () -> Unit) {
    val color = LocalPaleta.current; val forma = RoundedCornerShape(20.dp); val ultimo = paso == PARADAS.lastIndex
    Column(
        Modifier.fillMaxWidth().clip(forma).background(color.tarjeta).border(1.dp, color.borde, forma).pointerInput(Unit) { detectTapGestures { } }
            .semantics { paneTitle = "Tour por la app" }.verticalScroll(rememberScrollState()).padding(20.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        parada.capitulo?.let { c ->
            val suyas = PARADAS.indices.filter { PARADAS[it].capitulo == c }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Suave("${c.nombre} · ${suyas.indexOf(paso) + 1} de ${suyas.size}", tamano = 14.sp, cifras = true) }
                if (!ultimo) Salir("Salir", Modifier, alAcabar)
            }
        }
        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(8.dp)) {
            Texto(parada.titulo, Modifier.semantics { heading() }, 22.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
            Texto(parada.texto, tamano = 16.sp)
        }
        if (paso == 0) {
            Principal("Empezar", Modifier.fillMaxWidth().padding(top = 8.dp)) { alIr(1) }
            Suave("O ve directo a:", Modifier.padding(top = 4.dp), 14.sp)
            FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                for (c in Capitulo.entries) Boton(c.nombre) { alIr(PARADAS.indexOfFirst { it.capitulo == c }) }
            }
            Boton("Ya tengo una copia de seguridad", Modifier.fillMaxWidth().padding(top = 4.dp), alTocar = alRestaurar)
            Salir("Ahora no", Modifier.align(Alignment.CenterHorizontally), alAcabar)
        } else Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { siguienteCapitulo(paso)?.let { s -> Salir("Saltar apartado", Modifier) { alIr(s) } } }
            Principal(if (ultimo) "Terminar" else "Siguiente") { if (ultimo) alAcabar() else alIr(paso + 1) }
        }
    }
}

@Composable
private fun Salir(texto: String, modifier: Modifier, alTocar: () -> Unit) =
    Box(modifier.tocable(alTocar = alTocar).heightIn(min = 48.dp).widthIn(min = 48.dp).padding(horizontal = 8.dp), Alignment.Center) { Suave(texto, tamano = 16.sp) }
