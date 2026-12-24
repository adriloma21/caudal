package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.*
import com.suscripciones.calendario.patrimonio.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.net.URLDecoder
import java.time.Instant
import java.time.LocalDate

private const val BUENA = "contraseña uno"; private const val OTRA = "contraseña dos"; private const val PRINCIPAL = "patrimonio.json"
private fun activo(id: String) = MONEDA.copy(id = id, nombre = "Nombre$id", isin = "ES000$id")
private val A = Patrimonio(listOf(activo("a"))); private val B = Patrimonio(listOf(activo("b"))); private val C = Patrimonio(listOf(activo("c"), activo("d")))
private fun subs(id: String) = LocalDate.of(2026, 12, 23).let { listOf(Suscripcion(id, id, Aspecto(color = "#111111"), listOf(Tramo(it, it, Periodo("month"), 2999)), categoria = Categoria.DEPORTE, aviso = 1)) }

/** Un Drive de mentira que entiende las dos búsquedas de la app. */
private class Carpeta {
    val archivos = LinkedHashMap<String, Pair<String, String>>(); private var n = 0; private var reloj = Instant.parse("2026-12-24T10:00:00Z")
    var caido = false; var alPedir: (Peticion) -> Unit = {}
    /** El cambio llega a Drive, pero la respuesta se pierde. */
    var sinRespuesta: (Peticion) -> Boolean = { false }
    @Synchronized fun red(p: Peticion): Contestacion {
        if (caido) throw IOException("red")
        alPedir(p)
        val r = contestar(p); if (sinRespuesta(p)) throw IOException("red"); return r
    }
    private fun contestar(p: Peticion): Contestacion {
        val id = p.url.substringBefore('?').substringAfterLast('/'); val q = URLDecoder.decode(p.url.substringAfter('?', ""), "UTF-8")
        if (p.metodo in listOf("PATCH", "DELETE") && id !in archivos) return Contestacion(404, "")
        return Contestacion(200, when {
            p.metodo == "POST" -> { val (_, ficha, cuerpo) = p.cuerpo!!.split("\r\n\r\n"); archivos["f${++n}"] = analizar(ficha.substringBefore("\r\n--")).objeto()!!["name"].texto()!! to cuerpo.substringBefore("\r\n--"); """{"id":"f$n"}""" }
            p.metodo == "PATCH" -> { archivos[id] = archivos[id]!!.first to p.cuerpo!!; "{}" }
            p.metodo == "DELETE" -> { archivos.remove(id); "" }
            "alt=media" in q -> archivos[id]!!.second
            else -> {
                assertTrue("spaces=appDataFolder" in q); val (como, nombre) = Regex("name (!?=) '(.+?)'").find(q)!!.destructured
                archivos.filter { val suyo = it.value.first; (suyo == nombre) == (como == "=") }.entries.sortedByDescending { it.value.first }
                    .joinToString(",", """{"files":[""", "]}") { """{"id":"${it.key}","name":"${it.value.first}"}""" }
            }
        })
    }
    fun drive(prefijo: String = "") = Drive({ "p" }, ::red, prefijo = prefijo, ahora = { reloj.also { reloj = it.plusSeconds(1) } })
    val nombres get() = archivos.values.map { it.first }
    var principal: String
        get() = archivos.values.single { it.first == PRINCIPAL }.second
        set(t) { val id = archivos.entries.single { it.value.first == PRINCIPAL }.key; archivos[id] = PRINCIPAL to t }
    fun nadaALaVista() { for ((_, t) in archivos.values) for (secreto in listOf("Nombre", "ES000", "bitcoin", "wealth")) assertFalse(secreto in t) }
}

class PatrimonioNubeTest {
    private class Telefono(val e: Carpeta, override var patrimonio: Patrimonio, val ambito: CoroutineScope, inicial: String? = null, val prefijo: String = "") : AquiPatrimonio {
        var guardado = inicial; var lleno = false; var conCuenta = true
        override suspend fun poner(p: Patrimonio) { if (lleno) throw IOException("lleno"); patrimonio = p }
        override fun recordar(enlace: String?) { guardado = enlace }
        override fun drive() = if (conCuenta) e.drive(prefijo) else null
        val nube = NubePatrimonio(this, inicial, ambito, Dispatchers.IO, 1000)
        suspend fun quieta() { yield(); while (nube.ocupada) delay(2); yield() }
        suspend fun mirar() { nube.mirar(); quieta() }
        suspend fun conservar(laDeDrive: Boolean) { nube.conservar(laDeDrive); yield(); yield(); quieta() }
        suspend fun poner(contrasena: String = BUENA) = nube.poner(contrasena).also { quieta() }
        suspend fun todas() = nube.versiones().map { nube.abrir(it) }
    }
    private fun prueba(f: suspend CoroutineScope.(Carpeta) -> Unit) = runBlocking { withTimeout(30_000) { val s = CoroutineScope(coroutineContext + SupervisorJob()); try { s.f(Carpeta()) } finally { s.cancel() } } }
    private suspend fun motivo(f: suspend () -> Unit) = try { f(); null } catch (e: FalloNube) { e.motivo }

