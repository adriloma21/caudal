package com.suscripciones.calendario.datos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.patrimonio.EnlacePatrimonio
import com.suscripciones.calendario.patrimonio.FalloSobre
import com.suscripciones.calendario.patrimonio.Llave
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.Sobre
import com.suscripciones.calendario.patrimonio.cerrar
import com.suscripciones.calendario.patrimonio.derivar
import com.suscripciones.calendario.patrimonio.esCorta
import com.suscripciones.calendario.patrimonio.escribirContenido
import com.suscripciones.calendario.patrimonio.igual
import com.suscripciones.calendario.patrimonio.leerContenido
import com.suscripciones.calendario.patrimonio.leerSobre
import com.suscripciones.calendario.patrimonio.nuevaLlave
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Instant
import java.util.UUID
import kotlin.coroutines.CoroutineContext
import com.suscripciones.calendario.ui.APARATO

/** Lo que dura fresca una comparación con Drive para quien solo mira. */
private const val RECIEN = 30_000L

/** Lo que la copia necesita del resto de la app. Todo se llama desde el hilo de la pantalla. */
interface Aqui {
    val subs: List<Suscripcion>
    /** Cambia las suscripciones y espera a que estén guardadas; falla si no se puede. */
    suspend fun poner(subs: List<Suscripcion>)
    val ajustes: Ajustes
    /** Como `poner`. */
    suspend fun ponerAjustes(a: Ajustes)
    /** El patrimonio, abriendo la bóveda si hace falta. null: hay uno guardado que no se puede abrir. */
    suspend fun patrimonio(): Patrimonio?
    /** El de ahora, si ya está abierto; para ver si ha cambiado mientras se esperaba a la red. */
    val patrimonioAbierto: Patrimonio?
    suspend fun ponerPatrimonio(p: Patrimonio)
    /** El patrimonio que tenía la copia la última vez, que se guarda cifrado. */
    suspend fun baseDelPatrimonio(): Patrimonio?
    fun recordarBase(p: Patrimonio?)
    /** Lo que recordaban las versiones de antes de la copia del patrimonio, hasta que se olvide. */
    suspend fun herencia(): EnlacePatrimonio?
    fun olvidarHerencia()
    fun recordar(enlace: Enlace?)
    /** Sin preguntar nada, y siempre con la cuenta que se eligió. */
    fun drive(correo: String): Drive
    /** Con un permiso recién dado. */
    fun driveCon(permiso: String): Drive
    fun alAcabar()
    /** Con una versión que ya no se puede usar, la copia ni se mira ni se cambia. */
    val parada: Boolean get() = false
}

/** NO_ES: la contraseña no abre la copia. */
enum class Contrasena { BIEN, CORTA, NO_ES }
/** Una copia que se abre o se cierra con contraseña, como la ve la hoja donde se escribe. */
interface ConContrasena {
    /** Este aparato tiene la contraseña. */
    val puesta: Boolean
    /** Hay una copia hecha con una contraseña que este aparato tiene que escribir. null: no se ha mirado. */
    val hayEnDrive: Boolean?
    val ocupada: Boolean; val problema: Motivo?
    fun mirar()
    suspend fun poner(contrasena: String): Contrasena
    suspend fun cambiar(nueva: String): Contrasena
    suspend fun borrarDeDrive(): Boolean
}

/** La copia de Drive y lo de aquí han cambiado los dos en `partes`, y hay que elegir. */
class Choque(val remota: Contenido, val partes: Set<Parte>)
/** Lo que hay a cada lado. `unica`: el archivo de la copia, si ya existe. */
private class Lados(val unica: String?, val remota: Contenido?, val subs: List<Suscripcion>, val patrimonio: Patrimonio?, val ajustes: Ajustes, var deSubs: Decision, var dePatrimonio: Decision) {
    val dudas get() = setOfNotNull(Parte.SUSCRIPCIONES.takeIf { deSubs == Decision.PREGUNTAR }, Parte.PATRIMONIO.takeIf { dePatrimonio == Decision.PREGUNTAR })
}
/** Un archivo principal de antes. `dentro`: null si no se puede abrir con lo que se recuerda. */
private class Antigua(val fichero: Fichero, val parte: Parte, val sobre: Sobre?, val dentro: Contenido?)
/** Se ha desconectado a mitad de un trabajo: lo que faltaba ya no se hace. */
private class Dejado : Exception()

private fun ilegible(): Nothing = throw FalloNube(Motivo.ILEGIBLE)
/** null: el texto va en claro. */
private fun sobreSiCifrado(texto: String): Sobre? =
    if (analizar(texto).objeto()?.containsKey("kdf") == true) try { leerSobre(texto) } catch (_: FalloSobre) { ilegible() } else null
