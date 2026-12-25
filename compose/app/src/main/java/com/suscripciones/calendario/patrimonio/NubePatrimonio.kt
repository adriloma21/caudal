package com.suscripciones.calendario.patrimonio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.datos.Decision
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.Version
import com.suscripciones.calendario.datos.sobrantes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID
import kotlin.coroutines.CoroutineContext

/** Lo que la copia del patrimonio necesita del resto. Todo se llama desde el hilo de la pantalla. */
interface AquiPatrimonio {
    val patrimonio: Patrimonio
    /** Lo cambia y espera a que esté guardado; falla si no se puede. */
    suspend fun poner(p: Patrimonio)
    /** El texto que hay que recordar cifrado en la Boveda; null si ya no hay copia. */
    fun recordar(enlace: String?)
    /** La carpeta de Drive de la cuenta conectada; null si no hay cuenta. Sin preguntar nada. */
    fun drive(): Drive?
}

/** NO_ES: la contraseña no abre la copia que hay en Drive. */
enum class Contrasena { BIEN, CORTA, NO_ES }
/** Una copia de Drive que se cifra con contraseña, como la ve la hoja donde se escribe. */
interface ConContrasena {
    /** Este móvil tiene la contraseña. */
    val puesta: Boolean
    /** En Drive hay una copia que este móvil no sabe abrir. null: no se ha mirado. */
    val hayEnDrive: Boolean?
    val ocupada: Boolean; val problema: Motivo?
    fun mirar()
    suspend fun poner(contrasena: String): Contrasena
    suspend fun cambiar(nueva: String): Contrasena
    suspend fun borrarDeDrive(): Boolean
}

private const val PRINCIPAL = "patrimonio.json"; private const val ANTERIOR = "patrimonio-version-"
private val NOMBRE = Regex("${Regex.escape(ANTERIOR)}(.+)_\\d+\\.json")

/** Un archivo de Drive, aún cerrado y ya abierto. */
private class Cerrada(val archivo: String, val sobre: Sobre)
private class Abierta(val archivo: String, val que: Contenido)
/** Se ha quitado la copia a mitad de un trabajo: lo que faltaba ya no se hace. */
private class Dejado : Exception()

private fun ilegible(): Nothing = throw FalloNube(Motivo.ILEGIBLE)
private fun leerSobreDe(texto: String) = try { leerSobre(texto) } catch (_: FalloSobre) { ilegible() }
private suspend fun Sobre.contenido(llave: Llave) = try { leerContenido(abrir(llave)) } catch (_: FalloSobre) { null } ?: ilegible()

/** Como `decidir` con las suscripciones: PREGUNTAR si los dos lados han cambiado. */
private fun decidir(remota: Contenido?, p: Patrimonio, e: EnlacePatrimonio): Decision = when {
    remota == null -> Decision.SUBIR
    igual(remota.patrimonio, p) -> Decision.IGUAL
    e.sello == null || e.base == null -> if (p.vacio) Decision.BAJAR else if (remota.patrimonio.vacio) Decision.SUBIR else Decision.PREGUNTAR
    remota.sello == e.sello -> Decision.SUBIR
    igual(e.base, p) -> Decision.BAJAR
    else -> Decision.PREGUNTAR
}

/**
 * La copia del patrimonio en Drive, en su propio archivo y cifrada con una contraseña que solo sabe la persona.
 * Sin contraseña puesta no se sube nada. `iteraciones`: menos en los tests, para que no tarden.
 */
class NubePatrimonio(private val aqui: AquiPatrimonio, inicial: String?, private val ambito: CoroutineScope, private val red: CoroutineContext, private val iteraciones: Int = 600_000) : ConContrasena {
    private var enlace by mutableStateOf(leerEnlace(inicial))
    /** Hay contraseña puesta en este móvil. */
    override val puesta: Boolean get() = enlace?.llave != null
    override var ocupada by mutableStateOf(false); private set
    override var problema by mutableStateOf<Motivo?>(null); private set
    private var enChoque by mutableStateOf<Contenido?>(null)
    /** Los dos lados han cambiado y hay que elegir. Es lo que hay en Drive. */
    val choque: Patrimonio? get() = enChoque?.patrimonio
    /** En Drive hay una copia que este móvil aún no sabe abrir: hay que pedir la contraseña que se puso. null: no se ha mirado. */
    override var hayEnDrive by mutableStateOf<Boolean?>(null); private set
    /** Cuándo se guardó la última copia (ISO). */
    val guardada: String? get() = enlace?.guardada