    @Test fun sinContrasenaNoSeSubeNada() = prueba { e ->
        val t = Telefono(e, A, this); assertFalse(t.nube.puesta); assertNull(t.nube.hayEnDrive); t.nube.alCambiar(); t.nube.sincronizar(); t.mirar(); delay(2700); t.quieta()
        assertEquals(false, t.nube.hayEnDrive); assertTrue(e.archivos.isEmpty()); assertEquals(Contrasena.CORTA, t.poner("123456789")); assertTrue(e.archivos.isEmpty()); assertNull(t.guardado)
    }
    @Test fun dosMovilesSincronizan() = prueba { e ->
        val uno = Telefono(e, A, this); assertEquals(Contrasena.BIEN, uno.poner()); assertTrue(uno.nube.puesta); assertEquals("2026-12-24T10:00:00.000Z", uno.nube.guardada); assertEquals(listOf(PRINCIPAL), e.nombres); e.nadaALaVista()
        val dos = Telefono(e, Patrimonio(), this); dos.mirar(); assertEquals(true, dos.nube.hayEnDrive); assertFalse(dos.nube.puesta)
        assertEquals(Contrasena.NO_ES, dos.poner(OTRA)); assertFalse(dos.nube.puesta); assertEquals(true, dos.nube.hayEnDrive); assertEquals(Patrimonio(), dos.patrimonio); assertNull(dos.guardado)
        assertEquals(Contrasena.BIEN, dos.poner()); assertEquals(A, dos.patrimonio); assertEquals(false, dos.nube.hayEnDrive)
        dos.patrimonio = C; dos.mirar(); uno.mirar(); assertEquals(C, uno.patrimonio); assertNull(uno.nube.choque)
        // al volver a abrir la app sigue sabiendo la clave, y no guarda la contraseña
        assertFalse(BUENA in uno.guardado!!); val otraVez = Telefono(e, C, this, uno.guardado); assertTrue(otraVez.nube.puesta); otraVez.patrimonio = B; otraVez.mirar(); uno.mirar(); assertEquals(B, uno.patrimonio); e.nadaALaVista()
    }
    @Test fun unCambioSeSubeSoloAlRato() = prueba { e -> val t = Telefono(e, A, this); t.poner(); val antes = e.principal; t.patrimonio = B; t.nube.alCambiar(); delay(1000); assertEquals(antes, e.principal); delay(1800); t.quieta(); assertNotEquals(antes, e.principal); assertEquals(listOf(A), t.todas()) }
    @Test fun siChocanDecideLaPersonaYLaOtraQueda() = prueba { e ->
        Telefono(e, A, this).poner(); val t = Telefono(e, B, this); t.poner(); assertEquals(A, t.nube.choque); assertEquals(B, t.patrimonio); assertEquals(1, e.archivos.size)
        t.conservar(true); assertNull(t.nube.choque); assertEquals(A, t.patrimonio); assertEquals(listOf(B), t.todas())
        val otro = Telefono(e, C, this); otro.poner(); otro.conservar(false); assertNull(otro.nube.choque); assertEquals(setOf(A, B), otro.todas().toSet()); t.mirar(); assertEquals(C, t.patrimonio)
    }
    @Test fun siLaCopiaCambiaMientrasSeDecideSeVuelveAPreguntar() = prueba { e ->
        val uno = Telefono(e, A, this); uno.poner(); val t = Telefono(e, B, this); t.poner(); uno.patrimonio = C; uno.mirar(); t.conservar(false); assertEquals(C, t.nube.choque); uno.mirar(); assertEquals(C, uno.patrimonio)
    }
    @Test fun loQueCambiaMientrasSeLeeNoSePierde() = prueba { e ->
        val uno = Telefono(e, A, this); uno.poner(); val dos = Telefono(e, Patrimonio(), this); dos.poner(); dos.patrimonio = C; dos.mirar()
        e.alPedir = { uno.patrimonio = B; e.alPedir = {} }; uno.mirar(); assertEquals(B, uno.patrimonio); assertEquals(C, uno.nube.choque)
    }

