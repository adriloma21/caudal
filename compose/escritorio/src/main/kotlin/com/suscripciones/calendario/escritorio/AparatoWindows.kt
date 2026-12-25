package com.suscripciones.calendario.escritorio

import com.suscripciones.calendario.Aparato
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.patrimonio.Cifrador
import com.suscripciones.calendario.ui.recurso
import java.nio.file.Path
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.swing.SwingUtilities
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher

/** Lo que el modelo del móvil le pide al aparato, en Windows. */
class AparatoWindows(
    carpeta: Path,
    override val prueba: Boolean,
    private val google: Google,
    /** Los avisos que tocan. Se llama desde el disco. */
    private val alPonerFuera: (Caja) -> Unit,
    private val cifradorDe: (String) -> Cifrador = ::CifradorDeWindows,
) : Aparato {
    override val version: String = String(recurso("version.txt")).trim()
    override val caja: Caja = CajaDeArchivos(carpeta, cifradorDe("caja"))
    override fun cifrador(nombre: String) = cifradorDe(nombre)

    private val hilo = Executors.newSingleThreadExecutor()
    override fun enDisco(hacer: () -> Unit) { if (!hilo.isShutdown) hilo.execute(hacer) }
    override val disco: CoroutineContext = hilo.asCoroutineDispatcher()
    override fun enPantalla(hacer: () -> Unit) = SwingUtilities.invokeLater(hacer)
    override val red: CoroutineContext = Dispatchers.IO
    override fun reloj() = System.nanoTime() / 1_000_000

    override fun ponerFuera(): String? = try { alPonerFuera(caja); null }
    catch (e: RuntimeException) { e.printStackTrace(); "No se han podido programar los avisos." }
    // los de Windows se van solos
    override fun quitarAviso(id: Int) = Unit

    override fun permisoDrive(correo: String): suspend (String?) -> String = { caducado -> google.permiso(caducado) }
    override fun drive(permiso: suspend (String?) -> String) = Drive(permiso, prefijo = if (prueba) "prueba-" else "")

    private val cadaPoco = Executors.newSingleThreadScheduledExecutor { r -> Thread(r).apply { isDaemon = true } }
    // Java no avisa de que ha vuelto la red: se reintenta cada minuto, y el modelo solo lo hace si falló por eso
    override fun alVolverLaRed(hacer: () -> Unit) { cadaPoco.scheduleWithFixedDelay({ enPantalla(hacer) }, 1, 1, TimeUnit.MINUTES) }

    override fun notas() = String(recurso("notas.json"))

    override fun cerrar() {
        cadaPoco.shutdownNow()
        // lo que falte por guardar se guarda antes de salir
        hilo.shutdown(); hilo.awaitTermination(15, TimeUnit.SECONDS)
    }
}
