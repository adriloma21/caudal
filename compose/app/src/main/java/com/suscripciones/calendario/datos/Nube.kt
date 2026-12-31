package com.suscripciones.calendario.datos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.patrimonio.Llave
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.Sobre
import com.suscripciones.calendario.patrimonio.cerrar
import com.suscripciones.calendario.patrimonio.esCorta
import com.suscripciones.calendario.patrimonio.igual
import com.suscripciones.calendario.patrimonio.leerSobre
import com.suscripciones.calendario.patrimonio.nuevaLlave
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Instant
import java.util.UUID
import kotlin.coroutines.CoroutineContext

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

/** Cómo quedó la última comparación con Drive. */
sealed interface EstadoDeNube {
    data object SinMirar : EstadoDeNube
    data class AlDia(val desde: Long) : EstadoDeNube
    /** Drive y este aparato han cambiado los dos en `partes`, y hay que elegir. */
    class Choque(val remota: Contenido, val partes: Set<Parte>) : EstadoDeNube
    data class Parada(val motivo: Motivo) : EstadoDeNube
}

/** Lo que hay a cada lado. `unica`: el archivo de la copia, si ya existe. */
private class Lados(
    val unica: String?, val remota: Contenido?, val subs: List<Suscripcion>, val patrimonio: Patrimonio?, val ajustes: Ajustes,
    val deSubs: Manda, val dePatrimonio: Manda,
) {
    val dudas get() = setOfNotNull(Parte.SUSCRIPCIONES.takeIf { deSubs == Manda.NADIE }, Parte.PATRIMONIO.takeIf { dePatrimonio == Manda.NADIE })
    fun resueltos(m: Manda) = Lados(unica, remota, subs, patrimonio, ajustes, if (deSubs == Manda.NADIE) m else deSubs, if (dePatrimonio == Manda.NADIE) m else dePatrimonio)
}

private fun ilegible(): Nothing = throw FalloNube(Motivo.ILEGIBLE)
private suspend fun Sobre.contenido(llave: Llave): Contenido = leerContenido(abrir(llave)) ?: ilegible()
private suspend fun Drive.sobre(archivo: String): Sobre = leerSobre(leerTexto(archivo)) ?: ilegible()
private suspend fun Drive.unica(): Fichero? = todos().firstOrNull { it.nombre == UNICA }
private suspend fun Drive.versiones(): List<Version> = todos().mapNotNull(::versionDe).sortedByDescending { it.guardada }
/** Lo que no se puede leer se queda como está, sin parar lo demás. */
private suspend fun siSeLee(f: suspend () -> Unit) { try { f() } catch (e: FalloNube) { if (e.motivo != Motivo.ILEGIBLE) throw e } }

/**
 * Mantiene iguales este aparato y Drive, con un solo archivo cifrado que lleva las suscripciones y el patrimonio.
 * Los ajustes también van, pero cada aparato tiene los suyos: en la copia quedan los últimos que se cambiaron, y solo los coge
 * un aparato que se conecta por primera vez sin haber tocado los suyos.
 * Se usa desde un solo hilo, el de la pantalla; lo que espera a la red va en `red`. `iteraciones`: menos en los tests, para que no tarden.
 */
