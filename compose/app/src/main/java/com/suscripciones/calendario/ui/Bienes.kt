package com.suscripciones.calendario.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.comun.Emblema
import com.suscripciones.calendario.comun.Teclado
import com.suscripciones.calendario.comun.TipoCasilla
import com.suscripciones.calendario.pantallas.patrimonio.TAPADO
import com.suscripciones.calendario.pantallas.patrimonio.anoBajo
import com.suscripciones.calendario.pantallas.patrimonio.dentroDe
import com.suscripciones.calendario.pantallas.patrimonio.euros
import com.suscripciones.calendario.pantallas.patrimonio.momentoDe
import com.suscripciones.calendario.pantallas.patrimonio.sentido
import com.suscripciones.calendario.pantallas.patrimonio.textoVariacion
import com.suscripciones.calendario.pantallas.patrimonio.variacionLeida
import com.suscripciones.calendario.patrimonio.Futuro
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.CampoTexto
import com.suscripciones.calendario.ui.DECIMAL
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.hito
import java.time.LocalDate
import kotlin.math.roundToInt

/*
 * Las piezas de Patrimonio. La web tiene este mismo archivo, con las mismas firmas y su propio aspecto.
 */

/** Con la letra del móvil grande, lo que iba al lado va debajo. */
@Composable
fun letraGrande() = LocalDensity.current.fontScale > 1.3f

/* ── logos ── */

private val leidos = HashMap<String, Path>()
private fun dibujoDe(trazo: String) = leidos.getOrPut(trazo) { PathParser().parsePathString(trazo).toPath() }

/** El de la marca; si no se distingue del fondo, como el negro en el tema oscuro, el del texto. */
fun Paleta.fondoDe(e: Emblema): Color = when (e) {
    is Emblema.Accion -> texto
    is Emblema.Logo -> e.color?.let { Color(it) }?.takeIf { contraste(it, fondo) >= 1.3f } ?: texto
}
fun Paleta.tintaDe(e: Emblema): Color = when (e) {
    is Emblema.Accion -> fondo
    is Emblema.Logo -> if (e.blanca) Color.White else tintaSobre(fondoDe(e))
}

/** El logo o, si no se conoce, la sigla, del tamaño que quepa: hace de dibujo, así que no crece con la letra del móvil ni se lee en voz alta. */
@Composable
fun Sello(e: Emblema, lado: Dp, modifier: Modifier = Modifier, tinta: Color = LocalPaleta.current.tintaDe(e)) = Box(modifier.size(lado).clearAndSetSemantics { }, Alignment.Center) {
    when (e) {
        is Emblema.Accion -> Icono(e.icono, tinta, lado = lado * .6f)
        is Emblema.Logo -> if (e.trazo != null) Box(Modifier.fillMaxSize().drawBehind {
            val dibujo = dibujoDe(e.trazo); val b = dibujo.getBounds(); val escala = size.width * e.ocupa / maxOf(b.width, b.height)
            withTransform({ translate(center.x, center.y); scale(escala, escala, Offset.Zero); translate(-b.center.x, -b.center.y) }) { drawPath(dibujo, tinta) }
        }) else {
            val letra = lado * when (e.sigla.length) { 1 -> .8f; 2 -> .55f; 3 -> .4f; 4 -> .31f; else -> .25f }
            BasicText(e.sigla, Modifier.wrapContentSize(unbounded = true), TextStyle(tinta, with(LocalDensity.current) { letra.toSp() }, FontWeight(700), fontFamily = Ancha, lineHeight = 1.em), softWrap = false, maxLines = 1)
        }
    }
}
@Composable
fun Insignia(e: Emblema, salida: Salida? = null) =
    Box((salida?.hueco ?: Modifier).size(44.dp).clip(ESQUINA_ICONO).background(LocalPaleta.current.fondoDe(e)), Alignment.Center) { Sello(e, 37.dp, salida?.parte?.invoke("logo") ?: Modifier) }

/* ── huecos ── */

