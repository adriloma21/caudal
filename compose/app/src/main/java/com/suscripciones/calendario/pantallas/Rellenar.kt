package com.suscripciones.calendario.pantallas

import com.suscripciones.calendario.ui.ImporteGrande
import com.suscripciones.calendario.ui.Signo
import com.suscripciones.calendario.ui.hito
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
import com.suscripciones.calendario.cobros.QuienPaga
import com.suscripciones.calendario.cobros.TIPOS
import com.suscripciones.calendario.cobros.Tipo
import com.suscripciones.calendario.cobros.Unidad
import com.suscripciones.calendario.cobros.VistaFormulario
import com.suscripciones.calendario.cobros.camposDeNombre
import com.suscripciones.calendario.cobros.conNombre
import com.suscripciones.calendario.ui.*
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Logo
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.vivo
import java.time.LocalDate

private val FRECUENCIAS: List<Pair<Habitual?, String>> = Habitual.entries.map { it to it.nombre.replaceFirstChar(Char::uppercase) } + (null to "Personalizado")
private val COMPARTE = Comparte.entries.map { it to it.nombre }
private val PAGADORES: List<Pair<QuienPaga?, String>> = QuienPaga.entries.map { it to it.nombre }
private val UNIDADES = Unidad.entries.map { it to it.plural }
private val CATEGORIAS = Categoria.entries.map { it to it.nombre }

