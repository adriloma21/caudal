package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.*
import com.suscripciones.calendario.patrimonio.Contrasena
import com.suscripciones.calendario.patrimonio.nuevaLlave
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

private const val BUENA = "contraseña uno"; private const val OTRA = "contraseña dos"; private const val ACTUAL = "suscripciones.json"
private fun sub(id: String) = LocalDate.of(2026, 12, 23).let { Suscripcion(id, "Nombre$id", Aspecto(color = "#111111"), listOf(Tramo(it, it, Periodo("month"), 2999)), categoria = Categoria.DEPORTE, aviso = 1) }
private val a = sub("a"); private val b = sub("b"); private val c = sub("c"); private val d = sub("d")

/** Las copias de las suscripciones, cifradas con contraseña. */
class CopiaCifradaTest {
    private class Telefono(val e: Estante, override var subs: List<Suscripcion>, val ambito: CoroutineScope, inicial: Enlace? = null) : Aqui {
        var guardado = inicial; var lleno = false
        override suspend fun poner(subs: List<Suscripcion>) { if (lleno) throw IOException("lleno"); this.subs = subs }
        override fun recordar(enlace: Enlace?) { guardado = enlace }
        override fun drive(correo: String) = e.drive()
        override fun driveCon(permiso: String) = e.drive()
        override fun alAcabar() {}
        val nube = Nube(this, inicial, ambito, Dispatchers.IO, 1000)
        suspend fun quieta() { repeat(3) { yield() }; while (nube.ocupada) delay(2); yield() }
        suspend fun conectar() = apply { nube.conectar { "nuevo" }; quieta() }
        suspend fun mirar() { nube.sincronizar(); quieta() }
        suspend fun cambia(vararg s: Suscripcion) { subs = s.toList(); mirar() }
        suspend fun poner(contrasena: String = BUENA) = nube.poner(contrasena).also { quieta() }
        suspend fun dejar() { nube.dejarDeCifrar().join(); quieta() }
        suspend fun todas() = nube.versiones().map { nube.abrir(it) }
    }
    private fun prueba(f: suspend CoroutineScope.(Estante) -> Unit) = runBlocking { withTimeout(30_000) { val s = CoroutineScope(coroutineContext + SupervisorJob()); try { s.f(Estante()) } finally { s.cancel() } } }
    private suspend fun motivo(f: suspend () -> Unit) = try { f(); null } catch (e: FalloNube) { e.motivo }
    private val Estante.textos get() = archivos.values.map { it.second }
    private fun Estante.nadaALaVista() { assertTrue(textos.isNotEmpty()); for (t in textos) for (secreto in listOf("Nombre", "2999", "subs", "#111111")) assertFalse(secreto in t); for ((nombre, _) in archivos.values) assertTrue(nombre, nombre == ACTUAL || nombre.endsWith("_0.json")) }
    private fun Estante.todoEnClaro() { assertTrue(textos.isNotEmpty()); for (t in textos) { assertTrue("subs" in t); assertFalse("kdf" in t) } }

    @Test fun deSerieVaEnClaroComoSiempre() = prueba { e ->
        val t = Telefono(e, listOf(a), this).conectar(); t.cambia(a, b); assertEquals(Candado(), t.nube.candado); assertFalse(t.nube.puesta); e.todoEnClaro(); assertEquals(listOf(a, b), e.copia)
        assertEquals(Contrasena.CORTA, t.poner("123456789")); e.todoEnClaro()
    }
    @Test fun alActivarloSeCifranTambienLasVersionesQueHabia() = prueba { e ->
        val t = Telefono(e, listOf(a), this).conectar(); t.cambia(b); t.cambia(c); t.cambia(a, b, c); val antes = t.todas(); val cuando = t.nube.versiones().map { it.guardada }; val viejos = e.archivos.keys.toSet(); assertEquals(3, antes.size)
        assertEquals(Contrasena.BIEN, t.poner()); assertTrue(t.nube.puesta); assertNull(t.nube.problema); e.nadaALaVista()
        // archivos nuevos y los de antes borrados: Drive guarda un tiempo el contenido anterior de uno sustituido
        assertTrue(e.archivos.keys.none { it in viejos }); assertEquals(4, e.archivos.size)
        assertEquals(antes, t.todas()); assertEquals(cuando, t.nube.versiones().map { it.guardada }); assertFalse(t.nube.candado.repasar)
        t.cambia(d); e.nadaALaVista(); assertEquals(listOf(a, b, c), t.todas()[0]); repeat(6) { t.cambia(if (it % 2 == 0) a else b) }; assertEquals(5, t.nube.versiones().size); e.nadaALaVista()
    }
    @Test fun sinCopiaPreviaLaPrimeraYaSubeCifrada() = prueba { e -> val t = Telefono(e, listOf(a), this, Enlace("x@example.com", null, null, null)); assertEquals(Contrasena.BIEN, t.poner()); e.nadaALaVista(); assertEquals(1, e.archivos.size); assertTrue(e.visto.none { it.startsWith("DELETE") }) }
    @Test fun loQueAunNoSeHabiaSubidoSeSubeAlActivarlo() = prueba { e -> val t = Telefono(e, listOf(a), this).conectar(); t.subs = listOf(b); t.poner(); e.nadaALaVista(); assertEquals(listOf(b), t.subs); assertEquals(listOf(listOf(a)), t.todas()) }

