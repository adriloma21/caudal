package com.suscripciones.calendario.datos

import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.patrimonio.FalloSobre
import com.suscripciones.calendario.patrimonio.Llave
import com.suscripciones.calendario.patrimonio.Sobre
import com.suscripciones.calendario.patrimonio.cerrar
import com.suscripciones.calendario.patrimonio.leerSobre
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

enum class Motivo(val texto: String) {
    SIN_PERMISO("Google pide que vuelvas a conectar tu cuenta."),
    SIN_ALTA("Google todavía no reconoce esta app. Revisa el paquete, la huella SHA-1 y que la API de Drive esté activada en Google Cloud."),
    SIN_SERVICIOS("Este móvil no tiene los servicios de Google, o están desactualizados."),
    CANCELADO("No se ha conectado la cuenta."),
    SIN_RED("No hay conexión con Google. Se volverá a intentar solo."),
    ILEGIBLE("La copia de Drive no se puede leer, así que no se ha tocado. Puede que sea de una versión más nueva de la app."),
    RECHAZADO("Google ha rechazado el acceso a Drive. Vuelve a conectar y acepta el permiso."),
    CIFRADA("Las copias de tu Drive están cifradas y este móvil no tiene la contraseña. No se ha tocado nada."),
    DESCIFRADA("La copia de tu Drive está ahora sin cifrar. Este móvil no la tocará hasta que elijas qué hacer."),
    OTRO("Google ha dado un error inesperado. Inténtalo de nuevo más tarde."),
}
class FalloNube(val motivo: Motivo, detalle: String = "", causa: Throwable? = null) : Exception("$motivo $detalle", causa)

class Peticion(val metodo: String, val url: String, val permiso: String, val tipo: String?, val cuerpo: String?)
class Contestacion(val codigo: Int, val texto: String)

/** Un archivo de copia tal como está en Drive. `sobre`: null si está en claro. */
class Bulto(val archivo: String, val texto: String) {
    val sobre: Sobre? = if (analizar(texto).objeto()?.containsKey("kdf") == true) try { leerSobre(texto) } catch (_: FalloSobre) { throw FalloNube(Motivo.ILEGIBLE) } else null
    /** Lo de dentro, con la llave que lo abre si va cifrado. */
    fun abrir(llaves: List<Llave>): Pair<String, Llave?> {
        val s = sobre ?: return texto to null; val llave = llaves.find { it.sirve(s) } ?: throw FalloNube(Motivo.CIFRADA)
        return try { s.abrir(llave) to llave } catch (_: FalloSobre) { throw FalloNube(Motivo.ILEGIBLE) }
    }
    fun copia(llaves: List<Llave>): Copia = abrir(llaves).let { (claro, llave) -> leerCopia(archivo, claro)?.copy(llave = llave) } ?: throw FalloNube(Motivo.ILEGIBLE)
}
private fun meter(claro: String, llave: Llave?) = if (llave == null) claro else cerrar(claro, llave)

/** Siempre con milésimas, aunque sean cero: las versiones se ordenan por este texto. */
private val MOMENTO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

/**
 * La carpeta oculta de la app en Drive, con los mismos archivos que la app web.
 * `permiso(viejo)` da uno vigente; si recibe uno caducado, lo descarta antes. `prefijo` aparta los archivos de la app de prueba.
 * Espera a la red: fuera de la pantalla.
 */