class Nube(
    private val aqui: Aqui, inicial: Enlace?, private val ambito: CoroutineScope, private val red: CoroutineContext,
    private val iteraciones: Int = 600_000, private val reloj: () -> Long,
) {
    var enlace by mutableStateOf(inicial); private set
    var estado by mutableStateOf<EstadoDeNube>(EstadoDeNube.SinMirar); private set
    var ocupada by mutableStateOf(false); private set
    /** Este aparato tiene la contraseña. */
    val puesta get() = enlace?.llaves?.actual != null
    /** Cuándo se guardó la última copia (ISO). */
    val guardada get() = enlace?.guardada
    val motivo get() = (estado as? EstadoDeNube.Parada)?.motivo
    /** Ya se ha comparado con Drive, o no hay cuenta: se puede cambiar algo sin que choque con otro aparato. */
    val asentada get() = enlace == null || (!ocupada && (estado is EstadoDeNube.AlDia || estado is EstadoDeNube.Parada))

    /** Los trabajos van de uno en uno, y al desconectar se cortan. */
    private val trabajos = SupervisorJob(ambito.coroutineContext[Job]); private val turno = Mutex()
    /** Hay una comparación esperando su turno: otra más sobraría. */
    private var enCola = false
    private var espera: Job? = null

    private fun lanzar(trabajo: suspend () -> EstadoDeNube): Job = ambito.launch(trabajos) {
        turno.withLock {
            ocupada = true
            estado = try { trabajo() }
                catch (e: CancellationException) { throw e }
                catch (e: FalloNube) { EstadoDeNube.Parada(e.motivo) }
                catch (_: Exception) { EstadoDeNube.Parada(Motivo.OTRO) }
                finally { ocupada = false }
            aqui.alAcabar()
        }
    }
    /** Lo que pide la persona: cerrar la hoja no lo corta. Contesta en cuanto se llama a `listo`, y lo que quede sigue solo. null: ha acabado sin llamarlo. */
    private suspend fun <T : Any> pedir(trabajo: suspend (listo: (T) -> Unit) -> EstadoDeNube): T? {
        val r = CompletableDeferred<T?>()
        lanzar { trabajo { r.complete(it) } }.invokeOnCompletion { r.complete(null) }
        return r.await()
    }
    private suspend fun <T> enRed(f: suspend () -> T): T = withContext(red) { f() }

    private fun recordar(e: Enlace?) { enlace = e; aqui.recordar(e); alCambiar() }
    private fun conectada() = enlace ?: throw FalloNube(Motivo.SIN_PERMISO)
    private fun drive() = aqui.drive(conectada().correo)
    private fun cierre() = conectada().llaves.actual ?: throw FalloNube(Motivo.CIFRADA)

    /** La llave que abre este sobre, entre las que se recuerdan. Falla si la contraseña se cambió o se puso en otro aparato. */
    private fun llavePara(sobre: Sobre): Llave {
        val e = conectada(); val llave = e.llaves.todas.find { it.sirve(sobre) }
        // si era la de un cambio que se quedó a medias, faltan por pasar a ella las versiones anteriores
        if (llave !== e.llaves.actual) recordar(e.copy(llaves = e.llaves.con(llave), repasar = e.repasar || (llave != null && llave === e.llaves.pendiente)))
        return llave ?: throw FalloNube(Motivo.CIFRADA)
    }
    /** Lee lo de Drive y lo de aquí. Falla si no se puede seguir sin que la persona haga algo. */
    private suspend fun leer(drive: Drive): Lados {
        val subs = aqui.subs; val ajustes = aqui.ajustes; val patrimonio = aqui.patrimonio()
        val unicas = enRed { drive.todos() }.filter { it.nombre == UNICA }; val unica = unicas.firstOrNull()?.id
        if (unica == null && !puesta) throw FalloNube(Motivo.SIN_CONTRASENA)
        val remota = unica?.let { val sobre = enRed { drive.sobre(it) }; val llave = llavePara(sobre); enRed { sobre.contenido(llave) } }
        for (f in unicas.drop(1)) enRed { siSeLee { sobra(drive, f) } }
        return Lados(
            unica, remota, subs, patrimonio, ajustes,
            decidir(remota?.subs, subs, leerSubs(conectada().base), List<Suscripcion>::isEmpty) { x, y -> x == y },
            decidir(remota?.patrimonio, patrimonio, aqui.baseDelPatrimonio(), Patrimonio::vacio, ::igual),
        )
    }
    /** Si dos aparatos crearon la copia a la vez, la que sobra se guarda como versión. */
    private suspend fun sobra(drive: Drive, f: Fichero) {
        val sobre = drive.sobre(f.id)
        apartar(drive, sobre.contenido(conectada().llaves.todas.find { it.sirve(sobre) } ?: ilegible()))
        drive.borrarTexto(f.id)
    }
    private fun haCambiado(l: Lados) = aqui.subs != l.subs || aqui.ajustes != l.ajustes || !mismos(aqui.patrimonioAbierto ?: l.patrimonio, l.patrimonio)

    /** Aparta un contenido como versión anterior y quita las que sobran. Lo vacío no merece guardarse. */
    private suspend fun apartar(drive: Drive, c: Contenido) {
        if (c.subs.isNullOrEmpty() && c.patrimonio?.vacio != false) return
        drive.crearTexto(nombreDeVersion(c.guardada), cerrar(escribirContenido(c), cierre()))
        // si la limpieza falla no pasa nada: se repite la próxima vez
        try { for (v in sobrantes(drive.versiones())) drive.borrarTexto(v.archivo) } catch (_: FalloNube) { }
    }
    private suspend fun subir(drive: Drive, l: Lados, subs: List<Suscripcion>, patrimonio: Patrimonio?, ajustes: Ajustes): Contenido {
        val c = Contenido("${UUID.randomUUID()}", drive.momento(), subs, patrimonio, ajustes); val texto = cerrar(escribirContenido(c), cierre())
        if (l.remota != null && !mismo(l.remota, c)) apartar(drive, l.remota)
        if (l.unica == null) drive.crearTexto(UNICA, texto) else drive.sustituirTexto(l.unica, texto)
        return c
    }
    /** `ajustes`: los que se quedan en este aparato. */
    private fun anotar(c: Contenido, conPatrimonio: Boolean, ajustes: Ajustes) {
        // primero la base: si se corta a medias, nunca parecerá que lo viejo de aquí es un cambio nuevo
        if (conPatrimonio) aqui.recordarBase(c.patrimonio)
        val e = conectada(); val nuevo = e.copy(sello = c.sello, base = c.subs?.let(::escribirSubs), guardada = c.guardada, ajustes = ajustes)
        if (nuevo != e) recordar(nuevo)
    }
    /** Los que van en la copia: los de aquí si se han cambiado aquí o si no lleva ninguno. */
    private fun ajustesPara(l: Lados): Ajustes {
        val antes = conectada().ajustes
        return l.remota?.ajustes?.takeIf { antes == null || antes == l.ajustes } ?: l.ajustes
    }
    /** false: aquí se ha tocado algo mientras tanto, y hay que volver a mirar. */
    private suspend fun aplicar(drive: Drive, l: Lados): Boolean {
        if (haCambiado(l)) return false
        val remota = l.remota; val ajustes = ajustesPara(l)
        val subs = remota?.subs?.takeIf { l.deSubs == Manda.DRIVE } ?: l.subs
        val patrimonio = remota?.patrimonio?.takeIf { l.dePatrimonio == Manda.DRIVE } ?: l.patrimonio ?: remota?.patrimonio
        // un aparato recién conectado y con los ajustes sin tocar coge los de la copia
        val coge = remota?.ajustes?.takeIf { conectada().sello == null && l.ajustes == Ajustes() }
        val escrita = remota?.takeIf { it.ajustes == ajustes && it.subs == subs && mismos(it.patrimonio, patrimonio) } ?: enRed { subir(drive, l, subs, patrimonio, ajustes) }
        // lo que se haya tocado mientras se subía no se pisa
        if (haCambiado(l)) return false
        if (l.deSubs == Manda.DRIVE) aqui.poner(subs)
        if (l.dePatrimonio == Manda.DRIVE && patrimonio != null) aqui.ponerPatrimonio(patrimonio)
        if (coge != null) aqui.ponerAjustes(coge)
        anotar(escrita, l.patrimonio != null, coge ?: l.ajustes)
        return true
    }
    private suspend fun comparar(drive: Drive): EstadoDeNube {
        while (true) {
            val l = leer(drive)
            if (l.remota != null && l.dudas.isNotEmpty()) return EstadoDeNube.Choque(l.remota, l.dudas)
            if (aplicar(drive, l)) break
        }
        repasar(drive)
        return EstadoDeNube.AlDia(reloj())
    }
    /** Tras cambiar la contraseña, las versiones anteriores pasan a la nueva. Lo que falle se intenta otra vez en la siguiente. */
    private suspend fun repasar(drive: Drive) {
        val e = conectada(); val llave = cierre()
        if (!e.repasar) return
        try {
            enRed {
                for (v in drive.versiones()) siSeLee {
                    val sobre = drive.sobre(v.archivo)
                    val texto = if (llave.sirve(sobre)) null else e.llaves.viejas.find { it.sirve(sobre) }?.let { sobre.abrir(it) }
                    if (texto != null) drive.sustituirTexto(v.archivo, cerrar(texto, llave))
                }
            }
            recordar(conectada().copy(repasar = false))
        } catch (_: FalloNube) { }
    }

    fun sincronizar() {
        if (enlace == null || aqui.parada || enCola) return
        enCola = true
        lanzar { enCola = false; comparar(drive()) }
    }
    /** Solo por ver si hay algo nuevo, como al entrar en Patrimonio: sobra si ya se está en ello o se acaba de hacer. */
    fun asomarse() {
        val visto = (estado as? EstadoDeNube.AlDia)?.desde
        if (!ocupada && (visto == null || reloj() - visto >= RECIEN)) sincronizar()
    }
    /** Tras un cambio espera un poco, para no subir una copia por cada toque. */
    fun alCambiar() {
        espera?.cancel()
        // en otro trabajo: el que sube la copia no debe cortarse por un cambio nuevo
        if (puesta) espera = ambito.launch {
            delay(2500)
            val e = enlace ?: return@launch
            val cambia = leerSubs(e.base) != aqui.subs || e.ajustes != aqui.ajustes || aqui.patrimonioAbierto?.let { !mismos(aqui.baseDelPatrimonio(), it) } == true
            if (cambia) sincronizar()
        }
    }

    fun conectar(pedirPermiso: suspend () -> String) = lanzar {
        val permiso = pedirPermiso(); val correo = enRed { aqui.driveCon(permiso).correo() }; val e = enlace
        if (e?.correo != correo) {
            // otra cuenta es otra copia: de la anterior solo vale la contraseña
            if (e != null) aqui.recordarBase(null)
            recordar(Enlace(correo, llaves = e?.llaves ?: Llaves()))
        }
        comparar(drive())
    }
    fun desconectar() {
        trabajos.cancelChildren(); espera?.cancel(); enCola = false; estado = EstadoDeNube.SinMirar
        aqui.recordarBase(null); recordar(null)
    }

    /** Abre la copia que haya o, si no la hay, pone la contraseña con la que se creará. FalloNube si no se ha podido saber. */
    suspend fun poner(contrasena: String): Contrasena {
        if (esCorta(contrasena)) return Contrasena.CORTA
        return pedir { listo ->
            val drive = drive()
            val llave = enRed { val unica = drive.unica(); if (unica == null) nuevaLlave(contrasena, iteraciones) else drive.sobre(unica.id).llaveDe(contrasena) }
            if (llave == null) { listo(Contrasena.NO_ES); throw FalloNube(Motivo.CIFRADA) }
            ponerLlave(llave); listo(Contrasena.BIEN)
            comparar(drive)
        } ?: throw FalloNube(motivo ?: Motivo.OTRO)
    }
    private fun ponerLlave(llave: Llave) = conectada().let { recordar(it.copy(llaves = it.llaves.con(llave), repasar = true)) }
    /** NO_ES: se cambió antes en otro aparato, y primero hay que poner aquella. FalloNube si no se ha podido saber. */
    suspend fun cambiar(nueva: String): Contrasena {
        if (esCorta(nueva)) return Contrasena.CORTA
        if (!puesta) return poner(nueva)
        return pedir { listo ->
            val drive = drive(); val unica = enRed { drive.unica() }
            // se vuelve a cerrar lo que hay en Drive, no lo de aquí: lo que haya cambiado se compara después como siempre
            val texto = unica?.let {
                val sobre = enRed { drive.sobre(it.id) }
                val vieja = try { llavePara(sobre) } catch (e: FalloNube) { listo(Contrasena.NO_ES); throw e }
                enRed { sobre.abrir(vieja) } ?: ilegible()
            }
            val llave = enRed { nuevaLlave(nueva, iteraciones) }
            // antes de subir: si se pierde la respuesta, este aparato aún sabrá abrir lo que quedó en Drive
            conectada().let { recordar(it.copy(llaves = it.llaves.copy(pendiente = llave))) }
            if (unica != null && texto != null) enRed { drive.sustituirTexto(unica.id, cerrar(texto, llave)) }
            ponerLlave(llave)
            // ya está cambiada: pasar las versiones anteriores a la nueva puede tardar, y no hay que esperarlo
            listo(Contrasena.BIEN)
            comparar(drive)
        } ?: throw FalloNube(motivo ?: Motivo.OTRO)
    }

    /** Decide el choque: con la copia de Drive o con lo de este aparato. Lo que se deja queda como versión anterior. */
    fun conservar(quien: Manda) {
        // el que se está viendo al pulsar: si hay algo en marcha, puede ser otro cuando le toque
        val vista = estado as? EstadoDeNube.Choque ?: return
        lanzar { conservar(quien, vista) }
    }
    private suspend fun conservar(quien: Manda, vista: EstadoDeNube.Choque): EstadoDeNube {
        val drive = drive(); val l = leer(drive)
        // si la copia ha vuelto a cambiar mientras se decidía, se pregunta otra vez con la nueva
        if (l.remota?.sello == vista.remota.sello) {
            if (quien == Manda.DRIVE) enRed { apartar(drive, Contenido("", drive.momento(), l.subs, l.patrimonio)) }
            if (aplicar(drive, l.resueltos(quien))) return EstadoDeNube.AlDia(reloj())
        }
        return comparar(drive)
    }
    /** Borra la copia de Drive y sus versiones, por si se ha olvidado la contraseña. */
    suspend fun borrarDeDrive(): Boolean = pedir { listo ->
        val drive = drive()
        enRed {
            // la principal, la última: si se corta a medias se sigue viendo que queda algo por borrar
            val (unicas, otros) = drive.todos().partition { it.nombre == UNICA }
            for (f in otros.filter { versionDe(it) != null } + unicas) drive.borrarTexto(f.id)
        }
        aqui.recordarBase(null); recordar(Enlace(conectada().correo)); listo(true)
        EstadoDeNube.Parada(Motivo.SIN_CONTRASENA)
    } == true

    suspend fun versiones(): List<Version> = enlace?.let { e -> enRed { aqui.drive(e.correo).versiones() } }.orEmpty()
    /** Lo que hay dentro, sin las partes vacías si otra trae algo: allí no se usaban, y restaurar no debe borrar las de aquí. null: hace falta su contraseña, o la escrita no es. */
    private suspend fun abrir(sobre: Sobre, contrasena: String?): Contenido? {
        val llave = enlace?.llaves?.todas?.find { it.sirve(sobre) } ?: contrasena?.let { sobre.llaveDe(it) } ?: return null
        val c = sobre.contenido(llave); val subs = c.subs?.takeIf { it.isNotEmpty() }; val patrimonio = c.patrimonio?.takeIf { it != Patrimonio() }
        return if (subs == null && patrimonio == null) c else c.copy(subs = subs, patrimonio = patrimonio)
    }
    suspend fun abrir(v: Version, contrasena: String? = null): Contenido? = drive().let { enRed { abrir(it.sobre(v.archivo), contrasena) } }
    /** FalloNube ILEGIBLE: no es una copia. */
    suspend fun leerArchivo(texto: String, contrasena: String?): Contenido? = enRed { abrir(leerSobre(texto) ?: ilegible(), contrasena) }

    private suspend fun poner(c: Contenido) { c.subs?.let { aqui.poner(it) }; c.patrimonio?.let { aqui.ponerPatrimonio(it) } }
    /** Pone aquí y en Drive lo de una versión anterior, menos sus ajustes. false si no se ha llegado a cambiar nada. */
    suspend fun recuperar(c: Contenido): Boolean = pedir { listo ->
        val drive = drive(); val l = leer(drive)
        if (c.patrimonio != null && l.patrimonio == null) throw FalloNube(Motivo.OTRO, "el patrimonio de aquí no se puede abrir")
        // lo de aquí que aún no estuviera en Drive también se aparta
        val antes = Contenido("", drive.momento(), l.subs, l.patrimonio)
        if (l.remota == null || !mismo(l.remota, antes)) enRed { apartar(drive, antes) }
        if (!haCambiado(l)) {
            poner(c); listo(true)
            anotar(enRed { subir(drive, l, c.subs ?: l.subs, c.patrimonio ?: l.patrimonio ?: l.remota?.patrimonio, ajustesPara(l)) }, l.patrimonio != null, l.ajustes)
        }
        comparar(drive)
    } == true

    /**
     * El texto de un archivo de copia: cifrado con la contraseña que se dé o, con null, con la de la copia.
     * null si no hay con qué cifrarlo. Sin el patrimonio si aquí no se puede abrir.
     */
    suspend fun archivo(contrasena: String?): String? {
        if (contrasena != null && esCorta(contrasena)) return null
        val c = Contenido("${UUID.randomUUID()}", momentoDe(Instant.now()), aqui.subs, aqui.patrimonio(), aqui.ajustes)
        return enRed { (if (contrasena == null) enlace?.llaves?.actual else nuevaLlave(contrasena, iteraciones))?.let { cerrar(escribirContenido(c), it) } }
    }
    /** Pone aquí lo de un archivo, y la copia de Drive lo recoge. false si no se ha podido. */
    suspend fun restaurar(c: Contenido): Boolean {
        // antes se sube lo que falte, para que quede entre las versiones anteriores
        if (puesta) pedir<Unit> { comparar(drive()) }
        if (c.patrimonio != null && aqui.patrimonio() == null) return false
        try { poner(c); c.ajustes?.let { aqui.ponerAjustes(it) } } catch (_: IOException) { return false }
        sincronizar()
        return true
    }
}