/** El formulario de una suscripción: nueva, corregida o renovada. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.Rellenar(f: Formulario, v: VistaFormulario, formas: List<String>, sinCambio: Boolean, hoy: LocalDate, alReintentar: () -> Unit, alGuardar: () -> Unit, alCambiar: (Formulario) -> Unit) {
    val color = LocalPaleta.current; val probado = f.intentos > 0
    fun error(que: Fallo) = v.fallos[que]?.takeIf { probado }
    // al guardar con algo mal, lleva hasta lo primero que haya que corregir
    val sitios = remember { Fallo.entries.associateWith { BringIntoViewRequester() } }
    fun Modifier.sitio(que: Fallo) = bringIntoViewRequester(sitios.getValue(que))
    LaunchedEffect(f.intentos) { if (probado && v.borrador == null) sitios.getValue(v.fallos.keys.minOrNull() ?: Fallo.IMPORTE).bringIntoView() }

    // la cabecera va cambiando con la marca, el color y el nombre que se eligen
    Column(Modifier.fillMaxWidth().sitio(Fallo.IMPORTE).hito("formulario")) {
        val fondo = color.vivo(f.aspecto); val tinta = tintaSobre(fondo)
        CompositionLocalProvider(LocalPaleta provides color.sobre(tinta)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(fondo).padding(20.dp), Arrangement.spacedBy(8.dp)) {
                Row(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Logo(f.aspecto, f.nombre, 30.dp, tinta); Texto(f.nombre.ifBlank { "Sin nombre" }, tamano = 20.sp, color = tinta, peso = 700, familia = Ancha, lineas = 1, alto = 1.2f)
                }
                ImporteGrande(f.importe, if (f.comparte == Comparte.NO) "Importe" else "Precio completo", error(Fallo.IMPORTE) != null, { alCambiar(f.copy(importe = it)) }) {
                    val monedas = remember(f.moneda) { listOf(EURO to "Euros (€)") + MONEDAS.map { (k, m) -> k to "${m.first} (${m.second})" } + if (f.moneda == EURO || f.moneda in MONEDAS) emptyList() else listOf(f.moneda to f.moneda) }
                    Desplegable("Moneda", monedas, f.moneda, { alCambiar(f.copy(moneda = it)) }, color = color) {
                        Row(Modifier.heightIn(min = 48.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) { Signo(v.signo); Icono("desplegar", tinta) }
                    }
                }
                if (f.comparte != Comparte.NO) Texto("Precio completo", color = tinta)
                v.cambio?.let { Texto(it, color = tinta) }
                if (v.faltaCambio && !sinCambio) Texto("Buscando el cambio…", color = tinta)
            }
        }
        if (v.faltaCambio && sinCambio) { Fallo("No se ha podido consultar el cambio. Revisa la conexión."); Boton("Reintentar", alTocar = alReintentar) }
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
            Suave("Mi parte", tamano = 14.sp)
            Hueco(Modifier.width(112.dp), error(Fallo.PARTE) != null) { Escribir(f.parte, "Tu parte", Modifier.fillMaxWidth(), "0,00", estiloDe(alinear = TextAlign.Center, cifras = true), DECIMAL, 16) { alCambiar(f.copy(parte = it)) } }
            Suave(v.signo, tamano = 14.sp)
        }
        Fallo(error(Fallo.PARTE)); v.tuParte?.let { Pista(it) }
    }
    if (f.comparte != Comparte.NO) Grupo("¿Quién la paga?") {
        Opciones(PAGADORES, f.paga) { alCambiar(f.copy(paga = it)) }
        val nombres = camposDeNombre(f)
        if (nombres.isNotEmpty()) Column(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.spacedBy(8.dp)) {
            Suave("¿Quién te devuelve su parte? Es opcional: con nombres, apuntas quién te ha pagado.", tamano = 14.sp)
            nombres.forEachIndexed { i, nombre ->
                key(i) { Hueco(Modifier.fillMaxWidth()) { Escribir(nombre, "Persona ${i + 1}", Modifier.fillMaxWidth(), "Nombre", maximo = 30) { alCambiar(f.conNombre(i, it)) } } }
            }
            if (f.comparte == Comparte.OTRA) Suave("Lo que no pagas tú se reparte a partes iguales entre quienes apuntes.", tamano = 14.sp)
        }
        if (f.paga == QuienPaga.OTRO && f.sub?.gente?.isNotEmpty() == true) Suave("Al guardar se borran los nombres apuntados y lo que te debían.", Modifier.padding(top = 12.dp), tamano = 14.sp)
    }

    Column(Modifier.hito("formulario-mas")) {
        CampoTexto("Nombre", f.nombre, Modifier.sitio(Fallo.NOMBRE), "Mi gimnasio") { alCambiar(f.copy(nombre = it)) }
        Fallo(error(Fallo.NOMBRE))
        CampoDia(v.etiquetaDia, f.dia, hoy, DIAS_POSIBLES, modifier = Modifier.sitio(Fallo.DIA)) { alCambiar(f.copy(dia = it, diaTocado = true)) }
        Fallo(error(Fallo.DIA)); v.pistaDia?.let { Pista(it) }
        CampoElegir("Aviso", AVISOS, f.aviso) { alCambiar(f.copy(aviso = it, avisoTocado = true)) }
        CampoElegir("Categoría", CATEGORIAS, f.categoria) { alCambiar(f.copy(categoria = it)) }
    }
    Column {
        CampoTexto("Se paga con", f.pago, ejemplo = "Visa, nómina…", maximo = 30) { alCambiar(f.copy(pago = it)) }
        // los nombres ya usados, para no tener que volver a escribirlos; tocar el elegido lo quita
        if (formas.isNotEmpty()) Box(Modifier.padding(vertical = 8.dp)) {
            val elegida = formas.find { it.equals(f.pago.trim(), ignoreCase = true) }
            Opciones(formas.map { it to it }, elegida.orEmpty()) { alCambiar(f.copy(pago = if (it == elegida) "" else it)) }
        }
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
                    Box(Modifier.tocable(rol = Role.RadioButton) { alCambiar(f.copy(aspecto = f.aspecto.copy(color = c))) }.semantics { contentDescription = "Color ${i + 1}"; selected = si }.size(46.dp).then(if (si) Modifier.border(2.dp, color.texto, CONTROL) else Modifier), Alignment.Center) { Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(colorDe(c))) }
                }
            }
        }
    }
    v.nota?.let { Suave(it) }
    v.exceso?.let { Problema(it) }
    Principal(v.boton, alTocar = alGuardar)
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
