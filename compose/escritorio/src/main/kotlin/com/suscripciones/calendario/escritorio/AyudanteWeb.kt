package com.suscripciones.calendario.escritorio

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.leerWeb
import com.suscripciones.calendario.patrimonio.Consulta
import com.suscripciones.calendario.patrimonio.pedirWeb
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Las únicas fuentes a las que se pregunta en nombre de la web. */
private val FUENTES_WEB = setOf("query1.finance.yahoo.com", "query2.finance.yahoo.com", "api.coingecko.com", "api.frankfurter.dev", "www.ecb.europa.eu", "servicios.ine.es")

/** El navegador guarda los permisos (avisos, Windows Hello) por dirección: conviene que el puerto sea siempre el mismo. */
private val PUERTOS = listOf(47821, 47822, 47823)

private const val NORMAS = "default-src 'self'; script-src 'self' 'wasm-unsafe-eval'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; " +
    "connect-src 'self' data: blob: https://www.googleapis.com%s; font-src 'self' data:; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'"

private val TIPOS = mapOf(
    "html" to "text/html; charset=utf-8", "js" to "text/javascript; charset=utf-8", "mjs" to "text/javascript; charset=utf-8", "wasm" to "application/wasm",
    "svg" to "image/svg+xml", "png" to "image/png", "ttf" to "font/ttf", "json" to "application/json", "txt" to "text/plain; charset=utf-8",
)

/**
 * La versión web, servida desde el propio ordenador. Solo escucha en él y solo atiende al navegador que se haya abierto desde aquí
 * (le deja una galleta con un secreto de este usuario). Guarda los datos de la web cifrados, pregunta los precios, que el navegador
 * no puede pedir solo, y hace el inicio de sesión de Google.
 */
