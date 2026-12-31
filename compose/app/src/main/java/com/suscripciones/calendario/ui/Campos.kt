package com.suscripciones.calendario.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.diaYMes
import com.suscripciones.calendario.cobros.nombreMes
import com.suscripciones.calendario.cobros.semanasDe
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.DECIMAL
import com.suscripciones.calendario.ui.Escribir
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.anchoDe
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.vivo
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** La app está bloqueada: lo que se abre en su propia ventana quedaría por encima del candado. */
val LocalTapada = compositionLocalOf { false }

val CORREO = KeyboardOptions(KeyboardCapitalization.None, false, KeyboardType.Email)
val ENLACE = KeyboardOptions(KeyboardCapitalization.None, false, KeyboardType.Uri)
val DECIMAL = KeyboardOptions(keyboardType = KeyboardType.Decimal)
val NUMERO = KeyboardOptions(keyboardType = KeyboardType.Number)
val FRASE = KeyboardOptions(KeyboardCapitalization.Sentences)

/** Donde se escribe. `alEntrar`: con el foco se marca todo, para cambiarlo de una vez. */
@Composable
fun Escribir(
    valor: String, etiqueta: String, modifier: Modifier = Modifier, ejemplo: String = "", estilo: TextStyle = estiloDe(), teclado: KeyboardOptions = FRASE, maximo: Int = 40,
    lineas: Int = 1, marcarTodo: Boolean = false, vale: (Char) -> Boolean = { true }, alCambiar: (String) -> Unit,
) {
    var campo by remember { mutableStateOf(TextFieldValue(valor, TextRange(valor.length))) }
    // lo escrito manda; lo de fuera, solo si cambia por otra razón. Entre dos fotogramas pueden llegar varias teclas: `valor` va por detrás
    var fuera by remember { mutableStateOf(valor) }
    if (valor != fuera) { fuera = valor; if (campo.text != valor) campo = TextFieldValue(valor, TextRange(valor.length)) }
    var dentro by remember { mutableStateOf(false) }
    LaunchedEffect(dentro) { if (dentro && marcarTodo) campo = campo.copy(selection = TextRange(0, campo.text.length)) }
    BasicTextField(
        campo, { n -> if ((n.text.length <= maximo || n.text.length < campo.text.length) && n.text.all(vale)) { val otro = n.text != campo.text; campo = n; if (otro) alCambiar(n.text) } },
        modifier.onFocusChanged { dentro = it.isFocused }.semantics { contentDescription = etiqueta },
        textStyle = estilo, keyboardOptions = teclado, singleLine = lineas == 1, minLines = lineas, cursorBrush = SolidColor(LocalPaleta.current.texto),
        decorationBox = { interior ->
            Box(contentAlignment = if (lineas > 1) Alignment.TopStart else if (estilo.textAlign == TextAlign.End) Alignment.CenterEnd else if (estilo.textAlign == TextAlign.Center) Alignment.Center else Alignment.CenterStart, propagateMinConstraints = true) {
                if (valor.isEmpty() && ejemplo.isNotEmpty()) BasicText(ejemplo, style = estilo.copy(color = LocalPaleta.current.textoSuave), maxLines = lineas)
                interior()
            }
        },
    )
}

/** Lo que ocupa un texto, con sitio para el cursor detrás. */
@Composable
fun anchoDe(texto: String, estilo: TextStyle): Dp { val regla = rememberTextMeasurer(); return with(LocalDensity.current) { regla.measure(texto, estilo, maxLines = 1, softWrap = false).size.width.toDp() + 3.dp } }

