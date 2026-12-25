package com.suscripciones.calendario

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.suscripciones.calendario.patrimonio.libroDelPatrimonio
import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.*
import com.suscripciones.calendario.fuera.Avisador
import com.suscripciones.calendario.fuera.Google
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.fuera.Toque
import com.suscripciones.calendario.patrimonio.Boveda
import com.suscripciones.calendario.patrimonio.CifradorDelMovil
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.patrimonioDeEjemplo
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.Executors
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

enum class Pestana(val nombre: String, val icono: String) { CALENDARIO("Mes", "calendario"), LISTA("Cuotas", "lista"), PATRIMONIO("Patrimonio", "patrimonio"), AJUSTES("Ajustes", "ajustes") }
/** Lo que hay en la hoja de abajo. */
sealed interface Abierta {
    data class Detalle(val id: String, val dia: LocalDate? = null) : Abierta
    data object Buscar : Abierta
    data object Estadisticas : Abierta
    data object Tope : Abierta
    data object Versiones : Abierta
    /** La contraseña de las copias de las suscripciones. */
    data object Contrasena : Abierta
    data object Notas : Abierta
    data class DePatrimonio(val hoja: HojaPatrimonio) : Abierta
    /** El formulario: lo escrito está en `Modelo.formulario`. */
    data class Rellenar(val titulo: String) : Abierta
}

enum class Excel { NADA, HACIENDO, GUARDADO, FALLO }

/** Cambiarlo al cambiar los datos inventados. Todas las alphas de la 4.0 comparten el mismo, para no perder lo probado al pasar de una a otra. */
private const val MUESTRA = "4.0"

/** Los datos y por dónde se va. Sobrevive a girar el móvil. */
class Modelo(app: Application) : AndroidViewModel(app) {
    /** Instalada como «Prueba Compose», aparte de la app de verdad: tiene su propio almacén y empieza con datos inventados. */
    val prueba = app.packageName.endsWith(".prueba")
    private val caja = CajaDelMovil(app)
    private val almacen = Almacen(caja, CifradorDelMovil("suscripciones"))
    private val pantalla = Handler(Looper.getMainLooper())
    // de uno en uno y fuera de la pantalla: guardar espera al disco
    private val hilo = Executors.newSingleThreadExecutor()

    var hoy: LocalDate by mutableStateOf(LocalDate.now()); private set
    var problema by mutableStateOf(""); private set
    var datos by mutableStateOf(empezar()); private set
    private var vista by mutableStateOf(Pestana.CALENDARIO)
    var pestana get() = vista; set(p) = moverse { vista = p }
    /** Lo abierto, de abajo arriba: el formulario se abre encima de la ficha y al cerrarlo se vuelve a ella. */
    var pila by mutableStateOf(emptyList<Abierta>()); private set
    val abierta get() = pila.lastOrNull()
    var formulario by mutableStateOf<Formulario?>(null)
    /** El último cambio de moneda que se sabe, y si el último intento de preguntarlo falló. */
    var cambios by mutableStateOf(almacen.cambios); private set
    var sinCambios by mutableStateOf(false); private set
    var permiso by mutableStateOf(Permiso.PREGUNTAR); private set
    /** Hay que pedir permiso para avisar. */
    var pedir by mutableStateOf(false)
    var cerrando by mutableStateOf(false); private set

