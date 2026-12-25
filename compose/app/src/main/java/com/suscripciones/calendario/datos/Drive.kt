package com.suscripciones.calendario.datos

import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.IOException
import java.net.URLEncoder
import java.time.Instant
import java.util.UUID
import com.suscripciones.calendario.ui.APARATO
import com.suscripciones.calendario.ui.TEXTO_SIN_ALTA

enum class Motivo(val texto: String) {
    SIN_PERMISO("Google pide que vuelvas a conectar tu cuenta."),
    SIN_ALTA(TEXTO_SIN_ALTA),
    SIN_SERVICIOS("Este ${APARATO} no tiene los servicios de Google, o están desactualizados."),
    CANCELADO("No se ha conectado la cuenta."),
    SIN_RED("No hay conexión con Google. Se volverá a intentar solo."),
    ILEGIBLE("La copia no se puede leer, así que no se ha tocado. Puede que sea de una versión más nueva de la app."),
    RECHAZADO("Google ha rechazado el acceso a Drive. Vuelve a conectar y acepta el permiso."),
    CIFRADA("La copia de tu Drive está cifrada y este ${APARATO} no tiene la contraseña. No se ha tocado nada."),
    SIN_CONTRASENA("Para copiar a tu Drive falta ponerle una contraseña a la copia."),
    ANTIGUA("Una copia de antes tiene otra contraseña. No se ha tocado nada."),
    OTRO("Google ha dado un error inesperado. Inténtalo de nuevo más tarde."),
}
class FalloNube(val motivo: Motivo, detalle: String = "", causa: Throwable? = null) : Exception("$motivo $detalle", causa)

class Peticion(val metodo: String, val url: String, val permiso: String, val tipo: String?, val cuerpo: String?)
class Contestacion(val codigo: Int, val texto: String)

/** Un archivo de la carpeta. `nombre`: sin el prefijo. `cambiado`: cuándo, si Drive lo dice. */
class Fichero(val id: String, val nombre: String, val cambiado: String?)

/**
 * La carpeta oculta de la app en Drive, con los mismos archivos que la app web.
 * `permiso(viejo)` da uno vigente; si recibe uno caducado, lo descarta antes. `prefijo` aparta los archivos de la app de prueba.
 * Cómo se llega a la red lo pone cada sistema (`porInternet`).
 */
class Drive(
    private val permiso: suspend (caducado: String?) -> String, private val red: suspend (Peticion) -> Contestacion = ::porInternet,
    base: String = "https://www.googleapis.com", private val prefijo: String = "", private val ahora: () -> Instant = Instant::now,
) {
    private val api = "$base/drive/v3"; private val subida = "$base/upload/drive/v3/files"

    private suspend fun pedir(url: String, metodo: String = "GET", tipo: String? = null, cuerpo: String? = null): String {
        suspend fun enviar(p: String) = try { red(Peticion(metodo, url, p, tipo, cuerpo)) } catch (e: IOException) { throw FalloNube(Motivo.SIN_RED, causa = e) }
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
    private suspend fun crear(nombre: String, sello: String, cuerpo: String): String {
        val borde = "suscripciones-$sello"; val ficha = buildJsonObject { put("name", nombre); putJsonArray("parents") { add("appDataFolder") } }
        fun parte(json: String) = "--$borde\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$json\r\n"
        return analizar(pedir("$subida?uploadType=multipart&fields=id", "POST", "multipart/related; boundary=$borde", "${parte("$ficha")}${parte(cuerpo)}--$borde--")).objeto()?.get("id").texto() ?: raro()
    }

    suspend fun correo(): String = analizar(pedir("$api/about?fields=user(emailAddress)")).objeto()?.get("user").objeto()?.get("emailAddress").texto() ?: raro()

    fun momento(): String = momentoDe(ahora())
    /** Todo lo que hay en la carpeta con este prefijo, lo último cambiado primero. */
    suspend fun todos(): List<Fichero> {
        val datos = listOf("spaces" to "appDataFolder", "q" to "name != '-' and trashed = false", "orderBy" to "modifiedTime desc", "pageSize" to "1000", "fields" to "files(id,name,modifiedTime)")
        val o = analizar(pedir("$api/files?" + datos.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" })).objeto() ?: raro()
        // no saber si hay copia no es lo mismo que no haberla: con la duda no se crea otra
        return (o["files"].lista() ?: raro()).mapNotNull { f ->
            val x = f.objeto(); val id = x?.get("id").texto() ?: raro(); val nombre = x?.get("name").texto().orEmpty()
            if (nombre.startsWith(prefijo)) Fichero(id, nombre.removePrefix(prefijo), x?.get("modifiedTime").texto()) else null
        }
    }
    suspend fun leerTexto(archivo: String): String = pedir("$api/files/$archivo?alt=media")
    /** El cuerpo tiene que ser JSON. El nombre va sin el prefijo. Devuelve el archivo. */
    suspend fun crearTexto(nombre: String, json: String): String = crear(prefijo + nombre, "${UUID.randomUUID()}", json)
    suspend fun sustituirTexto(archivo: String, json: String) { pedir("$subida/$archivo?uploadType=media", "PATCH", "application/json", json) }
    suspend fun borrarTexto(archivo: String) { pedir("$api/files/$archivo", "DELETE") }
}
