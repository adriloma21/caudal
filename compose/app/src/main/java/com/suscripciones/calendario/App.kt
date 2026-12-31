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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusProperties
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
import com.suscripciones.calendario.cobros.Accion
import com.suscripciones.calendario.cobros.Cobro
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Marca
import com.suscripciones.calendario.cobros.Situacion
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.cobrar
import com.suscripciones.calendario.cobros.cobrosDelMes
import com.suscripciones.calendario.cobros.desmarcar
import com.suscripciones.calendario.cobros.formasDePago
import com.suscripciones.calendario.cobros.gastoMensual
import com.suscripciones.calendario.cobros.marcar
import com.suscripciones.calendario.cobros.proximoDeTodas
import com.suscripciones.calendario.cobros.situar
import com.suscripciones.calendario.cobros.vistaDe
import com.suscripciones.calendario.datos.Actualizar
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.pantallas.PARADAS
import com.suscripciones.calendario.pantallas.Tour
import com.suscripciones.calendario.pantallas.Ajustes
import com.suscripciones.calendario.pantallas.ApartadoDeAjustes
import com.suscripciones.calendario.pantallas.Buscador
import com.suscripciones.calendario.pantallas.Candado
import com.suscripciones.calendario.pantallas.ContrasenaDeAntes
import com.suscripciones.calendario.pantallas.ContrasenaDeCopias
import com.suscripciones.calendario.pantallas.GuardarCopia
import com.suscripciones.calendario.pantallas.HayQueActualizar
import com.suscripciones.calendario.pantallas.HayVersionNueva
import com.suscripciones.calendario.pantallas.RestaurarCopia
import com.suscripciones.calendario.pantallas.Detalle
import com.suscripciones.calendario.pantallas.Lista
import com.suscripciones.calendario.pantallas.Notas
import com.suscripciones.calendario.pantallas.Pagado
import com.suscripciones.calendario.pantallas.Pagos
import com.suscripciones.calendario.pantallas.Proximo
import com.suscripciones.calendario.pantallas.RepasoDeSubs
import com.suscripciones.calendario.pantallas.Rellenar
import com.suscripciones.calendario.pantallas.Topar
import com.suscripciones.calendario.pantallas.Varias
import com.suscripciones.calendario.pantallas.Versiones
import com.suscripciones.calendario.pantallas.patrimonio.ContenidoHoja
import com.suscripciones.calendario.pantallas.patrimonio.DetalleInversion
import com.suscripciones.calendario.pantallas.patrimonio.PestanaPatrimonio
import com.suscripciones.calendario.pantallas.patrimonio.colorDe
import com.suscripciones.calendario.pantallas.patrimonio.tituloDe
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.cobros.tocaRepaso
import com.suscripciones.calendario.ui.Hitos
import com.suscripciones.calendario.ui.LocalHitos
import com.suscripciones.calendario.ui.hito
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.AlVolver
import com.suscripciones.calendario.ui.CLARA
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Hoja
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalOrigen
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.LocalTapada
import com.suscripciones.calendario.ui.OSCURA
import com.suscripciones.calendario.ui.Origen
import com.suscripciones.calendario.ui.Pliego
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Problema
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.anchoDePantalla
import com.suscripciones.calendario.ui.recordarDedo
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.vivo
import java.time.YearMonth
import kotlinx.coroutines.delay
import com.suscripciones.calendario.ui.APARATO