/** Campos seguidos. */
@Composable
fun Campos(contenido: @Composable () -> Unit) = Column { contenido() }
/** Dos campos que en ancho van uno al lado del otro. */
@Composable
fun Pareja(contenido: @Composable () -> Unit) = Column(Modifier.padding(top = 8.dp)) { contenido() }
@Composable
fun Bloque(contenido: @Composable () -> Unit) = Column { contenido() }
@Composable
fun Seccion(titulo: String, valor: String? = null, contenido: @Composable () -> Unit) = Column {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(12.dp)) {
        Titulo(titulo, Modifier.weight(1f).alignByBaseline())
        if (valor != null) Texto(valor, Modifier.alignByBaseline(), 18.sp, peso = 700, cifras = true)
    }
    contenido()
}
/** Para elegir entre muchos. */
@Composable
fun Rejilla(contenido: @Composable () -> Unit) = Column { contenido() }
/** Lo que el tour señala. */
@Composable
fun Hito(clave: String, contenido: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().hito(clave), Arrangement.spacedBy(24.dp)) { contenido() }
@Composable
fun Tocable(etiqueta: String, alTocar: () -> Unit, contenido: @Composable () -> Unit) =
    Column(Modifier.fillMaxWidth().tocable(etiqueta, alTocar = alTocar).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(8.dp)) { contenido() }

/** El corrector cambiaría las siglas y el ISIN. */
private val SIN_CORREGIR = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false)
/** Lo que se busca, fijo arriba, y lo encontrado. Ocupa siempre lo mismo: la hoja no sube y baja según lo que haya. */
@Composable
fun ConBuscador(texto: String, ejemplo: String, alEscribir: (String) -> Unit, contenido: @Composable () -> Unit) = Column(Modifier.fillMaxHeight()) {
    val color = LocalPaleta.current
    Row(Modifier.fillMaxWidth().clip(CONTROL).background(color.superficie).heightIn(min = 54.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Icono("buscar", color.textoSuave, lado = 19.dp); Escribir(texto, ejemplo, Modifier.weight(1f).padding(vertical = 12.dp), ejemplo, teclado = SIN_CORREGIR, maximo = 80, alCambiar = alEscribir)
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 24.dp)) { contenido() }
}

/* ── textos ── */

/** Una explicación de lo que tiene encima. */
@Composable
fun Nota(texto: String?, vivo: Boolean = false) { if (texto != null) Box(Modifier.padding(top = 8.dp)) { Pista(texto, vivo) } }
@Composable
fun Normal(texto: String) = Texto(texto, tamano = 15.sp, cifras = true)
@Composable
fun Fuerte(texto: String, vivo: Boolean = false, mal: Boolean = false) = LocalPaleta.current.let { color ->
    Texto(texto, Modifier.padding(top = if (vivo) 12.dp else 0.dp).semantics { if (vivo) liveRegion = LiveRegionMode.Polite }, color = if (mal) color.mal else color.texto, peso = 600, cifras = true)
}
/** Un texto y, si lo hay, el botón que hace algo con él. */
@Composable
fun ConBoton(texto: String, boton: String?, alTocar: () -> Unit) = Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Suave(texto, Modifier.weight(1f), 14.sp, cifras = true)
    if (boton != null) Boton(boton, alTocar = alTocar)
}

/* ── cifras ── */

/** Una cifra que se encoge hasta caber en su línea. Con la letra del móvil grande, la más pequeña también tiene que caber. */
@Composable
fun CifraGrande(texto: String, tamano: TextUnit, color: Color = LocalPaleta.current.texto, modifier: Modifier = Modifier.fillMaxWidth(), medida: Medida? = null) = BasicText(
    texto, modifier, estiloDe(tamano, color, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.04f), medida?.alMedir,
    maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased((16 / LocalDensity.current.fontScale.coerceAtLeast(1f)).sp, tamano, 1.sp),
)
/** La cifra grande que contesta a lo que se ha venido a preguntar. */
@Composable
fun Respuesta(cifra: String, debajo: String, mal: Boolean = false, encima: String? = null) = Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(4.dp)) {
    if (encima != null) Suave(encima, tamano = 15.sp)
    CifraGrande(cifra, 48.sp, LocalPaleta.current.let { if (mal) it.mal else it.texto })
    Suave(debajo, tamano = if (encima == null) 16.sp else 14.sp)
}
/** Lo que se gana o se pierde, con su flecha y su signo: el color solo no basta. `tinta`: sobre un color vivo, todo va con ella. */
@Composable
fun Variacion(centimos: Long?, parte: Double?, tapado: Boolean, cuando: String = "", modifier: Modifier = Modifier, tamano: TextUnit = 14.sp, peso: Int = 600, tinta: Color? = null) {
    val color = LocalPaleta.current; val s = sentido(centimos, parte); val tono = tinta ?: if (s < 0) color.mal else color.texto
    val leida = AnnotatedString("${variacionLeida(centimos, parte, tapado)} $cuando".trim())
    Row(modifier.clearAndSetSemantics { text = leida }, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        if (s != 0) Icono(if (s > 0) "sube" else "cae", tono, lado = with(LocalDensity.current) { tamano.toDp() }, grosor = 2.5f)
        Texto("${textoVariacion(centimos, parte, tapado)} $cuando".trim(), Modifier.weight(1f, false), tamano, tono, peso, cifras = true, alto = 1.3f)
    }
}
/** Un nombre y su valor en una línea o, si no caben, en dos. */
@Composable
fun Dato(nombre: String, valor: String, detalle: String? = null) = Column {
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) { }, Arrangement.SpaceBetween) {
        Column(Modifier.padding(end = 16.dp)) { Suave(nombre, tamano = 15.sp); if (detalle != null) Suave(detalle) }
        Texto(valor, tamano = 15.sp, peso = 600, cifras = true)
    }
    Raya()
}
/** Lo que va en el sitio de un importe oculto. */
@Composable
fun Puntos() = Texto(TAPADO, Modifier.clearAndSetSemantics { contentDescription = "Importe oculto" }, peso = 600)
@Composable
fun ImporteOculto(debajo: String) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
    Texto(TAPADO, Modifier.clearAndSetSemantics { contentDescription = "Importe oculto" }, 44.sp, peso = 700, familia = Ancha, alto = 1.1f)
    Suave(debajo, tamano = 16.sp)
}