private suspend fun Sobre.contenido(llave: Llave): Contenido = try { leerContenido(abrir(llave)) } catch (_: FalloSobre) { null } ?: ilegible()
/** La llave de esta contraseña para este sobre, o null si no es. */
private suspend fun Sobre.llaveDe(contrasena: String): Llave? = derivar(contrasena, sal, iteraciones).takeIf { l -> try { abrir(l); true } catch (_: FalloSobre) { false } }

/**
 * Mantiene iguales este aparato y Drive, con un solo archivo cifrado que lleva las suscripciones y el patrimonio.
 * Los ajustes también van, pero cada aparato tiene los suyos: en la copia quedan los últimos que se cambiaron, y solo los coge
 * un aparato que se conecta por primera vez sin haber tocado los suyos.
 * Se usa desde un solo hilo, el de la pantalla; lo que espera a la red va en `red`. `iteraciones`: menos en los tests, para que no tarden.
 */
class Nube(private val aqui: Aqui, inicial: Enlace?, private val ambito: CoroutineScope, private val red: CoroutineContext, private val iteraciones: Int = 600_000, private val reloj: () -> Long) : ConContrasena {
    var enlace by mutableStateOf(inicial); private set
    override var ocupada by mutableStateOf(false); private set
    override var problema by mutableStateOf<Motivo?>(null); private set
    var choque by mutableStateOf<Choque?>(null); private set
    override var hayEnDrive by mutableStateOf<Boolean?>(null); private set
    /** Qué copia de antes no se puede abrir, y por eso aún no se han juntado. */
    var antiguaCerrada by mutableStateOf<Parte?>(null); private set
    /** Quedan en Drive copias de antes de juntarlas. */
    var antiguas by mutableStateOf(false); private set
    override val puesta get() = enlace?.llave != null
    /** Cuándo se guardó la última copia (ISO). */
    val guardada get() = enlace?.guardada
    private var hecha = false; private var otra = false; private var espera: Job? = null
    /** Cuándo acabó bien la última comparación con Drive, según `reloj`. */
    private var comprobada: Long? = null
    /** Cambia al desconectar, para que un trabajo a medias no lo vuelva a poner. */
    private var turno = 0
    /** Ya se ha comparado con Drive, o no hay cuenta: se puede cambiar algo sin que choque con otro aparato. */
    val asentada get() = enlace == null || (hecha && choque == null)

    /** Un trabajo cada vez; si llega otro mientras tanto, se repite la comprobación al acabar. */
    private suspend fun hacer(trabajo: suspend () -> Unit) {
        if (ocupada) { otra = true; return }
        ocupada = true; hecha = false
        try { trabajo(); problema = null }
        catch (e: CancellationException) { ocupada = false; throw e }
        catch (_: Dejado) { otra = false }
        catch (e: FalloNube) { problema = e.motivo; otra = false }
        catch (e: Exception) { problema = Motivo.OTRO; otra = false }
        ocupada = false
        if (otra) { otra = false; hacer(::comprobar) } else { hecha = true; aqui.alAcabar() }
    }
    /** Lo que pide la persona espera su vez. Va en `ambito`: cerrar la hoja no lo corta a la mitad. */
    private suspend fun pedir(trabajo: suspend () -> Unit) = ambito.async { while (ocupada) delay(20); hacer(trabajo) }.await()
    /** Como `pedir`, pero contesta en cuanto el trabajo llama a `listo`: lo que quede sigue solo. null: ha acabado sin llamarlo. */
    private suspend fun <T : Any> pedirHasta(trabajo: suspend (listo: (T) -> Unit) -> Unit): T? {
        val r = CompletableDeferred<T?>()
        ambito.launch { while (ocupada) delay(20); hacer { trabajo { r.complete(it) } } }.invokeOnCompletion { r.complete(null) }
        return r.await()
    }
    private suspend fun <T> siSigue(f: suspend () -> T): T { val mio = turno; val r = f(); if (mio != turno) throw Dejado(); return r }
    private suspend fun <T> enRed(f: suspend () -> T): T = siSigue { withContext(red) { f() } }

    private fun recordar(e: Enlace?) { enlace = e; aqui.recordar(e); alCambiar() }
    private fun conectada() = enlace ?: throw FalloNube(Motivo.SIN_PERMISO)
    private fun driveDeAhora() = aqui.drive(conectada().correo)
    private fun cierre() = conectada().llave ?: throw FalloNube(Motivo.CIFRADA)

