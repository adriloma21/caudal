package com.suscripciones.calendario

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.calendario.Calendario
import com.suscripciones.calendario.cobros.Cobro
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.cobrosDelMes
import com.suscripciones.calendario.cobros.desmarcar
import com.suscripciones.calendario.cobros.marcar
import com.suscripciones.calendario.cobros.proximoDeTodas
import com.suscripciones.calendario.comun.HojaDe
import com.suscripciones.calendario.comun.LoAbierto
import com.suscripciones.calendario.comun.avisoDeLaCopia
import com.suscripciones.calendario.comun.emblemaDe
import com.suscripciones.calendario.datos.Actualizar
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.pantallas.Ajustes
import com.suscripciones.calendario.comun.ApartadoDeAjustes
import com.suscripciones.calendario.pantallas.Candado
import com.suscripciones.calendario.pantallas.Detalle
import com.suscripciones.calendario.pantallas.HayQueActualizar
import com.suscripciones.calendario.pantallas.HayVersionNueva
import com.suscripciones.calendario.pantallas.Lista
import com.suscripciones.calendario.pantallas.Proximo
import com.suscripciones.calendario.pantallas.Tour
import com.suscripciones.calendario.pantallas.patrimonio.DetalleInversion
import com.suscripciones.calendario.pantallas.patrimonio.PestanaPatrimonio
import com.suscripciones.calendario.pantallas.patrimonio.tituloDe
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.ui.APARATO
import com.suscripciones.calendario.ui.AlVolver
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CLARA
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Hitos
import com.suscripciones.calendario.ui.Hoja
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalHitos
import com.suscripciones.calendario.ui.LocalOrigen
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.LocalTapada
import com.suscripciones.calendario.ui.OSCURA
import com.suscripciones.calendario.ui.Origen
import com.suscripciones.calendario.ui.Paleta
import com.suscripciones.calendario.ui.Pliego
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Problema
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.anchoDePantalla
import com.suscripciones.calendario.ui.fondoDe
import com.suscripciones.calendario.ui.hito
import com.suscripciones.calendario.ui.recordarDedo
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.vivo
import java.time.YearMonth
import kotlinx.coroutines.delay

@Composable
fun App(m: Modelo, movil: Movil) {
    // el ejemplo se ve encima de lo tuyo; si la app se ha bloqueado, primero hay que desbloquearla
    val visto = m.ejemploAbierto?.takeIf { !m.tapada && !m.obligada } ?: m
    // con la app bloqueada, el tour espera detrás del candado
    val paso = m.tour?.takeIf { !m.tapada && !m.obligada }
    val hitos = remember { Hitos() }
    LaunchedEffect(m) { if (!m.obligada) m.estrenar() }
    CompositionLocalProvider(LocalHitos provides hitos) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.detras(paso != null)) { key(visto) { Pantalla(visto, movil, velada = paso != null) } }
            if (paso != null) {
                CompositionLocalProvider(LocalPaleta provides if (oscura(m)) OSCURA else CLARA) {
                    Tour(paso, listOf(visto, visto.pila, visto.patrimonio), visto.abierta != null, hitos, m::irEnElTour, m::acabarTour) { m.acabarTour(); m.pestana = Pestana.AJUSTES; hitos.buscado = listOf("copia") }
                }
            }
        }
    }
}

@Composable
private fun oscura(m: Modelo) = when (m.datos.ajustes.tema) { Tema.SISTEMA -> isSystemInDarkTheme(); Tema.CLARO -> false; Tema.OSCURO -> true }

/** Dónde se escribe la contraseña de la copia. */
private val CON_CONTRASENA = setOf(Abierta.Hoja.CONTRASENA, Abierta.Hoja.GUARDAR_COPIA, Abierta.Hoja.RESTAURAR)

/** Lo que la app le pide al móvil según lo que se ve. */
@Composable
private fun Efectos(m: Modelo, movil: Movil) {
    val secreto = m.datos.ajustes.bloqueo || m.privado || m.pila.any { it in CON_CONTRASENA }
    LaunchedEffect(secreto) { movil.ocultar(secreto) }
    LaunchedEffect(m.privado) { movil.impedirCapturas(m.privado) }
    LaunchedEffect(m.pestana) { if (m.pestana == Pestana.PATRIMONIO || m.pestana == Pestana.AJUSTES) m.abrirBoveda() }
    LaunchedEffect(m.enPatrimonio, m.privado, m.tapada) { if (m.enPatrimonio && !m.tapada) m.patrimonio?.alMirar(); if (m.privado && m.cerrada) m.preguntarSiHaceFalta(movil) }
    LaunchedEffect(m.pedir) { if (m.pedir) { m.pedir = false; movil.pedirPermiso() } }
    LaunchedEffect(m) { while (true) { m.mirarFecha(); delay(60_000) } }
    AlVolver(m.pestana != Pestana.CALENDARIO) { m.pestana = Pestana.CALENDARIO }
    AlVolver(m.ejemplo && m.pestana == Pestana.CALENDARIO) { m.salirDelEjemplo() }
}

