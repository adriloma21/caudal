package com.suscripciones.calendario

import com.suscripciones.calendario.comun.*
import com.suscripciones.calendario.patrimonio.*
import com.suscripciones.calendario.datos.*
import com.suscripciones.calendario.datos.Parte as Trozo
import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.fuera.Permiso
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.net.URLDecoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

private const val BUENA = "contraseña uno"; private const val OTRA = "contraseña dos"; private const val TERCERA = "contraseña tres"
private const val ITERACIONES = 1000

private fun sub(id: String) = LocalDate.of(2026, 12, 23).let { Suscripcion(id, "Sub$id", Aspecto(color = "#111111"), listOf(Tramo(it, it, Periodo("month"), 2999)), categoria = Categoria.DEPORTE, aviso = 1) }
private val a = sub("a"); private val b = sub("b"); private val c = sub("c")
private fun escribirCopia(sello: String, guardada: String, subs: List<Suscripcion>) = """{"format":1,"stamp":"$sello","savedAt":"$guardada","subs":${escribirSubs(subs)}}"""
/** Un archivo con solo las suscripciones, cerrado con OTRA. */
private suspend fun soloSubs(subs: List<Suscripcion>) = cerrar(escribirCopia("s", "2026-12-20T10:00:00.000Z", subs), nuevaLlave(OTRA, ITERACIONES))
private fun activo(id: String) = MONEDA.copy(id = id, nombre = "Nombre$id", isin = "ES000$id")
private val A = Patrimonio(listOf(activo("a"))); private val B = Patrimonio(listOf(activo("b"))); private val C = Patrimonio(listOf(activo("c"), activo("d")))

/** Un Drive de mentira que entiende las búsquedas de la app. */
private class Carpeta {
    class Archivo(val nombre: String, var cuerpo: String, var cambiado: Int)
    val archivos = LinkedHashMap<String, Archivo>(); private var n = 0; private var turno = 0; private var reloj = Instant.parse("2026-12-24T10:00:00Z")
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
            p.url.substringBefore('?').endsWith("/about") -> """{"user":{"emailAddress":"x@example.com"}}"""
            p.metodo == "POST" -> { val (_, ficha, cuerpo) = p.cuerpo!!.split("\r\n\r\n"); poner(analizar(ficha.substringBefore("\r\n--")).objeto()!!["name"].texto()!!, cuerpo.substringBefore("\r\n--")).let { """{"id":"$it"}""" } }
            p.metodo == "PATCH" -> { archivos[id]!!.apply { cuerpo = p.cuerpo!!; cambiado = ++turno }; "{}" }
            p.metodo == "DELETE" -> { archivos.remove(id); "" }
            "alt=media" in q -> (archivos[id] ?: return Contestacion(404, "")).cuerpo
            else -> {
                assertTrue("spaces=appDataFolder" in q); val (como, nombre) = Regex("name (!?=) '(.+?)'").find(q)!!.destructured
                val suyos = archivos.filter { (it.value.nombre == nombre) == (como == "=") }.entries
                val orden = if ("modifiedTime desc" in q) suyos.sortedByDescending { it.value.cambiado } else suyos.sortedByDescending { it.value.nombre }
                orden.joinToString(",", """{"files":[""", "]}") { """{"id":"${it.key}","name":"${it.value.nombre}"}""" }
            }
        })
    }
    fun poner(nombre: String, cuerpo: String): String = "f${++n}".also { archivos[it] = Archivo(nombre, cuerpo, ++turno) }
    fun drive(prefijo: String = "") = Drive({ "p" }, ::red, prefijo = prefijo, ahora = { reloj.also { reloj = it.plusSeconds(1) } })
    val nombres get() = archivos.values.map { it.nombre }
    fun cuerpo(nombre: String) = archivos.values.single { it.nombre == nombre }.cuerpo
    fun foto() = archivos.values.map { it.nombre to it.cuerpo }
    /** Ningún archivo deja leer nada de dentro. */
    fun nadaALaVista() { for (f in archivos.values) for (secreto in listOf("Suba", "Subb", "Subc", "Nombre", "ES000", "subs", "wealth")) assertFalse("$secreto en ${f.nombre}", secreto in f.cuerpo) }
}