    private var otra = false; private var espera: Job? = null
    /** Cambia al quitar la copia, para que un trabajo a medias no la vuelva a poner. */
    private var turno = 0

    /** Un trabajo cada vez; si llega otro mientras tanto, se repite la comprobación al acabar. */
    private suspend fun hacer(trabajo: suspend () -> Unit) {
        if (ocupada) { otra = true; return }
        ocupada = true
        try {
            var que = trabajo
            while (true) {
                otra = false
                try { que(); problema = null }
                catch (e: CancellationException) { throw e }
                catch (_: Dejado) { }
                catch (e: FalloNube) { problema = e.motivo; return }
                catch (_: Exception) { problema = Motivo.OTRO; return }
                if (!otra) return
                que = ::comprobar
            }
        } finally { ocupada = false }
    }
    /** Lo que pide la persona espera su vez. Va en `ambito`: cerrar la hoja no lo corta a la mitad. */
    private suspend fun pedir(trabajo: suspend () -> Unit) = ambito.async { while (ocupada) delay(20); hacer(trabajo) }.await()
    private suspend fun <T> siSigue(f: suspend () -> T): T { val mio = turno; val r = f(); if (mio != turno) throw Dejado(); return r }
    private suspend fun <T> enRed(f: suspend () -> T): T = siSigue { withContext(red) { f() } }

    private fun recordar(e: EnlacePatrimonio?) { enlace = e; aqui.recordar(e?.let(::escribirEnlace)); alCambiar() }
    private fun recordar(c: Contenido) = recordar((enlace ?: throw Dejado()).copy(sello = c.sello, base = c.patrimonio, guardada = c.guardada))
    private fun masVieja(e: EnlacePatrimonio, l: Llave?) = if (l == null || e.viejas.any { it.es(l.sal, l.iteraciones) }) e.viejas else (e.viejas + l).takeLast(5)
    private fun driveOFalla() = aqui.drive() ?: throw FalloNube(Motivo.SIN_PERMISO)

    private suspend fun hallar(drive: Drive): Cerrada? = try {
        enRed { drive.textosLlamados(PRINCIPAL).firstOrNull()?.let { Cerrada(it, leerSobreDe(drive.leerTexto(it))) } }
    } catch (e: FalloNube) { if (e.motivo == Motivo.ILEGIBLE && !puesta) hayEnDrive = true; throw e }
    /** La de este móvil si abre lo que hay en Drive. null: la contraseña se cambió en otro móvil, y hay que volver a pedirla. */
    private fun llavePara(c: Cerrada?): Llave? {
        val e = enlace ?: return null; val llave = e.llave ?: return null
        if (c == null || llave.sirve(c.sobre)) return llave
        val nueva = e.pendiente?.takeIf { it.sirve(c.sobre) }
        recordar(e.copy(llave = nueva, viejas = masVieja(e, llave), pendiente = null))
        if (nueva == null) { enChoque = null; hayEnDrive = true }
        return nueva
    }

    private suspend fun escribir(drive: Drive, archivo: String?, p: Patrimonio, llave: Llave): Contenido {
        val c = Contenido("${UUID.randomUUID()}", drive.momento(), p); val texto = cerrar(escribirContenido(c), llave)
        if (archivo != null) drive.sustituirTexto(archivo, texto) else drive.crearTexto(PRINCIPAL, texto)
        return c
    }
    private suspend fun listar(drive: Drive): List<Version> = drive.textosQueEmpiezan(ANTERIOR).mapNotNull { (id, nombre) ->
        NOMBRE.matchEntire(nombre)?.groupValues?.get(1)?.takeIf { runCatching { Instant.parse(it) }.isSuccess }?.let { Version(id, it, 0) }
    }.sortedByDescending { it.guardada }
    /** Aparta como versión anterior y quita las que sobran. El nombre no dice cuántas inversiones hay: siempre 0. */
    private suspend fun apartar(drive: Drive, p: Patrimonio, llave: Llave, guardada: String = drive.momento()) {
        if (p.vacio) return
        drive.crearTexto("$ANTERIOR${guardada}_0.json", cerrar(escribirContenido(Contenido("${UUID.randomUUID()}", guardada, p)), llave))
        // si la limpieza falla no pasa nada: se repite la próxima vez
        try { for (v in sobrantes(listar(drive))) drive.borrarTexto(v.archivo) } catch (_: FalloNube) { }
    }
    private suspend fun subir(drive: Drive, vieja: Abierta?, p: Patrimonio, llave: Llave): Contenido {
        if (vieja != null && !igual(vieja.que.patrimonio, p)) apartar(drive, vieja.que.patrimonio, llave, vieja.que.guardada)
        return escribir(drive, vieja?.archivo, p, llave)
    }
    /** Tras cambiar la contraseña, las versiones anteriores pasan a la nueva. Lo que falle se intenta otra vez en la siguiente. */
    private suspend fun renovar(drive: Drive) {
        val e = enlace ?: return; val llave = e.llave ?: return
        if (e.viejas.isEmpty()) return
        try {
            enRed {
                for (v in listar(drive)) try {
                    val sobre = leerSobre(drive.leerTexto(v.archivo))
                    e.viejas.find { !llave.sirve(sobre) && it.sirve(sobre) }?.let { drive.sustituirTexto(v.archivo, cerrar(sobre.abrir(it), llave)) }
                } catch (_: FalloSobre) { /* una que no se puede abrir se queda como está */ }
            }
            enlace?.let { recordar(it.copy(viejas = emptyList())) }
        } catch (_: FalloNube) { }
    }