/** Una línea con su nombre a la izquierda y lo que se escribe o se elige a la derecha. */
@Composable
private fun Linea(nombre: String, modifier: Modifier = Modifier, contenido: @Composable RowScope.() -> Unit) = Row(modifier.fillMaxWidth().heightIn(min = 56.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
    Suave(nombre, tamano = 14.sp); contenido()
}
/** Tocar el nombre también lleva a escribir. */
@Composable
fun Modifier.llevaA(foco: FocusRequester) = pointerInput(foco) { detectTapGestures { foco.requestFocus() } }

@Composable
fun CampoTexto(nombre: String, valor: String, modifier: Modifier = Modifier, ejemplo: String = "", teclado: KeyboardOptions = FRASE, maximo: Int = 40, alCambiar: (String) -> Unit) = Column(modifier) {
    val foco = remember { FocusRequester() }
    Linea(nombre, Modifier.llevaA(foco)) { Box(Modifier.weight(1f), Alignment.CenterEnd) { Escribir(valor, nombre, Modifier.focusRequester(foco).padding(vertical = 16.dp).width(anchoDe(valor.ifEmpty { ejemplo }, estiloDe())), ejemplo, estiloDe(), teclado, maximo, alCambiar = alCambiar) } }
    Raya()
}

/** Un fallo a la vista en un formulario, y a qué altura está. */
class Fallado { val aLaVista = BringIntoViewRequester(); var alto = 0f }
/** Los del formulario en el que se está, para ir al primero al mandarlo. */
val LocalFallos = compositionLocalOf<MutableList<Fallado>?> { null }
@Composable
fun Fallo(texto: String?) {
    if (texto == null) return
    val este = remember { Fallado() }; val todos = LocalFallos.current
    DisposableEffect(todos) { todos?.add(este); onDispose { todos?.remove(este) } }
    Texto(texto, Modifier.bringIntoViewRequester(este.aLaVista).onGloballyPositioned { este.alto = it.positionInWindow().y }.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, 14.sp, LocalPaleta.current.mal)
}

/** Botones redondeados de los que se elige uno. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Opciones(opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val color = LocalPaleta.current
    for ((valor, nombre) in opciones) {
        val si = valor == elegida
        Box(Modifier.tocable(rol = Role.RadioButton) { alElegir(valor) }.semantics { selected = si }.clip(CONTROL).background(if (si) color.marcador else color.superficie).heightIn(min = 46.dp).padding(horizontal = 16.dp), Alignment.Center) {
            Texto(nombre, tamano = 14.sp, color = if (si) color.sobreMarcador else color.texto, peso = 600)
        }
    }
}

/** Debajo de lo que se tocó o, si no cabe, encima. */
private class Pegado(val hueco: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val debajo = anchorBounds.bottom + hueco; val encima = anchorBounds.top - hueco - popupContentSize.height
        val y = if (debajo + popupContentSize.height <= windowSize.height - hueco || encima < hueco) minOf(debajo, windowSize.height - hueco - popupContentSize.height) else encima
        return IntOffset((anchorBounds.right - popupContentSize.width).coerceIn(hueco, maxOf(hueco, windowSize.width - popupContentSize.width - hueco)), maxOf(hueco, y))
    }
}

/** Una lista que se despliega al tocar `visible`. `color` es el de la lista, por si `visible` va sobre un color vivo. */
@Composable
fun <T> Desplegable(etiqueta: String, opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit, modifier: Modifier = Modifier, color: Paleta = LocalPaleta.current, visible: @Composable () -> Unit) {
    var abierto by remember { mutableStateOf(false) }; val densidad = LocalDensity.current
    Box(modifier.tocable("Cambiar", Role.DropdownList) { abierto = true }.semantics { contentDescription = etiqueta; stateDescription = opciones.find { it.first == elegida }?.second ?: "" }) {
        visible()
        if (abierto && !LocalTapada.current) Popup(remember(densidad) { Pegado(with(densidad) { 8.dp.roundToPx() }) }, { abierto = false }, PopupProperties(focusable = true)) { CompositionLocalProvider(LocalPaleta provides color) {
            // empieza por la que está elegida
            val fila = 48.dp; val desplazado = rememberScrollState(with(densidad) { (fila * maxOf(0, opciones.indexOfFirst { it.first == elegida } - 2)).roundToPx() })
            Column(Modifier.dropShadow(CONTROL, Shadow(24.dp, Color.Black.copy(.3f), offset = DpOffset(0.dp, 8.dp))).clip(CONTROL).background(color.tarjeta).border(1.dp, color.borde, CONTROL).widthIn(200.dp, 300.dp).heightIn(max = 336.dp).verticalScroll(desplazado).padding(vertical = 6.dp)) {
                for ((valor, nombre) in opciones) {
                    val si = valor == elegida
                    Row(Modifier.fillMaxWidth().tocable(rol = Role.RadioButton) { abierto = false; alElegir(valor) }.semantics { selected = si }.background(if (si) color.superficie else Color.Transparent).heightIn(min = fila).padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        Texto(nombre, Modifier.weight(1f), peso = if (si) 500 else 400); if (si) Icono("elegido", color.texto, lado = 18.dp)
                    }
                }
            }
        } }
    }
}

@Composable
fun <T> CampoElegir(nombre: String, opciones: List<Pair<T, String>>, elegida: T, modifier: Modifier = Modifier, sinElegir: String = "Elegir", alElegir: (T) -> Unit) = Column(modifier) {
    Desplegable(nombre, opciones, elegida, alElegir, Modifier.fillMaxWidth()) { Linea(nombre) { Elegido(opciones.find { it.first == elegida }?.second ?: sinElegir) } }
    Raya()
}
@Composable
private fun RowScope.Elegido(texto: String) = Row(Modifier.weight(1f).heightIn(min = 54.dp), Arrangement.spacedBy(6.dp, Alignment.End), Alignment.CenterVertically) {
    Texto(texto, Modifier.weight(1f, false), alinear = TextAlign.End); Icono("desplegar", LocalPaleta.current.textoSuave, lado = 16.dp)
}

