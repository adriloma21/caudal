package com.suscripciones.calendario

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.CajaDelMovil
import com.suscripciones.calendario.datos.Datos
import java.time.LocalDate
import java.util.concurrent.Executors

enum class Pestana(val nombre: String, val icono: String) { CALENDARIO("Calendario", "calendario"), LISTA("Suscripciones", "lista"), AJUSTES("Ajustes", "ajustes") }
/** Lo que hay en la hoja de abajo. */
sealed interface Abierta {
    data class Detalle(val id: String, val dia: LocalDate? = null) : Abierta
    /** Una pantalla que todavía no se ha pasado a esta versión. */
    data class Pendiente(val titulo: String) : Abierta
}

/** Los datos y por dónde se va. Sobrevive a girar el móvil. */
class Modelo(app: Application) : AndroidViewModel(app) {
    /** Instalada como «Prueba Compose», aparte de la app de verdad: tiene su propio almacén y empieza con datos inventados. */
    val prueba = app.packageName.endsWith(".prueba")
    private val almacen = Almacen(CajaDelMovil(app))
    // de uno en uno y fuera de la pantalla: guardar espera al disco
    private val hilo = Executors.newSingleThreadExecutor()

    var hoy: LocalDate by mutableStateOf(LocalDate.now()); private set
    var problema by mutableStateOf(""); private set
    var datos by mutableStateOf(empezar()); private set
    var pestana by mutableStateOf(Pestana.CALENDARIO)
    var abierta by mutableStateOf<Abierta?>(null); private set
    var cerrando by mutableStateOf(false); private set

    private fun empezar(): Datos {
        if (prueba && almacen.sinEstrenar) return Datos(ejemplo(hoy))
        val l = almacen.leer()
        if (l.danados) problema = "Parte de los datos guardados estaba dañada y no se ha podido leer."
        return l.datos
    }
    fun mirarFecha() { LocalDate.now().let { if (it != hoy) hoy = it } }
    fun cambiar(f: (Datos) -> Datos) {
        val nuevos = f(datos)
        if (nuevos == datos) return
        datos = nuevos
        hilo.execute { if (!almacen.guardar(nuevos)) problema = "No se ha podido guardar el último cambio." }
    }
    fun cambiarSub(id: String, f: (Suscripcion) -> Suscripcion) = cambiar { d -> d.copy(subs = d.subs.map { if (it.id == id) f(it) else it }) }

    fun abrir(que: Abierta) { cerrando = false; abierta = que }
    fun cerrar() { cerrando = true }
    fun cerrada() { abierta = null; cerrando = false }

    override fun onCleared() = hilo.shutdown() // lo que falte por guardar se guarda
}