/* ── lo que se escribe ── */

/** La cantidad que se viene a escribir, en grande. */
@Composable
fun Importe(valor: String, etiqueta: String, debajo: String?, fallo: String?, alEscribir: (String) -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
    ImporteGrande(valor, etiqueta, fallo != null, alEscribir) { Signo("€") }
    if (debajo != null) Suave(debajo, tamano = 16.sp)
    Fallo(fallo)
}
@Composable
fun Campo(nombre: String, valor: String, ejemplo: String = "", fallo: String? = null, maximo: Int = 40, teclado: Teclado = Teclado.FRASE, alEscribir: (String) -> Unit) = Column {
    CampoTexto(nombre, valor, ejemplo = ejemplo, teclado = when (teclado) { Teclado.FRASE -> FRASE; Teclado.DECIMAL -> DECIMAL; Teclado.CORREO -> CORREO; Teclado.ENLACE -> ENLACE }, maximo = maximo, alCambiar = alEscribir)
    Fallo(fallo)
}
/** Donde se escribe un número al lado de algo. `ultima`: detrás no hay otra. */
@Composable
fun Casilla(valor: String, etiqueta: String, ejemplo: String, unidad: String, tipo: TipoCasilla, mal: Boolean = false, ultima: Boolean = false, alEscribir: (String) -> Unit) {
    val color = LocalPaleta.current; val foco = remember { FocusRequester() }; val seguir = if (ultima) ImeAction.Done else ImeAction.Next
    val estilo = estiloDe(if (tipo == TipoCasilla.PORCENTAJE) 18.sp else 16.sp, if (mal) color.mal else color.texto, if (tipo == TipoCasilla.PORCENTAJE) 600 else 400, alinear = TextAlign.End, cifras = true)
    Row(Modifier.llevaA(foco).clip(CONTROL).background(color.superficie).heightIn(min = 48.dp).padding(horizontal = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        val suyo = Modifier.focusRequester(foco).padding(vertical = 12.dp)
        when (tipo) {
            TipoCasilla.IMPORTE -> Escribir(valor, etiqueta, suyo.width(if (letraGrande()) 180.dp else 108.dp), ejemplo, estilo, KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = seguir), 16, marcarTodo = true, alCambiar = alEscribir)
            TipoCasilla.PORCENTAJE -> Escribir(valor, etiqueta, suyo.width(anchoDe("100", estilo)), ejemplo, estilo, KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = seguir), 3, marcarTodo = true, vale = Char::isDigit, alCambiar = alEscribir)
        }
        Suave(unidad, tamano = 16.sp)
    }
}

/* ── filas ── */

