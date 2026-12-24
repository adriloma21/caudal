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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Accion
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Marca
import com.suscripciones.calendario.cobros.Movimiento
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.fichaDe
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.ESQUINA_ICONO
import com.suscripciones.calendario.ui.Geist
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Mosaico
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.acercar
import com.suscripciones.calendario.ui.tocable
import java.time.LocalDate

private val ICONO_DE = mapOf(Accion.EDITAR to "editar", Accion.RENOVAR to "renovar", Accion.PAUSAR to "pausar", Accion.REACTIVAR to "reactivar", Accion.BAJA to "baja")

@Composable
fun ColumnScope.Detalle(sub: Suscripcion, dia: LocalDate?, hoy: LocalDate, alHacer: (Accion) -> Unit, alMarcar: (LocalDate, Marca) -> Unit, alEliminar: () -> Unit) {
    val color = LocalPaleta.current; val contexto = LocalContext.current
    val f = remember(sub, dia, hoy) { fichaDe(sub, dia, hoy) }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Mosaico(sub, 68.dp, Modifier.rotate(-3f).dropShadow(ESQUINA_ICONO, Shadow(16.dp, Color.Black.copy(.3f), (-6).dp, DpOffset(0.dp, 8.dp))).border(.5.dp, color.borde, ESQUINA_ICONO))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto(f.precio, Modifier.alignByBaseline(), 40.sp, peso = 500, familia = Geist, cifras = true, alto = 1.1f, juntar = -.03f)
            Suave(f.cadencia, Modifier.alignByBaseline(), 18.sp)
        }
        for (linea in f.lineas) Suave(linea, tamano = 16.sp, alinear = TextAlign.Center)
    }
    f.elegido?.let { Column { Titulo("Este cobro", Modifier.padding(bottom = 8.dp)); Fila(it, alMarcar) } }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        for (a in f.acciones) Column(Modifier.weight(1f).tocable { alHacer(a) }.clip(CONTROL).background(color.superficie).heightIn(min = 68.dp).padding(4.dp), Arrangement.spacedBy(5.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Icono(ICONO_DE.getValue(a), color.texto, grosor = 1.75f); Texto(a.texto, tamano = 13.sp, alinear = TextAlign.Center)
        }
    }
    f.nota?.let { Suave(it, Modifier.acercar(12.dp), 14.sp) }
    f.enlace?.let { (texto, web) ->
        Row(Modifier.acercar(12.dp).fillMaxWidth().tocable(rol = Role.Button) { abrir(contexto, web) }.clip(CONTROL).background(color.superficie).heightIn(min = 50.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Texto(texto, Modifier.weight(1f), 14.sp); Icono("fuera", color.textoSuave, lado = 18.dp)
        }
    }
    if (sub.cuenta != null || sub.notas != null) Column {
        Titulo("Tus datos", Modifier.padding(bottom = 8.dp))
        sub.cuenta?.let { cuenta ->
            var copiado by remember(cuenta) { mutableStateOf("Copiar") }
            Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Suave("Cuenta"); SelectionContainer { Texto(cuenta, peso = 500, lineas = 1) } }
                Boton(copiado, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { copiado = if (copiar(contexto, cuenta)) "Copiado" else "No se ha podido" }
            }
            Raya()
        }
        sub.notas?.let { Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Suave("Notas"); SelectionContainer { Texto(it) } }; Raya() }
    }
    if (f.cobros.isNotEmpty()) Column { Titulo(f.titulo, Modifier.padding(bottom = 8.dp)); for (m in f.cobros) Fila(m, alMarcar) }
    var seguro by remember(sub.id) { mutableStateOf(false) }
    val aLaVista = remember { BringIntoViewRequester() }
    LaunchedEffect(seguro) { if (seguro) aLaVista.bringIntoView() }
    if (seguro) Column(Modifier.bringIntoViewRequester(aLaVista).fillMaxWidth().clip(CONTROL).background(lerp(color.tarjeta, color.mal, .1f)).padding(16.dp).semantics { liveRegion = LiveRegionMode.Assertive }, Arrangement.spacedBy(12.dp)) {
        Texto("Se borrará ${sub.nombre} con todo su historial. No se puede deshacer.")
        Row(Modifier.align(Alignment.End), Arrangement.spacedBy(8.dp)) { Boton("Conservar") { seguro = false }; Boton("Eliminar", fondo = color.mal, tinta = color.tarjeta, alTocar = alEliminar) }
    } else Row(Modifier.fillMaxWidth().tocable { seguro = true }.heightIn(min = 48.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) { Icono("borrar", color.mal, lado = 18.dp); Texto("Eliminar", color = color.mal) }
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