    /** La primera vez tras actualizar, recoge la contraseña y el recuerdo de la copia del patrimonio. */
    private suspend fun heredar() {
        if (enlace == null) return
        val h = siSigue { aqui.herencia() } ?: return
        val e = conectada()
        // si aún no hay copia única, manda la contraseña del patrimonio
        val llave = if (e.sello == null) h.llave ?: e.llave else e.llave ?: h.llave
        val viejas = (listOfNotNull(e.llave, h.llave, h.pendiente) + e.viejas + h.viejas).filter { it !== llave }.distinctBy { it.sal.toList() to it.iteraciones }.takeLast(5)
        if (aqui.baseDelPatrimonio() == null) h.base?.let(aqui::recordarBase)
        recordar(e.copy(llave = llave, viejas = viejas))
        aqui.olvidarHerencia()
    }

    private suspend fun antiguas(drive: Drive, ficheros: List<Fichero>): List<Antigua> = ANTIGUAS.mapNotNull { (nombre, parte) ->
        val f = ficheros.firstOrNull { it.nombre == nombre } ?: return@mapNotNull null
        val llaves = conectada().llaves
        enRed {
            val texto = drive.leerTexto(f.id)
            try {
                val sobre = sobreSiCifrado(texto)
                val dentro = if (sobre == null) leerContenido(texto) else llaves.find { it.sirve(sobre) }?.let { sobre.contenido(it) }
                Antigua(f, parte, sobre, dentro)
            } catch (e: FalloNube) { if (e.motivo == Motivo.ILEGIBLE) Antigua(f, parte, null, null) else throw e }
        }
    }

    /** La llave que abre este sobre, entre las que se recuerdan. null: la contraseña se cambió o se puso en otro aparato. */
    private fun llavePara(sobre: Sobre): Llave? {
        val e = conectada()
        if (e.llave?.sirve(sobre) == true) return e.llave
        val otra = e.llaves.find { it.sirve(sobre) }
        // si era la de un cambio que se quedó a medias, faltan por pasar a ella las versiones anteriores
        if (otra != null || e.llave != null) recordar(e.con(otra).copy(repasar = e.repasar || (otra != null && otra === e.pendiente)))
        return otra
    }

    /** Lee lo de Drive y lo de aquí. Falla si no se puede seguir sin que la persona haga algo. */
    private suspend fun leer(drive: Drive): Lados {
        heredar()
        val subs = aqui.subs; val ajustes = aqui.ajustes; val patrimonio = siSigue { aqui.patrimonio() }
        val ficheros = enRed { drive.todos() }
        antiguas = ficheros.any { f -> versionDe(f)?.let { it.trae != Trae.TODO } == true }
        val unicas = ficheros.filter { it.nombre == UNICA }
        val remota: Contenido?
        if (unicas.isNotEmpty()) {
            val sobre = enRed { sobreSiCifrado(drive.leerTexto(unicas[0].id)) } ?: ilegible()
            antiguaCerrada = null
            val llave = llavePara(sobre) ?: run { hayEnDrive = true; choque = null; throw FalloNube(Motivo.CIFRADA) }
            remota = enRed { sobre.contenido(llave) }
            hayEnDrive = false
            sobran(drive, unicas.drop(1), llave)
        } else {
            val antes = antiguas(drive, ficheros)
            if (conectada().llave == null) {
                hayEnDrive = antes.any { it.sobre != null } && !conectada().sinAntiguas; choque = null; antiguaCerrada = null
                throw FalloNube(if (hayEnDrive == true) Motivo.CIFRADA else Motivo.SIN_CONTRASENA)
            }
            hayEnDrive = false
            antiguaCerrada = antes.firstOrNull { it.dentro == null }?.parte?.takeIf { !conectada().sinAntiguas }
            if (antiguaCerrada != null) { choque = null; throw FalloNube(Motivo.ANTIGUA) }
            val hay = antes.mapNotNull { it.dentro }
            remota = if (hay.isEmpty()) null else Contenido("antes", hay.maxOf { it.guardada }, hay.firstNotNullOfOrNull { it.subs }, hay.firstNotNullOfOrNull { it.patrimonio }, anterior = true)
        }
        val e = conectada(); val junta = remota?.sinPerder(subs)
        return Lados(
            unicas.firstOrNull()?.id, junta, subs, patrimonio, ajustes,
            decidir(junta?.subs, subs, e.base?.let { leerSubs(analizar(it)) }, List<Suscripcion>::isEmpty) { x, y -> x == y },
            decidir(remota?.patrimonio, patrimonio, siSigue { aqui.baseDelPatrimonio() }, Patrimonio::vacio, ::igual),
        )
    }
    /** Si dos aparatos la crearon a la vez, las demás se guardan como versiones. */
    private suspend fun sobran(drive: Drive, repetidas: List<Fichero>, llave: Llave) {
        for (f in repetidas) try {
            enRed {
                val sobre = sobreSiCifrado(drive.leerTexto(f.id)) ?: ilegible()
                apartar(drive, sobre.contenido(conectada().llaves.find { it.sirve(sobre) } ?: ilegible()), llave)
                drive.borrarTexto(f.id)
            }
        } catch (e: FalloNube) { if (e.motivo != Motivo.ILEGIBLE) throw e }
    }
    private fun haCambiado(l: Lados) = aqui.subs != l.subs || aqui.ajustes != l.ajustes || !mismos(aqui.patrimonioAbierto ?: l.patrimonio, l.patrimonio)

