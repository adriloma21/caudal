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
import java.time.LocalDate

private fun sub(id: String, nombre: String = id) = LocalDate.of(2026, 12, 23).let { Suscripcion(id, nombre, Aspecto(color = "#111111"), listOf(Tramo(it, it, Periodo("month"), 2999)), categoria = Categoria.DEPORTE, aviso = 1) }
private val a = sub("a"); private val b = sub("b"); private val c = sub("c")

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
    val copia get() = runBlocking { drive().leer()?.subs }
}
private inline fun motivo(f: () -> Unit) = try { f(); null } catch (e: FalloNube) { e.motivo }

class DriveTest {
    @Test fun creaActualizaElMismoArchivoYLee(): Unit = runBlocking<Unit> {
        val e = Estante(); val d = e.drive(); assertNull(d.leer())
        val una = d.guardar(null, listOf(a)); assertEquals(listOf(a), d.leer()!!.subs); assertEquals("2026-12-24T10:00:00.000Z", una.guardada)
        val dos = d.guardar(una, listOf(a, b)); assertNotEquals(una.sello, dos.sello); assertEquals(una.archivo, dos.archivo); assertEquals(dos, d.leer())
        assertEquals("x@example.com", d.correo()); assertEquals(2, e.archivos.size)
    }
    @Test fun renuevaUnPermisoCaducadoUnaSolaVez(): Unit = runBlocking<Unit> {
        val e = Estante(); assertNull(e.drive { if (it != null) "nuevo" else "viejo" }.leer()); assertEquals(2, e.visto.size)
        assertEquals(Motivo.SIN_PERMISO, motivo { e.drive { "viejo" }.leer() }); assertEquals(4, e.visto.size)
    }
    @Test fun distingueLosFallos(): Unit = runBlocking<Unit> {
        val e = Estante(); val d = e.drive(); suspend fun con(codigo: Int, texto: String = "") = run { e.codigo = codigo; e.texto = texto; motivo { d.leer() } }
        assertEquals(listOf(Motivo.SIN_ALTA, Motivo.RECHAZADO, Motivo.SIN_RED, Motivo.SIN_RED, Motivo.OTRO), listOf(con(403, "accessNotConfigured"), con(403), con(503), con(429), con(404)))
        // si no se sabe qué hay, no vale suponer que no hay copia
        assertEquals(Motivo.OTRO, con(200, "{}")); assertEquals(Motivo.OTRO, con(200, "<html>"))
        e.caido = true; assertEquals(Motivo.SIN_RED, motivo { d.leer() })
    }
    @Test fun unaCopiaIlegibleNoSeToca(): Unit = runBlocking<Unit> { val e = Estante(); e.drive().guardar(null, listOf(a)); e.archivos["f1"] = "suscripciones.json" to "{roto"; assertEquals(Motivo.ILEGIBLE, motivo { e.drive().leer() }) }
    @Test fun alSustituirLaAnteriorSeAparta(): Unit = runBlocking<Unit> {
        val d = Estante().drive(); val una = d.guardar(null, listOf(a, b)); assertEquals(emptyList<Version>(), d.versiones()); d.guardar(una, listOf(a))
        val v = d.versiones().single(); assertEquals(una.guardada to 2, v.guardada to v.cuantas); assertEquals(listOf(a, b), d.abrir(v.archivo).subs)
    }
    @Test fun niIgualNiVacia(): Unit = runBlocking<Unit> { val d = Estante().drive(); var u = d.guardar(null, emptyList()); u = d.guardar(u, listOf(a)); d.guardar(u, listOf(a)); assertEquals(0, d.versiones().size) }
    @Test fun siNoSePuedeApartarNoSePisa(): Unit = runBlocking<Unit> { val e = Estante(); val d = e.drive(); val u = d.guardar(null, listOf(a)); e.atascado = "POST"; assertEquals(Motivo.SIN_RED, motivo { d.guardar(u, listOf(b)) }); assertEquals(listOf(a), d.leer()!!.subs) }
    @Test fun siFallaLaLimpiezaSeGuardaIgual(): Unit = runBlocking<Unit> {
        val e = Estante(); val d = e.drive(); var u = d.guardar(null, listOf(a)); e.atascado = "DELETE"
        repeat(14) { u = d.guardar(u, listOf(if (it % 2 == 0) b else a)) }; assertEquals(14, d.versiones().size)
        e.atascado = ""; d.guardar(u, listOf(c)); val v = d.versiones(); assertEquals(5, v.size); assertEquals(listOf(c), d.leer()!!.subs)
        // quedan las últimas: la más nueva es la que se acaba de sustituir
        assertEquals(u.guardada, v[0].guardada); assertEquals(v.map { it.guardada }.sortedDescending(), v.map { it.guardada })
    }
    @Test fun laDePruebaNoSeMezclaConLaDeVerdad(): Unit = runBlocking<Unit> {
        val e = Estante(); val buena = e.drive(""); val prueba = e.drive("prueba-"); buena.guardar(buena.guardar(null, listOf(a)), listOf(b))
        assertNull(prueba.leer()); prueba.guardar(prueba.guardar(null, listOf(c)), listOf(a, c))
        assertEquals(listOf(b), buena.leer()!!.subs); assertEquals(1, buena.versiones().size); assertEquals(listOf(c), prueba.abrir(prueba.versiones().single().archivo).subs)
    }
}