/** Un título y las líneas que lo explican. */
@Composable
private fun Letras(titulo: String, detalles: List<String>, modifier: Modifier = Modifier, mas: @Composable () -> Unit = {}) = Column(modifier) {
    Texto(titulo, peso = 600, lineas = 6, cifras = true, alto = 1.3f)
    for (d in detalles) Suave(d, tamano = 14.sp, cifras = true)
    mas()
}
/** Una línea que lleva a otro sitio: con `valor`, lo que vale; sin él, una flecha. */
@Composable
fun Renglon(emblema: Emblema, titulo: String, detalles: List<String> = emptyList(), valor: String? = null, alTocar: () -> Unit) {
    val grande = letraGrande(); val cuanto = @Composable { if (valor != null) Texto(valor, peso = 600, cifras = true, alto = 1.3f) }
    Row(Modifier.fillMaxWidth().tocable(alTocar = alTocar).heightIn(min = 64.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Insignia(emblema)
        Letras(titulo, detalles, Modifier.weight(1f)) { if (grande) cuanto() }
        if (valor == null) Icono("seguir", LocalPaleta.current.textoSuave) else if (!grande) cuanto()
    }
}
@Composable
fun Ir(icono: String, titulo: String, detalle: String, alTocar: () -> Unit) = Renglon(Emblema.Accion(icono), titulo, listOf(detalle), alTocar = alTocar)
/** Algo y, a su lado, donde se escribe lo suyo. */
@Composable
fun Dentro(emblema: Emblema?, titulo: String, detalles: List<String>, debajo: @Composable () -> Unit, contenido: @Composable () -> Unit) = Column {
    val abajo = letraGrande() && emblema != null
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        if (emblema != null) Insignia(emblema)
        Letras(titulo, detalles, Modifier.weight(1f)) { if (abajo) contenido() }
        if (!abajo) contenido()
    }
    debajo()
    Raya()
}
/** Algo apuntado: se toca para corregirlo. `cual`: cómo se dice en voz alta. `aviso`: lo que hay que revisar. */
@Composable
fun Apunte(titulo: String, detalles: List<String>, cual: String = "", corregir: (() -> Unit)? = null, borrar: (() -> Unit)? = null, aviso: String? = null, extra: @Composable () -> Unit = {}) {
    val color = LocalPaleta.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row((if (corregir == null) Modifier else Modifier.tocable("Corregir", alTocar = corregir)).weight(1f).heightIn(min = 60.dp).padding(vertical = 10.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Letras(titulo, detalles, Modifier.weight(1f)) { if (aviso != null) Texto(aviso, tamano = 14.sp, color = color.mal); extra() }
            if (corregir != null && borrar == null) Icono("seguir", color.textoSuave)
        }
        if (borrar != null) Box(Modifier.tocable(alTocar = borrar).size(48.dp).semantics { contentDescription = "Borrar $cual" }, Alignment.Center) { Icono("borrar", color.textoSuave, lado = 19.dp) }
    }
    Raya()
}

/* ── tarjetas y botones ── */

internal val TARJETA = RoundedCornerShape(20.dp)