    /** Un aparato recién conectado y con los ajustes sin tocar coge los de la copia. */
    private fun ajustesQueCoge(l: Lados) = l.remota?.ajustes?.takeIf { enlace?.sello == null && l.ajustes == Ajustes() && it != l.ajustes }
    /** Los que van en la copia: los de aquí si se han cambiado aquí o si no lleva ninguno. */
    private fun ajustesPara(l: Lados): Ajustes {
        val antes = enlace?.ajustes
        return l.remota?.ajustes?.takeIf { antes == null || antes == l.ajustes } ?: l.ajustes
    }

    private suspend fun versionesDe(drive: Drive) = drive.todos().mapNotNull(::versionDe).sortedByDescending { it.guardada }
    /** Aparta un contenido como versión anterior y quita las que sobran. Lo vacío no merece guardarse. */
    private suspend fun apartar(drive: Drive, c: Contenido, llave: Llave) {
        if (c.subs.isNullOrEmpty() && c.patrimonio?.vacio != false) return
        drive.crearTexto("$UNICA_ANTERIOR${c.guardada}_0.json", cerrar(escribirContenido(c), llave))
        // si la limpieza falla no pasa nada: se repite la próxima vez
        try { for (v in sobrantes(versionesDe(drive).filter { it.trae == Trae.TODO })) drive.borrarTexto(v.archivo) } catch (_: FalloNube) { }
    }
    private suspend fun subir(drive: Drive, l: Lados, subs: List<Suscripcion>, patrimonio: Patrimonio?, ajustes: Ajustes, llave: Llave): Contenido {
        val c = Contenido("${UUID.randomUUID()}", drive.momento(), subs, patrimonio, ajustes = ajustes); val texto = cerrar(escribirContenido(c), llave)
        if (l.unica == null) drive.crearTexto(UNICA, texto)
        else {
            if (l.remota != null && !mismo(l.remota, c)) apartar(drive, l.remota, llave)
            drive.sustituirTexto(l.unica, texto)
        }
        return c
    }
    /** `ajustes`: los que se quedan en este aparato. */
    private fun anotar(c: Contenido, conPatrimonio: Boolean, ajustes: Ajustes) {
        // primero la base: si se corta a medias, nunca parecerá que lo viejo de aquí es un cambio nuevo
        if (conPatrimonio) aqui.recordarBase(c.patrimonio)
        val e = enlace ?: throw Dejado()
        val nuevo = e.copy(sello = c.sello, base = c.subs?.let { escribirSubs(it).toString() }, guardada = c.guardada, ajustes = ajustes)
        if (nuevo != e) recordar(nuevo)
    }
    private suspend fun aplicar(drive: Drive, l: Lados) {
        val llave = cierre()
        val subs = if (l.deSubs == Decision.BAJAR) l.remota?.subs ?: l.subs else l.subs
        val patrimonio = if (l.dePatrimonio == Decision.BAJAR) l.remota?.patrimonio else l.patrimonio ?: l.remota?.patrimonio
        val coge = ajustesQueCoge(l); val ajustes = ajustesPara(l)
        // una copia de formato anterior con datos que aquella app borraría se vuelve a escribir aunque no cambie nada
        val expuesta = l.remota?.anterior == true && subs.any { it.tieneLoNuevo }
        val escrita = if (l.unica != null && l.remota != null && !expuesta && l.remota.ajustes == ajustes && l.remota.subs == subs && mismos(l.remota.patrimonio, patrimonio)) l.remota
        else enRed { subir(drive, l, subs, patrimonio, ajustes, llave) }
        // lo que se haya tocado mientras se subía no se pisa: se vuelve a mirar
        if (haCambiado(l)) { otra = true; return }
        if (l.deSubs == Decision.BAJAR) siSigue { aqui.poner(subs) }
        if (l.dePatrimonio == Decision.BAJAR && patrimonio != null) siSigue { aqui.ponerPatrimonio(patrimonio) }
        coge?.let { siSigue { aqui.ponerAjustes(it) } }
        anotar(escrita, l.patrimonio != null, coge ?: l.ajustes)
    }