class Drive(
    private val permiso: (caducado: String?) -> String, private val red: (Peticion) -> Contestacion = ::porInternet,
    base: String = "https://www.googleapis.com", private val prefijo: String = "", private val ahora: () -> Instant = Instant::now,
) {
    private val api = "$base/drive/v3"; private val subida = "$base/upload/drive/v3/files"
    private val principal = "${prefijo}suscripciones.json"
    private val anterior = Regex("${Regex.escape(prefijo)}version-(.+)_(\\d+)\\.json")

    private fun pedir(url: String, metodo: String = "GET", tipo: String? = null, cuerpo: String? = null): String {
        fun enviar(p: String) = try { red(Peticion(metodo, url, p, tipo, cuerpo)) } catch (e: IOException) { throw FalloNube(Motivo.SIN_RED, causa = e) }
        val primero = permiso(null)
        var r = enviar(primero)
        if (r.codigo == 401) r = enviar(permiso(primero))
        if (r.codigo in 200..299) return r.texto
        throw FalloNube(
            when {
                r.codigo == 401 -> Motivo.SIN_PERMISO
                "accessNotConfigured" in r.texto || "SERVICE_DISABLED" in r.texto -> Motivo.SIN_ALTA
                r.codigo == 403 -> Motivo.RECHAZADO
                r.codigo >= 500 || r.codigo == 429 -> Motivo.SIN_RED
                else -> Motivo.OTRO
            }, "${r.codigo} ${r.texto}",
        )
    }
    private fun raro(): Nothing = throw FalloNube(Motivo.OTRO, "respuesta sin sentido")
    private fun buscar(q: String, orden: String, cuantos: Int): List<Pair<String, String>> {
        val datos = listOf("spaces" to "appDataFolder", "q" to "$q and trashed = false", "orderBy" to orden, "pageSize" to "$cuantos", "fields" to "files(id,name)")
        val o = analizar(pedir("$api/files?" + datos.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" })).objeto() ?: raro()
        // no saber si hay copia no es lo mismo que no haberla: con la duda no se crea otra
        return (o["files"].lista() ?: raro()).map { f -> (f.objeto()?.get("id").texto() ?: raro()) to f.objeto()?.get("name").texto().orEmpty() }
    }
    private fun crear(nombre: String, sello: String, cuerpo: String): String {
        val borde = "suscripciones-$sello"; val ficha = buildJsonObject { put("name", nombre); putJsonArray("parents") { add("appDataFolder") } }
        fun parte(json: String) = "--$borde\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$json\r\n"
        return analizar(pedir("$subida?uploadType=multipart&fields=id", "POST", "multipart/related; boundary=$borde", "${parte("$ficha")}${parte(cuerpo)}--$borde--")).objeto()?.get("id").texto() ?: raro()
    }

    fun correo(): String = analizar(pedir("$api/about?fields=user(emailAddress)")).objeto()?.get("user").objeto()?.get("emailAddress").texto() ?: raro()
    fun abrir(archivo: String, llaves: List<Llave> = emptyList()): Copia = Bulto(archivo, leerTexto(archivo)).copia(llaves)
    /** La copia actual, sin abrirla. */
    fun hallar(): Bulto? = buscar("name = '$principal'", "modifiedTime desc", 1).firstOrNull()?.let { Bulto(it.first, leerTexto(it.first)) }
    fun leer(llaves: List<Llave> = emptyList()): Copia? = hallar()?.copia(llaves)
    fun versiones(): List<Version> = buscar("name != '$principal'", "name desc", 100).mapNotNull { (id, nombre) ->
        val (guardada, cuantas) = anterior.matchEntire(nombre)?.destructured ?: return@mapNotNull null
        if (runCatching { Instant.parse(guardada) }.isFailure) null else Version(id, guardada, cuantas.toIntOrNull() ?: return@mapNotNull null)
    }.sortedByDescending { it.guardada }
    /** Aparta unas suscripciones como versión anterior y quita las que sobran. Una lista vacía no merece guardarse. */
    fun apartar(subs: List<Suscripcion>, llave: Llave? = null, guardada: String = MOMENTO.format(ahora())) {
        if (subs.isEmpty()) return
        val sello = "${UUID.randomUUID()}"
        crear(nombreDe(guardada, subs.size, llave), sello, meter(escribirCopia(sello, guardada, subs), llave))
        // si la limpieza falla no pasa nada: se repite la próxima vez
        try { for (v in sobrantes(versiones())) pedir("$api/files/${v.archivo}", "DELETE") } catch (_: FalloNube) { }
    }
    private fun nombreDe(guardada: String, cuantas: Int, llave: Llave?) = "${prefijo}version-${guardada}_${if (llave == null) cuantas else 0}.json"
    /** Sustituye la copia `vieja`, que antes se aparta como versión anterior. Tiene que estar cerrada igual: de cambiar eso se encarga `recerrar`. */
    fun guardar(vieja: Copia?, subs: List<Suscripcion>, llave: Llave? = null): Copia {
        check(vieja == null || vieja.llave === llave)
        val sello = "${UUID.randomUUID()}"; val guardada = MOMENTO.format(ahora()); val cuerpo = meter(escribirCopia(sello, guardada, subs), llave)
        if (vieja != null && vieja.subs != subs) apartar(vieja.subs, llave, vieja.guardada)
        if (vieja != null) pedir("$subida/${vieja.archivo}?uploadType=media", "PATCH", "application/json", cuerpo)
        return Copia(vieja?.archivo ?: crear(principal, sello, cuerpo), sello, guardada, subs, llave)
    }

    /*
     * Cambiar cómo están cerradas las copias (cifrarlas, cambiar la contraseña o quitarla). Se crea el archivo nuevo y después se
     * borra el de antes: al sustituir un archivo, Drive conserva un tiempo su contenido anterior, y ahí seguiría lo que se quiere cerrar.
     */
    /** Lo mismo, con el mismo sello, cerrado con `llave`; null, en claro. */
    fun recerrar(c: Copia, llave: Llave?): Copia {
        val archivo = crear(principal, "${UUID.randomUUID()}", meter(escribirCopia(c.sello, c.guardada, c.subs), llave))
        // si no se puede borrar, manda la más nueva y lo repite `repasar`
        try { borrarTexto(c.archivo) } catch (_: FalloNube) { }
        return c.copy(archivo = archivo, llave = llave)
    }
    /** Pasa a `llave` las versiones anteriores que se puedan abrir y quita las que sobran. Si falla a medias, se puede repetir. */
    fun repasar(llave: Llave?, llaves: List<Llave>) {
        fun listo(b: Bulto) = if (llave == null) b.sobre == null else b.sobre?.let(llave::sirve) == true
        // una copia actual que no se llegó a borrar: si dice otra cosa, se guarda antes como versión
        val actuales = textosLlamados("suscripciones.json")
        if (actuales.size > 1) {
            val buena = abrir(actuales[0], llaves)
            for (archivo in actuales.drop(1)) try {
                val c = abrir(archivo, llaves)
                if (c.subs != buena.subs) apartar(c.subs, llave, c.guardada)
                borrarTexto(archivo)
            } catch (e: FalloNube) { if (e.motivo != Motivo.CIFRADA && e.motivo != Motivo.ILEGIBLE) throw e }
        }
        val todas = versiones(); val sobran = sobrantes(todas)
        for (v in sobran) borrarTexto(v.archivo)
        for (v in todas - sobran.toSet()) try {
            val b = Bulto(v.archivo, leerTexto(v.archivo))
            if (listo(b)) continue
            // aunque la app no entienda lo de dentro, se cierra igual: no debe quedarse a la vista
            val claro = b.abrir(llaves).first
            crear(nombreDe(v.guardada, leerCopia(v.archivo, claro)?.subs?.size ?: 0, llave), "${UUID.randomUUID()}", meter(claro, llave))
            borrarTexto(v.archivo)
        } catch (e: FalloNube) { /* una que no se puede abrir se queda como está */ if (e.motivo != Motivo.CIFRADA && e.motivo != Motivo.ILEGIBLE) throw e }
    }
    /** Borra la copia y sus versiones, por si se ha olvidado la contraseña. La actual, la última: si se corta, se ve que queda algo. */
    fun borrarTodo() { for (v in versiones()) borrarTexto(v.archivo); for (archivo in textosLlamados("suscripciones.json")) borrarTexto(archivo) }

    // Archivos de texto sueltos, para lo que no son suscripciones. Los nombres van sin el prefijo.
    fun momento(): String = MOMENTO.format(ahora())
    /** Los que se llaman así, el último cambiado primero. */
    fun textosLlamados(nombre: String): List<String> = buscar("name = '$prefijo$nombre'", "modifiedTime desc", 100).filter { it.second == prefijo + nombre }.map { it.first }
    /**
     * Archivo y nombre de los que empiezan así, por nombre del último al primero. Se filtra aquí: el «contains» de Drive
     * busca por palabras y no está claro qué hace con los guiones.
     */
    fun textosQueEmpiezan(comienzo: String): List<Pair<String, String>> =
        buscar("name != '$principal'", "name desc", 1000).filter { it.second.startsWith(prefijo + comienzo) }.map { (id, nombre) -> id to nombre.removePrefix(prefijo) }
    fun leerTexto(archivo: String): String = pedir("$api/files/$archivo?alt=media")
    /** El cuerpo tiene que ser JSON. Devuelve el archivo. */
    fun crearTexto(nombre: String, json: String): String = crear(prefijo + nombre, "${UUID.randomUUID()}", json)
    fun sustituirTexto(archivo: String, json: String) { pedir("$subida/$archivo?uploadType=media", "PATCH", "application/json", json) }
    fun borrarTexto(archivo: String) { pedir("$api/files/$archivo", "DELETE") }
}

private fun porInternet(p: Peticion): Contestacion {
    val c = URL(p.url).openConnection() as HttpURLConnection
    try {
        c.requestMethod = p.metodo; c.connectTimeout = 20_000; c.readTimeout = 20_000
        c.setRequestProperty("Authorization", "Bearer ${p.permiso}"); p.tipo?.let { c.setRequestProperty("Content-Type", it) }
        p.cuerpo?.toByteArray()?.let { b -> c.doOutput = true; c.setFixedLengthStreamingMode(b.size); c.outputStream.use { it.write(b) } }
        val codigo = c.responseCode
        return Contestacion(codigo, (if (codigo < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty())
    } finally { c.disconnect() }
}
