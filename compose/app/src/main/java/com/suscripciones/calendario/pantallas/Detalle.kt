package com.suscripciones.calendario.pantallas

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.suscripciones.calendario.cobros.Accion
import com.suscripciones.calendario.cobros.AnoDeUna
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Marca
import com.suscripciones.calendario.cobros.Movimiento
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.anoDe
import com.suscripciones.calendario.cobros.cobrosEntre
import com.suscripciones.calendario.cobros.diaPorPagar
import com.suscripciones.calendario.cobros.fichaDe
import com.suscripciones.calendario.cobros.largo
import com.suscripciones.calendario.cobros.proximoCobro
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Logo
import com.suscripciones.calendario.ui.Medida
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.asomar
import com.suscripciones.calendario.ui.estiloDe
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.viajar
import com.suscripciones.calendario.ui.viajarBoton
import com.suscripciones.calendario.ui.vivo
import java.time.LocalDate

private val ICONO_DE = mapOf(Accion.EDITAR to "editar", Accion.RENOVAR to "renovar", Accion.PAUSAR to "pausar", Accion.REACTIVAR to "reactivar", Accion.BAJA to "baja")

@Composable
fun ColumnScope.Detalle(sub: Suscripcion, dia: LocalDate?, hoy: LocalDate, alCerrar: () -> Unit, alHacer: (Accion) -> Unit, alMarcar: (LocalDate, Marca) -> Unit, alEliminar: () -> Unit) {
    val color = LocalPaleta.current; val contexto = LocalContext.current; val fondo = color.vivo(sub.aspecto); val tinta = tintaSobre(fondo)
    val f = remember(sub, dia, hoy) { fichaDe(sub, dia, hoy) }; val ano = remember(sub, hoy) { anoDe(sub, hoy) }
    // el mismo cobro mientras la ficha esté abierta: si saltase al siguiente, un doble toque pagaría dos
    val porPagar = remember(sub.id, dia) { diaPorPagar(sub, dia, hoy) }; val cobro = remember(sub, porPagar, hoy) { porPagar?.let { cobrosEntre(sub, it, it, hoy).firstOrNull() } }
    val nombre = remember { Medida() }; val precio = remember { Medida() }
    var antes by remember(sub.id, dia) { mutableStateOf<Estado?>(null) }
    // por delante del resto: al abrirse desde abajo, el logo cruza la pantalla
    Box(Modifier.zIndex(1f).fillMaxWidth().background(fondo).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp)) {
            Box(Modifier.asomar().offset(x = (-12).dp).tocable(alTocar = alCerrar).size(48.dp).semantics { contentDescription = "Volver" }, Alignment.Center) { Icono("volver", tinta, lado = 26.dp, grosor = 2.25f) }
            Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Logo(sub, 36.dp, tinta, Modifier.viajar("logo")); Texto(sub.nombre, Modifier.weight(1f).viajar("nombre", nombre).semantics { heading() }, 26.sp, tinta, peso = 700, familia = Ancha, lineas = 2, alto = 1.15f, juntar = -.02f, alMedir = nombre.alMedir)
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(8.dp)) {
                BasicText(f.precio, Modifier.weight(1f, false).alignByBaseline().viajar("precio", precio), estiloDe(60.sp, tinta, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.04f), precio.alMedir, maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(26.sp, 60.sp, 2.sp))
                Texto(f.cadencia, Modifier.alignByBaseline().asomar(tarde = true), 18.sp, tinta)
            }
            for (linea in f.lineas) Texto(linea, Modifier.asomar(tarde = true), 17.sp, color = tinta, alto = 1.35f)
            if (cobro != null) {
                val pagado = cobro.estado == Estado.PAGADO; val previo = antes; val cual = largo(cobro.dia, hoy)
                // el botón es de este cobro: se dice cuál si no es el que ya pone arriba
                if (cobro.estado == Estado.FALLIDO) Texto("El cobro del $cual falló", Modifier.asomar(tarde = true), 17.sp, color = tinta, peso = 700, alto = 1.35f)
                else if ((!pagado || previo != null) && cobro.dia != remember(sub, hoy) { proximoCobro(sub, hoy)?.dia }) Texto("Cobro del $cual", Modifier.asomar(tarde = true), 17.sp, color = tinta, alto = 1.35f)
                if (!pagado) Ancho(if (cobro.estado == Estado.FALLIDO) "Al final se pagó" else "Ya está pagado", tinta, fondo) { antes = cobro.estado; alMarcar(cobro.dia, Marca.PAGADO) }
                else if (previo != null) Ancho("Pagado. Deshacer", tinta.copy(alpha = .16f), tinta) { antes = null; alMarcar(cobro.dia, if (previo == Estado.FALLIDO) Marca.FALLIDO else Marca.DESHACER) }
            }
        }
    }
    Column(Modifier.asomar().align(Alignment.CenterHorizontally).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).widthIn(max = 480.dp).fillMaxWidth().padding(20.dp), Arrangement.spacedBy(28.dp)) {
        // lo que ya se puede hacer arriba no se repite
        val sinRepetir = { m: Movimiento -> if (m.cobro.dia == cobro?.dia && (m.cobro.estado != Estado.PAGADO || antes != null)) m.copy(marcas = m.marcas - Marca.PAGADO - Marca.DESHACER) else m }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            for (a in f.acciones) Column(Modifier.weight(1f).tocable { alHacer(a) }.clip(CONTROL).background(color.superficie).heightIn(min = 68.dp).padding(4.dp), Arrangement.spacedBy(5.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                Icono(ICONO_DE.getValue(a), color.texto, grosor = 1.75f); Texto(a.texto, tamano = 14.sp, peso = 600, alinear = TextAlign.Center)
            }
        }
        f.elegido?.let { Column { Titulo("Este cobro", Modifier.padding(bottom = 4.dp)); Fila(sinRepetir(it), alMarcar) } }
        LoQueLlevas(sub, hoy)
        ano?.let { Ano(it, fondo) }
        if (f.nota != null || f.enlace != null) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            f.nota?.let { Suave(it, tamano = 14.sp) }
            f.enlace?.let { (texto, web) ->
                Row(Modifier.fillMaxWidth().tocable(rol = Role.Button) { abrir(contexto, web) }.clip(CONTROL).background(color.superficie).heightIn(min = 52.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Texto(texto, Modifier.weight(1f), 15.sp, peso = 600); Icono("fuera", color.textoSuave, lado = 18.dp)
                }
            }
        }
        if (sub.cuenta != null || sub.notas != null) Column {
            Titulo("Tus datos", Modifier.padding(bottom = 4.dp))
            sub.cuenta?.let { cuenta ->
                var copiado by remember(cuenta) { mutableStateOf("Copiar") }
                Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Suave("Cuenta"); SelectionContainer { Texto(cuenta, peso = 500, lineas = 1) } }
                    Boton(copiado, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { copiado = if (copiar(contexto, cuenta)) "Copiado" else "No se ha podido" }
                }
            }
            sub.notas?.let { Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Suave("Notas"); SelectionContainer { Texto(it) } } }
        }
        if (f.cobros.isNotEmpty()) Column { Titulo(f.titulo, Modifier.padding(bottom = 4.dp)); for (m in f.cobros) Fila(sinRepetir(m), alMarcar) }
        var seguro by remember(sub.id) { mutableStateOf(false) }
        val aLaVista = remember { BringIntoViewRequester() }
        LaunchedEffect(seguro) { if (seguro) aLaVista.bringIntoView() }
        if (seguro) Column(Modifier.bringIntoViewRequester(aLaVista).fillMaxWidth().clip(CONTROL).background(lerp(color.tarjeta, color.mal, .1f)).padding(16.dp).semantics { liveRegion = LiveRegionMode.Assertive }, Arrangement.spacedBy(12.dp)) {
            Texto("Se borrará ${sub.nombre} con todo su historial. No se puede deshacer.")
            Row(Modifier.align(Alignment.End), Arrangement.spacedBy(8.dp)) { Boton("Conservar") { seguro = false }; Boton("Eliminar", fondo = color.mal, tinta = color.tarjeta, alTocar = alEliminar) }
        } else Row(Modifier.fillMaxWidth().tocable { seguro = true }.heightIn(min = 48.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) { Icono("borrar", color.mal, lado = 18.dp); Texto("Eliminar", color = color.mal) }
    }
}

