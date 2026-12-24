package com.suscripciones.calendario

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.calendario.Calendario
import com.suscripciones.calendario.cobros.Accion
import com.suscripciones.calendario.cobros.Cobro
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Marca
import com.suscripciones.calendario.cobros.Situacion
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.cobrosDelMes
import com.suscripciones.calendario.cobros.desmarcar
import com.suscripciones.calendario.cobros.gastoMensual
import com.suscripciones.calendario.cobros.marcar
import com.suscripciones.calendario.cobros.situar
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.cobros.vistaDe
import com.suscripciones.calendario.pantallas.Ajustes
import com.suscripciones.calendario.pantallas.Buscador
import com.suscripciones.calendario.pantallas.Candado
import com.suscripciones.calendario.pantallas.Detalle
import com.suscripciones.calendario.pantallas.Notas
import com.suscripciones.calendario.pantallas.Pagado
import com.suscripciones.calendario.pantallas.Rellenar
import com.suscripciones.calendario.pantallas.Topar
import com.suscripciones.calendario.pantallas.Versiones
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Problema
import com.suscripciones.calendario.pantallas.Lista
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CLARA
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Geist
import com.suscripciones.calendario.ui.Hoja
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.LocalTapada
import com.suscripciones.calendario.ui.OSCURA
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.tocable
import kotlinx.coroutines.delay
import java.time.YearMonth

@Composable
fun App(m: Modelo, movil: Movil) {
    val oscura = when (m.datos.tema) { Tema.SISTEMA -> isSystemInDarkTheme(); Tema.CLARO -> false; Tema.OSCURO -> true }
    LaunchedEffect(oscura) { movil.pintarBarras(oscura) }
    LaunchedEffect(m.datos.bloqueo) { movil.ocultar(m.datos.bloqueo) }
    LaunchedEffect(m.pedir) { if (m.pedir) { m.pedir = false; movil.pedirPermiso() } }
    LaunchedEffect(m) { while (true) { m.mirarFecha(); delay(60_000) } }
    val color = if (oscura) OSCURA else CLARA; val subs = m.datos.subs; val hoy = m.hoy
    val cobrosDe = remember(subs, hoy) { val hechos = HashMap<YearMonth, List<Cobro>>(); { mes: YearMonth -> hechos.getOrPut(mes) { cobrosDelMes(subs, mes, hoy) } } }
    CompositionLocalProvider(LocalPaleta provides color, LocalTapada provides m.tapada) {
        BackHandler(m.pestana != Pestana.CALENDARIO) { m.pestana = Pestana.CALENDARIO }
        Box(Modifier.fillMaxSize().background(color.fondo).then(if (m.tapada) Modifier.clearAndSetSemantics { } else Modifier)) {
            // con la hoja abierta, lo de detrás no se lee
            Box(Modifier.fillMaxSize().then(if (m.abierta != null) Modifier.clearAndSetSemantics { } else Modifier), Alignment.TopCenter) {
                key(m.pestana) {
                    val borde = if (m.pestana == Pestana.CALENDARIO) 8.dp else 20.dp
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing).padding(borde, 32.dp, borde, 112.dp), Arrangement.spacedBy(32.dp), Alignment.CenterHorizontally) {
                        Column(Modifier.widthIn(max = 464.dp).fillMaxWidth(), Arrangement.spacedBy(32.dp)) {
                            if (m.problema.isNotEmpty()) Problema(m.problema)
                            if (m.pestana != Pestana.AJUSTES && m.nube.enlace != null) {
                                if (m.nube.choque != null) Problema("La copia de Drive no coincide con este móvil. Elige cuál conservar.") { m.pestana = Pestana.AJUSTES }
                                else if (m.nube.problema == Motivo.SIN_PERMISO) Problema("La copia en Drive está parada. Vuelve a conectar tu cuenta.") { m.pestana = Pestana.AJUSTES }
                            }
                            when (m.pestana) {
                                Pestana.CALENDARIO -> {
                                    Calendario(cobrosDe, hoy) { m.abrir(Abierta.Detalle(it.sub.id, it.dia)) }
                                    if (subs.isEmpty()) Principal("Añade tu primera suscripción", Modifier.align(Alignment.CenterHorizontally)) { m.abrir(Abierta.Buscar) }
                                }
                                Pestana.LISTA -> Lista(subs, hoy, m.datos.tope, { m.abrir(Abierta.Detalle(it.id)) }, { m.abrir(Abierta.Tope) }, { m.abrir(Abierta.Estadisticas) })
                                Pestana.AJUSTES -> Ajustes(m, movil)
                            }
                        }
                    }
                }
                // que lo que se desplaza no se mezcle con la hora
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(color.fondo).windowInsetsTopHeight(WindowInsets.safeDrawing))
                Barra(m)
            }
            m.abierta?.let { Abierto(it, m, subs) }
        }
        if (m.tapada) Candado(m.cerrada, { m.desbloquear(movil) }, movil::irse)
    }
}

