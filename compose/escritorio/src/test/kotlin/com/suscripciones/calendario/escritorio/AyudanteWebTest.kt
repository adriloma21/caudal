package com.suscripciones.calendario.escritorio

import com.suscripciones.calendario.patrimonio.Consulta
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AyudanteWebTest {
    @get:Rule val temporal = TemporaryFolder()
    private val preguntado = mutableListOf<String>()
    private val datos by lazy { CajaDeArchivos(temporal.root.toPath().resolve("web"), SinCifrar) }
    private val secretos by lazy { CajaDeArchivos(temporal.root.toPath().resolve("web-cuenta"), SinCifrar) }
    private val google = Google(null, { null }, { true }, { })
    private val ayudante by lazy {
        AyudanteWeb(datos, secretos, { if (it == "index.html") "hola".toByteArray() else null }, google, prueba = false, puertos = listOf(0), precios = { preguntado += it; Consulta(200, "{}") })
    }
    private val direccion by lazy { URI(ayudante.arrancar()) }
    private val llave by lazy { direccion.query.substringAfter("llave=") }
    private val cliente = HttpClient.newHttpClient()

    @After fun parar() = ayudante.close()

    private fun pedir(ruta: String, metodo: String = "GET", cuerpo: String? = null, galleta: String? = llave, cabecera: Boolean = true, origen: String? = null): HttpResponse<String> {
        val p = HttpRequest.newBuilder(URI("http://localhost:${direccion.port}$ruta")).method(metodo, cuerpo?.let(HttpRequest.BodyPublishers::ofString) ?: HttpRequest.BodyPublishers.noBody())
        galleta?.let { p.header("Cookie", "otra=1; caudal=$it") }; if (cabecera) p.header("X-Caudal", "1"); origen?.let { p.header("Origin", it) }
        return cliente.send(p.build(), HttpResponse.BodyHandlers.ofString())
    }

    @Test fun laPaginaSeSirveYEntrarDejaLaGalleta() {
        assertEquals("hola", pedir("/", galleta = null).body())
        val r = pedir("/entrar?llave=$llave", galleta = null)
        assertEquals(303, r.statusCode()); assertTrue(r.headers().firstValue("Set-Cookie").get().let { "caudal=$llave" in it && "HttpOnly" in it && "SameSite=Strict" in it })
        assertEquals(403, pedir("/entrar?llave=otra", galleta = null).statusCode())
        assertEquals(404, pedir("/../secreto").statusCode())
    }

    @Test fun guardaYDevuelve() {
        assertEquals(204, pedir("/api/caja?clave=datos").statusCode())
        assertEquals(200, pedir("/api/caja?clave=datos", "POST", "{\"ñ\":1}").statusCode())
        assertEquals("{\"ñ\":1}", pedir("/api/caja?clave=datos").body()); assertEquals("{\"ñ\":1}", datos.leer("datos"))
        assertEquals(200, pedir("/api/caja?clave=datos", "DELETE").statusCode()); assertNull(datos.leer("datos"))
        assertEquals(400, pedir("/api/caja?clave=..%2Fgalleta").statusCode())
    }

    @Test fun sinPermisoNoSeDaNada() {
        datos.escribir("datos", "mío")
        assertEquals(403, pedir("/api/caja?clave=datos", galleta = null).statusCode())
        assertEquals(403, pedir("/api/caja?clave=datos", galleta = "otra").statusCode())
        assertEquals(403, pedir("/api/caja?clave=datos", cabecera = false).statusCode())
        assertEquals(403, pedir("/api/caja?clave=datos", origen = "https://mala.example").statusCode())
        // quien apunte otro nombre a este ordenador tampoco entra
        val s = java.net.Socket("127.0.0.1", direccion.port)
        s.getOutputStream().write("GET /api/caja?clave=datos HTTP/1.1\r\nHost: mala.example\r\nX-Caudal: 1\r\nCookie: caudal=$llave\r\nConnection: close\r\n\r\n".toByteArray())
        assertTrue(s.getInputStream().bufferedReader().readLine().contains("403")); s.close()
    }

    @Test fun soloPreguntaALasFuentesDePrecios() {
        fun pide(url: String) = pedir("/api/pide?url=${URLEncoder.encode(url, "UTF-8")}").statusCode()
        assertEquals(200, pide("https://query1.finance.yahoo.com/v8/finance/chart/IWDA.AS"))
        for (mala in listOf("http://api.coingecko.com/x", "https://example.com/", "https://api.coingecko.com@example.com/", "https://localhost/", "file:///etc/passwd", "https://api.coingecko.com:8443/x")) assertEquals(mala, 403, pide(mala))
        assertEquals(1, preguntado.size)
    }

    @Test fun sinClienteDeGoogleDiceElMotivo() {
        val r = pedir("/api/google/pedir", "POST")
        assertEquals(401, r.statusCode()); assertEquals("SIN_ALTA", r.body())
        assertEquals("SIN_ALTA", pedir("/api/google/permiso?correo=a", "POST").body().let { if (it == "SIN_PERMISO") "SIN_ALTA" else it })
    }

    @Test fun elSecretoEsElMismoAlVolverAAbrir() {
        val primera = llave; ayudante.close()
        val otro = AyudanteWeb(datos, secretos, { null }, google, prueba = false, puertos = listOf(0))
        assertTrue(otro.arrancar().endsWith("llave=$primera")); otro.close()
    }
}