    @Test fun laContrasenaCambiadaEnOtroMovilSeVuelveAPedir() = prueba { e ->
        val uno = Telefono(e, A, this); uno.poner(); uno.patrimonio = C; uno.mirar(); val dos = Telefono(e, Patrimonio(), this); dos.poner()
        assertEquals(Contrasena.CORTA, uno.nube.cambiar("corta")); assertEquals(Contrasena.BIEN, uno.nube.cambiar(OTRA)); assertEquals(listOf(A), uno.todas())
        // el otro tenía algo sin subir: ni se pierde ni pisa nada
        dos.patrimonio = B; val antes = e.archivos.toMap(); dos.mirar(); assertFalse(dos.nube.puesta); assertEquals(true, dos.nube.hayEnDrive); assertEquals(B, dos.patrimonio); assertEquals(antes, e.archivos)
        dos.nube.alCambiar(); dos.nube.sincronizar(); dos.quieta(); assertEquals(Contrasena.NO_ES, dos.poner(BUENA)); assertEquals(antes, e.archivos)
        // también tras cerrar la app
        val vuelto = Telefono(e, B, this, dos.guardado); assertFalse(vuelto.nube.puesta); assertEquals(Contrasena.BIEN, vuelto.poner(OTRA)); assertTrue(vuelto.nube.puesta)
        // en Drive hay otro sello aunque lo mismo de antes, y aquí un cambio: decide la persona
        assertEquals(C, vuelto.nube.choque); vuelto.conservar(false); uno.mirar(); assertEquals(B, uno.patrimonio)
        // las versiones de antes se han pasado a la contraseña nueva
        val nuevo = Telefono(e, Patrimonio(), this); nuevo.poner(OTRA); assertEquals(setOf(A, C), nuevo.todas().toSet())
    }
    @Test fun cambiarNoPisaLoDeOtroMovil() = prueba { e ->
        val uno = Telefono(e, A, this); uno.poner(); val dos = Telefono(e, Patrimonio(), this); dos.poner(); dos.patrimonio = C; dos.mirar()
        uno.patrimonio = B; assertEquals(Contrasena.BIEN, uno.nube.cambiar(OTRA)); assertEquals(C, uno.nube.choque); assertEquals(B, uno.patrimonio)
    }
    @Test fun cambiarConAlgoSinSubir() = prueba { e -> val t = Telefono(e, A, this); t.poner(); t.patrimonio = B; assertEquals(Contrasena.BIEN, t.nube.cambiar(OTRA)); assertNull(t.nube.choque); val n = Telefono(e, Patrimonio(), this); n.poner(OTRA); assertEquals(B, n.patrimonio); assertEquals(listOf(A), n.todas()) }
    @Test fun siSePierdeLaRespuestaAlCambiarSeSigueAbriendo() = prueba { e ->
        val t = Telefono(e, A, this); t.poner(); e.sinRespuesta = { it.metodo == "PATCH" }; assertEquals(Motivo.SIN_RED, motivo { t.nube.cambiar(OTRA) }); e.sinRespuesta = { false }
        val vuelto = Telefono(e, A, this, t.guardado); vuelto.mirar(); assertTrue(vuelto.nube.puesta); assertNull(vuelto.nube.problema); vuelto.patrimonio = B; vuelto.mirar()
        val n = Telefono(e, Patrimonio(), this); assertEquals(Contrasena.NO_ES, n.poner(BUENA)); assertEquals(Contrasena.BIEN, n.poner(OTRA)); assertEquals(B, n.patrimonio)
    }
    @Test fun siElCambioNoLlegaSigueLaDeAntes() = prueba { e ->
        val t = Telefono(e, A, this); t.poner(); e.alPedir = { if (it.metodo == "PATCH") throw IOException("red") }; assertEquals(Motivo.SIN_RED, motivo { t.nube.cambiar(OTRA) }); e.alPedir = {}
        t.patrimonio = B; t.mirar(); assertNull(t.nube.problema); val n = Telefono(e, Patrimonio(), this); assertEquals(Contrasena.BIEN, n.poner(BUENA)); assertEquals(B, n.patrimonio)
    }
    @Test fun lasVersionesQueFaltanSePasanLuego() = prueba { e ->
        val t = Telefono(e, A, this); t.poner(); t.patrimonio = B; t.mirar(); val vieja = t.nube.versiones().single().archivo
        e.alPedir = { if (it.metodo == "PATCH" && vieja in it.url) throw IOException("red") }; assertEquals(Contrasena.BIEN, t.nube.cambiar(OTRA)); e.alPedir = {}
        assertEquals(listOf(A), t.todas()); val n = Telefono(e, Patrimonio(), this); n.poner(OTRA); assertEquals(Motivo.ILEGIBLE, motivo { n.todas() })
        t.mirar(); assertEquals(listOf(A), n.todas())
    }