    private suspend fun comprobar() { if (enlace != null) arreglar(driveDeAhora()) }
    private suspend fun arreglar(drive: Drive) {
        val l = leer(drive)
        if (haCambiado(l)) { otra = true; return }
        val dudas = l.dudas
        choque = if (dudas.isEmpty()) null else l.remota?.let { Choque(it, dudas) }
        if (dudas.isNotEmpty()) return
        aplicar(drive, l)
        repasar(drive)
        comprobada = reloj()
    }
    /** Tras cambiar la contraseña, las versiones anteriores pasan a la nueva. Lo que falle se intenta otra vez en la siguiente. */
    private suspend fun repasar(drive: Drive) {
        val e = enlace ?: return; val llave = e.llave ?: return
        if (!e.repasar) return
        try {
            enRed {
                for (v in versionesDe(drive).filter { it.trae == Trae.TODO }) try {
                    val sobre = sobreSiCifrado(drive.leerTexto(v.archivo)) ?: continue
                    if (llave.sirve(sobre)) continue
                    e.llaves.find { it.sirve(sobre) }?.let { drive.sustituirTexto(v.archivo, cerrar(sobre.abrir(it), llave)) }
                } catch (_: FalloSobre) { /* una que no se puede abrir se queda como está */ } catch (x: FalloNube) { if (x.motivo != Motivo.ILEGIBLE) throw x }
            }
            enlace?.let { recordar(it.copy(repasar = false)) }
        } catch (_: FalloNube) { }
    }

    override fun mirar() { sincronizar() }
    /** Solo por ver si hay algo nuevo, como al entrar en Patrimonio: sobra si ya se está en ello o se acaba de hacer. */
    fun asomarse() {
        // se decide ya dentro del trabajo: así lo pedido justo antes ya se ve en marcha
        if (enlace != null && !aqui.parada) ambito.launch { if (!ocupada && !recienComprobada()) hacer(::comprobar) }
    }
    private fun recienComprobada() = problema == null && comprobada?.let { reloj() - it < RECIEN } == true
    fun sincronizar() { if (enlace != null && !aqui.parada) ambito.launch { hacer(::comprobar) } }
    /** Tras un cambio espera un poco, para no subir una copia por cada toque. */
    fun alCambiar() {
        espera?.cancel()
        if (!puesta) return
        // en otro trabajo: el que sube la copia no debe cortarse por un cambio nuevo
        espera = ambito.launch {
            delay(2500)
            val e = enlace ?: return@launch
            val deSubs = leerSubs(analizar(e.base)) != aqui.subs
            val delPatrimonio = aqui.patrimonioAbierto?.let { p -> aqui.baseDelPatrimonio()?.let { igual(it, p) } != true } == true
            if (deSubs || delPatrimonio || e.ajustes != aqui.ajustes) sincronizar()
        }
    }

    fun conectar(pedir: suspend () -> String) = ambito.launch {
        hacer {
            val permiso = siSigue { pedir() }; val correo = enRed { aqui.driveCon(permiso).correo() }
            // otra cuenta es otra copia: de la anterior solo vale la contraseña
            val inicio = enlace?.takeIf { it.correo == correo } ?: Enlace(correo, llave = enlace?.llave, viejas = enlace?.viejas.orEmpty())
            if (inicio.correo != enlace?.correo && enlace != null) aqui.recordarBase(null)
            recordar(inicio)
            arreglar(driveDeAhora())
        }
    }
    fun desconectar() {
        turno++; espera?.cancel(); choque = null; problema = null; hayEnDrive = null; antiguaCerrada = null; antiguas = false
        aqui.recordarBase(null); aqui.olvidarHerencia(); recordar(null)
    }

    /** Prueba la contraseña en las copias de antes cifradas; devuelve las llaves que abren alguna. */
    private suspend fun llavesDeAntes(antes: List<Antigua>, contrasena: String): List<Llave> =
        antes.mapNotNull { a -> a.sobre?.let { s -> enRed { s.llaveDe(contrasena) } } }

