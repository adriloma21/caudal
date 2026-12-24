package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.AVISOS
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Comparte
import com.suscripciones.calendario.cobros.DIAS_POSIBLES
import com.suscripciones.calendario.cobros.EURO
import com.suscripciones.calendario.cobros.Fallo
import com.suscripciones.calendario.cobros.Formulario
import com.suscripciones.calendario.cobros.Habitual
import com.suscripciones.calendario.cobros.MONEDAS
import com.suscripciones.calendario.cobros.TIPOS
import com.suscripciones.calendario.cobros.Tipo
import com.suscripciones.calendario.cobros.Unidad
import com.suscripciones.calendario.cobros.VistaFormulario
import com.suscripciones.calendario.ui.*
import java.time.LocalDate

private val FRECUENCIAS: List<Pair<Habitual?, String>> = Habitual.entries.map { it to it.nombre.replaceFirstChar(Char::uppercase) } + (null to "Personalizado")
private val COMPARTE = Comparte.entries.map { it to it.nombre }
private val UNIDADES = Unidad.entries.map { it to it.plural }
private val CATEGORIAS = Categoria.entries.map { it to it.nombre }

/** El formulario de una suscripción: nueva, corregida o renovada. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.Rellenar(f: Formulario, v: VistaFormulario, sinCambio: Boolean, hoy: LocalDate, alReintentar: () -> Unit, alGuardar: () -> Unit, alCambiar: (Formulario) -> Unit) {
    val color = LocalPaleta.current; val probado = f.intentos > 0
    fun error(que: Fallo) = v.fallos[que]?.takeIf { probado }
    // al guardar con algo mal, lleva hasta lo primero que haya que corregir
    val sitios = remember { Fallo.entries.associateWith { BringIntoViewRequester() } }
    fun Modifier.sitio(que: Fallo) = bringIntoViewRequester(sitios.getValue(que))
    LaunchedEffect(f.intentos) { if (probado && v.borrador == null) sitios.getValue(v.fallos.keys.minOrNull() ?: Fallo.IMPORTE).bringIntoView() }

    Column(Modifier.fillMaxWidth().sitio(Fallo.IMPORTE).padding(top = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Mosaico(f.aspecto, f.nombre, 68.dp, Modifier.rotate(-3f).dropShadow(ESQUINA_ICONO, Shadow(16.dp, Color.Black.copy(.3f), (-6).dp, DpOffset(0.dp, 8.dp))).border(.5.dp, color.borde, ESQUINA_ICONO))
        val raya = if (error(Fallo.IMPORTE) != null) color.mal else color.borde; val cifra = estiloDe(40.sp, color.texto, 500, Geist, cifras = true, alto = 1.1f, juntar = -.03f)
        // tan ancho como lo escrito, con sitio para el cursor
        val ancho = anchoDe(f.importe.ifEmpty { "0,00" }, cifra).coerceIn(20.dp, 220.dp)
        Row(Modifier.drawBehind { drawRect(raya, Offset(0f, size.height - 2.dp.toPx()), Size(size.width, 2.dp.toPx())) }.padding(bottom = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Escribir(f.importe, if (f.comparte == Comparte.NO) "Importe" else "Precio completo", Modifier.width(ancho), "0,00", cifra, DECIMAL, 16) { alCambiar(f.copy(importe = it)) }
            val monedas = remember(f.moneda) { listOf(EURO to "Euros (€)") + MONEDAS.map { (k, m) -> k to "${m.first} (${m.second})" } + if (f.moneda == EURO || f.moneda in MONEDAS) emptyList() else listOf(f.moneda to f.moneda) }
            Desplegable("Moneda", monedas, f.moneda, { alCambiar(f.copy(moneda = it)) }) {
                Row(Modifier.heightIn(min = 48.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) { Texto(v.signo, tamano = 40.sp, peso = 500, familia = Geist, alto = 1.1f, juntar = -.03f); Icono("desplegar", color.textoSuave) }
            }
        }
        if (f.comparte != Comparte.NO) Suave("Precio completo", tamano = 16.sp)
        v.cambio?.let { Suave(it, tamano = 16.sp, alinear = TextAlign.Center) }
        if (v.faltaCambio) {
            if (sinCambio) { Fallo("No se ha podido consultar el cambio. Revisa la conexión."); Boton("Reintentar", alTocar = alReintentar) } else Suave("Buscando el cambio…", tamano = 16.sp)
        }
        Fallo(error(Fallo.IMPORTE))
    }

    Grupo("Tipo") { Opciones(TIPOS, f.tipo) { alCambiar(f.con(it, hoy)) } }
    Grupo(v.etiquetaPeriodo, Modifier.sitio(Fallo.PERIODO)) {
        Opciones(FRECUENCIAS, f.habitual) { alCambiar(f.copy(habitual = it)) }
        if (f.habitual == null) Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Suave(if (f.tipo == Tipo.UNICO) "Durante" else "Cada", tamano = 14.sp)
            Hueco(Modifier.width(68.dp), error(Fallo.PERIODO) != null) { Escribir(f.cantidad, "Cantidad", Modifier.fillMaxWidth(), estilo = estiloDe(alinear = TextAlign.Center, cifras = true), teclado = NUMERO, maximo = 2, marcarTodo = true, vale = { it in '0'..'9' }) { alCambiar(f.copy(cantidad = it)) } }
            Desplegable("Unidad", UNIDADES, f.unidad, { alCambiar(f.copy(unidad = it)) }, Modifier.weight(1f)) { Hueco(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically) { Texto(f.unidad.plural, Modifier.weight(1f)); Icono("desplegar", color.textoSuave, lado = 16.dp) } } }
        }
        Fallo(error(Fallo.PERIODO))
    }
    Grupo("¿La compartes?", Modifier.sitio(Fallo.PARTE)) {
        Opciones(COMPARTE, f.comparte) { alCambiar(f.copy(comparte = it)) }
        if (f.comparte == Comparte.OTRA) Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Suave("Yo pago", tamano = 14.sp)
            Hueco(Modifier.width(112.dp), error(Fallo.PARTE) != null) { Escribir(f.parte, "Tu parte", Modifier.fillMaxWidth(), "0,00", estiloDe(alinear = TextAlign.Center, cifras = true), DECIMAL, 16) { alCambiar(f.copy(parte = it)) } }
            Suave(v.signo, tamano = 14.sp)
        }
        Fallo(error(Fallo.PARTE)); v.tuParte?.let { Pista(it) }
    }

    Column {
        CampoTexto("Nombre", f.nombre, Modifier.sitio(Fallo.NOMBRE), "Mi gimnasio") { alCambiar(f.copy(nombre = it)) }
        Fallo(error(Fallo.NOMBRE))
        CampoDia(v.etiquetaDia, f.dia, hoy, DIAS_POSIBLES, Modifier.sitio(Fallo.DIA)) { alCambiar(f.copy(dia = it, diaTocado = true)) }
        Fallo(error(Fallo.DIA)); v.pistaDia?.let { Pista(it) }
        CampoElegir("Aviso", AVISOS, f.aviso) { alCambiar(f.copy(aviso = it, avisoTocado = true)) }
        CampoElegir("Categoría", CATEGORIAS, f.categoria) { alCambiar(f.copy(categoria = it)) }
    }
    Column {
        CampoTexto("Cuenta", f.cuenta, ejemplo = "Correo o usuario", teclado = CORREO, maximo = 80) { alCambiar(f.copy(cuenta = it)) }
        CampoTexto("Web para cancelar", f.web, Modifier.sitio(Fallo.WEB), "Opcional", ENLACE, 500) { alCambiar(f.copy(web = it)) }
        Fallo(error(Fallo.WEB))
        val foco = remember { FocusRequester() }; Suave("Notas", Modifier.fillMaxWidth().llevaA(foco).padding(top = 12.dp), 14.sp)
        Escribir(f.notas, "Notas", Modifier.fillMaxWidth().focusRequester(foco).padding(top = 8.dp, bottom = 12.dp), "Permanencia, número de socio…", maximo = 500, lineas = 2) { alCambiar(f.copy(notas = it)) }
        Raya(); Pista("No guardes aquí contraseñas ni datos de tarjetas.")
    }

    if (f.aspecto.marca == null) {
        Grupo("Icono") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((dibujo, nombre) in DIBUJOS) {
                    val si = f.aspecto.dibujo == dibujo
                    Box(Modifier.tocable(rol = Role.RadioButton) { alCambiar(f.copy(aspecto = f.aspecto.copy(dibujo = dibujo))) }.semantics { contentDescription = nombre; selected = si }.size(46.dp).clip(CONTROL).background(if (si) color.marcador else color.superficie), Alignment.Center) { Icono(dibujo, if (si) color.sobreMarcador else color.texto, lado = 21.dp) }
                }
            }
        }
        Grupo("Color") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                COLORES.forEachIndexed { i, c ->
                    val si = f.aspecto.color == c
                    Box(Modifier.tocable(rol = Role.RadioButton) { alCambiar(f.copy(aspecto = f.aspecto.copy(color = c))) }.semantics { contentDescription = "Color ${i + 1}"; selected = si }.size(46.dp).then(if (si) Modifier.border(2.dp, color.texto, CircleShape) else Modifier), Alignment.Center) { Box(Modifier.size(34.dp).clip(CircleShape).background(colorDe(c))) }
                }
            }
        }
    }
    v.nota?.let { Suave(it) }
    v.exceso?.let { Problema(it) }
    Principal(v.boton, Modifier.fillMaxWidth(), alGuardar)
}

@Composable
private fun Grupo(titulo: String, modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth()) { Titulo(titulo, Modifier.padding(bottom = 8.dp)); contenido() }
@Composable
private fun Pista(texto: String) = Suave(texto, Modifier.padding(vertical = 8.dp), 14.sp)
/** El recuadro gris donde se escribe algo corto. */
@Composable
private fun Hueco(modifier: Modifier, mal: Boolean = false, contenido: @Composable () -> Unit) = LocalPaleta.current.let { color ->
    Box(modifier.clip(CONTROL).background(color.superficie).then(if (mal) Modifier.border(2.dp, color.mal, CONTROL) else Modifier).heightIn(min = 48.dp).padding(horizontal = 16.dp), Alignment.CenterStart) { contenido() }
}
