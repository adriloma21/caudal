package com.suscripciones.calendario.datos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.patrimonio.ConContrasena
import com.suscripciones.calendario.patrimonio.Contrasena
import com.suscripciones.calendario.patrimonio.FalloSobre
import com.suscripciones.calendario.patrimonio.Llave
import com.suscripciones.calendario.patrimonio.derivar
import com.suscripciones.calendario.patrimonio.esCorta
import com.suscripciones.calendario.patrimonio.nuevaLlave
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext
import com.suscripciones.calendario.ui.APARATO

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

/** Cómo está la copia que hay en Drive. */
enum class EnDrive { NADA, CLARA, CIFRADA }

/**
 * Mantiene iguales este móvil y Drive. Se usa desde un solo hilo, el de la pantalla; lo que espera a la red va en `red`.
 * Las copias pueden ir cifradas con una contraseña, con el mismo sobre que el patrimonio. `iteraciones`: menos en los tests, para que no tarden.
 */
class Nube(private val aqui: Aqui, inicial: Enlace?, private val ambito: CoroutineScope, private val red: CoroutineContext, private val iteraciones: Int = 600_000) : ConContrasena {
    var enlace by mutableStateOf(inicial); private set
    override var ocupada by mutableStateOf(false); private set
    override var problema by mutableStateOf<Motivo?>(null); private set
    /** La copia de Drive, cuando no coincide con lo de aquí y hay que elegir. */
    var choque by mutableStateOf<Copia?>(null); private set
    /** null: no se ha mirado. */
    var enDrive by mutableStateOf<EnDrive?>(null); private set
    val candado get() = enlace?.candado ?: Candado()
    override val puesta get() = candado.puesto && candado.llave != null
    override val hayEnDrive get() = if (!candado.puesto) false else enDrive?.let { it == EnDrive.CIFRADA }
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
        if (otra) { otra = false; hacer(::comprobar) } else { hecha = true; aqui.alAcabar() }
    }
    private fun recordar(e: Enlace?) { enlace = e; aqui.recordar(e); alCambiar() }
    // primero los datos: si la app se cierra a medias, nunca parecerá que lo viejo de aquí es un cambio nuevo
    private suspend fun traer(copia: Copia) { aqui.poner(copia.subs); recordar(copia) }
    private fun recordar(copia: Copia) { enlace?.let { recordar(enlazar(it, copia)) } }
    private fun recordar(c: Candado) { enlace?.let { if (it.candado != c) recordar(it.copy(candado = c)) } }
    private suspend fun <T> enRed(f: suspend () -> T): T = withContext(red) { f() }
    /** Lo que pide la persona espera su vez. Va en `ambito`: cerrar la hoja no lo corta a la mitad. */
    private suspend fun pedir(trabajo: suspend () -> Unit) = ambito.async { while (ocupada) delay(20); hacer(trabajo) }.await()

    /** La copia de Drive, aún cerrada. Si está cifrada con una llave que no es la que se usa, busca entre las que se recuerdan. */
    private suspend fun hallar(drive: Drive): Bulto? {
        val b = enRed { drive.hallar() }; val sobre = b?.sobre; val c = candado
        enDrive = if (b == null) EnDrive.NADA else if (sobre == null) EnDrive.CLARA else EnDrive.CIFRADA
        if (sobre == null || (c.puesto && c.llave?.sirve(sobre) == true)) return b
        val otra = c.llaves.find { it.sirve(sobre) }
        // la contraseña se puso o se cambió en otro móvil: hay que pedirla, y mientras no se sube nada
        if (otra == null) choque = null
        if (otra != null || !c.puesto || c.llave != null) recordar(c.con(otra, puesto = true))
        return b
    }
    /** La copia abierta; null si no hay. Falla si no se puede seguir sin que la persona haga algo. */
    private suspend fun leer(drive: Drive): Copia? {
        val b = hallar(drive); val c = candado
        val copia = b?.let { enRed { it.copia(listOfNotNull(c.llave)) } }
        if (c.puesto && copia != null && copia.llave == null) { choque = null; throw FalloNube(Motivo.DESCIFRADA) }
        cierre()
        return copia
    }
    /** Con qué se cierra lo que se sube. Si va cifrado y no se tiene la llave, falla: nunca se sube en claro sin querer. */
    private fun cierre(): Llave? = conectada().candado.let { if (it.puesto && it.llave == null) throw FalloNube(Motivo.CIFRADA) else it.llave }

    private suspend fun comprobar() { enlace?.let { arreglar(it) } }
    private suspend fun arreglar(inicio: Enlace) {
        val subs = aqui.subs; val drive = aqui.drive(inicio.correo); val remota = leer(drive); val llave = cierre()
        // si ha cambiado algo mientras se leía, se vuelve a mirar con lo nuevo
        if (aqui.subs != subs) { otra = true; return }
        val que = decidir(remota, subs, enlace ?: return)
        choque = if (que == Decision.PREGUNTAR) remota else null
        when (que) {
            Decision.SUBIR -> recordar(enRed { drive.guardar(remota, subs, llave) })
            Decision.BAJAR -> traer(remota!!)
            Decision.IGUAL -> if (enlace?.sello != remota!!.sello) recordar(remota)
            Decision.PREGUNTAR -> {}
        }
        repasar(drive)
    }
    /** Las versiones anteriores, cerradas como la actual. Lo que falle se intenta otra vez en la siguiente. */
    private suspend fun repasar(drive: Drive) {
        val c = candado
        if (!c.repasar) return
        try { enRed { drive.repasar(c.llave, c.llaves) }; recordar(Candado(c.puesto, c.llave)) } catch (_: FalloNube) { }
    }
    /** Vuelve a cerrar lo que hay en Drive, no lo de aquí: lo que haya cambiado se compara después como siempre. */
    private suspend fun cerrarCon(drive: Drive, remota: Copia?, llave: Llave?) {
        // antes de subir: si se pierde la respuesta, este móvil aún sabrá abrir lo que quedó en Drive
        if (llave != null) recordar(candado.copy(pendiente = llave))
        if (remota != null && remota.llave !== llave) enRed { drive.recerrar(remota, llave) }
        recordar(candado.con(llave))
        enDrive = if (remota == null) EnDrive.NADA else if (llave == null) EnDrive.CLARA else EnDrive.CIFRADA
    }
    private fun conectada() = enlace ?: throw FalloNube(Motivo.SIN_PERMISO)

    override fun mirar() { sincronizar() }
    /** Abre la copia cifrada que haya o, si este móvil ya la abre o está en claro, la cierra con esta. FalloNube si no se ha podido saber. */
    override suspend fun poner(contrasena: String): Contrasena {
        if (esCorta(contrasena)) return Contrasena.CORTA
        var r: Contrasena? = null
        pedir {
            val e = conectada(); val drive = aqui.drive(e.correo); val b = hallar(drive); val sobre = b?.sobre
            if (sobre != null && candado.llave == null) {
                val llave = enRed { derivar(contrasena, sobre.sal, sobre.iteraciones).takeIf { l -> try { sobre.abrir(l); true } catch (_: FalloSobre) { false } } }
                if (llave == null) { r = Contrasena.NO_ES; throw FalloNube(Motivo.CIFRADA) }
                recordar(candado.con(llave))
            } else {
                val remota = b?.let { enRed { it.copia(listOfNotNull(candado.llave)) } }
                cerrarCon(drive, remota, enRed { nuevaLlave(contrasena, iteraciones) })
            }
            // ya está puesta: si la copia falla ahora, se ve en `problema` y se reintenta sola
            r = Contrasena.BIEN
            arreglar(conectada())
        }
        return r ?: throw FalloNube(problema ?: Motivo.OTRO)
    }
    override suspend fun cambiar(nueva: String) = poner(nueva)
    /** Se quitó en otro móvil: la vuelve a poner con la contraseña que este recuerda. */
    fun volverACifrar() = ambito.launch { pedir {
        val e = conectada(); val drive = aqui.drive(e.correo); val b = hallar(drive); val llave = cierre()
        cerrarCon(drive, b?.let { enRed { it.copia(listOfNotNull(llave)) } }, llave)
        arreglar(conectada())
    } }
    /** Las copias vuelven a ir en claro, también las versiones anteriores. Si no se puede abrir lo que hay, no cambia nada. */
    fun dejarDeCifrar() = ambito.launch { pedir {
        val e = conectada(); val drive = aqui.drive(e.correo); val b = hallar(drive)
        cerrarCon(drive, b?.let { enRed { it.copia(listOfNotNull(candado.llave)) } }, null)
        arreglar(conectada())
    } }
    /** Borra lo de Drive cuando se ha olvidado la contraseña. Sigue puesto el cifrado: no se sube nada hasta poner otra o decir que no. */
    override suspend fun borrarDeDrive(): Boolean {
        var bien = false
        pedir {
            val e = conectada(); val drive = aqui.drive(e.correo)
            enRed { drive.borrarTodo() }
            choque = null; enDrive = EnDrive.NADA; recordar(Enlace(e.correo, null, null, null, Candado(puesto = true))); bien = true
        }
        return bien
    }

    fun sincronizar() { if (enlace != null) ambito.launch { hacer(::comprobar) } }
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
            // otra cuenta es otra copia: lo recordado de la anterior no vale, salvo que se quería cifrar
            val inicio = enlace?.takeIf { it.correo == correo } ?: Enlace(correo, null, null, null, candado.let { if (it.puesto) Candado(true, it.llave) else Candado() })
            recordar(inicio)
            arreglar(inicio)
        }
    }
    fun desconectar() { choque = null; problema = null; enDrive = null; recordar(null as Enlace?) }
    /** Decide el choque: con la copia de Drive o con lo de este móvil. */
    fun conservar(laDeDrive: Boolean) = ambito.launch {
        hacer {
            val correo = enlace?.correo ?: return@hacer; val vista = choque ?: return@hacer; val subs = aqui.subs
            val drive = aqui.drive(correo); val remota = leer(drive); val llave = cierre()
            // la copia ha vuelto a cambiar mientras se decidía: se pregunta otra vez con la nueva
            if (remota != null && remota.sello != vista.sello) { choque = remota; return@hacer }
            if (laDeDrive && remota != null) { enRed { drive.apartar(subs, llave) }; traer(remota) }
            else recordar(enRed { drive.guardar(remota, subs, llave) })
            choque = null
        }
    }

    suspend fun versiones(): List<Version> = enlace?.let { e -> enRed { aqui.drive(e.correo).versiones() } }.orEmpty()
    suspend fun abrir(v: Version): List<Suscripcion> = (enlace ?: throw FalloNube(Motivo.SIN_PERMISO)).let { e -> enRed { aqui.drive(e.correo).abrir(v.archivo, e.candado.llaves) }.subs }
    /** Pone aquí y en Drive las suscripciones de una versión anterior. false si no se ha llegado a cambiar nada. */
    suspend fun recuperar(viejas: List<Suscripcion>): Boolean {
        var bien = false
        hacer {
            val correo = enlace?.correo ?: return@hacer; val subs = aqui.subs
            val drive = aqui.drive(correo); val remota = leer(drive); val llave = cierre()
            // lo de aquí que aún no estuviera en Drive también se aparta
            if (remota == null || remota.subs != subs) enRed { drive.apartar(subs, llave) }
            aqui.poner(viejas)
            bien = true
            recordar(enRed { drive.guardar(remota, viejas, llave) })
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
        try { f() } catch (e: FalloNube) {
            fallo = when (e.motivo) { Motivo.ILEGIBLE -> "Esta versión no se puede leer. Prueba con otra."; Motivo.CIFRADA -> "Esta versión está cifrada con una contraseña que este ${APARATO} no tiene."; else -> e.motivo.texto }
        }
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