    /** Abre la copia que haya o, si no la hay, pone la contraseña con la que se creará. FalloNube si no se ha podido saber. */
    override suspend fun poner(contrasena: String): Contrasena {
        if (esCorta(contrasena)) return Contrasena.CORTA
        var r: Contrasena? = null
        pedir {
            heredar()
            val drive = driveDeAhora(); val ficheros = enRed { drive.todos() }
            val unica = ficheros.firstOrNull { it.nombre == UNICA }
            val llaves: List<Llave>
            if (unica != null) {
                val sobre = enRed { sobreSiCifrado(drive.leerTexto(unica.id)) } ?: ilegible()
                llaves = listOfNotNull(enRed { sobre.llaveDe(contrasena) })
            } else {
                val antes = antiguas(drive, ficheros); val deAntes = llavesDeAntes(antes, contrasena)
                val hayCifradas = antes.any { it.sobre != null } && !conectada().sinAntiguas
                llaves = if (deAntes.isNotEmpty() || (hayCifradas && !puesta)) deAntes else listOf(enRed { nuevaLlave(contrasena, iteraciones) })
            }
            if (llaves.isEmpty()) { hayEnDrive = true; r = Contrasena.NO_ES; throw FalloNube(Motivo.CIFRADA) }
            val e = conectada().con(llaves[0])
            recordar(e.copy(viejas = (e.viejas + llaves.drop(1)).takeLast(5), repasar = true))
            // ya está puesta: si la copia falla ahora, se ve en `problema` y se reintenta sola
            hayEnDrive = false; r = Contrasena.BIEN
            arreglar(drive)
        }
        return r ?: throw FalloNube(problema ?: Motivo.OTRO)
    }
    /** NO_ES: se cambió antes en otro aparato, y primero hay que poner aquella. FalloNube si no se ha podido saber. */
    override suspend fun cambiar(nueva: String): Contrasena {
        if (esCorta(nueva)) return Contrasena.CORTA
        if (!puesta) return poner(nueva)
        return pedirHasta { listo ->
            val drive = driveDeAhora(); val unica = enRed { drive.todos() }.firstOrNull { it.nombre == UNICA }
            var sobre: Sobre? = null; var dentro: Contenido? = null
            if (unica != null) {
                val s = enRed { sobreSiCifrado(drive.leerTexto(unica.id)) } ?: ilegible()
                val vieja = llavePara(s) ?: run { hayEnDrive = true; listo(Contrasena.NO_ES); return@pedirHasta }
                sobre = s; dentro = enRed { s.contenido(vieja) }
            }
            val llave = enRed { nuevaLlave(nueva, iteraciones) }
            // antes de subir: si se pierde la respuesta, este aparato aún sabrá abrir lo que quedó en Drive
            recordar(conectada().copy(pendiente = llave))
            // se vuelve a cerrar lo que hay en Drive, no lo de aquí: lo que haya cambiado se compara después como siempre
            if (sobre != null) enRed { drive.sustituirTexto(unica!!.id, cerrar(escribirContenido(dentro!!), llave)) }
            recordar(conectada().con(llave).copy(repasar = true))
            // ya está cambiada: pasar las versiones anteriores a la nueva puede tardar, y no hay que esperarlo
            listo(Contrasena.BIEN)
            arreglar(drive)
        } ?: throw FalloNube(problema ?: Motivo.OTRO)
    }
    /** La contraseña de la copia de antes que no se podía abrir. */
    suspend fun abrirAntigua(contrasena: String): Contrasena {
        var r: Contrasena? = null
        pedir {
            val drive = driveDeAhora(); val antes = antiguas(drive, enRed { drive.todos() })
            val llaves = llavesDeAntes(antes.filter { it.dentro == null }, contrasena)
            if (llaves.isEmpty()) { r = Contrasena.NO_ES; throw FalloNube(Motivo.ANTIGUA) }
            recordar(conectada().let { it.copy(viejas = (it.viejas + llaves).takeLast(5)) })
            r = Contrasena.BIEN
            arreglar(drive)
        }
        return r ?: throw FalloNube(problema ?: Motivo.OTRO)
    }
    /** Junta lo que se pueda abrir. La que no, se queda en Drive como está. */
    fun seguirSinAntiguas() = ambito.launch {
        while (ocupada) delay(20)
        hacer { recordar(conectada().copy(sinAntiguas = true)); antiguaCerrada = null; arreglar(driveDeAhora()) }
    }