    @Test fun unaContrasenaMalaNoCambiaNada() = prueba { e ->
        val uno = Telefono(e, listOf(a), this).conectar(); uno.cambia(a, b); uno.poner(); val drive = e.archivos.toMap()
        for (suyas in listOf(emptyList(), listOf(c))) {
            val dos = Telefono(e, suyas, this).conectar(); assertEquals(Motivo.CIFRADA, dos.nube.problema); assertEquals(true, dos.nube.hayEnDrive)
            assertEquals(Contrasena.NO_ES, dos.poner(OTRA)); assertEquals(Contrasena.CORTA, dos.poner("corta")); assertEquals(suyas, dos.subs); assertEquals(drive, e.archivos)
            // tampoco por otros caminos
            dos.cambia(d); dos.nube.conservar(false); dos.quieta(); assertFalse(dos.nube.recuperar(listOf(b))); dos.dejar(); assertEquals(listOf(d), dos.subs); assertEquals(drive, e.archivos); assertTrue(dos.nube.candado.puesto)
            assertEquals(Motivo.CIFRADA, motivo { dos.nube.abrir(dos.nube.versiones()[0]) })
        }
    }
    @Test fun otroMovilLaAbreConLaBuena() = prueba { e ->
        val uno = Telefono(e, listOf(a), this).conectar(); uno.cambia(a, b); uno.poner()
        val dos = Telefono(e, emptyList(), this).conectar(); assertEquals(emptyList<Suscripcion>(), dos.subs); assertEquals(Contrasena.BIEN, dos.poner()); assertEquals(listOf(a, b), dos.subs); assertEquals(listOf(listOf(a)), dos.todas())
        dos.cambia(a, b, c); uno.mirar(); assertEquals(listOf(a, b, c), uno.subs); e.nadaALaVista()
        // con datos distintos pregunta, como siempre
        val tres = Telefono(e, listOf(d), this).conectar(); tres.poner(); assertEquals(listOf(a, b, c), tres.nube.choque!!.subs); assertEquals(listOf(d), tres.subs)
        tres.nube.conservar(true); tres.quieta(); assertEquals(listOf(a, b, c), tres.subs); assertEquals(listOf(d), tres.todas()[0]); e.nadaALaVista()
    }
    @Test fun unMovilYaConectadoParaYPideLaContrasena() = prueba { e ->
        val uno = Telefono(e, listOf(a), this).conectar(); val dos = Telefono(e, listOf(a), this).conectar(); uno.poner(); val drive = e.archivos.toMap()
        dos.cambia(a, b); assertEquals(Motivo.CIFRADA, dos.nube.problema); assertEquals(drive, e.archivos); assertEquals(listOf(a, b), dos.subs)
        // al reabrir la app se sigue sabiendo, aunque no haya red
        val otraVez = Telefono(e, dos.subs, this, dos.guardado); assertTrue(otraVez.nube.candado.puesto); assertFalse(otraVez.nube.puesta)
        // el cambio que tenía pendiente no choca: la copia es la misma, solo que cerrada
        assertEquals(Contrasena.BIEN, dos.poner()); assertNull(dos.nube.choque); uno.mirar(); assertEquals(listOf(a, b), uno.subs); e.nadaALaVista()
    }