/** El color de la ficha abierta, que llega hasta la hora. */
private fun fondoDeLaFicha(m: Modelo, color: Paleta): Color? = (if (m.cerrando) m.pila.dropLast(1) else m.pila).firstNotNullOfOrNull { a ->
    when (a) {
        is Abierta.Detalle -> m.datos.subs.find { it.id == a.id }?.let { color.vivo(it.aspecto) }
        is Abierta.DePatrimonio -> (a.hoja as? HojaPatrimonio.Inversion)?.let { h -> m.patrimonio?.patrimonio?.activos?.find { it.id == h.id } }?.let { color.fondoDe(emblemaDe(it)) }
        is Abierta.DeAjustes, is Abierta.Comun -> null
    }
}

@Composable
private fun Pantalla(m: Modelo, movil: Movil, velada: Boolean) {
    Efectos(m, movil)
    val oscura = oscura(m); val color = if (oscura) OSCURA else CLARA; val subs = m.datos.subs; val origen = remember { Origen() }
    CompositionLocalProvider(LocalPaleta provides color, LocalTapada provides m.tapada, LocalOrigen provides origen) {
        val siguiente = remember(subs, m.hoy) { proximoDeTodas(subs, m.hoy) }.takeIf { m.pestana == Pestana.CALENDARIO }
        // Patrimonio se queda como estaba al ir a otra pestaña y volver: por dónde iba y lo elegido dentro
        val rolloPatrimonio = rememberScrollState(); val dePatrimonio = rememberSaveableStateHolder()
        val rollo = if (m.pestana == Pestana.PATRIMONIO) rolloPatrimonio else key(m.pestana) { rememberScrollState() }
        // mientras el próximo cobro toca el borde de arriba, su color llega hasta la hora
        var altoProximo by remember { mutableIntStateOf(0) }; val altoHora = WindowInsets.safeDrawing.getTop(LocalDensity.current)
        val alBorde by remember(siguiente == null, altoHora) { derivedStateOf { siguiente != null && rollo.value < altoProximo - altoHora } }
        val bajoLaHora = if (m.tapada) null else fondoDeLaFicha(m, color) ?: siguiente?.takeIf { alBorde && !m.obligada }?.let { color.vivo(it.sub.aspecto) }
        val arriba = bajoLaHora?.let { tintaSobre(it) == Color.White } ?: oscura
        // el candado invierte los colores; bajo el velo del tour, todo es oscuro
        LaunchedEffect(arriba, oscura, m.cerrada, velada) { if (m.cerrada) movil.pintarBarras(!oscura, !oscura) else movil.pintarBarras(arriba || velada, oscura || velada) }
        var pagado by remember { mutableStateOf<Cobro?>(null) }
        Box(Modifier.fillMaxSize().background(color.fondo).recordarDedo(origen).detras(m.tapada)) {
            Box(Modifier.fillMaxSize().detras(m.abierta != null || m.obligada), Alignment.TopCenter) {
                key(m.pestana) {
                    Column(Modifier.fillMaxSize().verticalScroll(rollo).padding(bottom = if (m.ejemplo) 164.dp else 104.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (siguiente != null) Proximo(siguiente, m.hoy, Modifier.onSizeChanged { altoProximo = it.height }.hito("proximo"), { m.abrir(Abierta.Detalle(it.sub.id, it.dia)) }) { c ->
                            m.cambiarSub(c.sub.id) { marcar(it, c.dia, Estado.PAGADO) }; pagado = c
                        }
                        DeLaPestana(m, siguiente != null) { patrimonio -> dePatrimonio.SaveableStateProvider("patrimonio") { PestanaPatrimonio(m, patrimonio, rollo) } }
                    }
                }
                // que lo que se desplaza no se mezcle con la hora
                if (!alBorde) Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(color.fondo).windowInsetsTopHeight(WindowInsets.safeDrawing))
                Column(Modifier.align(Alignment.BottomCenter)) {
                    pagado?.let { c -> Hecho("${c.sub.nombre}, pagado", c, { pagado = null }) { m.cambiarSub(c.sub.id) { desmarcar(it, c.dia) }; pagado = null } }
                    if (m.ejemplo) FranjaDeEjemplo(m::salirDelEjemplo)
                    Barra(m)
                }
            }
            // lo que ya estaba abierto se puede acabar, y la copia se guarda encima
            if (m.obligada) Box(Modifier.fillMaxSize().detras(m.abierta != null)) { HayQueActualizar(m, movil::irse) }
            m.pila.forEachIndexed { i, que -> key(i) { val ultima = i == m.pila.lastIndex; Box(Modifier.fillMaxSize().detras(!ultima)) { Abierto(que, m, movil, ultima && m.cerrando) } } }
        }
        if (m.tapada) Candado(m.cerrada, m.datos.ajustes.bloqueo, { m.desbloquear(movil) }) { if (m.datos.ajustes.bloqueo) movil.irse() else m.salirDePatrimonio() }
    }
}

