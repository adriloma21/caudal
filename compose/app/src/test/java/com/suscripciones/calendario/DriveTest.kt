package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.IOException
import java.net.URLDecoder
import java.time.Instant

/** Un Drive de mentira, con su propio reloj para que cada copia tenga otra hora. */
internal class Estante(val prefijo: String = "") {
    val archivos = LinkedHashMap<String, Pair<String, String>>(); private val cambiado = HashMap<String, Int>(); private var turno = 0; val visto = ArrayList<String>()
    var atascado = ""; var caido = false; var codigo = 0; var texto = ""; var bueno = "nuevo"; var alPedir: () -> Unit = {}
    /** El cambio llega a Drive, pero la respuesta se pierde. */
    var sinRespuesta: (Peticion) -> Boolean = { false }
    private var n = 0; private var reloj = Instant.parse("2026-12-24T10:00:00Z")
    fun red(p: Peticion): Contestacion = contestar(p).also { if (sinRespuesta(p)) throw IOException("red") }
    private fun contestar(p: Peticion): Contestacion {
        if (caido) throw IOException("red")
        val ruta = p.url.substringBefore('?').substringAfter("googleapis.com"); val id = ruta.substringAfterLast('/'); visto += "${p.metodo} $ruta"; alPedir()
        if (p.permiso != bueno) return Contestacion(401, "")
        if (codigo != 0) return Contestacion(codigo, texto)
        if (p.metodo == atascado) return Contestacion(503, "")
        val q = URLDecoder.decode(p.url.substringAfter('?', ""), "UTF-8")
        return Contestacion(200, when {
            ruta.endsWith("/about") -> """{"user":{"emailAddress":"x@example.com"}}"""
            p.metodo == "POST" -> {
                assertTrue(""""parents":["appDataFolder"]""" in p.cuerpo!!)
                val (_, ficha, cuerpo) = p.cuerpo.split("\r\n\r\n"); archivos["f${++n}"] = analizar(ficha.substringBefore("\r\n--")).objeto()!!["name"].texto()!! to cuerpo.substringBefore("\r\n--"); cambiado["f$n"] = ++turno; """{"id":"f$n"}"""
            }
            p.metodo == "PATCH" -> { archivos[id] = archivos[id]!!.first to p.cuerpo!!; cambiado[id] = ++turno; "{}" }
            p.metodo == "DELETE" -> { archivos.remove(id); "" }
            "alt=media" in q -> archivos[id]!!.second
            else -> {
                assertTrue("spaces=appDataFolder" in q); val (no, nombre) = Regex("name (!?)= '(.+?)'").find(q)!!.destructured
                archivos.filter { (it.value.first == nombre) != (no == "!") }.entries.sortedByDescending { if (no == "!") 0 else cambiado[it.key] ?: 0 }.joinToString(",", """{"files":[""", "]}") { """{"id":"${it.key}","name":"${it.value.first}"}""" }
            }
        })
    }
    fun drive(prefijo: String = this.prefijo, permiso: (String?) -> String = { "nuevo" }) = Drive(permiso, ::red, prefijo = prefijo, ahora = { reloj.also { reloj = it.plusSeconds(1) } })
}
private inline fun motivo(f: () -> Unit) = try { f(); null } catch (e: FalloNube) { e.motivo }

class DriveTest {
    @Test fun guardaListaSustituyeYBorra(): Unit = runBlocking<Unit> {
        val e = Estante(); val d = e.drive(); assertTrue(d.todos().isEmpty())
        d.crearTexto("uno.json", "1"); val f = d.todos().single(); assertEquals("uno.json" to "1", f.nombre to d.leerTexto(f.id))
        d.sustituirTexto(f.id, "2"); assertEquals("2", d.leerTexto(f.id)); d.borrarTexto(f.id); assertTrue(d.todos().isEmpty())
        assertEquals("x@example.com", d.correo())
    }
    @Test fun renuevaUnPermisoCaducadoUnaSolaVez(): Unit = runBlocking<Unit> {
        val e = Estante(); assertTrue(e.drive { if (it != null) "nuevo" else "viejo" }.todos().isEmpty()); assertEquals(2, e.visto.size)
        assertEquals(Motivo.SIN_PERMISO, motivo { e.drive { "viejo" }.todos() }); assertEquals(4, e.visto.size)
    }
    @Test fun distingueLosFallos(): Unit = runBlocking<Unit> {
        val e = Estante(); val d = e.drive(); suspend fun con(codigo: Int, texto: String = "") = run { e.codigo = codigo; e.texto = texto; motivo { d.todos() } }
        assertEquals(listOf(Motivo.SIN_ALTA, Motivo.RECHAZADO, Motivo.SIN_RED, Motivo.SIN_RED, Motivo.OTRO), listOf(con(403, "accessNotConfigured"), con(403), con(503), con(429), con(404)))
        // si no se sabe qué hay, no vale suponer que no hay copia
        assertEquals(Motivo.OTRO, con(200, "{}")); assertEquals(Motivo.OTRO, con(200, "<html>"))
        e.caido = true; assertEquals(Motivo.SIN_RED, motivo { d.todos() })
    }
    @Test fun laDePruebaNoSeMezclaConLaDeVerdad(): Unit = runBlocking<Unit> {
        val e = Estante(); e.drive("").crearTexto("caudal.json", "buena"); val prueba = e.drive("prueba-")
        assertTrue(prueba.todos().isEmpty()); prueba.crearTexto("caudal.json", "de prueba")
        assertEquals(listOf("caudal.json"), prueba.todos().map { it.nombre }); assertEquals("de prueba", prueba.leerTexto(prueba.todos().single().id))
        assertEquals(listOf("caudal.json" to "buena", "prueba-caudal.json" to "de prueba"), e.archivos.values.toList())
    }
}

class NotasTest {
    private val casos = recurso("notas.json"); private val notas = leerNotas(File("src/main/assets/notas.json").readText())
    @Test fun laPrimeraEsLaVersionQueSeCompila() = assertEquals(Regex("versionName = \"(.+?)\"").find(File("build.gradle.kts").readText())!!.groupValues[1], notas[0].version)
    @Test fun todasTienenAlgoQueContar(): Unit = runBlocking<Unit> { assertTrue(notas.size >= 19); for (n in notas) { assertTrue(n.titulo.isNotEmpty()); assertTrue(n.cambios.isNotEmpty() && n.cambios.all { it.second.isNotEmpty() }) } }
    @Test fun fechasComoEnLaWeb(): Unit = runBlocking<Unit> {
        for (f in casos["moments"].lista()!!) assertEquals(f.lista()!![1].texto(), cuando(f.lista()!![0].texto()!!))
        for (f in casos["days"].lista()!!) assertEquals(f.lista()!![1].texto(), fechaCompleta(f.lista()!![0].dia()!!))
    }
}
