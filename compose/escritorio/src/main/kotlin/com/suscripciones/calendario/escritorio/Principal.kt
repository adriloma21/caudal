package com.suscripciones.calendario.escritorio

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import com.suscripciones.calendario.App
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.Aviso
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.lineasWidget
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.fuera.Toque
import com.suscripciones.calendario.ui.Atras
import com.suscripciones.calendario.ui.SistemaWindows
import com.suscripciones.calendario.ui.recurso
import java.awt.GraphicsEnvironment
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import java.net.URI
import java.time.YearMonth
import javax.swing.SwingUtilities
import javax.swing.Timer
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay

/**
 * El programa de Windows: la misma app del móvil en una ventana, y un icono junto al reloj que sigue ahí al cerrarla, para
 * avisar de los cobros y enseñar los próximos (lo que en el móvil hace el widget).
 *
 * `--oculto`: sin ventana, como al encender el ordenador. `--web`: abre además la versión del navegador.
 * `-Dcaudal.prueba=true`: datos inventados, aparte de los de verdad.
 */
fun main(args: Array<String>) {
    val prueba = System.getProperty("caudal.prueba") == "true"
    val carpeta = carpetaDeDatos().let { if (prueba) it.resolveSibling("${it.fileName}-prueba") else it }
    var ver by mutableStateOf("--oculto" !in args && "--web" !in args)
    var alFrente by mutableStateOf(0)
    fun enseñar() { ver = true; alFrente++ }
    val unica = UnaSola.tomar(carpeta) { SwingUtilities.invokeLater(::enseñar) } ?: return

    var bandejaDice: ((String) -> Unit)? = null
    var porDar by mutableStateOf(emptyList<Aviso>())
    var ultimo: Pair<Aviso, Long>? = null
    val cuenta = CajaDeArchivos(carpeta, CifradorDeWindows("caja"))
    val cliente = leerClienteGoogle(runCatching { String(recurso("google-escritorio.json")) }.getOrNull())
    val google = Google(
        cliente,
        { cuenta.leer("google") }, { cuenta.escribir("google", it) }, { SistemaWindows.abrir(it) },
    )
    val avisar: (Aviso) -> Unit = { a -> SwingUtilities.invokeLater { porDar = porDar + a } }
    val aparato = AparatoWindows(carpeta, prueba, google, { caja -> Avisos(caja, avisar).poner() })
    val modelo = Modelo(aparato, MainScope())
    modelo.alVolver(Permiso.SI)

    // cada minuto, los avisos que hayan llegado; cada hora, lo que se haya cambiado en el móvil
    var minutos = 0
    Timer(60_000) {
        modelo.mirarFecha()
        aparato.enDisco { aparato.ponerFuera() }
        if (++minutos % 60 == 0) modelo.nube.sincronizar()
    }.start()

    // la versión del navegador: queda atendiendo desde el principio, para que valga un marcador guardado
    val secretosWeb = CajaDeArchivos(carpeta.resolve("web-cuenta"), CifradorDeWindows("web-cuenta"))
    val ayudante = AyudanteWeb(
        CajaDeArchivos(carpeta.resolve("web"), CifradorDeWindows("web")), secretosWeb,
        { n -> runCatching { recurso("web/$n") }.getOrNull() },
        Google(cliente, { secretosWeb.leer("google") }, { secretosWeb.escribir("google", it) }, { SistemaWindows.abrir(it) }),
        prueba,
    )
    fun abrirEnElNavegador() {
        try { SistemaWindows.abrir(URI(ayudante.arrancar())) }
        catch (e: Exception) { e.printStackTrace(); bandejaDice?.invoke("No se ha podido abrir Caudal en el navegador.") }
    }
    runCatching { ayudante.arrancar() }.onFailure { it.printStackTrace() }
    if ("--web" in args) abrirEnElNavegador()

    // con datos inventados no se toca el arranque de Windows
    val arranque = System.getProperty("jpackage.app-path")?.takeIf { enWindows && !prueba }?.let { Arranque(it) }
    // la primera vez se deja puesto, que sin él no hay avisos; si se quita, no vuelve
    if (arranque != null && aparato.caja.leer("arranque") == null) { arranque.puesto = true; aparato.caja.escribir("arranque", "puesto") }

    application {
        val icono = remember { BitmapPainter(org.jetbrains.skia.Image.makeFromEncoded(recurso("caudal.png")).toComposeImageBitmap()) }
        val bandeja = rememberTrayState()
        bandejaDice = { bandeja.sendNotification(Notification("Caudal", it)) }
        LaunchedEffect(porDar) {
            val a = porDar.firstOrNull() ?: return@LaunchedEffect
            bandeja.sendNotification(Notification(a.titulo, a.texto))
            ultimo = a to System.currentTimeMillis()
            delay(4_000); porDar = porDar.drop(1)
        }
        fun salir() { ayudante.close(); modelo.soltar(); unica.close(); exitApplication() }

        Tray(icono, bandeja, tooltip = "Caudal", onAction = {
            enseñar()
            // pulsar un aviso recién llegado abre su cobro
            ultimo?.takeIf { System.currentTimeMillis() - it.second < 30_000 }?.let { (a, _) -> modelo.atender(Toque(a.sub, a.dia, null)) }
            ultimo = null
        }) {
            Item("Abrir Caudal", onClick = ::enseñar)
            Item("Abrir en el navegador", onClick = ::abrirEnElNavegador)
            val lineas = lineasWidget(modelo.datos.subs, modelo.hoy)
            if (lineas.isNotEmpty()) {
                Separator()
                Item("Queda por pagar este mes: ${dinero(lineas.filter { YearMonth.from(it.dia) == YearMonth.from(modelo.hoy) }.sumOf { it.centimos })}", enabled = false, onClick = { })
                for (l in lineas.take(6)) Item("${diaCorto(l.dia)} · ${l.nombre}${if (l.centimos > 0) " · ${dinero(l.centimos)}" else ""}", onClick = { enseñar(); modelo.atender(Toque(l.sub, l.dia, null)) })
            }
            Separator()
            if (arranque != null) {
                var puesto by remember { mutableStateOf(arranque.puesto) }
                CheckboxItem("Abrir al encender el ordenador", puesto, onCheckedChange = { arranque.puesto = it; puesto = it })
            }
            Item("Salir", onClick = ::salir)
        }

        if (ver) {
            val alto = remember { minOf(900, GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds.height) }
            val estado = rememberWindowState(size = DpSize(460.dp, alto.dp))
            Window(
                onCloseRequest = { ver = false; modelo.alSalir() }, title = if (prueba) "Caudal (prueba)" else "Caudal", icon = icono, state = estado,
                onKeyEvent = { it.key == Key.Escape && it.type == KeyEventType.KeyDown && Atras.volver() },
            ) {
                val movil = remember { MovilWindows(modelo, google, { window }, { estado.isMinimized = true }) }
                LaunchedEffect(alFrente) { estado.isMinimized = false; window.toFront(); window.requestFocus() }
                DisposableEffect(window) {
                    // como en el móvil: al volver se sincroniza y, pasado un minuto fuera, vuelve a pedir la huella
                    val respiro = Timer(250) { if (window.isFocused) modelo.preguntarSiHaceFalta(movil) }.apply { isRepeats = false }
                    val foco = object : WindowFocusListener {
                        override fun windowGainedFocus(e: WindowEvent?) { modelo.alEntrar(); modelo.alVolver(Permiso.SI); respiro.restart() }
                        override fun windowLostFocus(e: WindowEvent?) { respiro.stop(); modelo.alSalir() }
                    }
                    window.addWindowFocusListener(foco)
                    if (window.isFocused) foco.windowGainedFocus(null)
                    onDispose { respiro.stop(); window.removeWindowFocusListener(foco) }
                }
                Box(Modifier.fillMaxSize()) { App(modelo, movil) }
            }
        }
    }
}