    private suspend fun comprobar() { val drive = aqui.drive(); if (drive == null) hayEnDrive = null else arreglar(drive) }
    private suspend fun arreglar(drive: Drive) {
        val p = aqui.patrimonio; val cerrada = hallar(drive)
        if (!puesta) { hayEnDrive = cerrada != null; return }
        val llave = llavePara(cerrada) ?: return
        val remota = cerrada?.let { enRed { Abierta(it.archivo, it.sobre.contenido(llave)) } }
        hayEnDrive = false
        // si ha cambiado algo mientras se leía, se vuelve a mirar con lo nuevo
        if (!igual(aqui.patrimonio, p)) { otra = true; return }
        val que = decidir(remota?.que, p, enlace ?: return)
        enChoque = if (que == Decision.PREGUNTAR) remota?.que else null
        when (que) {
            Decision.SUBIR -> recordar(enRed { subir(drive, remota, p, llave) })
            Decision.BAJAR -> traer(remota!!.que)
            Decision.IGUAL -> if (enlace?.sello != remota!!.que.sello) recordar(remota.que)
            Decision.PREGUNTAR -> {}
        }
        renovar(drive)
    }
    // primero los datos: si la app se cierra a medias, nunca parecerá que lo viejo de aquí es un cambio nuevo
    private suspend fun traer(c: Contenido) { siSigue { aqui.poner(c.patrimonio) }; recordar(c) }