    /** Decide el choque: con la copia de Drive o con lo de este aparato. */
    fun conservar(laDeDrive: Boolean) {
        ambito.launch {
            pedir {
                val vista = choque ?: return@pedir
                val drive = driveDeAhora(); val l = leer(drive)
                // la copia ha vuelto a cambiar mientras se decidía: se pregunta otra vez con la nueva
                if (l.remota != null && l.remota.sello != vista.remota.sello && l.dudas.isNotEmpty()) { choque = Choque(l.remota, l.dudas); return@pedir }
                if (l.deSubs == Decision.PREGUNTAR) l.deSubs = if (laDeDrive) Decision.BAJAR else Decision.SUBIR
                if (l.dePatrimonio == Decision.PREGUNTAR) l.dePatrimonio = if (laDeDrive) Decision.BAJAR else Decision.SUBIR
                if (laDeDrive) enRed { apartar(drive, Contenido("", drive.momento(), l.subs, l.patrimonio), cierre()) }
                if (haCambiado(l)) { otra = true; return@pedir }
                aplicar(drive, l)
                choque = null
            }
        }
    }
    /** Borra la copia de Drive y sus versiones, por si se ha olvidado la contraseña. Las de antes no se tocan. */
    override suspend fun borrarDeDrive(): Boolean {
        var bien = false
        pedir {
            val e = conectada(); val drive = driveDeAhora()
            enRed {
                val todos = drive.todos()
                // la principal, la última: si se corta a medias se sigue viendo que queda algo por borrar
                for (f in todos.filter { versionDe(it)?.trae == Trae.TODO } + todos.filter { it.nombre == UNICA }) drive.borrarTexto(f.id)
            }
            choque = null; antiguaCerrada = null; hayEnDrive = false; aqui.recordarBase(null); recordar(Enlace(e.correo, sinAntiguas = true)); bien = true
        }
        return bien
    }
    /**
     * Quita las copias de antes, y solo tras bajar la nueva y abrirla. Lo que alguna tenga distinto se guarda como versión,
     * y la que no se pueda abrir se queda.
     */
    suspend fun borrarAntiguas(): Boolean {
        var bien = false
        pedir {
            val drive = driveDeAhora(); val llave = cierre(); val llaves = conectada().llaves
            antiguas = enRed {
                val todos = drive.todos(); val unica = todos.firstOrNull { it.nombre == UNICA } ?: ilegible()
                val buena = (sobreSiCifrado(drive.leerTexto(unica.id)) ?: ilegible()).contenido(llave)
                var quedan = false
                for (f in todos) {
                    val v = versionDe(f)?.takeIf { it.trae != Trae.TODO } ?: continue
                    val dentro = try {
                        val texto = drive.leerTexto(f.id); val sobre = sobreSiCifrado(texto)
                        if (sobre == null) leerContenido(texto) else llaves.find { it.sirve(sobre) }?.let { sobre.contenido(it) }
                    } catch (e: FalloNube) { if (e.motivo != Motivo.ILEGIBLE) throw e; null }
                    if (dentro == null) { quedan = true; continue }
                    if (v.antigua && !((dentro.subs == null || dentro.subs == buena.subs) && (dentro.patrimonio == null || mismos(dentro.patrimonio, buena.patrimonio)))) apartar(drive, dentro, llave)
                    drive.borrarTexto(f.id)
                }
                quedan
            }
            bien = true
        }
        return bien
    }

    suspend fun versiones(): List<Version> = enlace?.let { e -> withContext(red) { versionesDe(aqui.drive(e.correo)) } }.orEmpty()
    private suspend fun texto(v: Version): Pair<String, Sobre?> = driveDeAhora().let { d -> withContext(red) { d.leerTexto(v.archivo).let { it to sobreSiCifrado(it) } } }
    /** Una parte vacía junto a otra que trae algo es que allí no se usaba: restaurar no debe borrar la de aquí. */
    private fun Contenido.sinLoVacio(): Contenido {
        val s = subs?.takeIf { it.isNotEmpty() }; val p = patrimonio?.takeIf { it != Patrimonio() }
        return if (s == null && p == null) this else copy(subs = s, patrimonio = p)
    }
    /** FalloNube CIFRADA: hace falta su contraseña. */
    suspend fun abrir(v: Version): Contenido {
        val (texto, sobre) = texto(v); val llaves = conectada().llaves
        return withContext(red) { if (sobre == null) leerContenido(texto) ?: ilegible() else sobre.contenido(llaves.find { it.sirve(sobre) } ?: throw FalloNube(Motivo.CIFRADA)) }.sinLoVacio()
    }
    /** null: la contraseña no es. */
    suspend fun abrir(v: Version, contrasena: String): Contenido? {
        val (texto, sobre) = texto(v)
        return withContext(red) { if (sobre == null) leerContenido(texto) ?: ilegible() else sobre.llaveDe(contrasena)?.let { sobre.contenido(it) } }?.sinLoVacio()
    }