class NubeTest {
    private class Telefono(val e: Estante, override var subs: List<Suscripcion>, val ambito: CoroutineScope) : Aqui {
        var guardado: Enlace? = null; var lleno = false; var veces = 0
        override suspend fun poner(subs: List<Suscripcion>) { if (lleno) throw IOException("lleno"); this.subs = subs }
        override fun recordar(enlace: Enlace?) { guardado = enlace }
        override fun drive(correo: String) = e.drive()
        override fun driveCon(permiso: String) = e.drive { if (it != null) throw FalloNube(Motivo.SIN_PERMISO) else permiso }
        override fun alAcabar() { veces++ }
        val nube = Nube(this, null, ambito, Dispatchers.IO)
        suspend fun quieta() { yield(); while (nube.ocupada) delay(2); yield() }
        suspend fun conectar() { nube.conectar { "nuevo" }; quieta() }
        suspend fun mirar() { nube.sincronizar(); quieta() }
    }
    private fun prueba(f: suspend CoroutineScope.(Estante) -> Unit) = runBlocking { withTimeout(20_000) { val s = CoroutineScope(coroutineContext + SupervisorJob()); try { s.f(Estante()) } finally { s.cancel() } } }

    @Test fun conectarSubeYElOtroMovilLoTrae() = prueba { e ->
        val uno = Telefono(e, listOf(a), this); assertTrue(uno.nube.asentada); uno.conectar(); assertEquals(listOf(a), e.copia); assertEquals("x@example.com", uno.guardado!!.correo); assertTrue(uno.nube.asentada)
        val dos = Telefono(e, emptyList(), this); dos.conectar(); assertEquals(listOf(a), dos.subs)
        dos.subs = listOf(a, b); dos.mirar(); uno.mirar(); assertEquals(listOf(a, b), uno.subs); assertEquals(uno.guardado, dos.guardado)
    }
    @Test fun unCambioSeSubeSoloAlRato() = prueba { e -> val t = Telefono(e, listOf(a), this); t.conectar(); t.subs = listOf(b); t.nube.alCambiar(); delay(1000); assertEquals(listOf(a), e.copia); delay(1700); t.quieta(); assertEquals(listOf(b), e.copia) }
    @Test fun siChocanDecideLaPersonaYLaOtraQueda() = prueba { e ->
        Telefono(e, listOf(a), this).conectar(); val t = Telefono(e, listOf(b), this); t.conectar()
        assertEquals(listOf(a), t.nube.choque!!.subs); assertFalse(t.nube.asentada); assertEquals(listOf(b), t.subs); assertEquals(listOf(a), e.copia)
        t.nube.conservar(true); t.quieta(); assertNull(t.nube.choque); assertEquals(listOf(a), t.subs); assertEquals(listOf(b), t.nube.abrir(t.nube.versiones().single()))
        val otro = Telefono(e, listOf(c), this); otro.conectar(); otro.nube.conservar(false); otro.quieta(); assertEquals(listOf(c), e.copia); assertEquals(2, otro.nube.versiones().size)
    }
    @Test fun siLaCopiaCambiaMientrasSeDecideSeVuelveAPreguntar() = prueba { e ->
        val uno = Telefono(e, listOf(a), this); uno.conectar(); val t = Telefono(e, listOf(b), this); t.conectar(); uno.subs = listOf(a, c); uno.mirar()
        t.nube.conservar(false); t.quieta(); assertEquals(listOf(a, c), t.nube.choque!!.subs); assertEquals(listOf(a, c), e.copia)
    }
    @Test fun loQueCambiaMientrasSeLeeNoSePierde() = prueba { e ->
        val uno = Telefono(e, listOf(a), this); uno.conectar(); val dos = Telefono(e, emptyList(), this); dos.conectar(); dos.subs = listOf(a, b); dos.mirar()
        e.alPedir = { uno.subs = listOf(a, c); e.alPedir = {} }; uno.mirar(); assertEquals(listOf(a, c), uno.subs); assertNotNull(uno.nube.choque)
    }
    @Test fun sinRedNoSeTocaNadaYLuegoSigue() = prueba { e ->
        val t = Telefono(e, listOf(a), this); t.conectar(); val antes = t.guardado; t.subs = listOf(b); e.caido = true; t.mirar(); assertEquals(Motivo.SIN_RED, t.nube.problema); assertEquals(antes, t.guardado); assertTrue(t.nube.asentada)
        e.caido = false; t.mirar(); assertNull(t.nube.problema); assertEquals(listOf(b), e.copia)
    }
    @Test fun siNoSePuedeGuardarNoSeDaPorTraida() = prueba { e ->
        Telefono(e, listOf(a), this).conectar(); val t = Telefono(e, emptyList(), this); t.lleno = true; t.conectar(); assertEquals(Motivo.OTRO, t.nube.problema); assertNull(t.guardado!!.sello)
        t.lleno = false; t.mirar(); assertEquals(listOf(a), t.subs)
    }
    @Test fun recuperarGuardaLoQueHabia() = prueba { e ->
        val t = Telefono(e, listOf(a), this); t.conectar(); t.subs = listOf(b); t.mirar(); t.subs = listOf(c)
        assertTrue(t.nube.recuperar(t.nube.abrir(t.nube.versiones().single()))); assertEquals(listOf(a), t.subs); assertEquals(listOf(a), e.copia); assertEquals(setOf(listOf(a), listOf(b), listOf(c)), t.nube.versiones().map { t.nube.abrir(it) }.toSet())
        e.caido = true; assertFalse(t.nube.recuperar(listOf(b))); assertEquals(listOf(a), t.subs)
    }
    @Test fun cancelarYDesconectar() = prueba { e ->
        val t = Telefono(e, listOf(a), this); t.nube.conectar { throw FalloNube(Motivo.CANCELADO) }; t.quieta(); assertEquals(Motivo.CANCELADO, t.nube.problema); assertNull(t.nube.enlace)
        t.conectar(); t.nube.desconectar(); assertNull(t.guardado); assertNull(t.nube.problema); assertEquals(listOf(a), e.copia); t.mirar(); assertEquals(listOf(a), e.copia)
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