    @Test fun loIlegibleOMasNuevoNoSeToca() = prueba { e ->
        val t = Telefono(e, A, this); t.poner(); val bueno = e.principal
        for (malo in listOf("{roto", bueno.replace("\"format\":1", "\"format\":2"), Regex("\"data\":\"..").replace(bueno, "\"data\":\"AA"))) {
            e.principal = malo; t.patrimonio = B; t.mirar(); assertEquals(Motivo.ILEGIBLE, t.nube.problema); assertEquals(malo, e.principal); assertEquals(1, e.archivos.size)
            assertEquals(Motivo.ILEGIBLE, motivo { t.nube.cambiar(OTRA) }); assertFalse(t.nube.recuperar(C)); assertEquals(B, t.patrimonio); assertEquals(malo, e.principal); assertTrue(t.nube.puesta)
        }
        e.principal = bueno.replace("\"format\":1", "\"format\":2"); val n = Telefono(e, B, this); assertEquals(Motivo.ILEGIBLE, motivo { n.poner() }); assertEquals(true, n.nube.hayEnDrive); assertFalse(n.nube.puesta)
        assertTrue(n.nube.borrarDeDrive()); assertTrue(e.archivos.isEmpty()); assertEquals(false, n.nube.hayEnDrive)
    }
    @Test fun seGuardanCincoVersionesYElNombreNoDiceCuantas() = prueba { e ->
        val t = Telefono(e, Patrimonio(), this); t.poner(); for (i in 1..9) { t.patrimonio = Patrimonio(List(i) { activo("$i$it") }); t.mirar() }
        val v = t.nube.versiones(); assertEquals(5, v.size); assertEquals(listOf(8, 7, 6, 5, 4), t.todas().map { it.activos.size }); assertTrue(e.nombres.filter { it != PRINCIPAL }.all { Regex("patrimonio-version-2026-12-24T10:\\d\\d:\\d\\d\\.000Z_0\\.json").matches(it) }); e.nadaALaVista()
    }
    @Test fun niSeVenNiSeBorranConLasSuscripciones() = prueba { e ->
        val d = e.drive(); val t = Telefono(e, A, this); val prueba = Telefono(e, B, this, prefijo = "prueba-"); t.poner(); prueba.poner(OTRA); var copia = d.guardar(null, subs("s0"))
        for (i in 1..8) { copia = d.guardar(copia, subs("s$i")); t.patrimonio = Patrimonio(listOf(activo("$i"))); t.mirar(); prueba.patrimonio = t.patrimonio; prueba.mirar() }
        assertEquals(subs("s8"), d.leer()!!.subs); assertEquals(5, d.versiones().size); for (v in d.versiones()) assertEquals(1, d.abrir(v.archivo).subs.size)
        assertEquals(listOf("7", "6", "5", "4", "3"), t.todas().map { it.activos.single().id }); assertEquals(t.todas(), prueba.todas()); assertEquals(18, e.archivos.size)
        assertTrue(t.nube.borrarDeDrive()); assertEquals(12, e.archivos.size); assertEquals(5, d.versiones().size); assertEquals(5, prueba.todas().size); assertEquals(subs("s8"), d.leer()!!.subs)
        assertNull(t.guardado); assertFalse(t.nube.puesta); assertEquals(activo("8"), t.patrimonio.activos.single())
    }
    @Test fun recuperarGuardaLoQueHabia() = prueba { e ->
        val t = Telefono(e, A, this); t.poner(); t.patrimonio = B; t.mirar(); t.patrimonio = C; assertTrue(t.nube.recuperar(t.todas().single())); assertEquals(A, t.patrimonio); assertEquals(setOf(A, B, C), t.todas().toSet())
        e.caido = true; assertFalse(t.nube.recuperar(B)); assertEquals(A, t.patrimonio)
    }

