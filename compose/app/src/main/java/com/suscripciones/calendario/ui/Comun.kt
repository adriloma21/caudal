package com.suscripciones.calendario.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Las piezas con las que se escriben las pantallas de `comun`, que son las mismas en el móvil y en la web.
 * La web tiene este mismo archivo, con las mismas firmas y su propio aspecto.
 */

/** Una explicación; null, ninguna. `vivo`: el lector de pantalla la dice en cuanto cambia. */
@Composable
fun Pista(texto: String?, vivo: Boolean = false) { if (texto != null) Suave(texto, if (vivo) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier, 14.sp) }
/** Lo primero que se lee en una hoja. */
@Composable
fun Parrafo(texto: String, vivo: Boolean = false) = Suave(texto, if (vivo) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier, 16.sp)
@Composable
fun Subtitulo(texto: String) = Texto(texto, Modifier.padding(top = 12.dp).semantics { heading() }, peso = 700)
/** Un dato y lo que lo explica, leídos juntos. */
@Composable
fun Doble(texto: String, detalle: String, vivo: Boolean = false, mal: Boolean = false) = LocalPaleta.current.let { color ->
    Column(Modifier.semantics(mergeDescendants = true) { if (vivo) liveRegion = LiveRegionMode.Polite }) { Texto(texto, peso = 500); Texto(detalle, tamano = 13.sp, color = if (mal) color.mal else color.textoSuave) }
}
/** Un nombre pequeño y, debajo, lo que importa. */
@Composable
fun Grupo(nombre: String, texto: String) = Column(Modifier.semantics(mergeDescendants = true) { }) { Suave(nombre, tamano = 14.sp); SelectionContainer { Texto(texto, peso = 500) } }

@Composable
fun Botones(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) = FlowRow(modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) { contenido() }
/** El que más se espera de los que hay a la vista. */
@Composable
fun BotonFuerte(texto: String, puede: Boolean = true, alTocar: () -> Unit) = Boton(texto, puede = puede, alTocar = alTocar)

/** Una de las dos cosas entre las que hay que elegir. */
@Composable
fun Eleccion(titulo: String, detalle: String, puede: Boolean, alTocar: () -> Unit) = LocalPaleta.current.let { color ->
    Column(
        Modifier.fillMaxWidth().alpha(if (puede) 1f else .5f).tocable(puede = puede, alTocar = alTocar).clip(CONTROL).background(color.tarjeta)
            .border(1.dp, color.borde, CONTROL).heightIn(min = 64.dp).padding(16.dp, 12.dp),
        Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) { Texto(titulo, peso = 500); Suave(detalle) }
}
/** Una línea de una lista que lleva a otra parte. */
@Composable
fun Fila(titulo: String, detalle: String, puede: Boolean, alTocar: () -> Unit) {
    Row(Modifier.fillMaxWidth().tocable(puede = puede, alTocar = alTocar).heightIn(min = 64.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Texto(titulo, peso = 500); Suave(detalle) }
        Icono("seguir", LocalPaleta.current.textoSuave)
    }
    Raya()
}
/** Una línea de Ajustes: qué es y cómo está. `clave`: por la que la señala el tour. `mal`: hay algo que arreglar. */
@Composable
fun LineaDeAjustes(titulo: String, clave: String? = null, estado: String = "", mal: Boolean = false, alTocar: () -> Unit) {
    val color = LocalPaleta.current
    // con la letra del móvil muy grande no caben uno al lado del otro
    val debajo = LocalDensity.current.fontScale > 1.3f
    val como = @Composable { if (estado.isNotEmpty()) Texto(estado, tamano = 15.sp, color = if (mal) color.mal else color.textoSuave, peso = if (mal) 600 else 400, cifras = true) }
    Row((if (clave == null) Modifier else Modifier.hito(clave)).fillMaxWidth().tocable(alTocar = alTocar).heightIn(min = 52.dp).padding(vertical = 6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Texto(titulo, peso = 500, alto = 1.3f); if (debajo) como() }
        if (!debajo) como()
        Icono("seguir", color.textoSuave, lado = 18.dp)
    }
}
@Composable
fun GrupoDeAjustes(titulo: String?, lineas: @Composable () -> Unit) = Column { if (titulo != null) Titulo(titulo, Modifier.padding(bottom = 4.dp)); lineas() }
/** Las líneas de una lista, seguidas. */
@Composable
fun Filas(contenido: @Composable () -> Unit) = Column { contenido() }