    /** Mira si hay algo en Drive, sin contraseña. */
    override fun mirar() { ambito.launch { hacer(::comprobar) } }
    /** Pone la contraseña: abre la copia que haya o crea la primera. FalloNube si no se ha podido saber. */
    override suspend fun poner(contrasena: String): Contrasena {
        if (esCorta(contrasena)) return Contrasena.CORTA
        var r: Contrasena? = null
        pedir {
            val drive = driveOFalla(); val cerrada = hallar(drive)
            val llave = enRed {
                if (cerrada == null) nuevaLlave(contrasena, iteraciones)
                else derivar(contrasena, cerrada.sobre.sal, cerrada.sobre.iteraciones).takeIf { l -> try { cerrada.sobre.abrir(l); true } catch (_: FalloSobre) { false } }
            }
            if (llave == null) { if (!puesta) hayEnDrive = true; r = Contrasena.NO_ES; return@pedir }
            val e = enlace ?: EnlacePatrimonio()
            recordar(e.copy(llave = llave, viejas = masVieja(e, e.llave?.takeIf { !it.es(llave.sal, llave.iteraciones) }), pendiente = null))
            // ya está puesta: si la copia falla ahora, se ve en `problema` y se reintenta sola
            hayEnDrive = false; r = Contrasena.BIEN
            arreglar(drive)
        }
        return r ?: throw FalloNube(problema ?: Motivo.OTRO)
    }
    /** NO_ES: se cambió antes en otro móvil, y primero hay que poner aquella. FalloNube si no se ha podido saber. */
    override suspend fun cambiar(nueva: String): Contrasena {
        if (esCorta(nueva)) return Contrasena.CORTA
        if (!puesta) return poner(nueva)
        var r: Contrasena? = null
        pedir {
            val drive = driveOFalla(); val cerrada = hallar(drive)
            val vieja = llavePara(cerrada) ?: run { r = Contrasena.NO_ES; return@pedir }
            val remota = cerrada?.let { enRed { Abierta(it.archivo, it.sobre.contenido(vieja)) } }
            val llave = enRed { nuevaLlave(nueva, iteraciones) }
            // antes de subir: si se pierde la respuesta, este móvil aún sabrá abrir lo que quedó en Drive
            recordar((enlace ?: throw Dejado()).copy(pendiente = llave))
            // se vuelve a cerrar lo que hay en Drive, no lo de aquí: lo que haya cambiado se compara después como siempre
            val copia = remota?.let { enRed { escribir(drive, it.archivo, it.que.patrimonio, llave) } }
            val e = enlace ?: throw Dejado(); val alDia = copia != null && remota.que.sello == e.sello
            recordar(e.copy(llave = llave, viejas = masVieja(e, vieja), pendiente = null, sello = if (alDia) copia!!.sello else e.sello, guardada = if (alDia) copia!!.guardada else e.guardada))
            r = Contrasena.BIEN
            arreglar(drive)
        }
        return r ?: throw FalloNube(problema ?: Motivo.OTRO)
    }
    fun sincronizar() { if (enlace != null) mirar() }
    /** Tras un cambio; espera un poco para no subir una copia por toque. */
    fun alCambiar() {
        espera?.cancel()
        if (!puesta) return
        // en otro trabajo: el que sube la copia no debe cortarse por un cambio nuevo
        espera = ambito.launch { delay(2500); if (enlace?.base?.let { igual(it, aqui.patrimonio) } != true) sincronizar() }
    }
    fun conservar(laDeDrive: Boolean) {
        ambito.launch {
            pedir {
                val vista = enChoque ?: return@pedir; val p = aqui.patrimonio
                val drive = driveOFalla(); val cerrada = hallar(drive); val llave = llavePara(cerrada) ?: return@pedir
                val remota = cerrada?.let { enRed { Abierta(it.archivo, it.sobre.contenido(llave)) } }
                // la copia ha vuelto a cambiar mientras se decidía: se pregunta otra vez con la nueva
                if (remota != null && remota.que.sello != vista.sello) { enChoque = remota.que; return@pedir }
                if (laDeDrive && remota != null) {
                    enRed { apartar(drive, p, llave) }
                    if (!igual(aqui.patrimonio, p)) { otra = true; return@pedir }
                    traer(remota.que)
                } else recordar(enRed { subir(drive, remota, p, llave) })
                enChoque = null
            }
        }
    }
    private fun olvidar() { turno++; espera?.cancel(); enChoque = null; recordar(null) }
    /** Este móvil deja de copiar. Lo que hay en Drive se queda. */
    fun quitar() { olvidar(); problema = null; hayEnDrive = null }
    /** Borra también lo de Drive, por si se ha olvidado la contraseña y se quiere empezar otra vez. */
    override suspend fun borrarDeDrive(): Boolean {
        var bien = false
        pedir {
            val drive = driveOFalla()
            // la principal, la última: si se corta a medias se sigue viendo que queda algo por borrar
            enRed { for ((archivo) in drive.textosQueEmpiezan(ANTERIOR)) drive.borrarTexto(archivo); for (archivo in drive.textosLlamados(PRINCIPAL)) drive.borrarTexto(archivo) }
            olvidar(); hayEnDrive = false; bien = true
        }
        return bien
    }

    suspend fun versiones(): List<Version> = aqui.drive()?.let { d -> withContext(red) { listar(d) } }.orEmpty()
    suspend fun abrir(v: Version): Patrimonio {
        val drive = driveOFalla(); val llaves = enlace?.let { listOfNotNull(it.llave) + it.viejas }.orEmpty()
        return withContext(red) { val sobre = leerSobreDe(drive.leerTexto(v.archivo)); sobre.contenido(llaves.find { it.sirve(sobre) } ?: ilegible()).patrimonio }
    }
    /** Pone aquí y en Drive lo de una versión anterior. false si no se ha llegado a cambiar nada. */
    suspend fun recuperar(p: Patrimonio): Boolean {
        var bien = false
        pedir {
            val antes = aqui.patrimonio; val drive = driveOFalla(); val cerrada = hallar(drive); val llave = llavePara(cerrada) ?: return@pedir
            val remota = cerrada?.let { enRed { Abierta(it.archivo, it.sobre.contenido(llave)) } }
            // lo de aquí que aún no estuviera en Drive también se aparta
            if (remota == null || !igual(remota.que.patrimonio, antes)) enRed { apartar(drive, antes, llave) }
            if (!igual(aqui.patrimonio, antes)) { otra = true; return@pedir }
            siSigue { aqui.poner(p) }
            bien = true
            recordar(enRed { subir(drive, remota, p, llave) })
            enChoque = null
        }
        return bien
    }
}