/** De qué se trata, con su color. */
@Composable
fun Cartel(emblema: Emblema, nombre: String, detalle: String? = null) = LocalPaleta.current.let { color ->
    val tinta = color.tintaDe(emblema)
    Row(Modifier.fillMaxWidth().clip(TARJETA).background(color.fondoDe(emblema)).padding(20.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Sello(emblema, 42.dp)
        Column(Modifier.weight(1f)) { Texto(nombre, tamano = 20.sp, color = tinta, peso = 700, familia = Ancha, lineas = 5, alto = 1.2f); if (detalle != null) Texto(detalle, tamano = 14.sp, color = tinta) }
    }
}
/** Algo que toca hacer, con sus dos respuestas. */
@Composable
fun Aviso(emblema: Emblema?, titulo: String, detalle: String, si: String, alSi: () -> Unit, no: String, alNo: () -> Unit, nota: String? = null) = LocalPaleta.current.let { color ->
    Column(Modifier.fillMaxWidth().clip(TARJETA).background(color.superficie).padding(14.dp), Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { if (emblema != null) Insignia(emblema); Letras(titulo, listOf(detalle), Modifier.weight(1f)) }
        Botones { Boton(si, fondo = color.marcador, tinta = color.sobreMarcador, alTocar = alSi); Boton(no, fondo = color.tarjeta, alTocar = alNo) }
        if (nota != null) Suave(nota)
    }
}
@Composable
fun Peligro(texto: String, alTocar: () -> Unit) = LocalPaleta.current.let { color ->
    Row(Modifier.fillMaxWidth().tocable(alTocar = alTocar).heightIn(min = 48.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) { Icono("borrar", color.mal, lado = 18.dp); Texto(texto, color = color.mal) }
}
/** El botón que borra algo, con su pregunta. */
@Composable
fun Borrable(texto: String, pregunta: String, si: String = texto, alBorrar: () -> Unit) {
    var seguro by remember { mutableStateOf(false) }
    if (seguro) Confirmar(pregunta, si, alNo = { seguro = false }, alSi = alBorrar) else Peligro(texto) { seguro = true }
}

/* ── barras ── */

@Composable
internal fun Barra(parte: Float, alto: Dp, tono: Color = LocalPaleta.current.marcador, modifier: Modifier = Modifier) =
    Box(modifier.fillMaxWidth(parte.coerceIn(0f, 1f)).widthIn(min = alto).height(alto).clip(RoundedCornerShape(alto / 2)).background(tono))

@Composable
fun BarraDeAvance(nombre: String, parte: Float, tanto: String) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Titulo(nombre, Modifier.padding(end = 12.dp)); Texto(tanto, tamano = 18.sp, peso = 700, cifras = true, alto = 1.3f) }
    Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(LocalPaleta.current.linea).clearAndSetSemantics { }) { if (parte > 0f) Barra(parte, 10.dp) }
}
/** Lo que pesa, como barra, y lo que se quiere, como marca. */
@Composable
fun BarraDeReparto(peso: Double, quiere: Int?) {
    val color = LocalPaleta.current; val tiene = peso.toFloat().coerceIn(0f, 1f)
    Box(Modifier.fillMaxWidth().padding(bottom = 10.dp).height(14.dp).drawBehind {
        val alto = 8.dp.toPx(); val arriba = (size.height - alto) / 2; val redondo = CornerRadius(alto / 2); val marca = 3.dp.toPx()
        drawRoundRect(color.superficie, Offset(0f, arriba), Size(size.width, alto), redondo)
        if (tiene > 0) drawRoundRect(color.marcador, Offset(0f, arriba), Size(maxOf(size.width * tiene, alto), alto), redondo)
        if (quiere != null) drawRect(color.texto, Offset((size.width * quiere / 100f - marca / 2).coerceIn(0f, size.width - marca), 0f), Size(marca, size.height))
    })
}
/** Un lado de una comparación, con una barra según lo que vale. */
@Composable
fun BarraComparada(nombre: String, valor: String, rentabilidad: Double, ancho: Float, principal: Boolean) = Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, Arrangement.spacedBy(5.dp)) {
    Suave(nombre, tamano = 15.sp)
    Texto(valor, tamano = 24.sp, peso = 700, familia = Ancha, cifras = true, alto = 1.2f)
    Variacion(null, rentabilidad, false, "sobre lo metido")
    Barra(ancho, 12.dp, LocalPaleta.current.let { if (principal) it.marcador else it.textoSuave })
}

/** El año que se mira y las flechas para cambiarlo. */
@Composable
fun PasarAno(ano: Int, anos: IntRange, alCambiar: (Int) -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    val color = LocalPaleta.current
    Texto("$ano", Modifier.weight(1f).semantics { heading() }, 22.sp, peso = 700, familia = Ancha, cifras = true, alto = 1.2f)
    for ((icono, nombre, otro) in listOf(Triple("volver", "Año anterior", ano - 1), Triple("seguir", "Año siguiente", ano + 1))) {
        val puede = otro in anos
        Box(Modifier.alpha(if (puede) 1f else .35f).tocable(puede = puede) { alCambiar(otro) }.size(48.dp).clip(CONTROL).background(color.superficie).semantics { contentDescription = nombre }, Alignment.Center) { Icono(icono, color.texto) }
    }
}

/* ── una gráfica ── */