class AyudanteWeb(
    /** Los datos de la web, aparte de los de la ventana: se juntan por Drive, como los de dos aparatos. */
    private val datos: Caja,
    /** Lo que la web no puede leer: la llave de Google y el secreto de la galleta. */
    private val secretos: Caja,
    private val estaticos: (String) -> ByteArray?,
    private val google: Google,
    private val prueba: Boolean,
    private val drive: String? = null,
    private val puertos: List<Int> = PUERTOS,
    private val precios: (String) -> Consulta = { url -> runBlocking { if (URI(url).host == "www.ecb.europa.eu") leerWeb(url)?.let { Consulta(200, it) } ?: throw IOException(url) else pedirWeb(url) } },
) : AutoCloseable {
    private val secreto = secretos.leer("galleta")?.takeIf { it.length >= 40 && it != ILEGIBLE }
        ?: Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(SecureRandom()::nextBytes)).also { secretos.escribir("galleta", it) }
    private var servidores = emptyList<HttpServer>()
    private var puerto = 0
    private val hilos = Executors.newCachedThreadPool { r -> Thread(r).apply { isDaemon = true } }

    /** Empieza a escuchar, si no lo hacía, y devuelve la dirección que hay que abrir en el navegador. */
    @Synchronized
    fun arrancar(): String {
        if (servidores.isEmpty()) {
            var fallo: IOException? = null
            for (p in puertos) {
                try {
                    val uno = escuchar("127.0.0.1", p)
                    puerto = uno.address.port
                    // «localhost» puede ser cualquiera de las dos direcciones del propio ordenador
                    val dos = try { escuchar("::1", puerto) } catch (_: IOException) { null }
                    servidores = listOfNotNull(uno, dos)
                    break
                } catch (e: IOException) { fallo = e }
            }
            if (servidores.isEmpty()) throw fallo ?: IOException("sin puerto")
        }
        return "http://localhost:$puerto/entrar?llave=$secreto"
    }

    private fun escuchar(donde: String, p: Int) = HttpServer.create(InetSocketAddress(InetAddress.getByName(donde), p), 0).apply {
        createContext("/") { x ->
            try { atender(x) } catch (e: Exception) { e.printStackTrace(); runCatching { x.sendResponseHeaders(500, -1) } } finally { x.close() }
        }
        executor = hilos
        start()
    }

    private fun igual(a: String, b: String) = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

    private fun atender(x: HttpExchange) {
        val pedido = x.requestHeaders
        // una web de fuera podría apuntar su nombre a este ordenador: solo se contesta a quien pregunta por «localhost»
        if (pedido.getFirst("Host") != "localhost:$puerto") return contestar(x, 403)
        val ruta = x.requestURI.path
        val q = x.requestURI.rawQuery.orEmpty().split("&").filter { "=" in it }.associate { it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }
        if (ruta == "/entrar") {
            if (!igual(q["llave"].orEmpty(), secreto)) return contestar(x, 403)
            x.responseHeaders.add("Set-Cookie", "caudal=$secreto; Path=/; Max-Age=31536000; HttpOnly; SameSite=Strict")
            x.responseHeaders.add("Location", "/")
            return contestar(x, 303)
        }
        if (!ruta.startsWith("/api/")) return archivo(x, ruta)
        // otra web no puede poner esta cabecera sin permiso, y no se le da
        val origen = pedido.getFirst("Origin")
        if (pedido.getFirst("X-Caudal") != "1" || (origen != null && origen != "http://localhost:$puerto")) return contestar(x, 403)
        val galleta = pedido["Cookie"].orEmpty().flatMap { it.split(";") }.map { it.trim() }.filter { it.startsWith("caudal=") }.map { it.removePrefix("caudal=") }
        if (galleta.none { igual(it, secreto) }) return contestar(x, 403)
        val metodo = x.requestMethod
        when (ruta) {
            "/api/config" -> contestar(x, 200, buildJsonObject { put("prueba", if (prueba) "si" else "no"); drive?.let { put("drive", it) } }.toString())
            "/api/caja" -> caja(x, metodo, q["clave"].orEmpty())
            "/api/pide" -> pide(x, q["url"].orEmpty())
            "/api/google/pedir" -> if (metodo == "POST") permiso(x) { google.conectar() } else contestar(x, 405)
            "/api/google/permiso" -> if (metodo == "POST") permiso(x) { google.permiso(q["caducado"]) } else contestar(x, 405)
            else -> contestar(x, 404)
        }
    }

    private fun caja(x: HttpExchange, metodo: String, clave: String) {
        if (!Regex("[A-Za-z0-9_-]{1,80}").matches(clave)) return contestar(x, 400)
        when (metodo) {
            "GET" -> datos.leer(clave).let { if (it == null) contestar(x, 204) else contestar(x, 200, it) }
            "POST", "DELETE" -> {
                val valor = if (metodo == "DELETE") null else x.requestBody.readNBytes(MAXIMO + 1).also { if (it.size > MAXIMO) return contestar(x, 413) }.decodeToString()
                contestar(x, if (datos.escribir(clave, valor)) 200 else 500)
            }
            else -> contestar(x, 405)
        }
    }

    private fun pide(x: HttpExchange, url: String) {
        val u = runCatching { URI(url) }.getOrNull()
        if (u == null || u.scheme != "https" || u.host !in FUENTES_WEB || u.userInfo != null || u.port !in listOf(-1, 443)) return contestar(x, 403)
        val r = try { precios(url) } catch (_: Exception) { return contestar(x, 502) }
        contestar(x, r.codigo.takeIf { it in 200..599 } ?: 502, r.texto)
    }

    /** El permiso, o el nombre del motivo por el que no lo hay. */
    private fun permiso(x: HttpExchange, dar: () -> String) {
        try { contestar(x, 200, dar()) }
        catch (e: FalloNube) { contestar(x, 401, e.motivo.name) }
        catch (e: Exception) { e.printStackTrace(); contestar(x, 401, Motivo.OTRO.name) }
    }

    private fun archivo(x: HttpExchange, ruta: String) {
        if (x.requestMethod != "GET" && x.requestMethod != "HEAD") return contestar(x, 405)
        val nombre = ruta.removePrefix("/").ifEmpty { "index.html" }
        if (".." in nombre || !Regex("[A-Za-z0-9_./-]+").matches(nombre)) return contestar(x, 404)
        val bytes = estaticos(nombre) ?: return contestar(x, 404)
        x.responseHeaders.add("Content-Type", TIPOS[nombre.substringAfterLast('.')] ?: "application/octet-stream")
        contestarBytes(x, 200, bytes)
    }

    private fun contestar(x: HttpExchange, codigo: Int, texto: String? = null) {
        if (texto != null) x.responseHeaders.add("Content-Type", "text/plain; charset=utf-8")
        contestarBytes(x, codigo, texto?.toByteArray())
    }

    private fun contestarBytes(x: HttpExchange, codigo: Int, bytes: ByteArray?) {
        x.responseHeaders.apply {
            // al actualizar el programa no puede quedar en el navegador nada de la versión anterior
            add("Cache-Control", "no-store"); add("X-Content-Type-Options", "nosniff"); add("Referrer-Policy", "no-referrer"); add("Content-Security-Policy", NORMAS.format(drive?.let { " $it" }.orEmpty()))
        }
        if (bytes == null || bytes.isEmpty() || x.requestMethod == "HEAD") x.sendResponseHeaders(codigo, -1)
        else { x.sendResponseHeaders(codigo, bytes.size.toLong()); x.responseBody.use { it.write(bytes) } }
    }

    @Synchronized
    override fun close() { servidores.forEach { it.stop(0) }; servidores = emptyList() }

    private companion object { const val MAXIMO = 8 * 1024 * 1024 }
}