@Composable
fun App(m: Modelo, movil: Movil) {
    // el ejemplo se ve encima de lo tuyo; si la app se ha bloqueado, primero hay que desbloquearla
    val visto = m.ejemploAbierto?.takeIf { !m.tapada && !m.obligada } ?: m
    // con la app bloqueada, el tour espera detrás del candado
    val paso = m.tour?.takeIf { !m.tapada && !m.obligada }
    val hitos = remember { Hitos() }
    LaunchedEffect(m) { if (!m.obligada) m.estrenar() }
    // acabado el tour, Patrimonio vuelve a ir por donde se deje
    LaunchedEffect(m.tour == null) { if (m.tour == null) hitos.dentro = null }
    CompositionLocalProvider(LocalHitos provides hitos) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.detras(paso != null)) { key(visto) { Pantalla(visto, movil, velada = paso != null) } }
            if (paso != null) {
                val oscura = when (m.datos.tema) { Tema.SISTEMA -> isSystemInDarkTheme(); Tema.CLARO -> false; Tema.OSCURO -> true }
                fun ir(i: Int) = with(PARADAS[i]) { hitos.dentro = dentro; m.irEnElTour(i, pestana, deVerdad, abre) }
                CompositionLocalProvider(LocalPaleta provides if (oscura) OSCURA else CLARA) {
                    Tour(paso, listOf(visto, visto.pila, visto.patrimonio), visto.abierta != null, hitos, ::ir, m::acabarTour) { m.acabarTour(); m.pestana = Pestana.AJUSTES; hitos.buscado = listOf("copia") }
                }
            }
        }
    }
}

