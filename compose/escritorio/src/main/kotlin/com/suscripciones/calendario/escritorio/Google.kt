package com.suscripciones.calendario.escritorio

import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/** Los mismos motivos que entiende la copia de Drive (`datos.Motivo`). */
enum class Fallo { SIN_ALTA, SIN_PERMISO, CANCELADO, SIN_RED, OTRO }
class FalloGoogle(val fallo: Fallo, detalle: String = "", causa: Throwable? = null) : Exception("$fallo $detalle", causa)

/** El cliente «de ordenador» del proyecto de Google Cloud. Google no considera secreto el suyo, pero no va en el repositorio. */
class ClienteGoogle(val id: String, val secreto: String)

private fun objeto(texto: String): JsonObject? = runCatching { Json.parseToJsonElement(texto) }.getOrNull() as? JsonObject
private fun JsonObject.texto(clave: String) = (this[clave] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

/** El JSON que se descarga de Google Cloud al crear el cliente. */
fun leerClienteGoogle(json: String?): ClienteGoogle? {
    val o = json?.let(::objeto)?.get("installed") as? JsonObject ?: return null
    return ClienteGoogle(o.texto("client_id") ?: return null, o.texto("client_secret") ?: return null)
}

private const val CARPETA = "https://www.googleapis.com/auth/drive.appdata"
private const val AUTORIZAR = "https://accounts.google.com/o/oauth2/v2/auth"
private const val CANJEAR = "https://oauth2.googleapis.com/token"

private fun codificar(t: String) = URLEncoder.encode(t, "UTF-8")
private fun url64(b: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(b)
private fun azar() = url64(ByteArray(32).also(SecureRandom()::nextBytes))

private fun porInternet(url: String, campos: Map<String, String>): Pair<Int, String> {
    val c = URI(url).toURL().openConnection() as HttpURLConnection
    try {
        c.requestMethod = "POST"; c.connectTimeout = 20_000; c.readTimeout = 20_000; c.doOutput = true
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        c.outputStream.use { it.write(campos.entries.joinToString("&") { (k, v) -> "$k=${codificar(v)}" }.toByteArray()) }
        val codigo = c.responseCode
        return codigo to (if (codigo < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
    } finally { c.disconnect() }
}

/**
 * El permiso para la carpeta oculta de la app en Drive, como en el móvil. Se concede una vez en el navegador (con PKCE, y Google
 * vuelve a un servidor que solo escucha en este ordenador) y queda una llave de refresco, que `guardar` deja cifrada.
 * Espera a la red y a la persona: fuera de la pantalla.
 */
class Google(
    private val cliente: ClienteGoogle?,
    private val leer: () -> String?,
    private val guardar: (String?) -> Boolean,
    private val navegador: (URI) -> Unit,
    private val enviar: (String, Map<String, String>) -> Pair<Int, String> = ::porInternet,
    private val ahora: () -> Long = System::currentTimeMillis,
    private val espera: Long = 5 * 60_000,
) {
    private var permiso: String? = null
    private var caduca = 0L
    private var enCurso: CompletableFuture<String>? = null

    private fun cliente() = cliente ?: throw FalloGoogle(Fallo.SIN_ALTA, "esta copia de Caudal no lleva el cliente de Google")

    /** Abre Google en el navegador y espera. Devuelve un permiso recién dado. Volver a llamar abandona el intento anterior. */
    fun conectar(): String {
        val c = cliente()
        val codigo = CompletableFuture<String>()
        synchronized(this) { enCurso?.completeExceptionally(FalloGoogle(Fallo.CANCELADO)); enCurso = codigo }
        val estado = azar(); val secreto = azar()
        val servidor = HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0)
        try {
            val vuelta = "http://127.0.0.1:${servidor.address.port}"
            servidor.createContext("/") { x ->
                val q = x.requestURI.rawQuery.orEmpty().split("&").filter { "=" in it }.associate { it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }
                // cualquier otra cosa (el icono de la pestaña, otra web que pruebe el puerto) se ignora
                val nuestra = q["state"] == estado && (q["code"] != null || q["error"] != null)
                val texto = if (!nuestra) "" else "<!doctype html><meta charset=utf-8><title>Caudal</title><p>${if (q["code"] != null) "Listo." else "No se ha conectado."} Ya puedes cerrar esta pestaña y volver a Caudal."
                val bytes = texto.toByteArray()
                x.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
                x.sendResponseHeaders(if (nuestra) 200 else 404, if (bytes.isEmpty()) -1 else bytes.size.toLong())
                if (bytes.isNotEmpty()) x.responseBody.use { it.write(bytes) }
                x.close()
                if (nuestra) q["code"]?.let(codigo::complete) ?: codigo.completeExceptionally(FalloGoogle(Fallo.CANCELADO, q["error"].orEmpty()))
            }
            servidor.start()
            val reto = url64(MessageDigest.getInstance("SHA-256").digest(secreto.toByteArray()))
            val pregunta = listOf(
                "client_id" to c.id, "redirect_uri" to vuelta, "response_type" to "code", "scope" to CARPETA, "state" to estado,
                "code_challenge" to reto, "code_challenge_method" to "S256", "access_type" to "offline", "prompt" to "consent select_account",
            )
            try { navegador(URI("$AUTORIZAR?" + pregunta.joinToString("&") { (k, v) -> "$k=${codificar(v)}" })) }
            catch (e: Exception) { throw FalloGoogle(Fallo.OTRO, "no se ha podido abrir el navegador", e) }
            val recibido = try { codigo.get(espera, TimeUnit.MILLISECONDS) }
            catch (e: TimeoutException) { throw FalloGoogle(Fallo.CANCELADO, causa = e) }
            catch (e: ExecutionException) { throw e.cause as? FalloGoogle ?: FalloGoogle(Fallo.OTRO, causa = e) }
            val r = pedir(mapOf("grant_type" to "authorization_code", "code" to recibido, "code_verifier" to secreto, "redirect_uri" to vuelta))
            // Google deja conceder el permiso a medias: sin la carpeta no hay copia
            if (CARPETA !in r.texto("scope").orEmpty().split(" ")) throw FalloGoogle(Fallo.SIN_PERMISO)
            val refresco = r.texto("refresh_token") ?: throw FalloGoogle(Fallo.OTRO, "sin llave de refresco")
            if (!guardar(refresco)) throw FalloGoogle(Fallo.OTRO, "no se ha podido guardar")
            return recordar(r)
        } finally { servidor.stop(0) }
    }

    /** Uno vigente. Si recibe el que Drive ha rechazado, pide otro. */
    @Synchronized
    fun permiso(caducado: String?): String {
        permiso?.takeIf { it != caducado && ahora() < caduca }?.let { return it }
        val refresco = leer()?.takeIf { it.isNotEmpty() && it != ILEGIBLE } ?: throw FalloGoogle(Fallo.SIN_PERMISO)
        return recordar(pedir(mapOf("grant_type" to "refresh_token", "refresh_token" to refresco)))
    }

    private fun recordar(r: JsonObject): String {
        val nuevo = r.texto("access_token") ?: throw FalloGoogle(Fallo.OTRO, "respuesta sin permiso")
        // un minuto de margen para que no caduque por el camino
        synchronized(this) { permiso = nuevo; caduca = ahora() + ((r["expires_in"] as? JsonPrimitive)?.longOrNull ?: 0) * 1000 - 60_000 }
        return nuevo
    }

    private fun pedir(campos: Map<String, String>): JsonObject {
        val c = cliente()
        val (codigo, texto) = try { enviar(CANJEAR, campos + mapOf("client_id" to c.id, "client_secret" to c.secreto)) }
        catch (e: IOException) { throw FalloGoogle(Fallo.SIN_RED, causa = e) }
        if (codigo in 200..299) return objeto(texto) ?: throw FalloGoogle(Fallo.OTRO, "respuesta sin sentido")
        val error = objeto(texto)?.texto("error")
        throw FalloGoogle(
            when {
                // revocada o caducada: ya no sirve
                error == "invalid_grant" -> Fallo.SIN_PERMISO.also { synchronized(this) { permiso = null }; guardar(null) }
                error == "invalid_client" || error == "unauthorized_client" -> Fallo.SIN_ALTA
                codigo >= 500 || codigo == 429 -> Fallo.SIN_RED
                else -> Fallo.OTRO
            }, "$codigo $texto",
        )
    }
}