    @Test fun cambiarLaContrasena() = prueba { e ->
        val uno = Telefono(e, listOf(a), this).conectar(); uno.cambia(b); uno.poner(); val dos = Telefono(e, emptyList(), this).conectar(); dos.poner()
        assertEquals(Contrasena.BIEN, uno.nube.cambiar(OTRA)); uno.quieta(); assertEquals(listOf(listOf(a)), uno.todas()); assertEquals(1, uno.nube.candado.llaves.size)
        dos.mirar(); assertEquals(Motivo.CIFRADA, dos.nube.problema); assertEquals(Contrasena.NO_ES, dos.poner(BUENA)); assertEquals(Contrasena.BIEN, dos.poner(OTRA)); assertEquals(listOf(b), dos.subs); assertEquals(listOf(listOf(a)), dos.todas()); e.nadaALaVista()
    }
    @Test fun quitarla() = prueba { e ->
        val uno = Telefono(e, listOf(a), this).conectar(); uno.cambia(b); uno.poner(); uno.cambia(c); val dos = Telefono(e, emptyList(), this).conectar(); dos.poner()
        uno.dejar(); e.todoEnClaro(); assertEquals(Candado(), uno.nube.candado); assertEquals(listOf(listOf(b), listOf(a)), uno.todas()); assertEquals(listOf(1, 1), uno.nube.versiones().map { it.cuantas })
        // el otro móvil no pasa a subir en claro por su cuenta: pregunta
        val drive = e.archivos.toMap(); dos.cambia(a, c); assertEquals(Motivo.DESCIFRADA, dos.nube.problema); assertEquals(drive, e.archivos)
        dos.nube.volverACifrar().join(); dos.quieta(); assertNull(dos.nube.problema); e.nadaALaVista(); uno.mirar(); assertEquals(Motivo.CIFRADA, uno.nube.problema); uno.poner(); assertEquals(listOf(a, c), uno.subs)
        uno.dejar(); dos.mirar(); dos.dejar(); assertNull(dos.nube.problema); e.todoEnClaro(); dos.cambia(d); uno.mirar(); assertEquals(listOf(d), uno.subs)
    }

    @Test fun siSePierdeLaRespuestaAlActivarloSeSigueDondeEstaba() = prueba { e ->
        val t = Telefono(e, listOf(a), this).conectar(); t.cambia(b); e.sinRespuesta = { it.metodo == "POST" }; assertEquals(Motivo.SIN_RED, motivo { t.poner() }); assertEquals(3, e.archivos.size)
        // al reabrir la app
        e.sinRespuesta = { false }; val otraVez = Telefono(e, t.subs, this, t.guardado); otraVez.mirar(); assertNull(otraVez.nube.problema); assertTrue(otraVez.nube.puesta); e.nadaALaVista(); assertEquals(2, e.archivos.size); assertEquals(listOf(listOf(a)), otraVez.todas())
        val otro = Telefono(e, emptyList(), this).conectar(); assertEquals(Contrasena.BIEN, otro.poner()); assertEquals(listOf(b), otro.subs)
    }
    @Test fun siNoSePuedeSubirSigueComoEstaba() = prueba { e ->
        val t = Telefono(e, listOf(a), this).conectar(); val drive = e.archivos.toMap(); e.atascado = "POST"; assertEquals(Motivo.SIN_RED, motivo { t.poner() }); assertEquals(drive, e.archivos); assertFalse(t.nube.puesta)
        e.atascado = ""; t.cambia(b); assertNull(t.nube.problema); e.todoEnClaro(); assertEquals(Contrasena.BIEN, t.poner(OTRA)); e.nadaALaVista()
    }
    @Test fun loQueNoSePudoBorrarSeBorraDespues() = prueba { e ->
        val t = Telefono(e, listOf(a), this).conectar(); t.cambia(b); t.cambia(c); val antes = t.todas(); e.atascado = "DELETE"; assertEquals(Contrasena.BIEN, t.poner()); assertTrue(t.nube.candado.repasar); assertTrue(e.textos.any { "Nombre" in it })
        t.cambia(d); e.atascado = ""; t.mirar(); assertFalse(t.nube.candado.repasar); e.nadaALaVista(); assertEquals(listOf(listOf(c)) + antes, t.todas()); assertEquals(listOf(d), t.subs)
    }
    @Test fun enCadaCorteNoSePierdeNadaNiQuedaNadaAlaVista(): Unit = runBlocking<Unit> {
        // se corta la red en cada petición, una por una, y luego se sigue
        for (corte in 1..25) for (llega in listOf(false, true)) prueba { e ->
            val t = Telefono(e, listOf(a), this).conectar(); t.cambia(b); t.cambia(c); val antes = t.todas(); var n = 0
            e.alPedir = { if (++n >= corte && !llega) e.caido = true; if (n > corte) throw IOException("red") }; e.sinRespuesta = { llega && n >= corte }
            motivo { t.poner() }; e.alPedir = {}; e.sinRespuesta = { false }; e.caido = false
            val s = Telefono(e, t.subs, this, t.guardado); s.mirar(); if (!s.nube.puesta) assertEquals(Contrasena.BIEN, s.poner()); s.mirar()
            assertNull("$corte", s.nube.problema); e.nadaALaVista(); assertEquals("$corte", listOf(c), s.subs); assertEquals("$corte", antes, s.todas()); assertEquals("$corte", 3, e.archivos.size)
        }
    }

