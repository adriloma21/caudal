package com.suscripciones.calendario.escritorio

import com.suscripciones.calendario.Excel
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.datos.TOPE_COPIA
import com.suscripciones.calendario.datos.leerHasta
import com.suscripciones.calendario.fuera.Permiso
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.SwingUtilities
import kotlin.concurrent.thread

/** Lo que las pantallas le piden al sistema (en el móvil, `MainActivity`). */
class MovilWindows(
    private val modelo: Modelo,
    private val google: Google,
    private val ventana: () -> Frame?,
    private val minimizar: () -> Unit,
) : Movil {
    // Windows no pide permiso para avisar: se quita en sus ajustes
    override fun pedirPermiso() = modelo.permitir(Permiso.SI)
    override fun pintarBarras(arriba: Boolean, abajo: Boolean) = Unit
    override fun pedirLlave(titulo: String, alResponder: (Respuesta) -> Unit) {
        thread(isDaemon = true) { val r = preguntarHello(titulo); SwingUtilities.invokeLater { alResponder(r) } }
    }
    override fun ocultar(si: Boolean) = Unit

    override fun guardarExcel() {
        val dialogo = FileDialog(ventana(), "Guardar el Excel", FileDialog.SAVE).apply { file = modelo.nombreExcel; isVisible = true }
        val elegido = Path.of(dialogo.directory ?: return, dialogo.file?.let { if (it.endsWith(".xlsx", true)) it else "$it.xlsx" } ?: return)
        modelo.exportar(Excel.GUARDADO, { Files.write(elegido, it) })
    }
    /** En el ordenador no hay «compartir»: se abre el archivo con el programa de hojas de cálculo. */
    override fun compartirExcel() {
        val archivo = Path.of(System.getProperty("java.io.tmpdir"), "Caudal", modelo.nombreExcel)
        modelo.exportar(Excel.NADA, { Files.createDirectories(archivo.parent); Files.write(archivo, it) }) { runCatching { Desktop.getDesktop().open(archivo.toFile()) } }
    }

    override fun guardarCopia() {
        val dialogo = FileDialog(ventana(), "Guardar la copia", FileDialog.SAVE).apply { file = modelo.nombreCopia; isVisible = true }
        val elegido = Path.of(dialogo.directory ?: return, dialogo.file?.let { if (it.endsWith(".caudal", true)) it else "$it.caudal" } ?: return)
        modelo.guardarCopiaEn({ Files.write(elegido, it) })
    }
    override fun compartirCopia() = guardarCopia()
    override fun abrirCopia() {
        val dialogo = FileDialog(ventana(), "Restaurar desde un archivo", FileDialog.LOAD).apply { isVisible = true }
        val elegido = Path.of(dialogo.directory ?: return, dialogo.file ?: return)
        modelo.elegirCopia { Files.newInputStream(elegido).use { leerHasta(it, TOPE_COPIA) } }
    }

    private var intento = 0
    override fun pedirGoogle() {
        val este = ++intento
        thread(isDaemon = true) {
            val r = runCatching { google.conectar() }
            // si entre tanto se ha vuelto a pedir, esta respuesta ya no cuenta
            SwingUtilities.invokeLater { if (este == intento) modelo.alConectar(r) }
        }
    }
    override fun irse() = minimizar()
}