    private suspend fun poner(c: Contenido) {
        c.subs?.let { aqui.poner(it) }; c.patrimonio?.let { aqui.ponerPatrimonio(it) }
    }
    /** Pone aquí y en Drive lo de una versión anterior, menos sus ajustes. false si no se ha llegado a cambiar nada. */
    suspend fun recuperar(c: Contenido): Boolean {
        var bien = false
        pedir {
            val drive = driveDeAhora(); val l = leer(drive); val llave = cierre()
            if (c.patrimonio != null && l.patrimonio == null) throw FalloNube(Motivo.OTRO, "el patrimonio de aquí no se puede abrir")
            // lo de aquí que aún no estuviera en Drive también se aparta
            val antes = Contenido("", drive.momento(), l.subs, l.patrimonio)
            if (l.remota == null || !mismo(l.remota, antes)) enRed { apartar(drive, antes, llave) }
            if (haCambiado(l)) { otra = true; return@pedir }
            siSigue { poner(c) }
            bien = true
            val subs = c.subs ?: l.subs; val patrimonio = c.patrimonio ?: l.patrimonio ?: l.remota?.patrimonio
            val ajustes = ajustesPara(l)
            anotar(enRed { subir(drive, l, subs, patrimonio, ajustes, llave) }, l.patrimonio != null, l.ajustes)
            choque = null
        }
        return bien
    }

    /**
     * El texto de un archivo de copia: cifrado con la contraseña que se dé o, con null, con la de la copia.
     * null si no hay con qué cifrarlo. Sin el patrimonio si aquí no se puede abrir.
     */
    suspend fun archivo(contrasena: String?): String? {
        if (contrasena != null && esCorta(contrasena)) return null
        val subs = aqui.subs; val ajustes = aqui.ajustes; val patrimonio = aqui.patrimonio()
        return withContext(red) {
            val llave = if (contrasena == null) enlace?.llave else nuevaLlave(contrasena, iteraciones)
            llave?.let { cerrar(escribirContenido(Contenido("${UUID.randomUUID()}", momentoDe(Instant.now()), subs, patrimonio, ajustes = ajustes)), it) }
        }
    }
    /** Lo que hay en un archivo de copia. null: hace falta su contraseña, o la escrita no es. FalloNube ILEGIBLE: no es una copia. */
    suspend fun leerArchivo(texto: String, contrasena: String?): Contenido? {
        val llaves = enlace?.llaves.orEmpty()
        return withContext(red) {
            val sobre = sobreSiCifrado(texto) ?: ilegible()
            val llave = llaves.find { it.sirve(sobre) } ?: contrasena?.let { sobre.llaveDe(it) }
            llave?.let { sobre.contenido(it) }
        }?.sinLoVacio()
    }
    /** Pone aquí lo de un archivo, y la copia de Drive lo recoge. false si no se ha podido. */
    suspend fun restaurar(c: Contenido): Boolean {
        // antes se sube lo que falte, para que quede entre las versiones anteriores
        if (puesta) pedir(::comprobar)
        while (ocupada) delay(20)
        if (c.patrimonio != null && aqui.patrimonio() == null) return false
        try { poner(c); c.ajustes?.let { aqui.ponerAjustes(it) } } catch (_: IOException) { return false }
        sincronizar()
        return true
    }
}

/** La pantalla «Versiones anteriores»: la lista y la que se está mirando. */
class Historial(private val nube: Nube, private val ambito: CoroutineScope) {
    class Elegida(val version: Version, val dentro: Contenido)
    var lista by mutableStateOf<List<Version>?>(null); private set
    var elegida by mutableStateOf<Elegida?>(null); private set
    /** La que no se abre sin escribir su contraseña. */
    var cerrada by mutableStateOf<Version?>(null); private set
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
    fun abrir(v: Version) {
        if (abriendo != null) return
        abriendo = v.archivo
        intentar({ abriendo = null }) {
            try { elegida = Elegida(v, nube.abrir(v)) } catch (e: FalloNube) { if (e.motivo == Motivo.CIFRADA) cerrada = v else throw e }
        }
    }
    fun abrirCon(contrasena: String) {
        val v = cerrada ?: return
        if (abriendo != null) return
        abriendo = v.archivo
        intentar({ abriendo = null }) {
            val dentro = nube.abrir(v, contrasena)
            if (dentro == null) fallo = "Esa contraseña no abre esta copia." else { elegida = Elegida(v, dentro); cerrada = null }
        }
    }
    fun volver() { elegida = null; cerrada = null; fallo = null }
    fun recuperar(alAcabar: () -> Unit) {
        val e = elegida ?: return
        intentar { if (nube.recuperar(e.dentro)) alAcabar() else fallo = "No se ha podido recuperar. No se ha cambiado nada; inténtalo de nuevo." }
    }
}