    private fun empezar(): Datos {
        // los datos inventados de una prueba anterior se cambian por los de esta, que tienen qué enseñar en cada función
        if (prueba && (almacen.sinEstrenar || caja.leer("muestra") != MUESTRA)) return Datos(ejemplo(hoy)).also { almacen.guardar(it); caja.escribir("muestra", MUESTRA) }
        val l = almacen.leer()
        if (l.danados) problema = "Parte de los datos guardados estaba dañada y no se ha podido leer."
        return l.datos
    }
    fun mirarFecha() { LocalDate.now().let { if (it != hoy) { hoy = it; cambiar { d -> d }; ponerFuera() } } }
    fun alVolver(p: Permiso) { permiso = p; mirarFecha(); ponerFuera(); nube.sincronizar(); patrimonio?.let { if (enPatrimonio && !tapada) it.alMirar() else it.nube.sincronizar() }; if (datos.subs.any { it.tramo.divisa != null && it.situacion == Situacion.ACTIVA }) pedirCambios() }
    /** Los avisos y el widget, que viven fuera de la app, leen lo que hay guardado. */
    private fun ponerFuera() = hilo.execute {
        val app = getApplication<Application>()
        try { Avisador.poner(app) } catch (e: RuntimeException) { Log.e("avisos", "", e); problema = "No se han podido programar los avisos." }
        try { ChargesWidget.refrescar(app) } catch (e: RuntimeException) { Log.e("widget", "", e) }
    }
    fun permitir(p: Permiso) { permiso = p; ponerFuera() }
    fun cambiar(f: (Datos) -> Datos) {
        // lo que está en otra moneda se pone al día con el último cambio que se sepa; antes de mirar Drive no, o chocaría con otro móvil
        val nuevos = f(datos).let { d -> cambios?.takeIf { nube.asentada }?.let { d.copy(subs = ponerAlDia(d.subs, it, hoy)) } ?: d }
        if (nuevos == datos) return
        val otras = nuevos.subs != datos.subs
        datos = nuevos
        hilo.execute { if (!almacen.guardar(nuevos)) problema = "No se ha podido guardar el último cambio." }
        ponerFuera()
        if (otras) nube.alCambiar()
    }
    fun cambiarSub(id: String, f: (Suscripcion) -> Suscripcion) = cambiar { d -> d.copy(subs = d.subs.map { if (it.id == id) f(it) else it }) }

    // los datos inventados nunca se mezclan con la copia de la app de verdad
    private fun driveDe(permiso: (String?) -> String) = if (BuildConfig.DRIVE_FALSO.isEmpty()) Drive(permiso, prefijo = if (prueba) "prueba-" else "") else Drive(permiso, base = BuildConfig.DRIVE_FALSO, prefijo = if (prueba) "prueba-" else "")
    /** La copia en Google Drive. */
    val nube = Nube(object : Aqui {
        override val subs get() = datos.subs
        override suspend fun poner(subs: List<Suscripcion>) {
            val nuevos = datos.copy(subs = subs)
            datos = nuevos
            if (!withContext(hilo.asCoroutineDispatcher()) { almacen.guardar(nuevos) }) throw IOException("no se ha podido guardar")
            ponerFuera()
        }
        override fun recordar(enlace: Enlace?) { hilo.execute { almacen.enlace = enlace } }
        override fun drive(correo: String) = driveDe(Google.callado(app, correo))
        override fun driveCon(permiso: String) = driveDe { caducado -> if (caducado != null) throw FalloNube(Motivo.SIN_PERMISO) else permiso }
        override fun alAcabar() = cambiar { it }
    }, almacen.enlace, viewModelScope, Dispatchers.IO)
    private var esperaGoogle: CompletableDeferred<String>? = null
    fun conectar(movil: Movil) = nube.conectar { CompletableDeferred<String>().also { esperaGoogle = it; movil.pedirGoogle() }.await() }
    fun alConectar(r: Result<String>) { esperaGoogle?.let { e -> r.fold(e::complete, e::completeExceptionally) } }
    var historial by mutableStateOf<Historial?>(null); private set
    fun verVersiones() { historial = Historial(nube, viewModelScope); abrir(Abierta.Versiones) }
    private val conexion = app.getSystemService(ConnectivityManager::class.java)
    private val alHaberRed = object : ConnectivityManager.NetworkCallback() { override fun onAvailable(network: Network) { pantalla.post { if (nube.problema == Motivo.SIN_RED) nube.sincronizar(); patrimonio?.nube?.let { if (it.problema == Motivo.SIN_RED) it.sincronizar() } } } }
    init { try { conexion.registerDefaultNetworkCallback(alHaberRed) } catch (e: RuntimeException) { Log.e("copia", "", e) } }

    val version: String = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
    val notas by lazy { leerNotas(app.assets.open("notas.json").bufferedReader().use { it.readText() }) }