@Composable
fun CampoDia(nombre: String, dia: LocalDate?, hoy: LocalDate, posibles: ClosedRange<LocalDate>, fallo: String? = null, modifier: Modifier = Modifier, alElegir: (LocalDate) -> Unit) = Column(modifier) {
    var abierto by remember { mutableStateOf(false) }; val texto = dia?.let { "${diaCorto(it)} ${it.year}" } ?: "Elegir"
    Linea(nombre, Modifier.tocable("Cambiar") { abierto = true }.semantics { contentDescription = nombre; stateDescription = texto }) { Elegido(texto) }
    Raya(); Fallo(fallo)
    if (abierto && !LocalTapada.current) Dialog({ abierto = false }, DialogProperties(usePlatformDefaultWidth = false)) { ElegirDia(nombre, dia, hoy, posibles) { abierto = false; alElegir(it) } }
}

/** La hora se elige con el reloj de cada sistema. */
@Composable
fun CampoHora(nombre: String, hora: LocalTime, alElegir: (LocalTime) -> Unit) = Column {
    var abierto by remember { mutableStateOf(false) }; val texto = hora.toString()
    Linea(nombre, Modifier.tocable("Cambiar") { abierto = true }.semantics { contentDescription = nombre; stateDescription = texto }) { Elegido(texto) }
    Raya()
    if (abierto && !LocalTapada.current) RelojDeHora(hora, alElegir) { abierto = false }
}

/** Un calendario pequeño: las flechas dobles van de año en año. */
@Composable
private fun ElegirDia(titulo: String, dia: LocalDate?, hoy: LocalDate, posibles: ClosedRange<LocalDate>, alElegir: (LocalDate) -> Unit) {
    val color = LocalPaleta.current; var mes by remember { mutableStateOf(YearMonth.from(dia ?: hoy)) }
    val primero = YearMonth.from(posibles.start); val ultimo = YearMonth.from(posibles.endInclusive)
    Column(Modifier.padding(16.dp).widthIn(max = 360.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(color.tarjeta).verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(4.dp)) {
        Texto(titulo, Modifier.padding(start = 8.dp, top = 4.dp), 14.sp, color.textoSuave)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            @Composable fun flecha(icono: String, nombre: String, meses: Long) = Box(
                Modifier.tocable { mes = mes.plusMonths(meses).coerceIn(primero, ultimo) }.size(44.dp).semantics { contentDescription = nombre }, Alignment.Center) { Icono(icono, color.texto) }
            flecha("antes", "Año anterior", -12); flecha("volver", "Mes anterior", -1)
            Texto("${nombreMes(mes).replaceFirstChar { it.uppercase() }} ${mes.year}", Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, peso = 500, alinear = TextAlign.Center, lineas = 1)
            flecha("seguir", "Mes siguiente", 1); flecha("despues", "Año siguiente", 12)
        }
        Row { for (d in listOf("L", "M", "X", "J", "V", "S", "D")) Suave(d, Modifier.weight(1f).padding(vertical = 6.dp), 12.sp, TextAlign.Center) }
        val semanas = semanasDe(mes)
        // siempre seis filas: así las flechas no se mueven de un mes a otro
        for (i in 0 until 6) Row(Modifier.heightIn(min = 44.dp)) {
            for (d in semanas.getOrNull(i) ?: emptyList()) Box(Modifier.weight(1f), Alignment.Center) {
                if (YearMonth.from(d) == mes) {
                    val si = d == dia
                    Box(
                        Modifier.tocable { alElegir(d) }.semantics { contentDescription = "${diaYMes(d)} de ${d.year}"; selected = si }.size(42.dp).clip(CONTROL).background(if (si) color.marcador else Color.Transparent)
                            .then(if (d == hoy) Modifier.border(2.dp, color.texto, CONTROL) else Modifier), Alignment.Center,
                    ) { Texto("${d.dayOfMonth}", tamano = 15.sp, color = if (si) color.sobreMarcador else color.texto, peso = if (si) 500 else 400, cifras = true) }
                }
            }
        }
    }
}

/** El importe grande que se escribe, tan ancho como lo escrito, y al lado su moneda. */
@Composable
fun ImporteGrande(valor: String, etiqueta: String, mal: Boolean, alCambiar: (String) -> Unit, moneda: @Composable RowScope.() -> Unit) {
    val color = LocalPaleta.current; val raya = if (mal) color.mal else color.borde
    val cifra = estiloDe(44.sp, color.texto, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.03f); val ancho = anchoDe(valor.ifEmpty { "0,00" }, cifra).coerceIn(20.dp, 230.dp)
    Row(Modifier.drawBehind { drawRect(raya, Offset(0f, size.height - 2.dp.toPx()), Size(size.width, 2.dp.toPx())) }.padding(bottom = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Escribir(valor, etiqueta, Modifier.width(ancho), "0,00", cifra, DECIMAL, 16, alCambiar = alCambiar)
        moneda()
    }
}
/** El símbolo que acompaña al importe. */
@Composable
fun Signo(texto: String) = Texto(texto, tamano = 44.sp, peso = 700, familia = Ancha, alto = 1.1f, juntar = -.03f)