    @Test fun unaCopiaIlegibleNoSeToca() = prueba { e ->
        val t = Telefono(e, listOf(a), this).conectar(); val id = e.archivos.keys.single()
        for (malo in listOf("{roto", """{"format":2,"kdf":"x"}""", """{"format":1,"kdf":"PBKDF2-HMAC-SHA256"}""")) { e.archivos[id] = ACTUAL to malo; assertEquals(Motivo.ILEGIBLE, motivo { t.poner() }); assertEquals(malo, e.archivos.values.single().second); assertEquals(listOf(a), t.subs) }
    }
    @Test fun unaVersionQueNoSeEntiendeTambienSeCierra() = prueba { e ->
        val t = Telefono(e, listOf(a), this).conectar(); t.cambia(b); val id = e.archivos.entries.single { it.value.first != ACTUAL }.key; e.archivos[id] = e.archivos[id]!!.first to """{"format":9,"Nombre":1}"""
        t.poner(); e.nadaALaVista(); assertEquals(Motivo.ILEGIBLE, motivo { t.nube.abrir(t.nube.versiones().single()) })
    }
    @Test fun volverAUnaVersionDeAntesDeCifrar() = prueba { e ->
        val t = Telefono(e, listOf(a), this).conectar(); t.cambia(b); t.poner(); assertTrue(t.nube.recuperar(t.todas().single())); assertEquals(listOf(a), t.subs); assertEquals(listOf(b), t.todas()[0]); e.nadaALaVista()
    }
    @Test fun olvidadaSeBorraYNoSubeNadaHastaDecidir() = prueba { e ->
        val uno = Telefono(e, listOf(a), this).conectar(); uno.cambia(b); uno.poner(); e.archivos["p"] = "patrimonio.json" to "{}"; e.archivos["v"] = "patrimonio-version-2026-12-24T10:00:00.000Z_0.json" to "{}"
        val dos = Telefono(e, listOf(c), this).conectar(); assertTrue(dos.nube.borrarDeDrive()); assertEquals(setOf("p", "v"), e.archivos.keys); dos.cambia(c, d); assertEquals(2, e.archivos.size); assertEquals(false, dos.nube.hayEnDrive); assertEquals(listOf(c, d), dos.subs)
        assertEquals(Contrasena.BIEN, dos.poner(OTRA)); e.archivos.remove("p"); e.archivos.remove("v"); e.nadaALaVista()
        dos.nube.borrarDeDrive(); dos.dejar(); assertEquals(listOf(c, d), e.copia); assertEquals(Candado(), dos.nube.candado)
    }

    @Test fun lasLlavesSeGuardanCifradasEnElMovil(): Unit = runBlocking<Unit> {
        val m = object : Caja { val m = HashMap<String, String?>(); override fun leer(clave: String) = m[clave]; override fun escribir(clave: String, valor: String?): Boolean { m[clave] = valor; return true } }
        val cifrador = CifradorDePrueba(); val una = nuevaLlave(BUENA, 1000); val vieja = nuevaLlave(OTRA, 1000); val x = Enlace("ana@ejemplo.es", "s", "[]", "d", Candado(true, una, listOf(vieja), null, true))
        Almacen(m, cifrador).enlace = x; for (l in listOf(una, vieja)) assertFalse(java.util.Base64.getEncoder().encodeToString(l.bytes) in m.m["cloud"]!!)
        val l = Almacen(m, cifrador).enlace!!; assertArrayEquals(una.bytes, l.candado.llave!!.bytes); assertArrayEquals(vieja.bytes, l.candado.viejas.single().bytes); assertTrue(l.candado.puesto && l.candado.repasar); assertEquals("s", l.sello)
        // sin poder abrirlas sigue puesto y pide la contraseña: nunca pasa a copiar en claro
        for (otro in listOf(null, CifradorDePrueba())) assertEquals(Candado(true, repasar = true), Almacen(m, otro).enlace!!.candado)
        m.m["cloud"] = """{"email":"ana@ejemplo.es","stamp":null,"base":null,"savedAt":null,"lock":7}"""; assertTrue(Almacen(m, cifrador).enlace!!.candado.puesto)
        Almacen(m, cifrador).enlace = Enlace("ana@ejemplo.es", null, null, null); assertFalse("lock" in m.m["cloud"]!!)
    }
}