/** Año a año: lo que habría y, a trazos, lo que se habría puesto. Empieza en cero, para que se vea cuánto es cada cosa. */
@Composable
fun CurvaDeFuturo(anos: List<Futuro>, hoy: LocalDate, tapado: Boolean) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
    val color = LocalPaleta.current; val fin = anos.last()
    // el año que se está mirando con el dedo; sin él, se dice el último
    var elegido by remember(anos) { mutableStateOf<Int?>(null) }; val visto = elegido?.let(anos::getOrNull) ?: fin
    val leida = "Gráfica de cómo crecería ${dentroDe(fin.anos)}" + if (tapado) "" else ": de ${euros(anos.first().total)} hoy a ${euros(fin.total)}, de los que habrías puesto ${euros(fin.puesto)}"
    // va encima de la gráfica, para que el dedo no lo tape
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
        Suave(momentoDe(visto.anos, hoy), tamano = 14.sp)
        Texto("Tendrías ${euros(visto.total, tapado)}", tamano = 18.sp, peso = 700, cifras = true, alto = 1.3f)
        Texto("Habrías puesto ${euros(visto.puesto, tapado)}", tamano = 15.sp, peso = 600, cifras = true)
    }
    Box(Modifier.fillMaxWidth().height(180.dp).semantics {
        // para quien no ve la gráfica es un control que se sube y se baja, y dice cada año
        contentDescription = leida
        stateDescription = momentoDe(visto.anos, hoy) + if (tapado) "" else ": tendrías ${euros(visto.total)}, habrías puesto ${euros(visto.puesto)}"
        progressBarRangeInfo = ProgressBarRangeInfo(visto.anos.toFloat(), 0f..fin.anos.toFloat())
        setProgress { a ->
            val i = a.roundToInt(); val ahora = elegido ?: fin.anos
            // con pocos años, el paso del lector es menor que uno: que avance al menos uno
            elegido = (if (i != ahora) i else if (a > ahora) i + 1 else if (a < ahora) i - 1 else i).coerceIn(0, anos.lastIndex); true
        }
    }.pointerInput(anos) {
        // deslizando, como en las otras gráficas
        detectHorizontalDragGestures({ elegido = anoEn(it.x, anos.lastIndex) }, { elegido = null }, { elegido = null }) { toque, _ -> toque.consume(); elegido = anoEn(toque.position.x, anos.lastIndex) }
    }.pointerInput(anos) {
        // dejando el dedo (o el botón del ratón) quieto; a partir de ahí la pantalla no se desplaza hasta soltar
        detectDragGesturesAfterLongPress({ elegido = anoEn(it.x, anos.lastIndex) }, { elegido = null }, { elegido = null }) { toque, _ -> toque.consume(); elegido = anoEn(toque.position.x, anos.lastIndex) }
    }.drawBehind {
        val tope = maxOf(fin.total, fin.puesto, 1L).toDouble(); val lado = LADO.toPx()
        fun punto(i: Int, centimos: Long) = Offset(lado + (size.width - 2 * lado) * i / anos.lastIndex, (size.height - lado) - (size.height - 2 * lado) * (centimos / tope).toFloat())
        fun linea(que: (Futuro) -> Long) = Path().apply { anos.forEachIndexed { i, a -> punto(i, que(a)).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        val total = linea { it.total }
        drawPath(Path().apply { addPath(total); lineTo(size.width - lado, size.height); lineTo(lado, size.height); close() }, color.texto.copy(alpha = .08f))
        drawPath(linea { it.puesto }, color.textoSuave, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))))
        drawPath(total, color.texto, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color.linea, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        val i = elegido?.takeIf { it in anos.indices } ?: return@drawBehind
        val arriba = punto(i, anos[i].total); val abajo = punto(i, anos[i].puesto)
        drawLine(color.borde, Offset(arriba.x, 0f), Offset(arriba.x, size.height), 1.5.dp.toPx())
        drawCircle(color.fondo, 6.dp.toPx(), abajo); drawCircle(color.textoSuave, 4.dp.toPx(), abajo)
        drawCircle(color.fondo, 7.dp.toPx(), arriba); drawCircle(color.texto, 5.dp.toPx(), arriba)
    })
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, Arrangement.SpaceBetween) { Suave("Hoy"); Suave("En ${fin.anos} años") }
    FlowRow(Modifier.fillMaxWidth().clearAndSetSemantics { }, Arrangement.spacedBy(16.dp)) { Leyenda("Lo que tendrías", color.texto, false); Leyenda("Lo que habrías puesto", color.textoSuave, true) }
    Suave("Mantén pulsada la gráfica y muévete por ella para ver cada año.", tamano = 14.sp)
}

/** Lo que se deja a cada lado, para que el punto del extremo no se corte. */
private val LADO = 6.dp
private fun PointerInputScope.anoEn(x: Float, ultimo: Int): Int = LADO.toPx().let { lado -> anoBajo((x - lado) / (size.width - 2 * lado), ultimo) }

@Composable
private fun Leyenda(texto: String, tono: Color, trazos: Boolean) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(18.dp, 10.dp).drawBehind { drawLine(tono, Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx(), pathEffect = if (trazos) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) else null) })
    Suave(texto)
}