/** Los avisos y lo que toca en cada pestaña. `bajoProximo`: va debajo del próximo cobro, que ya deja sitio a la hora. */
@Composable
private fun DeLaPestana(m: Modelo, bajoProximo: Boolean, patrimonio: @Composable (ModeloPatrimonio) -> Unit) {
    val calendario = m.pestana == Pestana.CALENDARIO
    val lados = if (bajoProximo) WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom) else WindowInsets.safeDrawing
    Column(Modifier.windowInsetsPadding(lados).padding(if (calendario) 8.dp else 20.dp, if (bajoProximo) 16.dp else 32.dp).widthIn(max = 464.dp).fillMaxWidth(), Arrangement.spacedBy(if (calendario) 16.dp else 32.dp)) {
        if (m.problema.isNotEmpty()) Problema(m.problema)
        if (m.actualizar == Actualizar.AVISAR) m.publicada?.let { HayVersionNueva(it.ultima, m::dejarVersion) }
        if (m.pestana != Pestana.AJUSTES) avisoDeLaCopia(m.nube)?.let { Problema(it) { m.verCopiaDeDrive() } }
        when (m.pestana) {
            Pestana.CALENDARIO -> DelMes(m)
            Pestana.LISTA -> Lista(m)
            Pestana.PATRIMONIO -> DePatrimonio(m, patrimonio)
            Pestana.AJUSTES -> Ajustes(m)
        }
    }
}

@Composable
private fun ColumnScope.DelMes(m: Modelo) {
    val subs = m.datos.subs; val hoy = m.hoy
    val cobrosDe = remember(subs, hoy) { val hechos = HashMap<YearMonth, List<Cobro>>(); { mes: YearMonth -> hechos.getOrPut(mes) { cobrosDelMes(subs, mes, hoy) } } }
    Calendario(cobrosDe, hoy) { m.abrir(Abierta.Detalle(it.sub.id, it.dia)) }
    if (subs.isNotEmpty()) return
    Principal("Añade tu primera suscripción", Modifier.align(Alignment.CenterHorizontally)) { m.abrir(Abierta.Hoja.BUSCAR) }
    if (!m.ejemplo) Boton("Ver un ejemplo", Modifier.align(Alignment.CenterHorizontally)) { m.verEjemplo() }
}

@Composable
private fun DePatrimonio(m: Modelo, pintar: @Composable (ModeloPatrimonio) -> Unit) {
    if (m.sinLlave) Suave("Tu $APARATO no tiene PIN ni huella, así que cualquiera que lo coja puede ver esto.", tamano = 14.sp)
    if (!m.patrimonioIlegible) { m.patrimonio?.let { pintar(it) }; return }
    Problema("Este $APARATO no puede descifrar el patrimonio guardado.")
    Suave("Si tenías copia en Drive, empieza de nuevo y ábrela con tu contraseña desde Ajustes. Lo de ahora se deja aparte, sin borrarlo.")
    Boton("Empezar de nuevo", alTocar = m::empezarPatrimonio)
}

/** Con algo encima, esto ni se lee ni recibe teclas, tampoco las de un teclado conectado al móvil. */
private fun Modifier.detras(si: Boolean) = if (si) focusProperties { onEnter = { cancelFocusChange() } }.focusGroup().onPreviewKeyEvent { true }.clearAndSetSemantics { } else this

@Composable
private fun Abierto(que: Abierta, m: Modelo, movil: Movil, cerrando: Boolean) = when (que) {
    is Abierta.Detalle -> MientrasCierra(que, m.datos.subs.find { it.id == que.id }, m) { sub ->
        Pliego(sub.nombre, LocalPaleta.current.vivo(sub.aspecto), cerrando, m::cerrar, m::cerrada) { Detalle(m, sub, que.dia) }
    }
    is Abierta.DePatrimonio -> MientrasCierra(que, m.patrimonio, m) { mesa ->
        val hoja = que.hoja
        if (hoja is HojaPatrimonio.Inversion) MientrasCierra(que, mesa.patrimonio.activos.find { it.id == hoja.id }, m) { a ->
            Pliego(a.nombre, LocalPaleta.current.fondoDe(emblemaDe(a)), cerrando, m::cerrar, m::cerrada) { DetalleInversion(a, mesa) }
        } else Hoja(tituloDe(hoja, mesa), que, cerrando, m::cerrar, m::cerrada, desplaza = hoja != HojaPatrimonio.Buscar) { HojaDe(hoja, mesa) }
    }
    is Abierta.DeAjustes -> Hoja(que.titulo, que, cerrando, m::cerrar, m::cerrada) { Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) { ApartadoDeAjustes(que, m, movil) } }
    is Abierta.Comun -> Hoja(que.titulo, que, cerrando, m::cerrar, m::cerrada, desplaza = que != Abierta.Hoja.BUSCAR) { LoAbierto(que, m, movil) }
}