/** La pantalla «Versiones anteriores». */
class Historial(private val nube: Nube, private val ambito: CoroutineScope) {
    /** Lo que se está viendo. */
    sealed interface Vista {
        data object Lista : Vista
        class Dentro(val version: Version, val contenido: Contenido) : Vista
        /** No se abre sin escribir su contraseña. */
        class Cerrada(val version: Version) : Vista
    }
    var vista by mutableStateOf<Vista>(Vista.Lista); private set
    var lista by mutableStateOf<List<Version>?>(null); private set
    /** El archivo que se está abriendo. */
    var abriendo by mutableStateOf<String?>(null); private set
    var fallo by mutableStateOf<String?>(null); private set
    init { buscar() }

    private fun intentar(f: suspend () -> Unit) = ambito.launch {
        fallo = null
        try { f() } catch (e: FalloNube) { fallo = if (e.motivo == Motivo.ILEGIBLE) "Esta versión no se puede leer. Prueba con otra." else e.motivo.texto }
        abriendo = null
    }
    fun buscar() { intentar { lista = nube.versiones() } }
    fun mirar(v: Version) {
        if (abriendo != null) return
        abriendo = v.archivo
        intentar { vista = nube.abrir(v)?.let { Vista.Dentro(v, it) } ?: Vista.Cerrada(v) }
    }
    /** Con su contraseña. Devuelve lo que ha fallado, o null si se ha abierto. */
    suspend fun abrir(v: Version, contrasena: String): String? {
        vista = Vista.Dentro(v, nube.abrir(v, contrasena) ?: return "Esa contraseña no abre esta copia.")
        return null
    }
    fun volver() { vista = Vista.Lista; fallo = null }
    fun recuperar(c: Contenido, alAcabar: () -> Unit) {
        intentar { if (nube.recuperar(c)) alAcabar() else fallo = "No se ha podido recuperar. No se ha cambiado nada; inténtalo de nuevo." }
    }
}