@Composable
private fun Ancho(texto: String, fondo: Color, tinta: Color, alTocar: () -> Unit) =
    Box(Modifier.padding(top = 20.dp).fillMaxWidth().tocable(alTocar = alTocar).viajarBoton("boton", fondo, 14.dp).heightIn(min = 52.dp).semantics { liveRegion = LiveRegionMode.Polite }, Alignment.Center) { Texto(texto, color = tinta, peso = 700, lineas = 1) }

/** Los doce meses: lleno si se pagó, con borde rojo si falló y gris si no hay nada o está por llegar. */
@Composable
private fun Ano(ano: AnoDeUna, vivo: Color) = Column(Modifier.fillMaxWidth()) {
    val color = LocalPaleta.current
    Titulo(ano.titulo, Modifier.padding(bottom = 10.dp))
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = ano.leido }, Arrangement.spacedBy(4.dp)) {
        for (c in ano.casillas) Column(Modifier.weight(1f), Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
            val forma = RoundedCornerShape(6.dp)
            Box(Modifier.fillMaxWidth().aspectRatio(1 / 1.5f).clip(forma).then(when (c.estado) { Estado.PAGADO -> Modifier.background(vivo); Estado.FALLIDO -> Modifier.border(2.dp, color.mal, forma); else -> Modifier.background(color.superficie) }))
            Suave(c.letra, alinear = TextAlign.Center)
        }
    }
    if (ano.casillas.any { it.estado == Estado.FALLIDO }) Suave("Con borde rojo, los que fallaron.", Modifier.padding(top = 8.dp).clearAndSetSemantics { }, 14.sp)
}

/** Un cobro de hoy sin confirmar tiene dos botones: van debajo, para que la fecha y el importe se lean enteros. */
@Composable
private fun Fila(m: Movimiento, alMarcar: (LocalDate, Marca) -> Unit) {
    val color = LocalPaleta.current
    val textos = @Composable { modifier: Modifier -> Column(modifier.semantics(mergeDescendants = true) { }) { Texto(m.dia, peso = 500, lineas = 1); Texto(m.estado, tamano = 13.sp, color = if (m.cobro.estado == Estado.FALLIDO) color.mal else color.textoSuave) } }
    if (m.marcas.size > 1) Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
        textos(Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { for (x in m.marcas) Boton(x.texto, Modifier.weight(1f)) { alMarcar(m.cobro.dia, x) } }
    } else Row(Modifier.fillMaxWidth().heightIn(min = 58.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        textos(Modifier.weight(1f)); for (x in m.marcas) Boton(x.texto) { alMarcar(m.cobro.dia, x) }
    }
    Raya()
}

private fun abrir(contexto: Context, web: String) = try { contexto.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web)).addCategory(Intent.CATEGORY_BROWSABLE)) }
    catch (_: ActivityNotFoundException) { Toast.makeText(contexto, "No hay ningún navegador para abrirla", Toast.LENGTH_LONG).show() }
private fun copiar(contexto: Context, texto: String) = try { contexto.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Cuenta", texto)); true } catch (_: RuntimeException) { false }