private class Ultimo<T : Any> { var visto: T? = null }
/** Al eliminarlo ya no está, pero se sigue viendo mientras baja la hoja. */
@Composable
private fun <T : Any> MientrasCierra(llave: Any, ahora: T?, m: Modelo, contenido: @Composable (T) -> Unit) = key(llave) {
    val ultimo = remember { Ultimo<T>() }
    val visto = ahora ?: ultimo.visto
    ultimo.visto = visto
    if (visto == null) LaunchedEffect(Unit) { m.cerrada() } else contenido(visto)
}

/** Lo que se acaba de hacer, unos segundos, por si no se quería. */
@Composable
private fun Hecho(texto: String, llave: Any, alAcabar: () -> Unit, alDeshacer: () -> Unit) {
    val color = LocalPaleta.current; val fin by rememberUpdatedState(alAcabar)
    // quien usa un lector de pantalla necesita más tiempo, y Android sabe cuánto
    val avisos = LocalAccessibilityManager.current
    LaunchedEffect(llave) { delay(avisos?.calculateRecommendedTimeoutMillis(5000, containsText = true, containsControls = true) ?: 5000); fin() }
    Row(Modifier.padding(16.dp, 8.dp).widthIn(max = 464.dp).fillMaxWidth().clip(CONTROL).background(color.texto).heightIn(min = 54.dp).padding(start = 18.dp, end = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
        Texto(texto, Modifier.weight(1f), color = color.fondo, lineas = 1)
        Box(Modifier.tocable(alTocar = alDeshacer).heightIn(min = 48.dp).padding(horizontal = 12.dp), Alignment.Center) { Texto("Deshacer", color = color.fondo, peso = 700) }
    }
}

/** Que se note que lo que se ve es inventado, y cómo salir. */
@Composable
private fun FranjaDeEjemplo(alSalir: () -> Unit) {
    val color = LocalPaleta.current
    Row(Modifier.padding(16.dp, 8.dp).widthIn(max = 464.dp).fillMaxWidth().clip(CONTROL).background(color.marcador).heightIn(min = 52.dp).padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Texto("Ejemplo · datos inventados", Modifier.weight(1f), color = color.sobreMarcador, peso = 600, lineas = 2)
        Box(Modifier.tocable(alTocar = alSalir).heightIn(min = 48.dp).padding(horizontal = 12.dp), Alignment.Center) { Texto("Salir", color = color.sobreMarcador, peso = 700) }
    }
}

/** La navegación de abajo. */
@Composable
private fun Barra(m: Modelo) {
    val color = LocalPaleta.current
    // con la letra del móvil muy grande, los cuatro nombres no cabrían
    val cabe = (((minOf(anchoDePantalla(), 520) - 88) / 4f) / 73).coerceIn(.8f, 1.15f)
    val letra = 13.sp * minOf(1f, cabe / LocalDensity.current.fontScale)
    Column(Modifier.fillMaxWidth().background(color.fondo), horizontalAlignment = Alignment.CenterHorizontally) {
        Raya()
        Row(Modifier.windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout).bottom()).widthIn(max = 520.dp).fillMaxWidth().padding(8.dp, 6.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            for (p in Pestana.entries) {
                val si = m.pestana == p; val tinta = if (si) color.texto else color.textoSuave
                Column(Modifier.weight(1f).hito("pestana-${p.name}").tocable(rol = Role.Tab) { m.pestana = p }.semantics { selected = si }.height(54.dp), Arrangement.spacedBy(3.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                    Icono(p.icono, tinta, lado = 23.dp, grosor = if (si) 2.25f else 1.75f); Texto(p.nombre, tamano = letra, color = tinta, peso = if (si) 700 else 500, lineas = 1, alto = 1.2f)
                }
            }
            val apunta = m.enPatrimonio && m.patrimonio != null
            Box(Modifier.hito("mas").tocable { if (apunta) m.patrimonio?.abrir(HojaPatrimonio.Buscar) else m.abrir(Abierta.Hoja.BUSCAR) }.size(56.dp, 52.dp).clip(RoundedCornerShape(16.dp)).background(color.texto).semantics { contentDescription = if (apunta) "Apuntar una compra" else "Añadir suscripción" }, Alignment.Center) { Icono("mas", color.fondo, lado = 24.dp) }
        }
    }
}
@Composable
private fun WindowInsets.bottom() = this.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