@Composable
private fun Abierto(que: Abierta, m: Modelo, subs: List<Suscripcion>) {
    // al eliminarla ya no está, pero se sigue viendo mientras baja la hoja
    val ultima = remember(que) { arrayOfNulls<Suscripcion>(1) }
    val sub = (que as? Abierta.Detalle)?.let { d -> subs.find { it.id == d.id } ?: ultima[0] }?.also { ultima[0] = it }
    val titulo = when (que) { Abierta.Estadisticas -> "Estadísticas"; Abierta.Tope -> "Tope al mes"; Abierta.Versiones -> "Versiones anteriores"; Abierta.Notas -> "Notas de versión"; is Abierta.Rellenar -> que.titulo; Abierta.Buscar -> "Nueva suscripción"; is Abierta.Detalle -> sub?.nombre ?: "" }
    Hoja(titulo, que, m.cerrando, m::cerrar, m::cerrada, desplaza = que != Abierta.Buscar) {
        if (que is Abierta.Detalle && sub != null) Detalle(
            sub, que.dia, m.hoy,
            { a ->
                when (a) {
                    Accion.EDITAR -> m.corregir(sub)
                    Accion.RENOVAR -> m.renovarla(sub)
                    Accion.PAUSAR -> m.cambiarSub(sub.id) { situar(it, Situacion.PAUSADA, m.hoy) }
                    Accion.REACTIVAR -> m.cambiarSub(sub.id) { situar(it, Situacion.ACTIVA, m.hoy) }
                    Accion.BAJA -> m.cambiarSub(sub.id) { situar(it, Situacion.CANCELADA, m.hoy) }
                }
            },
            { dia, x -> m.cambiarSub(sub.id) { when (x) { Marca.PAGADO -> marcar(it, dia, Estado.PAGADO); Marca.FALLIDO -> marcar(it, dia, Estado.FALLIDO); Marca.DESHACER -> desmarcar(it, dia) } } },
            { m.cambiar { d -> d.copy(subs = d.subs.filter { it.id != sub.id }) }; m.cerrar() },
        ) else if (que == Abierta.Buscar) Buscador(m::nueva)
        else if (que is Abierta.Rellenar) m.formulario?.let { f ->
            val v = remember(f, subs, m.datos.tope, m.cambios, m.hoy) { vistaDe(f, subs, m.datos.tope, m.cambios, m.hoy) }
            Rellenar(f, v, m.sinCambios, m.hoy, m::pedirCambios, m::guardarFormulario, m::escribir)
        } else if (que == Abierta.Estadisticas) Pagado(subs, m.hoy) { m.abrir(Abierta.Detalle(it.id)) }
        else if (que == Abierta.Tope) Topar(m.datos.tope, remember(subs, m.hoy) { gastoMensual(subs, m.hoy) }, m::ponerTope)
        else if (que == Abierta.Versiones) m.historial?.let { Versiones(it, subs, m.nube.ocupada, m::cerrar) }
        else if (que == Abierta.Notas) Notas(m.notas, m.version)
    }
}

/** La navegación de abajo. */
@Composable
private fun BoxScope.Barra(m: Modelo) {
    val color = LocalPaleta.current
    fun Modifier.flota() = dropShadow(CircleShape, Shadow(20.dp, Color.Black.copy(.3f), (-8).dp, DpOffset(0.dp, 8.dp)))
    // con la letra del móvil muy grande, los tres nombres no cabrían
    val letra = 11.sp * minOf(1f, 1.1f / LocalDensity.current.fontScale)
    Row(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(0f to color.fondo.copy(0f), .55f to color.fondo)).windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).bottom()).padding(12.dp, 24.dp, 12.dp, 12.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f, false).flota().clip(CircleShape).background(color.tarjeta).border(1.dp, color.linea, CircleShape).padding(5.dp)) {
            for (p in Pestana.entries) {
                val si = m.pestana == p; val tinta = if (si) color.sobreMarcador else color.textoSuave
                Column(Modifier.weight(1f, false).tocable(rol = Role.Tab) { m.pestana = p }.semantics { selected = si }.clip(CircleShape).background(if (si) color.marcador else Color.Transparent).height(50.dp).widthIn(min = 86.dp).padding(horizontal = 8.dp), Arrangement.spacedBy(2.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                    Icono(p.icono, tinta, grosor = 1.75f); Texto(p.nombre, tamano = letra, color = tinta, peso = 500, lineas = 1)
                }
            }
        }
        Box(Modifier.tocable { m.abrir(Abierta.Buscar) }.flota().size(60.dp).clip(CircleShape).background(color.texto).semantics { contentDescription = "Añadir suscripción" }, Alignment.Center) { Icono("mas", color.fondo, lado = 24.dp) }
    }
}
@Composable
private fun WindowInsets.bottom() = this.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