/** Pregunta en el sitio antes de algo que no se puede deshacer. */
@Composable
fun Confirmar(texto: String, si: String, no: String = "Conservar", puede: Boolean = true, alNo: () -> Unit, alSi: () -> Unit) {
    val color = LocalPaleta.current; val aLaVista = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) { aLaVista.bringIntoView() }
    Column(
        Modifier.bringIntoViewRequester(aLaVista).fillMaxWidth().clip(CONTROL).background(lerp(color.tarjeta, color.mal, .1f)).padding(16.dp).semantics { liveRegion = LiveRegionMode.Assertive },
        Arrangement.spacedBy(12.dp),
    ) {
        Texto(texto)
        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End), Arrangement.spacedBy(8.dp)) {
            Boton(no, puede = puede, alTocar = alNo)
            Boton(si, fondo = color.mal, tinta = color.tarjeta, puede = puede, alTocar = alSi)
        }
    }
}
/** Algo importante que se dice antes de seguir. */
@Composable
fun Ojo(titulo: String, texto: String) = LocalPaleta.current.let { color ->
    Row(Modifier.fillMaxWidth().clip(CONTROL).background(lerp(color.tarjeta, color.mal, .1f)).padding(16.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(12.dp)) {
        Icono("llave", color.texto, Modifier.padding(top = 2.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) { Texto(titulo, peso = 700); Texto(texto, tamano = 15.sp) }
    }
}

/** Campos y el botón que los manda. Si algo falla, se va al primer fallo. */
@Composable
fun Formulario(boton: String, puede: Boolean = true, alMandar: () -> Unit, campos: @Composable () -> Unit) {
    val fallos = remember { mutableListOf<Fallado>() }; var intentos by remember { mutableIntStateOf(0) }
    // los fallos se pintan en el fotograma siguiente
    LaunchedEffect(intentos) { if (intentos > 0) { repeat(2) { withFrameNanos { } }; fallos.minByOrNull { it.alto }?.aLaVista?.bringIntoView() } }
    CompositionLocalProvider(LocalFallos provides fallos, campos)
    Principal(boton, puede = puede) { intentos++; alMandar() }
}
/** Lo escrito en un campo secreto. Con `remember` y no `rememberSaveable`: Android lo guardaría fuera de la app. */
typealias Escrito = TextFieldState
val Escrito.texto get() = text.toString()
fun Escrito.vaciar() = clearText()
/** Donde se escribe una contraseña: no se ve, no se copia y el teclado no la aprende. `alAcabar`: null si detrás hay otro campo. */
@Composable
fun Secreto(nombre: String, escrito: Escrito, ver: Boolean, mal: Boolean, nueva: Boolean, alAcabar: (() -> Unit)?) = Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val color = LocalPaleta.current
    Suave(nombre, Modifier.clearAndSetSemantics { }, 14.sp)
    BasicSecureTextField(
        escrito, Modifier.fillMaxWidth().semantics { contentDescription = nombre }, textStyle = estiloDe(17.sp),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = if (alAcabar == null) ImeAction.Next else ImeAction.Done),
        onKeyboardAction = { seguir -> if (alAcabar == null) seguir() else alAcabar() },
        cursorBrush = SolidColor(color.texto), textObfuscationMode = if (ver) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        decorator = { interior ->
            val borde = if (mal) Modifier.border(2.dp, color.mal, CONTROL) else Modifier
            Box(Modifier.clip(CONTROL).background(color.superficie).then(borde).heightIn(min = 54.dp).padding(16.dp, 14.dp), Alignment.CenterStart) { interior() }
        },
    )
}
