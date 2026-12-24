package com.suscripciones.calendario.datos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.Suscripcion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

/** Lo que la copia necesita del resto de la app. */
interface Aqui {
    val subs: List<Suscripcion>
    /** Cambia las suscripciones y espera a que estén guardadas; falla si no se puede. */
    suspend fun poner(subs: List<Suscripcion>)
    fun recordar(enlace: Enlace?)
    /** Sin preguntar nada, y siempre con la cuenta que se eligió. */
    fun drive(correo: String): Drive
    /** Con un permiso recién dado. */
    fun driveCon(permiso: String): Drive
    fun alAcabar()
}

/** Mantiene iguales este móvil y Drive. Se usa desde un solo hilo, el de la pantalla; lo que espera a la red va en `red`. */
class Nube(private val aqui: Aqui, inicial: Enlace?, private val ambito: CoroutineScope, private val red: CoroutineContext) {
    var enlace by mutableStateOf(inicial); private set
    var ocupada by mutableStateOf(false); private set
    var problema by mutableStateOf<Motivo?>(null); private set
    /** La copia de Drive, cuando no coincide con lo de aquí y hay que elegir. */
    var choque by mutableStateOf<Copia?>(null); private set
    private var hecha = false; private var otra = false; private var espera: Job? = null
    /** Ya se ha comparado con Drive, o no hay cuenta: se puede cambiar algo sin que choque con otro móvil. */
    val asentada get() = enlace == null || (hecha && choque == null)

    /** Un trabajo cada vez; si llega otro mientras tanto, se repite la comprobación al acabar. */
    private suspend fun hacer(trabajo: suspend () -> Unit) {
        if (ocupada) { otra = true; return }
        ocupada = true; hecha = false
        try { trabajo(); problema = null }
        catch (e: CancellationException) { throw e }
        catch (e: FalloNube) { problema = e.motivo; otra = false }
        catch (e: Exception) { problema = Motivo.OTRO; otra = false }
        ocupada = false
        if (otra) { otra = false; hacer(::mirar) } else { hecha = true; aqui.alAcabar() }
    }
    private fun recordar(e: Enlace?) { enlace = e; aqui.recordar(e); alCambiar() }
    // primero los datos: si la app se cierra a medias, nunca parecerá que lo viejo de aquí es un cambio nuevo
    private suspend fun traer(correo: String, copia: Copia) { aqui.poner(copia.subs); recordar(enlazar(correo, copia)) }
    private suspend fun <T> enRed(f: () -> T): T = withContext(red) { f() }

    private suspend fun mirar() { enlace?.let { arreglar(it) } }
    private suspend fun arreglar(inicio: Enlace) {
        val subs = aqui.subs; val drive = aqui.drive(inicio.correo); val remota = enRed { drive.leer() }
        // si ha cambiado algo mientras se leía, se vuelve a mirar con lo nuevo
        if (aqui.subs != subs) { otra = true; return }
        val que = decidir(remota, subs, inicio)
        choque = if (que == Decision.PREGUNTAR) remota else null
        when (que) {
            Decision.SUBIR -> recordar(enlazar(inicio.correo, enRed { drive.guardar(remota, subs) }))
            Decision.BAJAR -> traer(inicio.correo, remota!!)
            Decision.IGUAL -> if (inicio.sello != remota!!.sello) recordar(enlazar(inicio.correo, remota))
            Decision.PREGUNTAR -> {}
        }
    }

    fun sincronizar() { if (enlace != null) ambito.launch { hacer(::mirar) } }
    /** Tras un cambio espera un poco, para no subir una copia por cada toque. */
    fun alCambiar() {
        espera?.cancel()
        val e = enlace ?: return
        // en otro trabajo: el que sube la copia no debe cortarse por un cambio nuevo
        espera = ambito.launch { delay(2500); if (leerSubs(analizar(e.base)) != aqui.subs) sincronizar() }
    }
    fun conectar(pedir: suspend () -> String) = ambito.launch {
        hacer {
            val permiso = pedir(); val correo = enRed { aqui.driveCon(permiso).correo() }
            // otra cuenta es otra copia: lo recordado de la anterior no vale
            val inicio = enlace?.takeIf { it.correo == correo } ?: Enlace(correo, null, null, null)
            recordar(inicio)
            arreglar(inicio)
        }
    }
    fun desconectar() { choque = null; problema = null; recordar(null) }
    /** Decide el choque: con la copia de Drive o con lo de este móvil. */
    fun conservar(laDeDrive: Boolean) = ambito.launch {
        hacer {
            val correo = enlace?.correo ?: return@hacer; val vista = choque ?: return@hacer; val subs = aqui.subs
            val drive = aqui.drive(correo); val remota = enRed { drive.leer() }
            // la copia ha vuelto a cambiar mientras se decidía: se pregunta otra vez con la nueva
            if (remota != null && remota.sello != vista.sello) { choque = remota; return@hacer }
            if (laDeDrive && remota != null) { enRed { drive.apartar(subs) }; traer(correo, remota) }
            else recordar(enlazar(correo, enRed { drive.guardar(remota, subs) }))
            choque = null
        }
    }

    suspend fun versiones(): List<Version> = enlace?.let { e -> enRed { aqui.drive(e.correo).versiones() } }.orEmpty()
    suspend fun abrir(v: Version): List<Suscripcion> = (enlace ?: throw FalloNube(Motivo.SIN_PERMISO)).let { e -> enRed { aqui.drive(e.correo).abrir(v.archivo) }.subs }
    /** Pone aquí y en Drive las suscripciones de una versión anterior. false si no se ha llegado a cambiar nada. */
    suspend fun recuperar(viejas: List<Suscripcion>): Boolean {
        var bien = false
        hacer {
            val correo = enlace?.correo ?: return@hacer; val subs = aqui.subs
            val drive = aqui.drive(correo); val remota = enRed { drive.leer() }
            // lo de aquí que aún no estuviera en Drive también se aparta
            if (remota == null || remota.subs != subs) enRed { drive.apartar(subs) }
            aqui.poner(viejas)
            bien = true
            recordar(enlazar(correo, enRed { drive.guardar(remota, viejas) }))
            choque = null
        }
        return bien
    }
}

/** La pantalla «Versiones anteriores»: la lista y la que se está mirando. */
class Historial(private val nube: Nube, private val ambito: CoroutineScope) {
    class Elegida(val version: Version, val subs: List<Suscripcion>)
    var lista by mutableStateOf<List<Version>?>(null); private set
    var elegida by mutableStateOf<Elegida?>(null); private set
    /** El archivo que se está abriendo. */
    var abriendo by mutableStateOf<String?>(null); private set
    var fallo by mutableStateOf<String?>(null); private set
    init { buscar() }

    private fun intentar(alFinal: () -> Unit = {}, f: suspend () -> Unit) = ambito.launch {
        fallo = null
        try { f() } catch (e: FalloNube) { fallo = if (e.motivo == Motivo.ILEGIBLE) "Esta versión no se puede leer. Prueba con otra." else e.motivo.texto }
        alFinal()
    }
    fun buscar() { intentar { lista = nube.versiones() } }
    fun abrir(v: Version) { if (abriendo == null) { abriendo = v.archivo; intentar({ abriendo = null }) { elegida = Elegida(v, nube.abrir(v)) } } }
    fun volver() { elegida = null; fallo = null }
    fun recuperar(alAcabar: () -> Unit) {
        val e = elegida ?: return
        intentar { if (nube.recuperar(e.subs)) alAcabar() else fallo = "No se ha podido recuperar. No se ha cambiado nada; inténtalo de nuevo." }
    }
}