@Composable
private fun Pantalla(m: Modelo, movil: Movil, velada: Boolean) {
    val oscura = when (m.datos.tema) { Tema.SISTEMA -> isSystemInDarkTheme(); Tema.CLARO -> false; Tema.OSCURO -> true }
    val secreto = m.datos.bloqueo || m.privado || m.pila.any { it == Abierta.Contrasena || it == Abierta.ContrasenaAntigua || it == Abierta.GuardarCopia || it == Abierta.Restaurar }
    LaunchedEffect(secreto) { movil.ocultar(secreto) }
    LaunchedEffect(m.privado) { movil.impedirCapturas(m.privado) }
    LaunchedEffect(m.pestana) { if (m.pestana == Pestana.PATRIMONIO || m.pestana == Pestana.AJUSTES) m.abrirBoveda() }
    LaunchedEffect(m.enPatrimonio, m.privado, m.tapada) { if (m.enPatrimonio && !m.tapada) m.patrimonio?.alMirar(); if (m.privado && m.cerrada) m.preguntarSiHaceFalta(movil) }
    LaunchedEffect(m.pedir) { if (m.pedir) { m.pedir = false; movil.pedirPermiso() } }
    LaunchedEffect(m) { while (true) { m.mirarFecha(); delay(60_000) } }
    val color = if (oscura) OSCURA else CLARA; val subs = m.datos.subs; val hoy = m.hoy
    val cobrosDe = remember(subs, hoy) { val hechos = HashMap<YearMonth, List<Cobro>>(); { mes: YearMonth -> hechos.getOrPut(mes) { cobrosDelMes(subs, mes, hoy) } } }
    val origen = remember { Origen() }
    CompositionLocalProvider(LocalPaleta provides color, LocalTapada provides m.tapada, LocalOrigen provides origen) {
        val siguiente = remember(subs, hoy) { proximoDeTodas(subs, hoy) }.takeIf { m.pestana == Pestana.CALENDARIO }
        // Patrimonio se queda como estaba al ir a otra pestaña y volver: por dónde iba y lo elegido dentro
        val rolloPatrimonio = rememberScrollState(); val dePatrimonio = rememberSaveableStateHolder()
        val rollo = if (m.pestana == Pestana.PATRIMONIO) rolloPatrimonio else key(m.pestana) { rememberScrollState() }
        // mientras el próximo cobro toca el borde de arriba, su color llega hasta la hora
        var altoProximo by remember { mutableIntStateOf(0) }; val altoHora = WindowInsets.safeDrawing.getTop(LocalDensity.current)
        val alBorde by remember(siguiente == null, altoHora) { derivedStateOf { siguiente != null && rollo.value < altoProximo - altoHora } }
        // la ficha también llega hasta la hora
        val ficha = (if (m.cerrando) m.pila.dropLast(1) else m.pila).firstNotNullOfOrNull { a ->
            when (a) { is Abierta.Detalle -> subs.find { it.id == a.id }?.let { color.vivo(it.aspecto) }; is Abierta.DePatrimonio -> (a.hoja as? HojaPatrimonio.Inversion)?.let { h -> m.patrimonio?.patrimonio?.activos?.find { it.id == h.id } }?.let { colorDe(it) }; else -> null }
        }
        val arriba = if (ficha != null && !m.tapada) tintaSobre(ficha) == Color.White else if (alBorde && !m.tapada && !m.obligada && siguiente != null) tintaSobre(color.vivo(siguiente.sub.aspecto)) == Color.White else oscura
        // el candado invierte los colores
        // bajo el velo del tour, todo es oscuro
        LaunchedEffect(arriba, oscura, m.cerrada, velada) { if (m.cerrada) movil.pintarBarras(!oscura, !oscura) else movil.pintarBarras(arriba || velada, oscura || velada) }
        var pagado by remember { mutableStateOf<Cobro?>(null) }
        AlVolver(m.pestana != Pestana.CALENDARIO) { m.pestana = Pestana.CALENDARIO }
        AlVolver(m.ejemplo && m.pestana == Pestana.CALENDARIO) { m.salirDelEjemplo() }
        Box(Modifier.fillMaxSize().background(color.fondo).recordarDedo(origen).detras(m.tapada)) {
            Box(Modifier.fillMaxSize().detras(m.abierta != null || m.obligada), Alignment.TopCenter) {
                key(m.pestana) {
                    Column(Modifier.fillMaxSize().verticalScroll(rollo).padding(bottom = if (m.ejemplo) 164.dp else 104.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (siguiente != null) Proximo(siguiente, hoy, Modifier.onSizeChanged { altoProximo = it.height }.hito("proximo"), { m.abrir(Abierta.Detalle(it.sub.id, it.dia)) }) { c ->
                            m.cambiarSub(c.sub.id) { marcar(it, c.dia, Estado.PAGADO) }; pagado = c
                        }
                        val lados = if (siguiente != null) WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom) else WindowInsets.safeDrawing
                        Column(Modifier.windowInsetsPadding(lados).padding(if (m.pestana == Pestana.CALENDARIO) 8.dp else 20.dp, if (siguiente != null) 16.dp else 32.dp).widthIn(max = 464.dp).fillMaxWidth(), Arrangement.spacedBy(if (m.pestana == Pestana.CALENDARIO) 16.dp else 32.dp)) {
                            if (m.problema.isNotEmpty()) Problema(m.problema)
                            if (m.actualizar == Actualizar.AVISAR) m.publicada?.let { HayVersionNueva(it.ultima, m::dejarVersion) }
                            if (m.pestana != Pestana.AJUSTES && m.nube.enlace != null) {
                                if (m.nube.choque != null) Problema("La copia de Drive no coincide con este ${APARATO}. Elige cuál conservar.") { m.verCopiaDeDrive() }
                                else if (m.nube.problema == Motivo.SIN_PERMISO) Problema("La copia en Drive está parada. Vuelve a conectar tu cuenta.") { m.verCopiaDeDrive() }
                                else if (m.nube.problema == Motivo.CIFRADA) Problema("La copia en Drive está parada. Falta su contraseña.") { m.verCopiaDeDrive() }
                                else if (m.nube.problema == Motivo.SIN_CONTRASENA) Problema("La copia en Drive está parada. Ponle una contraseña.") { m.verCopiaDeDrive() }
                                else if (m.nube.problema == Motivo.ANTIGUA) Problema("La copia en Drive está parada. Una copia de antes tiene otra contraseña.") { m.verCopiaDeDrive() }
                            }
                            when (m.pestana) {
                                Pestana.CALENDARIO -> {
                                    Calendario(cobrosDe, hoy) { m.abrir(Abierta.Detalle(it.sub.id, it.dia)) }
                                    if (subs.isEmpty()) {
                                        Principal("Añade tu primera suscripción", Modifier.align(Alignment.CenterHorizontally)) { m.abrir(Abierta.Buscar) }
                                        if (!m.ejemplo) Boton("Ver un ejemplo", Modifier.align(Alignment.CenterHorizontally)) { m.verEjemplo() }
                                    }
                                }
                                Pestana.LISTA -> Lista(
                                    subs, hoy, m.datos.tope, { m.abrir(Abierta.Detalle(it.id)) }, { m.abrir(Abierta.Tope) }, { m.abrir(Abierta.Estadisticas) }, { m.abrir(Abierta.Pagos) }, if (m.ejemplo) null else m::verEjemplo,
                                    { m.abrir(Abierta.Repaso) }, if (m.tocaRepaso) m::aplazarRepaso else null,
                                )
                                Pestana.PATRIMONIO -> {
                                    if (m.sinLlave) Suave("Tu ${APARATO} no tiene PIN ni huella, así que cualquiera que lo coja puede ver esto.", tamano = 14.sp)
                                    if (m.patrimonioIlegible) { Problema("Este ${APARATO} no puede descifrar el patrimonio guardado."); Suave("Si tenías copia en Drive, empieza de nuevo y ábrela con tu contraseña desde Ajustes. Lo de ahora se deja aparte, sin borrarlo."); Boton("Empezar de nuevo", alTocar = m::empezarPatrimonio) }
                                    else m.patrimonio?.let {
                                        dePatrimonio.SaveableStateProvider("patrimonio") { PestanaPatrimonio(it, rollo) }
                                        if (it.patrimonio.vacio && !m.ejemplo) Boton("Ver un ejemplo", Modifier.align(Alignment.CenterHorizontally)) { m.verEjemplo() }
                                    }
                                }
                                Pestana.AJUSTES -> Ajustes(m)
                            }
                        }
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
            m.pila.forEachIndexed { i, que -> key(i) { val ultima = i == m.pila.lastIndex; Box(Modifier.fillMaxSize().detras(!ultima)) { Abierto(que, m, movil, subs, ultima && m.cerrando) } } }
        }
        if (m.tapada) Candado(m.cerrada, m.datos.bloqueo, { m.desbloquear(movil) }) { if (m.datos.bloqueo) movil.irse() else m.salirDePatrimonio() }
    }
}

/** Con algo encima, esto ni se lee ni recibe teclas, tampoco las de un teclado conectado al móvil. */
private fun Modifier.detras(si: Boolean) = if (si) focusProperties { onEnter = { cancelFocusChange() } }.focusGroup().onPreviewKeyEvent { true }.clearAndSetSemantics { } else this

@Composable
private fun Abierto(que: Abierta, m: Modelo, movil: Movil, subs: List<Suscripcion>, cerrando: Boolean) {
    // al eliminarla ya no está, pero se sigue viendo mientras baja la hoja
    val ultima = remember(que) { arrayOfNulls<Suscripcion>(1) }
    val sub = (que as? Abierta.Detalle)?.let { d -> subs.find { it.id == d.id } ?: ultima[0] }?.also { ultima[0] = it }
    val titulo = when (que) { Abierta.Estadisticas -> "Estadísticas"; Abierta.Repaso -> "Repaso"; Abierta.Tope -> "Tope al mes"; Abierta.Pagos -> "Tarjetas y cuentas"; Abierta.Versiones -> "Versiones anteriores"; Abierta.Contrasena -> "Contraseña de la copia"; Abierta.ContrasenaAntigua -> "Copia de antes"; Abierta.GuardarCopia -> "Guardar en un archivo"; Abierta.Restaurar -> "Restaurar copia"; Abierta.Notas -> "Novedades"; is Abierta.DeAjustes -> que.titulo; is Abierta.Rellenar -> que.titulo; Abierta.Buscar -> "Nueva suscripción"; Abierta.Varias -> "Varias de golpe"; is Abierta.Detalle -> sub?.nombre ?: ""; is Abierta.DePatrimonio -> m.patrimonio?.let { tituloDe(que.hoja, it) }.orEmpty() }
    if (que is Abierta.DePatrimonio) return DePatrimonio(que.hoja, que, titulo, m, cerrando)
    if (que is Abierta.Detalle) {
        if (sub == null) return LaunchedEffect(que) { m.cerrada() }
        key(que) { Pliego(titulo, LocalPaleta.current.vivo(sub.aspecto), cerrando, m::cerrar, m::cerrada) { DetalleDe(sub, que, m) } }
    } else Hoja(titulo, que, cerrando, m::cerrar, m::cerrada, desplaza = que != Abierta.Buscar) {
        if (que == Abierta.Buscar) Buscador(m.marcadas, m::elegirVarias, m::marcar, m::seguirConLasMarcadas, m::nueva)
        else if (que == Abierta.Varias) Varias(m.varias, m.intentosVarias, m.hoy, m::escribirRapida, m::quitarRapida, m::guardarVarias)
        else if (que is Abierta.Rellenar) m.formulario?.let { f ->
            val v = remember(f, subs, m.datos.tope, m.cambios, m.hoy) { vistaDe(f, subs, m.datos.tope, m.cambios, m.hoy) }
            val formas = remember(subs, m.hoy) { formasDePago(subs, m.hoy) }
            Rellenar(f, v, formas, m.sinCambios, m.hoy, m::pedirCambios, m::guardarFormulario, m::escribir)
        } else if (que == Abierta.Estadisticas) Pagado(subs, m.hoy) { m.encima(Abierta.Detalle(it.id)) }
        else if (que == Abierta.Repaso) {
            // hecho el repaso, el siguiente se cuenta desde hoy
            val proximo = tocaRepaso(subs, m.datos.repasoCada, m.datos.repasoDesde, m.datos.repasoAplazado)
            RepasoDeSubs(subs, m.hoy, m.datos.repasoCada, proximo, m::repasar, m::acabarRepaso) { m.encima(Abierta.Detalle(it.id)) }
        }
        else if (que == Abierta.Pagos) Pagos(subs, m.hoy) { m.encima(Abierta.Detalle(it.id)) }
        else if (que == Abierta.Tope) Topar(m.datos.tope, remember(subs, m.hoy) { gastoMensual(subs, m.hoy) }, m::ponerTope)
        else if (que == Abierta.Versiones) m.historial?.let { Versiones(it, m, m::cerrar) }
        else if (que == Abierta.Contrasena) ContrasenaDeCopias(m, m::cerrar)
        else if (que == Abierta.ContrasenaAntigua) ContrasenaDeAntes(m.nube, m::cerrar)
        else if (que == Abierta.GuardarCopia) GuardarCopia(m, movil, m::cerrar)
        else if (que == Abierta.Restaurar) RestaurarCopia(m, m::cerrar)
        else if (que == Abierta.Notas) Notas(m.notas, m.version)
        else if (que is Abierta.DeAjustes) ApartadoDeAjustes(que, m, movil)
    }
}

@Composable
private fun DePatrimonio(h: HojaPatrimonio, llave: Any, titulo: String, m: Modelo, cerrando: Boolean) {
    val mesa = m.patrimonio ?: return LaunchedEffect(llave) { m.cerrada() }
    if (h !is HojaPatrimonio.Inversion) return Hoja(titulo, llave, cerrando, m::cerrar, m::cerrada, desplaza = h != HojaPatrimonio.Buscar) { ContenidoHoja(h, mesa) }
    // al eliminarla ya no está, pero se sigue viendo mientras se cierra
    val ultima = remember(llave) { arrayOfNulls<Activo>(1) }
    val a = (mesa.patrimonio.activos.find { it.id == h.id } ?: ultima[0])?.also { ultima[0] = it } ?: return LaunchedEffect(llave) { m.cerrada() }
    key(llave) { Pliego(titulo.ifEmpty { a.nombre }, colorDe(a), cerrando, m::cerrar, m::cerrada) { DetalleInversion(a, mesa) } }
}

@Composable
private fun ColumnScope.DetalleDe(sub: Suscripcion, que: Abierta.Detalle, m: Modelo) =
    Detalle(
        sub, que.dia, m.hoy, m::cerrar,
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
        { persona, dias, pagado -> m.cambiarSub(sub.id) { cobrar(it, persona, dias, pagado) } },
        { yo -> m.cambiarSub(sub.id) { it.copy(laPago = yo) } },
        { m.cambiar { d -> d.copy(subs = d.subs.filter { it.id != sub.id }) }; m.cerrar() },
    )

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
            Box(Modifier.hito("mas").tocable { if (apunta) m.patrimonio?.abrir(HojaPatrimonio.Buscar) else m.abrir(Abierta.Buscar) }.size(56.dp, 52.dp).clip(RoundedCornerShape(16.dp)).background(color.texto).semantics { contentDescription = if (apunta) "Apuntar una compra" else "Añadir suscripción" }, Alignment.Center) { Icono("mas", color.fondo, lado = 24.dp) }
        }
    }
}
@Composable
private fun WindowInsets.bottom() = this.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