    @Test fun sinRedNoSeTocaNadaYLuegoSigue() = prueba { e ->
        val t = Telefono(e, A, this); e.caido = true; assertEquals(Motivo.SIN_RED, motivo { t.poner() }); assertFalse(t.nube.puesta); e.caido = false; t.poner()
        t.patrimonio = B; val antes = t.guardado; e.caido = true; t.mirar(); assertEquals(Motivo.SIN_RED, t.nube.problema); assertEquals(antes, t.guardado); assertFalse(t.nube.borrarDeDrive()); assertTrue(t.nube.puesta)
        e.caido = false; t.mirar(); assertNull(t.nube.problema); assertEquals(listOf(A), t.todas())
    }
    @Test fun siSeCortaAMitadNoSePierdeNada() = prueba { e ->
        val t = Telefono(e, A, this)
        // la primera copia no llega: la contraseña queda puesta y se reintenta
        e.alPedir = { if (it.metodo == "POST") throw IOException("red") }; assertEquals(Contrasena.BIEN, t.poner()); assertEquals(Motivo.SIN_RED, t.nube.problema); assertTrue(e.archivos.isEmpty())
        e.alPedir = {}; t.mirar(); assertEquals(1, e.archivos.size); val antes = e.principal
        // no se puede apartar: no se pisa
        e.alPedir = { if (it.metodo == "POST") throw IOException("red") }; t.patrimonio = B; t.mirar(); assertEquals(antes, e.principal)
        // se aparta pero no se sustituye, y luego sí: la repetida no estorba
        e.alPedir = { if (it.metodo == "PATCH") throw IOException("red") }; t.mirar(); assertEquals(antes, e.principal); e.alPedir = {}; t.mirar(); assertEquals(listOf(A), t.todas())
        // llega, pero no se sabe
        e.sinRespuesta = { it.metodo == "PATCH" }; t.patrimonio = C; t.mirar(); assertEquals(Motivo.SIN_RED, t.nube.problema); e.sinRespuesta = { false }; t.mirar(); assertNull(t.nube.problema); assertNull(t.nube.choque); assertEquals(setOf(A, B), t.todas().toSet())
    }
    @Test fun siNoSePuedeGuardarNoSeDaPorTraida() = prueba { e ->
        Telefono(e, A, this).poner(); val t = Telefono(e, Patrimonio(), this); t.lleno = true; assertEquals(Contrasena.BIEN, t.poner()); assertEquals(Motivo.OTRO, t.nube.problema); t.lleno = false; t.mirar(); assertEquals(A, t.patrimonio)
    }
    @Test fun quitarAMitadNoLaVuelveAPoner() = prueba { e ->
        val t = Telefono(e, A, this); t.poner(); t.patrimonio = B; var dentro = false
        e.alPedir = { if (it.metodo == "PATCH") { dentro = true; Thread.sleep(200) } }; t.nube.mirar(); while (!dentro) delay(5)
        t.nube.quitar(); t.quieta(); assertFalse(t.nube.puesta); assertNull(t.guardado); assertNull(t.nube.problema); assertNull(t.nube.hayEnDrive); assertEquals(PRINCIPAL, e.nombres.first())
    }
    @Test fun cerrarLaHojaNoCortaLaContrasena() = repeat(50) { prueba { e ->
        val t = Telefono(e, A, this); val hoja = launch { t.nube.poner(BUENA) }; while (!t.nube.ocupada && hoja.isActive) delay(1); hoja.cancel(); t.quieta(); assertTrue(t.nube.puesta); assertEquals(1, e.archivos.size); t.mirar(); assertFalse(t.nube.ocupada)
    } }
    @Test fun sinCuenta() = prueba { e -> val t = Telefono(e, A, this); t.conCuenta = false; t.mirar(); assertNull(t.nube.hayEnDrive); assertEquals(Motivo.SIN_PERMISO, motivo { t.poner() }); assertEquals(emptyList<Version>(), t.nube.versiones()); assertFalse(t.nube.borrarDeDrive()) }
    @Test fun unRecuerdoRotoEsNoTenerlo() = prueba { e -> assertFalse(Telefono(e, A, this, "{roto").nube.puesta) }
}