private class Telefono(val e: Carpeta, override var subs: List<Suscripcion>, var wealth: Patrimonio?, val ambito: CoroutineScope, inicial: Enlace? = null) : Aqui {
    var guardado: Enlace? = inicial; var base: Patrimonio? = null; var lleno = false
    override suspend fun poner(subs: List<Suscripcion>) { if (lleno) throw IOException("lleno"); this.subs = subs }
    override var ajustes = Ajustes()
    override suspend fun ponerAjustes(a: Ajustes) { if (lleno) throw IOException("lleno"); ajustes = a }
    override suspend fun patrimonio() = wealth
    override val patrimonioAbierto get() = wealth
    override suspend fun ponerPatrimonio(p: Patrimonio) { if (lleno) throw IOException("lleno"); wealth = p }
    override suspend fun baseDelPatrimonio() = base
    override fun recordarBase(p: Patrimonio?) { base = p }
    override fun recordar(enlace: Enlace?) { guardado = enlace }
    override fun drive(correo: String) = e.drive()
    override fun driveCon(permiso: String) = e.drive()
    override fun alAcabar() {}
    var reloj = 0L
    val nube = Nube(this, inicial, ambito, Dispatchers.IO, 1000) { reloj }
    suspend fun quieta() { yield(); while (nube.ocupada) delay(2); yield() }
    suspend fun conectar() { nube.conectar { "p" }; quieta() }
    suspend fun mirar() { nube.sincronizar(); quieta() }
    suspend fun poner(contrasena: String = BUENA) = nube.poner(contrasena).also { quieta() }
    val choque get() = nube.estado as? EstadoDeNube.Choque
    suspend fun conservar(quien: Manda) { nube.conservar(quien); yield(); yield(); quieta() }
    suspend fun todas() = nube.versiones().map { nube.abrir(it)!! }
}

private fun prueba(f: suspend CoroutineScope.(Carpeta) -> Unit) = runBlocking { withTimeout(30_000) { val s = CoroutineScope(coroutineContext + SupervisorJob()); try { s.f(Carpeta()) } finally { s.cancel() } } }
private suspend fun motivo(f: suspend () -> Unit) = try { f(); null } catch (e: FalloNube) { e.motivo }

class CopiaUnicaTest {
    private val compartida = LocalDate.of(2026, 12, 23).let { a.copy(pago = "Visa", repaso = Repaso(it, true), gente = listOf(Persona("Ana", it)), laPago = true) }

    /** De una versión más nueva no se lee nada: guardar encima borraría lo que aquí no se conoce. */
    @Test fun unaCopiaDeUnaVersionMasNuevaNoSeLee() {
        val copia = escribirContenido(Contenido("s", "2026-12-27T00:00:00.000Z", listOf(compartida), A))
        assertEquals(2L, analizar(copia).objeto()!!["format"].entero())
        assertEquals(listOf(compartida), leerContenido(copia)!!.subs)
        assertNull(leerContenido(copia.replaceFirst("\"format\":2", "\"format\":3")))
    }

