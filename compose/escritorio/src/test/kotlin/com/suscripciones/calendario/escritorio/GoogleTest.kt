package com.suscripciones.calendario.escritorio

import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.Base64
import org.junit.Assert.*
import org.junit.Test

class GoogleTest {
    private val cliente = ClienteGoogle("id-de-prueba", "secreto-de-prueba")
    private val carpeta = "https://www.googleapis.com/auth/drive.appdata"
    private var guardado: String? = null
    private var ahora = 1_000_000L
    private val pedidas = mutableListOf<Map<String, String>>()
    private var contestar: (Map<String, String>) -> Pair<Int, String> = { 200 to """{"access_token":"a1","refresh_token":"r1","expires_in":3600,"scope":"$carpeta"}""" }
    private var abierta: URI? = null

    private fun consulta(u: URI) = u.rawQuery.split("&").associate { it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }
    /** El navegador de mentira: hace lo que Google, volver a la app con un código. */
    private fun volver(u: URI, extra: (Map<String, String>) -> String = { "code=c1&state=${it["state"]}" }) {
        val q = consulta(u)
        Thread { (URI("${q["redirect_uri"]}/?${extra(q)}").toURL().openConnection() as HttpURLConnection).responseCode }.start()
    }
    private fun google(navegador: (URI) -> Unit = { volver(it) }, c: ClienteGoogle? = cliente) = Google(
        c, { guardado }, { guardado = it; true }, { abierta = it; navegador(it) },
        { _, campos -> pedidas += campos; contestar(campos) }, { ahora }, espera = 3_000,
    )
    private fun fallo(f: () -> Unit) = assertThrows(FalloNube::class.java) { f() }.motivo

    @Test fun conectaConPkceYGuardaLaLlaveDeRefresco() {
        assertEquals("a1", google().conectar())
        val q = consulta(abierta!!)
        assertEquals(carpeta, q["scope"]); assertEquals("offline", q["access_type"]); assertEquals("S256", q["code_challenge_method"])
        assertTrue(q["redirect_uri"]!!.startsWith("http://127.0.0.1:"))
        val canje = pedidas.single()
        assertEquals("c1", canje["code"]); assertEquals("authorization_code", canje["grant_type"]); assertEquals(q["redirect_uri"], canje["redirect_uri"])
        val reto = Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(canje["code_verifier"]!!.toByteArray()))
        assertEquals(q["code_challenge"], reto)
        assertEquals("r1", guardado)
    }
    @Test fun noHaceCasoAUnaRespuestaConOtroEstado() {
        val g = google({ u ->
            volver(u) { "code=intruso&state=otro" }
            Thread { Thread.sleep(300); volver(u) }.start()
        })
        g.conectar()
        assertEquals("c1", pedidas.single()["code"])
    }
    @Test fun siSeCancelaEnGoogleNoSePideNada() {
        assertEquals(Motivo.CANCELADO, fallo { google({ u -> volver(u) { "error=access_denied&state=${it["state"]}" } }).conectar() })
        assertTrue(pedidas.isEmpty())
    }
    @Test fun siNadieContestaSeDaPorCancelado() { assertEquals(Motivo.CANCELADO, fallo { google({ }).conectar() }) }
    @Test fun sinElPermisoDeLaCarpetaNoValeLaConexion() {
        contestar = { 200 to """{"access_token":"a1","refresh_token":"r1","expires_in":3600,"scope":"openid"}""" }
        assertEquals(Motivo.SIN_PERMISO, fallo { google().conectar() })
        assertNull(guardado)
    }
    @Test fun sinClienteDeGoogleLoDice() { assertEquals(Motivo.SIN_ALTA, fallo { google(c = null).conectar() }) }

    @Test fun elPermisoSeReutilizaMientrasValeYSeRenuevaAlCaducar() {
        guardado = "r1"; var n = 0
        contestar = { 200 to """{"access_token":"a${++n}","expires_in":3600}""" }
        val g = google()
        assertEquals("a1", g.permiso(null)); assertEquals("a1", g.permiso(null))
        assertEquals("r1", pedidas.single()["refresh_token"])
        ahora += 3_600_000
        assertEquals("a2", g.permiso(null))
        // Drive lo ha rechazado antes de tiempo
        assertEquals("a3", g.permiso("a2"))
    }
    @Test fun unaLlaveRevocadaPideVolverAConectarYSeOlvida() {
        guardado = "r1"; contestar = { 400 to """{"error":"invalid_grant"}""" }
        assertEquals(Motivo.SIN_PERMISO, fallo { google().permiso(null) })
        assertNull(guardado)
    }
    @Test fun sinRedNoSeOlvidaNada() {
        guardado = "r1"; contestar = { throw java.io.IOException("sin red") }
        assertEquals(Motivo.SIN_RED, fallo { google().permiso(null) })
        contestar = { 503 to "" }
        assertEquals(Motivo.SIN_RED, fallo { google().permiso(null) })
        assertEquals("r1", guardado)
    }
    @Test fun sinHaberConectadoNoHayPermiso() { assertEquals(Motivo.SIN_PERMISO, fallo { google().permiso(null) }) }

    @Test fun leeElArchivoDeClienteQueDaGoogle() {
        val c = leerClienteGoogle("""{"installed":{"client_id":"x","client_secret":"y","redirect_uris":["http://localhost"]}}""")!!
        assertEquals("x", c.id); assertEquals("y", c.secreto)
        assertNull(leerClienteGoogle(null)); assertNull(leerClienteGoogle("""{"web":{}}""")); assertNull(leerClienteGoogle("esto no es"))
    }
}
