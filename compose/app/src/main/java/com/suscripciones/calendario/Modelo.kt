package com.suscripciones.calendario

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.consultarCambios
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.CajaDelMovil
import com.suscripciones.calendario.datos.Datos
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.Executors

enum class Pestana(val nombre: String, val icono: String) { CALENDARIO("Calendario", "calendario"), LISTA("Suscripciones", "lista"), AJUSTES("Ajustes", "ajustes") }
/** Lo que hay en la hoja de abajo. */
sealed interface Abierta {
    data class Detalle(val id: String, val dia: LocalDate? = null) : Abierta
    data object Buscar : Abierta
    data object Estadisticas : Abierta
    data object Tope : Abierta
    /** El formulario: lo escrito está en `Modelo.formulario`. */
    data class Rellenar(val titulo: String) : Abierta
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
    var formulario by mutableStateOf<Formulario?>(null)
    /** El último cambio de moneda que se sabe, y si el último intento de preguntarlo falló. */
    var cambios by mutableStateOf(almacen.cambios); private set
    var sinCambios by mutableStateOf(false); private set
    var cerrando by mutableStateOf(false); private set

    private fun empezar(): Datos {
        if (prueba && almacen.sinEstrenar) return Datos(ejemplo(hoy))
        val l = almacen.leer()
        if (l.danados) problema = "Parte de los datos guardados estaba dañada y no se ha podido leer."
        return l.datos
    }
    fun mirarFecha() { LocalDate.now().let { if (it != hoy) { hoy = it; cambiar { d -> d } } } }
    fun alVolver() { mirarFecha(); if (datos.subs.any { it.tramo.divisa != null && it.situacion == Situacion.ACTIVA }) pedirCambios() }
    fun cambiar(f: (Datos) -> Datos) {
        // lo que está en otra moneda se pone al día con el último cambio que se sepa
        val nuevos = f(datos).let { d -> cambios?.let { d.copy(subs = ponerAlDia(d.subs, it, hoy)) } ?: d }
        if (nuevos == datos) return
        datos = nuevos
        hilo.execute { if (!almacen.guardar(nuevos)) problema = "No se ha podido guardar el último cambio." }
    }
    fun cambiarSub(id: String, f: (Suscripcion) -> Suscripcion) = cambiar { d -> d.copy(subs = d.subs.map { if (it.id == id) f(it) else it }) }

    private val red = Executors.newSingleThreadExecutor(); private val pantalla = Handler(Looper.getMainLooper())
    private var pidiendo = false; private var ida = false
    fun pedirCambios() {
        if (pidiendo || !anticuado(cambios, System.currentTimeMillis())) return
        pidiendo = true; sinCambios = false
        red.execute {
            val nuevos = consultarCambios()
            pantalla.post {
                pidiendo = false
                if (nuevos == null) sinCambios = true
                else if (!ida) { cambios = nuevos; hilo.execute { almacen.cambios = nuevos }; cambiar { it } }
            }
        }
    }

    fun nueva(i: Inicio) = rellenar(i.nombre.ifEmpty { "Nueva suscripción" }, formularioNuevo(i, hoy))
    fun corregir(sub: Suscripcion) = rellenar("Editar", formularioDe(sub, false, hoy))
    fun renovarla(sub: Suscripcion) = rellenar("Renovar", formularioDe(sub, true, hoy))
    private fun rellenar(titulo: String, f: Formulario) { formulario = f; abrir(Abierta.Rellenar(titulo)); if (f.moneda != EURO) pedirCambios() }
    fun escribir(f: Formulario) { val otra = f.moneda != formulario?.moneda; formulario = f; if (otra && f.moneda != EURO) pedirCambios() }
    /** Si falta algo, el formulario lo señala; si no, guarda y cierra. */
    fun guardarFormulario() {
        val f = formulario ?: return
        // mientras la hoja baja, otro toque la guardaría dos veces
        if (cerrando) return
        val b = vistaDe(f, datos.subs, datos.tope, cambios, hoy).borrador
        if (b == null) { formulario = f.copy(intentos = f.intentos + 1); return }
        if (f.sub == null) cambiar { it.copy(subs = it.subs + crear(UUID.randomUUID().toString(), b)) }
        else cambiarSub(f.sub.id) { if (f.renueva) renovar(it, b) else editar(it, b, hoy) }
        cerrar()
    }

    fun ponerTope(tope: Long?) { if (cerrando) return; cambiar { it.copy(tope = tope) }; cerrar() }

    fun abrir(que: Abierta) { cerrando = false; abierta = que }
    fun cerrar() { cerrando = true }
    fun cerrada() { abierta = null; cerrando = false }

    override fun onCleared() { ida = true; red.shutdownNow(); hilo.shutdown() } // lo que falte por guardar se guarda
}