    private val red = Executors.newSingleThreadExecutor(); 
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
    private fun rellenar(titulo: String, f: Formulario) { formulario = f; Abierta.Rellenar(titulo).let { if (abierta is Abierta.Detalle) encima(it) else abrir(it) }; if (f.moneda != EURO) pedirCambios() }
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
        // un aviso no debe pedir la huella solo porque se dejó abierto Patrimonio
        if (privado && !datos.bloqueo) salirDePatrimonio()
        if (t.pagado != null) cambiarSub(t.sub) { saldar(it, t.dia, hoy) }
        // con la app bloqueada, se abre al desbloquear
        Abierta.Detalle(t.sub, t.dia).let { if (tapada) espera = it else abrir(it) }
    }

    fun ponerTope(tope: Long?) { if (cerrando) return; cambiar { it.copy(tope = tope) }; cerrar() }

    /** El patrimonio, una vez abierta la bóveda: se lee la primera vez que hace falta. */
    var patrimonio by mutableStateOf<ModeloPatrimonio?>(null); private set
    /** Hay un patrimonio guardado que este móvil no puede descifrar. */
    var patrimonioIlegible by mutableStateOf(false); private set
    private val boveda by lazy { Boveda(caja, CifradorDelMovil()) }; private var abriendo = false
    fun abrirBoveda() {
        if (patrimonio != null || abriendo) return
        abriendo = true
        hilo.execute {
            if (prueba && (caja.leer("wealth") == null || caja.leer("muestra-patrimonio") != MUESTRA)) { boveda.guardar(patrimonioDeEjemplo(hoy)); caja.escribir("muestra-patrimonio", MUESTRA) }
            val l = boveda.leer(); val guardado = LoGuardado(l.patrimonio, boveda.leerMercado(), boveda.leerEnlace())
            pantalla.post {
                abriendo = false; if (ida) return@post
                patrimonioIlegible = l.ilegible
                if (!l.ilegible) patrimonio = ModeloPatrimonio(casa, boveda, guardado, viewModelScope, hilo).also { if (enPatrimonio && !tapada) it.alMirar() else it.nube.sincronizar() }
            }
        }
    }
    /** Deja aparte lo que no se puede descifrar y empieza de cero, para poder traer la copia de Drive. */
    fun empezarPatrimonio() { hilo.execute { boveda.apartar(); pantalla.post { patrimonioIlegible = false; abrirBoveda() } } }
    private val casa = object : Casa {
        override val hoy get() = this@Modelo.hoy; override val cambios get() = this@Modelo.cambios; override val cuenta get() = nube.enlace?.correo; override val cerrando get() = this@Modelo.cerrando
        override fun drive() = cuenta?.let { driveDe(Google.callado(getApplication(), it)) }
        override fun pedirCambios() = this@Modelo.pedirCambios()
        override fun abrir(h: HojaPatrimonio) = Abierta.DePatrimonio(h).let { if ((abierta as? Abierta.DePatrimonio)?.hoja is HojaPatrimonio.Inversion) encima(it) else this@Modelo.abrir(it) }
        override fun cerrar() = this@Modelo.cerrar()
        override fun fallo(texto: String) { problema = texto }
    }
    val enPatrimonio get() = pestana == Pestana.PATRIMONIO
    /** Se ve algo del patrimonio: su pestaña o una de sus hojas, que también se abren desde Ajustes. */
    val privado get() = enPatrimonio || pila.any { it is Abierta.DePatrimonio }
    fun salirDePatrimonio() = moverse { if (enPatrimonio) vista = Pestana.CALENDARIO; pila = emptyList(); cerrando = false }
    /** Salir de Patrimonio cierra su puerta como salir de la app: si se vuelve enseguida no pregunta otra vez. */
    private inline fun moverse(cambiar: () -> Unit) {
        val antes = privado; cambiar()
        if (!datos.bloqueo && privado != antes) puerta = if (antes) salir(puerta, ahora()) else entrar(puerta, ahora())
    }

    /** Con el bloqueo puesto, y siempre en Patrimonio, solo se ve la app con la puerta abierta. */
    private var puerta by mutableStateOf<Puerta>(Puerta.Cerrada)
    private val conLlave get() = datos.bloqueo || privado
    val tapada get() = conLlave && puerta != Puerta.Abierta
    val cerrada get() = conLlave && puerta == Puerta.Cerrada
    /** El móvil no tiene PIN ni huella: Patrimonio se abre sin preguntar, y conviene decirlo. */
    var sinLlave by mutableStateOf(false); private set
    private var espera: Abierta? = null
    private var preguntando = false; private var preguntado = -2000L
    // el reloj que no se puede cambiar en los ajustes del móvil
    private fun ahora() = SystemClock.elapsedRealtime()
    private fun pasar(p: Puerta) { puerta = p; if (!tapada) espera?.let { espera = null; abrir(it) } }
    fun alSalir() { puerta = salir(puerta, ahora()) }
    fun alEntrar() { if (conLlave) pasar(entrar(puerta, ahora())) }
    /** Al volver se pregunta sola, salvo que la vuelta sea la de la propia pregunta al cancelarla. */
    fun preguntarSiHaceFalta(movil: Movil) { if (cerrada && !preguntando && ahora() - preguntado > 1000) desbloquear(movil) }
    fun desbloquear(movil: Movil) {
        preguntando = true
        movil.pedirLlave(if (datos.bloqueo) "Desbloquea Caudal" else "Abre tu patrimonio") { preguntando = false; preguntado = ahora(); sinLlave = it == Respuesta.SIN_LLAVE; if (abre(it)) pasar(Puerta.Abierta) }
    }
    fun bloquear(si: Boolean) { puerta = if (si) Puerta.Abierta else salir(puerta, ahora()); cambiar { it.copy(bloqueo = si) } }
    /** Quien espera la huella o el PIN. Aquí, para que no se pierda si Android rehace la pantalla mientras tanto. */
    var alResponder: ((Respuesta) -> Unit)? = null

    var excel by mutableStateOf(Excel.NADA); private set
    fun olvidarExcel() { if (excel != Excel.HACIENDO) excel = Excel.NADA }
    /** `hacer` recibe el archivo fuera de la pantalla; `luego` se llama ya en ella. */
    private fun exportar(alAcabar: Excel, hacer: (ByteArray) -> Unit, luego: () -> Unit = {}) {
        val subs = datos.subs; val dia = hoy; val dePatrimonio = excelDePatrimonio; val suyo = patrimonio?.patrimonio
        excel = Excel.HACIENDO
        hilo.execute {
            val bien = try { hacer(if (dePatrimonio) libroDelPatrimonio(suyo ?: throw IOException("el patrimonio no está abierto")) else libroDe(subs, dia)); true } catch (e: IOException) { Log.e("excel", "", e); false } catch (e: RuntimeException) { Log.e("excel", "", e); false }
            pantalla.post { excel = if (bien) alAcabar else Excel.FALLO; if (bien) luego() }
        }
    }
    /** Qué va en el archivo. Se apunta también en el móvil, por si Android cierra la app mientras se elige la carpeta. */
    var excelDePatrimonio by mutableStateOf(caja.leer("excel-patrimonio") != null); private set
    fun elegirExcel(dePatrimonio: Boolean) { olvidarExcel(); excelDePatrimonio = dePatrimonio; caja.escribir("excel-patrimonio", if (dePatrimonio) "1" else null) }
    // el del patrimonio va sin cifrar: la copia que se hizo para compartirlo no se queda en la app
    init { hilo.execute { File(app.cacheDir, "export").listFiles()?.filter { it.name.startsWith("Patrimonio") }?.forEach { it.delete() } } }
    val nombreExcel get() = "${if (excelDePatrimonio) "Patrimonio" else "Suscripciones"} $hoy.xlsx"
    fun guardarExcel(donde: Uri) = exportar(Excel.GUARDADO, { b -> (getApplication<Application>().contentResolver.openOutputStream(donde, "wt") ?: throw IOException("sin salida")).use { it.write(b) } })
    fun compartirExcel(enviar: (File) -> Unit) {
        // solo se conserva el último: la app que lo recibe puede tardar en leerlo
        val carpeta = File(getApplication<Application>().cacheDir, "export"); val archivo = File(carpeta, nombreExcel)
        exportar(Excel.NADA, { b -> carpeta.listFiles()?.forEach { it.delete() }; carpeta.mkdirs(); archivo.writeBytes(b) }) { enviar(archivo) }
    }

    /** Abre esto y nada más. */
    fun abrir(que: Abierta) = moverse { cerrando = false; pila = listOf(que) }
    fun encima(que: Abierta) = moverse { cerrando = false; pila = pila + que }
    fun cerrar() { cerrando = true }
    fun cerrada() = moverse { pila = pila.dropLast(1); cerrando = false }

    override fun onCleared() { ida = true; try { conexion.unregisterNetworkCallback(alHaberRed) } catch (_: RuntimeException) { }; red.shutdownNow(); hilo.shutdown() } // lo que falte por guardar se guarda
}