    @Test fun sinContrasenaNoSeSubeNada() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.nube.alCambiar(); t.mirar()
        assertTrue(e.archivos.isEmpty()); assertFalse(t.nube.puesta); assertEquals(Motivo.SIN_CONTRASENA, t.nube.motivo)
        assertEquals(Contrasena.CORTA, t.poner("123456789")); assertTrue(e.archivos.isEmpty())
    }
    @Test fun unSoloArchivoCifradoConTodoQueOtroMovilRecupera() = prueba { e ->
        val uno = Telefono(e, listOf(a), A, this); uno.conectar(); assertEquals(Contrasena.BIEN, uno.poner())
        assertEquals(listOf(UNICA), e.nombres); e.nadaALaVista(); assertNull(uno.nube.motivo); assertNotNull(uno.nube.guardada)
        val dos = Telefono(e, emptyList(), Patrimonio(), this); dos.conectar(); assertEquals(Motivo.CIFRADA, dos.nube.motivo)
        assertEquals(Contrasena.NO_ES, dos.poner(OTRA)); assertEquals(emptyList<Suscripcion>(), dos.subs); assertEquals(Patrimonio(), dos.wealth)
        assertEquals(Contrasena.BIEN, dos.poner()); assertEquals(listOf(a), dos.subs); assertEquals(A, dos.wealth); assertEquals(1, e.archivos.size)
    }
    @Test fun cambiosDeDosMovilesEnPartesDistintasSeJuntanSolos() = prueba { e ->
        val uno = Telefono(e, listOf(a), A, this); uno.conectar(); uno.poner()
        val dos = Telefono(e, emptyList(), Patrimonio(), this); dos.conectar(); dos.poner()
        uno.subs = listOf(a, b); uno.mirar(); dos.wealth = C; dos.mirar()
        assertNull(dos.choque); assertEquals(listOf(a, b), dos.subs); assertEquals(C, dos.wealth)
        uno.mirar(); assertEquals(listOf(a, b), uno.subs); assertEquals(C, uno.wealth); e.nadaALaVista()
    }
    @Test fun siChocanDecideLaPersonaYLaOtraQueda() = prueba { e ->
        val uno = Telefono(e, listOf(a), A, this); uno.conectar(); uno.poner()
        val dos = Telefono(e, listOf(b), B, this); dos.conectar(); dos.poner()
        assertEquals(setOf(Trozo.SUSCRIPCIONES, Trozo.PATRIMONIO), dos.choque!!.partes); assertFalse(dos.nube.asentada)
        assertEquals(listOf(b), dos.subs); assertEquals(B, dos.wealth)
        dos.conservar(Manda.DRIVE); assertNull(dos.choque); assertEquals(listOf(a), dos.subs); assertEquals(A, dos.wealth)
        val apartada = dos.todas().single(); assertEquals(listOf(b), apartada.subs); assertEquals(B, apartada.patrimonio)
    }
    @Test fun soloChocaLoQueCambioEnLosDosYLoDemasSeJunta() = prueba { e ->
        val uno = Telefono(e, listOf(a), A, this); uno.conectar(); uno.poner()
        val dos = Telefono(e, emptyList(), Patrimonio(), this); dos.conectar(); dos.poner()
        uno.subs = listOf(a, b); uno.wealth = B; uno.mirar(); dos.wealth = C; dos.mirar()
        assertEquals(setOf(Trozo.PATRIMONIO), dos.choque!!.partes); dos.conservar(Manda.AQUI)
        assertEquals(listOf(a, b), dos.subs); assertEquals(C, dos.wealth); uno.mirar(); assertEquals(C, uno.wealth)
    }
    @Test fun unPatrimonioQueNoSePuedeAbrirNoVaciaElDeDrive() = prueba { e ->
        val uno = Telefono(e, listOf(a), A, this); uno.conectar(); uno.poner()
        uno.wealth = null; uno.base = null; uno.subs = listOf(a, b); uno.mirar()
        val dos = Telefono(e, emptyList(), Patrimonio(), this); dos.conectar(); dos.poner(); assertEquals(listOf(a, b), dos.subs); assertEquals(A, dos.wealth)
        // al empezar de nuevo, vacío y sin recuerdo, se trae lo de Drive
        uno.wealth = Patrimonio(); uno.mirar(); assertEquals(A, uno.wealth)
    }
    @Test fun unCambioSeSubeSoloAlRato() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.poner(); val antes = e.cuerpo(UNICA)
        t.wealth = B; t.nube.alCambiar(); delay(1000); assertEquals(antes, e.cuerpo(UNICA)); delay(1800); t.quieta(); assertNotEquals(antes, e.cuerpo(UNICA)); assertEquals(A, t.todas().single().patrimonio)
    }
    @Test fun loQueCambiaMientrasSeLeeNoSePierde() = prueba { e ->
        val uno = Telefono(e, listOf(a), A, this); uno.conectar(); uno.poner(); val dos = Telefono(e, emptyList(), Patrimonio(), this); dos.conectar(); dos.poner(); dos.wealth = C; dos.mirar()
        e.alPedir = { uno.wealth = B; e.alPedir = {} }; uno.mirar(); assertEquals(B, uno.wealth); assertEquals(C, uno.choque!!.remota.patrimonio)
    }

    // Contraseña, fallos y versiones

    @Test fun laContrasenaCambiadaEnOtroMovilSeVuelveAPedir() = prueba { e ->
        val uno = Telefono(e, listOf(a), A, this); uno.conectar(); uno.poner(); uno.wealth = C; uno.mirar()
        val dos = Telefono(e, emptyList(), Patrimonio(), this); dos.conectar(); dos.poner()
        assertEquals(Contrasena.CORTA, uno.nube.cambiar("corta")); assertEquals(Contrasena.BIEN, uno.nube.cambiar(OTRA)); uno.quieta(); assertEquals(A, uno.todas().single().patrimonio)
        dos.wealth = B; val antes = e.foto(); dos.mirar(); assertFalse(dos.nube.puesta); assertEquals(Motivo.CIFRADA, dos.nube.motivo); assertEquals(B, dos.wealth); assertEquals(antes, e.foto())
        assertEquals(Contrasena.NO_ES, dos.poner(BUENA)); assertEquals(Contrasena.BIEN, dos.poner(OTRA)); assertNull(dos.choque); uno.mirar(); assertEquals(B, uno.wealth)
    }
    @Test fun siSePierdeLaRespuestaAlCambiarSeSigueAbriendo() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.poner(); t.subs = listOf(b); t.mirar()
        e.sinRespuesta = { it.metodo == "PATCH" }; assertEquals(Motivo.SIN_RED, motivo { t.nube.cambiar(OTRA) }); e.sinRespuesta = { false }
        val vuelto = Telefono(e, listOf(b), A, this, t.guardado); vuelto.base = t.base; vuelto.mirar(); assertTrue(vuelto.nube.puesta); assertNull(vuelto.nube.motivo)
        // y las versiones anteriores también pasan a la nueva
        val nueva = vuelto.guardado!!.llaves.actual!!; assertFalse(vuelto.guardado!!.repasar); assertTrue(e.archivos.size > 1); for (f in e.archivos.values) assertTrue(f.nombre, nueva.sirve(leerSobre(f.cuerpo)!!))
    }
    @Test fun loIlegibleNoSeToca() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.poner()
        e.archivos.values.single().cuerpo = "{roto"; t.wealth = B; t.mirar(); assertEquals(Motivo.ILEGIBLE, t.nube.motivo); assertEquals("{roto", e.cuerpo(UNICA)); assertEquals(1, e.archivos.size)
        assertTrue(t.nube.borrarDeDrive()); assertTrue(e.archivos.isEmpty()); assertFalse(t.nube.puesta)
    }
    @Test fun olvidarLaContrasenaBorraLaCopiaYSusVersionesYNadaMas() = prueba { e ->
        e.poner("otra-cosa.json", "{}")
        val otro = Telefono(e, listOf(a), A, this); otro.conectar(); otro.poner(); otro.subs = listOf(b); otro.mirar(); assertEquals(3, e.archivos.size)
        val n = Telefono(e, listOf(c), Patrimonio(), this); n.conectar(); assertTrue(n.nube.borrarDeDrive()); assertEquals(listOf("otra-cosa.json"), e.nombres)
        assertEquals(Contrasena.BIEN, n.poner(OTRA)); assertEquals(listOf(c), n.subs)
    }
    @Test fun unaVersionConOtraContrasenaLaPide() = prueba { e ->
        e.poner("caudal-version-2026-12-19T10:00:00.000Z_0.json", soloSubs(listOf(b)))
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.poner(); val v = t.nube.versiones().single()
        assertNull(t.nube.abrir(v)); assertNull(t.nube.abrir(v, TERCERA)); assertTrue(t.nube.recuperar(t.nube.abrir(v, OTRA)!!)); assertEquals(listOf(b), t.subs); assertEquals(A, t.wealth)
    }
    @Test fun seGuardanDiezVersionesYElNombreNoDiceNada() = prueba { e ->
        val t = Telefono(e, listOf(a), Patrimonio(), this); t.conectar(); t.poner(); for (i in 1..14) { t.wealth = Patrimonio(List(i) { activo("$i$it") }); t.mirar() }
        val v = t.nube.versiones(); assertEquals(10, v.size); assertEquals((13 downTo 4).toList(), t.todas().map { it.patrimonio!!.activos.size })
        assertTrue(e.nombres.filter { it != UNICA }.all { Regex("caudal-version-2026-12-24T10:\\d\\d:\\d\\d\\.000Z_0\\.json").matches(it) }); e.nadaALaVista()
    }
    @Test fun sinRedNoSeTocaNadaYLuegoSigue() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.poner(); t.wealth = B; val antes = t.guardado; val base = t.base
        e.caido = true; t.mirar(); assertEquals(Motivo.SIN_RED, t.nube.motivo); assertEquals(antes, t.guardado); assertEquals(base, t.base); assertFalse(t.nube.recuperar(Contenido("x", "x", listOf(c), null))); assertEquals(listOf(a), t.subs)
        e.caido = false; t.mirar(); assertNull(t.nube.motivo); assertEquals(listOf(A), t.todas().map { it.patrimonio })
    }
    @Test fun siNoSePuedeApartarNoSePisa() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.poner(); val antes = e.cuerpo(UNICA)
        e.alPedir = { if (it.metodo == "POST") throw IOException("red") }; t.wealth = B; t.mirar(); assertEquals(antes, e.cuerpo(UNICA))
    }
    @Test fun siNoSePuedeGuardarNoSeDaPorTraida() = prueba { e ->
        val uno = Telefono(e, listOf(a), A, this); uno.conectar(); uno.poner()
        val t = Telefono(e, emptyList(), Patrimonio(), this); t.conectar(); t.lleno = true; assertEquals(Contrasena.BIEN, t.poner()); assertEquals(Motivo.OTRO, t.nube.motivo); assertNull(t.guardado!!.sello)
        t.lleno = false; t.mirar(); assertEquals(listOf(a), t.subs); assertEquals(A, t.wealth)
    }
    @Test fun desconectarOlvidaYNoBorraNada() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.poner(); val antes = e.foto()
        t.nube.desconectar(); assertNull(t.guardado); assertNull(t.base); assertNull(t.nube.motivo); t.mirar(); assertEquals(antes, e.foto())
    }

    // A un archivo y desde un archivo

    @Test fun elArchivoVaCifradoYOtroMovilLoRestaura() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); val archivo = t.nube.archivo(BUENA)!!
        for (secreto in listOf("Suba", "Nombre", "ES000", "wealth")) assertFalse(secreto in archivo)
        val n = Telefono(e, listOf(c), B, this); assertNull(n.nube.leerArchivo(archivo, null)); assertNull(n.nube.leerArchivo(archivo, OTRA))
        val dentro = n.nube.leerArchivo(archivo, BUENA)!!; assertEquals(listOf(a), dentro.subs); assertEquals(A, dentro.patrimonio)
        assertTrue(n.nube.restaurar(dentro)); n.quieta(); assertEquals(listOf(a), n.subs); assertEquals(A, n.wealth)
    }
    @Test fun cambiarLaContrasenaNoEsperaALasVersionesAnteriores() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.poner(); for (s in listOf(b, c, a)) { t.subs = listOf(s); t.mirar() }
        assertEquals(Contrasena.BIEN, t.nube.cambiar(OTRA)); assertTrue(t.nube.ocupada); assertTrue(t.guardado!!.repasar)
        t.quieta(); assertNull(t.nube.motivo); assertFalse(t.guardado!!.repasar)
        val nueva = t.guardado!!.llaves.actual!!; assertTrue(e.archivos.size > 3); for (f in e.archivos.values) assertTrue(f.nombre, nueva.sirve(leerSobre(f.cuerpo)!!))
    }

    // Los ajustes

    private val mios = Ajustes(Tema.OSCURO, LocalTime.of(8, 30), 22_000, true, false, 6)
    private val otros = Ajustes(Tema.CLARO, tope = 5_000)
    @Test fun elArchivoLlevaLosAjustesYAlRestaurarSePonen() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.ajustes = mios; val archivo = t.nube.archivo(BUENA)!!
        val n = Telefono(e, emptyList(), Patrimonio(), this); n.ajustes = otros
        val dentro = n.nube.leerArchivo(archivo, BUENA)!!; assertEquals(mios, dentro.ajustes)
        assertTrue(n.nube.restaurar(dentro)); assertEquals(mios, n.ajustes)
    }
    @Test fun unArchivoSinAjustesNoTocaLosDeAqui() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.ajustes = mios
        val dentro = t.nube.leerArchivo(soloSubs(listOf(b)), OTRA)!!; assertNull(dentro.ajustes)
        assertTrue(t.nube.restaurar(dentro)); assertEquals(listOf(b), t.subs); assertEquals(mios, t.ajustes)
    }
    @Test fun unMovilNuevoCogeLosAjustesDeDrive() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.ajustes = mios; t.conectar(); t.poner()
        val n = Telefono(e, emptyList(), Patrimonio(), this); n.conectar(); n.poner(); assertEquals(mios, n.ajustes); assertEquals(mios, n.guardado!!.ajustes)
        // si no se pueden guardar, se vuelve a intentar
        val m = Telefono(e, listOf(a), A, this); m.conectar(); m.lleno = true; m.poner(); assertEquals(Motivo.OTRO, m.nube.motivo)
        m.lleno = false; m.mirar(); assertEquals(mios, m.ajustes)
    }
    @Test fun cadaMovilSigueConSusAjustesYNoSePelean() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.ajustes = mios; t.conectar(); t.poner()
        val n = Telefono(e, listOf(a), A, this); n.ajustes = otros; n.conectar(); n.poner(); assertEquals(otros, n.ajustes)
        suspend fun enDrive() = t.nube.let { leerContenido(leerSobre(e.cuerpo(UNICA))!!.abrir(it.enlace!!.llaves.actual!!))!!.ajustes }
        assertEquals(mios, enDrive()); val foto = e.foto(); t.mirar(); n.mirar(); t.mirar(); assertEquals(foto, e.foto())
        // el que los cambia los deja en la copia, sin apartar una versión ni tocar los del otro
        n.ajustes = otros.copy(tope = 7_000); n.mirar(); assertEquals(n.ajustes, enDrive()); assertEquals(foto.size, e.foto().size)
        t.mirar(); assertEquals(mios, t.ajustes)
        t.subs = listOf(b); t.mirar(); assertEquals(n.ajustes, enDrive()); n.mirar(); assertEquals(listOf(b), n.subs); assertEquals(7_000L, n.ajustes.tope)
    }
    @Test fun unaCopiaSinAjustesLosRecibeYUnaVersionAnteriorNoLosCambia() = prueba { e ->
        val llave = nuevaLlave(BUENA, 1000); e.poner(UNICA, cerrar(escribirContenido(Contenido("s", "2026-12-24T10:00:00.000Z", listOf(a), A)), llave))
        val t = Telefono(e, listOf(a), A, this); t.ajustes = mios; t.conectar(); t.poner(); assertEquals(mios, t.ajustes)
        assertEquals(mios, leerContenido(leerSobre(e.cuerpo(UNICA))!!.abrir(llave))!!.ajustes)
        t.subs = listOf(b); t.mirar(); t.ajustes = otros; t.mirar()
        assertTrue(t.nube.recuperar(t.todas().first { it.subs == listOf(a) })); assertEquals(listOf(a), t.subs); assertEquals(otros, t.ajustes)
    }
    @Test fun losAjustesYLasLlavesSeRecuerdan() = prueba {
        val cifra = CifradorDePrueba(); val llave = nuevaLlave(BUENA, ITERACIONES); val texto = escribirEnlaceDrive(Enlace("x@example.com", llaves = Llaves(llave), ajustes = mios), cifra)
        val vuelve = leerEnlaceDrive(texto, cifra)!!; assertEquals(mios, vuelve.ajustes); assertTrue(llave.bytes.contentEquals(vuelve.llaves.actual!!.bytes)); assertFalse(enBase64(llave.bytes) in texto)
        // sin la clave del aparato se vuelve a pedir la contraseña, y nunca se escribe a la vista
        cifra.otraClave(); assertEquals(Llaves(), leerEnlaceDrive(texto, cifra)!!.llaves)
        for (sin in listOf(null, CifradorDePrueba().also { it.roto = true })) assertFalse("key" in escribirEnlaceDrive(Enlace("x@example.com", llaves = Llaves(llave)), sin))
    }
    @Test fun conLaCopiaPuestaElArchivoUsaSuContrasena() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); assertNull(t.nube.archivo(null)); t.conectar(); t.poner(); val archivo = t.nube.archivo(null)!!
        assertEquals(listOf(a), t.nube.leerArchivo(archivo, null)!!.subs)
    }
    @Test fun restaurarUnArchivoConUnaSolaParteNoVaciaLaOtra() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this)
        assertTrue(t.nube.restaurar(t.nube.leerArchivo(soloSubs(listOf(b)), OTRA)!!)); assertEquals(listOf(b), t.subs); assertEquals(A, t.wealth)
    }
    @Test fun unaParteVaciaNoBorraLaDelOtro() = prueba { e ->
        val sinPatrimonio = Telefono(e, listOf(a), Patrimonio(), this).nube.archivo(BUENA)!!; val sinSubs = Telefono(e, emptyList(), A, this).nube.archivo(BUENA)!!
        val n = Telefono(e, listOf(c), B, this)
        val uno = n.nube.leerArchivo(sinPatrimonio, BUENA)!!; assertNull(uno.patrimonio); assertTrue(n.nube.restaurar(uno)); assertEquals(listOf(a), n.subs); assertEquals(B, n.wealth)
        val dos = n.nube.leerArchivo(sinSubs, BUENA)!!; assertNull(dos.subs); assertTrue(n.nube.restaurar(dos)); assertEquals(listOf(a), n.subs); assertEquals(A, n.wealth)
    }
    @Test fun loRestauradoDeUnArchivoSeSubeYLoDeAntesQueda() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.poner(); val viejo = t.nube.archivo(null)!!; t.subs = listOf(b); t.mirar()
        assertTrue(t.nube.restaurar(t.nube.leerArchivo(viejo, null)!!)); t.quieta(); assertNull(t.choque)
        val n = Telefono(e, emptyList(), Patrimonio(), this); n.conectar(); n.poner(); assertEquals(listOf(a), n.subs); assertTrue(n.todas().any { it.subs == listOf(b) })
    }
    @Test fun unArchivoQueNoEsUnaCopiaSeDice() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this)
        for (malo in listOf("", "hola", """{"subs":[]}""", escribirCopia("s", "g", listOf(b)))) assertEquals(Motivo.ILEGIBLE, motivo { t.nube.leerArchivo(malo, BUENA) })
        assertEquals(listOf(a), t.subs)
    }

    /* Las miradas: al volver a la app o al entrar en Patrimonio. No deben bajar la copia más veces de las que hacen falta. */
    private fun Carpeta.contarBajadas(): () -> Int { var n = 0; alPedir = { if ("alt=media" in it.url) n++ }; return { n } }
    private suspend fun Telefono.asomarse() { nube.asomarse(); quieta() }
    @Test fun unaMiradaNoRepiteLaComprobacionEnMarcha() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.poner(); t.reloj += 600_000; val bajadas = e.contarBajadas()
        t.nube.sincronizar(); t.nube.asomarse(); t.quieta(); assertEquals(1, bajadas())
    }
    @Test fun unaMiradaJustoDespuesDeComprobarNoBajaNada() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.poner(); val bajadas = e.contarBajadas()
        t.reloj += 29_000; t.asomarse(); assertEquals(0, bajadas())
        t.reloj += 2_000; t.asomarse(); assertEquals(1, bajadas())
    }
    @Test fun trasUnFalloUnaMiradaLoVuelveAIntentar() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.poner()
        e.caido = true; t.mirar(); assertEquals(Motivo.SIN_RED, t.nube.motivo)
        e.caido = false; t.asomarse(); assertNull(t.nube.motivo)
    }
    @Test fun unCambioSeSubeAunqueSeAcabeDeComprobar() = prueba { e ->
        val t = Telefono(e, listOf(a), A, this); t.conectar(); t.poner(); val antes = e.cuerpo(UNICA)
        t.subs = listOf(a, b); t.nube.alCambiar(); delay(2800); t.quieta(); assertNotEquals(antes, e.cuerpo(UNICA))
    }
    /** Al volver a la app estando en Patrimonio, la copia se baja una vez y no dos. */
    @Test fun volverALaAppEnPatrimonioBajaLaCopiaUnaVez() = prueba { e ->
        val cifra = CifradorDePrueba(); val cosas = HashMap<String, String>()
        val caja = object : Caja { override fun leer(clave: String) = cosas[clave]; override fun escribir(clave: String, valor: String?): Boolean { if (valor == null) cosas.remove(clave) else cosas[clave] = valor; return true } }
        var reloj = 0L; val vida = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext[Job]))
        val aparato = object : Aparato {
            override val prueba = false; override val version = "0"; override val caja = caja
            override val preciosFijos = A.activos.mapNotNull { it.clave }.toSet()
            override fun cifrador(nombre: String) = cifra
            override fun enDisco(hacer: () -> Unit) = hacer()
            override val disco = Dispatchers.Unconfined; override val red = Dispatchers.Unconfined
            override fun enPantalla(hacer: () -> Unit) = hacer()
            override fun reloj() = reloj
            override fun ponerFuera(): String? = null
            override fun quitarAviso(id: Int) {}
            override fun permisoDrive(correo: String): suspend (String?) -> String = { "p" }
            override fun drive(permiso: suspend (String?) -> String) = e.drive()
            override fun alVolverLaRed(hacer: () -> Unit) {}
            override fun notas() = "[]"
            override fun cerrar() {}
        }
        // un móvil con la copia ya puesta, y con suscripciones y patrimonio
        val otro = Telefono(e, listOf(a), A, this); otro.conectar(); otro.poner()
        Almacen(caja, cifra).apply { guardar(Datos(listOf(a))); enlace = otro.guardado }
        assertTrue(Boveda(caja, cifra).guardar(A))
        val m = Modelo(aparato, vida)
        suspend fun quieto() { yield(); while (m.nube.ocupada) delay(2); yield() }
        m.pestana = Pestana.PATRIMONIO; m.abrirBoveda(); m.desbloquear(MovilQueAbre()); quieto()
        reloj += 600_000; val bajadas = e.contarBajadas()
        m.alVolver(Permiso.SI); quieto(); assertEquals(1, bajadas())
    }

    /** Lo que se lee en la línea de Ajustes, y si sale en rojo. */
    @Test fun laLineaDeAjustesDiceComoEstaLaCopia() = prueba { e ->
        val hoy = Instant.parse("2026-12-24T10:00:00Z").atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        fun Telefono.dice() = estadoDeDrive(nube, hoy).let { it.texto to it.mal }
        val uno = Telefono(e, listOf(a), A, this); assertEquals("Sin conectar" to false, uno.dice())
        uno.conectar(); assertEquals("falta la contraseña", "Parada" to true, uno.dice())
        uno.poner(); uno.dice().let { (texto, mal) -> assertTrue(texto, texto.startsWith("Hoy, ")); assertFalse(mal) }
        e.caido = true; uno.mirar(); assertEquals("Sin conexión" to false, uno.dice())
    }
}
