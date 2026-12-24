package com.suscripciones.calendario

import android.app.Application
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.consultarCambios
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.CajaDelMovil
import com.suscripciones.calendario.datos.Datos
import com.suscripciones.calendario.fuera.Avisador
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.fuera.Toque
import java.io.File
import java.io.IOException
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

enum class Excel { NADA, HACIENDO, GUARDADO, FALLO }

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
    var permiso by mutableStateOf(Permiso.PREGUNTAR); private set
    /** Hay que pedir permiso para avisar. */
    var pedir by mutableStateOf(false)
    var cerrando by mutableStateOf(false); private set

    private fun empezar(): Datos {
        if (prueba && almacen.sinEstrenar) return Datos(ejemplo(hoy)).also { almacen.guardar(it) }
        val l = almacen.leer()
        if (l.danados) problema = "Parte de los datos guardados estaba dañada y no se ha podido leer."
        return l.datos
    }
    fun mirarFecha() { LocalDate.now().let { if (it != hoy) { hoy = it; cambiar { d -> d }; ponerFuera() } } }
    fun alVolver(p: Permiso) { permiso = p; mirarFecha(); ponerFuera(); if (datos.subs.any { it.tramo.divisa != null && it.situacion == Situacion.ACTIVA }) pedirCambios() }
    /** Los avisos y el widget, que viven fuera de la app, leen lo que hay guardado. */
    private fun ponerFuera() = hilo.execute {
        val app = getApplication<Application>()
        try { Avisador.poner(app) } catch (e: RuntimeException) { Log.e("avisos", "", e); problema = "No se han podido programar los avisos." }
        try { ChargesWidget.refrescar(app) } catch (e: RuntimeException) { Log.e("widget", "", e) }
    }
    fun permitir(p: Permiso) { permiso = p; ponerFuera() }
    fun cambiar(f: (Datos) -> Datos) {
        // lo que está en otra moneda se pone al día con el último cambio que se sepa
        val nuevos = f(datos).let { d -> cambios?.let { d.copy(subs = ponerAlDia(d.subs, it, hoy)) } ?: d }
        if (nuevos == datos) return
        datos = nuevos
        hilo.execute { if (!almacen.guardar(nuevos)) problema = "No se ha podido guardar el último cambio." }
        ponerFuera()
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
        if (!f.renueva && b.aviso != null && permiso == Permiso.PREGUNTAR) pedir = true
    }

    /** Se ha tocado un aviso, su botón «Pagado» o un cobro del widget. */
    fun atender(t: Toque) {
        if (t.pagado != null) Avisador.quitar(getApplication(), t.pagado)
        if (datos.subs.none { it.id == t.sub }) return
        mirarFecha()
        if (t.pagado != null) cambiarSub(t.sub) { saldar(it, t.dia, hoy) }
        // con la app bloqueada, se abre al desbloquear
        Abierta.Detalle(t.sub, t.dia).let { if (tapada) espera = it else abrir(it) }
    }

    fun ponerTope(tope: Long?) { if (cerrando) return; cambiar { it.copy(tope = tope) }; cerrar() }

    /** Con el bloqueo puesto, solo se ve la app con la puerta abierta. */
    private var puerta by mutableStateOf<Puerta>(Puerta.Cerrada)
    val tapada get() = datos.bloqueo && puerta != Puerta.Abierta
    val cerrada get() = datos.bloqueo && puerta == Puerta.Cerrada
    private var espera: Abierta? = null
    private var preguntando = false; private var preguntado = -2000L
    // el reloj que no se puede cambiar en los ajustes del móvil
    private fun ahora() = SystemClock.elapsedRealtime()
    private fun pasar(p: Puerta) { puerta = p; if (!tapada) espera?.let { espera = null; abrir(it) } }
    fun alSalir() { puerta = salir(puerta, ahora()) }
    fun alEntrar() = pasar(entrar(puerta, ahora()))
    /** Al volver se pregunta sola, salvo que la vuelta sea la de la propia pregunta al cancelarla. */
    fun preguntarSiHaceFalta(movil: Movil) { if (cerrada && !preguntando && ahora() - preguntado > 1000) desbloquear(movil) }
    fun desbloquear(movil: Movil) {
        preguntando = true
        movil.pedirLlave("Desbloquea Suscripciones") { preguntando = false; preguntado = ahora(); if (abre(it)) pasar(Puerta.Abierta) }
    }
    fun bloquear(si: Boolean) { if (si) puerta = Puerta.Abierta; cambiar { it.copy(bloqueo = si) } }
    /** Quien espera la huella o el PIN. Aquí, para que no se pierda si Android rehace la pantalla mientras tanto. */
    var alResponder: ((Respuesta) -> Unit)? = null

    var excel by mutableStateOf(Excel.NADA); private set
    fun olvidarExcel() { if (excel != Excel.HACIENDO) excel = Excel.NADA }
    /** `hacer` recibe el archivo fuera de la pantalla; `luego` se llama ya en ella. */
    private fun exportar(alAcabar: Excel, hacer: (ByteArray) -> Unit, luego: () -> Unit = {}) {
        val subs = datos.subs; val dia = hoy
        excel = Excel.HACIENDO
        hilo.execute {
            val bien = try { hacer(libroDe(subs, dia)); true } catch (e: IOException) { Log.e("excel", "", e); false } catch (e: RuntimeException) { Log.e("excel", "", e); false }
            pantalla.post { excel = if (bien) alAcabar else Excel.FALLO; if (bien) luego() }
        }
    }
    val nombreExcel get() = "Suscripciones $hoy.xlsx"
    fun guardarExcel(donde: Uri) = exportar(Excel.GUARDADO, { b -> (getApplication<Application>().contentResolver.openOutputStream(donde, "wt") ?: throw IOException("sin salida")).use { it.write(b) } })
    fun compartirExcel(enviar: (File) -> Unit) {
        // solo se conserva el último: la app que lo recibe puede tardar en leerlo
        val carpeta = File(getApplication<Application>().cacheDir, "export"); val archivo = File(carpeta, nombreExcel)
        exportar(Excel.NADA, { b -> carpeta.listFiles()?.forEach { it.delete() }; carpeta.mkdirs(); archivo.writeBytes(b) }) { enviar(archivo) }
    }

    fun abrir(que: Abierta) { cerrando = false; abierta = que }
    fun cerrar() { cerrando = true }
    fun cerrada() { abierta = null; cerrando = false }

    override fun onCleared() { ida = true; red.shutdownNow(); hilo.shutdown() } // lo que falte por guardar se guarda
}
