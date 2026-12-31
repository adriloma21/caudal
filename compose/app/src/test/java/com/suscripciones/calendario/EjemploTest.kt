package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Ajustes
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.cobros.cobrosEntre
import com.suscripciones.calendario.patrimonio.mercadoParaVer
import com.suscripciones.calendario.patrimonio.patrimonioParaVer
import java.time.LocalDate
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.patrimonio.Cifrador
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lo que hay guardado de verdad: aquí se ve si el ejemplo ha tocado algo. */
private class CajaReal : Caja {
    val cosas = LinkedHashMap<String, String>()
    var escrituras = 0
    override fun leer(clave: String) = cosas[clave]
    override fun escribir(clave: String, valor: String?): Boolean { escrituras++; if (valor == null) cosas.remove(clave) else cosas[clave] = valor; return true }
}

private class AparatoReal(private val cifra: Cifrador) : Aparato {
    override val caja = CajaReal()
    var fuera = 0; var drives = 0; var cerrado = false
    override val prueba = false
    override val version = "4.2"
    override fun cifrador(nombre: String) = cifra
    override fun enDisco(hacer: () -> Unit) = hacer()
    override val disco: CoroutineContext = Dispatchers.Unconfined
    override fun enPantalla(hacer: () -> Unit) = hacer()
    override val red: CoroutineContext = Dispatchers.Unconfined
    override fun reloj() = 0L
    override fun ponerFuera(): String? { fuera++; return null }
    override fun quitarAviso(id: Int) {}
    override fun permisoDrive(correo: String): suspend (caducado: String?) -> String = { "" }
    override fun drive(permiso: suspend (caducado: String?) -> String): Drive { drives++; throw IllegalStateException("sin Drive") }
    override fun alVolverLaRed(hacer: () -> Unit) {}
    override fun notas() = "[]"
    override fun cerrar() { cerrado = true }
}

/** El ejemplo se abre encima de lo tuyo y no lo toca. */
class EjemploTest {
    private val aparato = AparatoReal(CifradorDePrueba())
    private fun modelo() = Modelo(aparato, CoroutineScope(Dispatchers.Unconfined))
    private val gimnasio = Inicio("Mi gimnasio", Categoria.DEPORTE, Aspecto(dibujo = "dumbbell"))

    @Test fun traeDatosInventadosSinMarcas() {
        val m = modelo(); m.verEjemplo()
        val e = m.ejemploAbierto!!
        assertTrue(e.ejemplo); assertFalse(m.ejemplo)
        assertTrue(e.datos.subs.size >= 8)
        assertTrue(e.datos.subs.all { it.aspecto.marca == null })
        e.abrirBoveda()
        val p = e.patrimonio!!.patrimonio
        assertTrue(p.activos.size >= 4); assertTrue(p.cuentas.isNotEmpty())
        assertTrue(p.cuentas.all { it.banco == null })
    }

    /** En abril el ejemplo empieza en febrero, que no tiene día 30. */
    @Test fun enAbrilNoSeCierra() {
        val m = modelo()
        suscripcionesParaVer(LocalDate.of(2027, 4, 15))
        m.verEjemplo()
    }

    /** Lo inventado se monta según el día que es: tiene que salir cualquiera, también en abril y a fin de mes. */
    @Test fun saleCualquierDiaDelAnoYSiempreHayUnCobroHoy() {
        var hoy = LocalDate.of(2026, 12, 1)
        while (hoy < LocalDate.of(2029, 1, 1)) {
            val subs = try { suscripcionesParaVer(hoy) } catch (e: java.time.DateTimeException) { throw AssertionError("$hoy: ${e.message}") }
            patrimonioParaVer(hoy); mercadoParaVer(hoy)
            assertTrue("$hoy sin cobro", cobrosEntre(subs.first { it.id == "musica" }, hoy, hoy, hoy).isNotEmpty())
            hoy = hoy.plusDays(1)
        }
    }

    @Test fun nadaDeLoQueSeHagaDentroSaleFuera() {
        val m = modelo()
        m.nueva(gimnasio); m.escribir(m.formulario!!.copy(importe = "30")); m.guardarFormulario(); m.cerrada()
        val guardado = LinkedHashMap(aparato.caja.cosas); val escrituras = aparato.caja.escrituras; val fuera = aparato.fuera; val mias = m.datos
        m.verEjemplo(); val e = m.ejemploAbierto!!
        e.nueva(gimnasio); e.escribir(e.formulario!!.copy(importe = "99")); e.guardarFormulario(); e.cerrada()
        e.cambiar { it.copy(subs = emptyList(), ajustes = Ajustes(tema = Tema.OSCURO, tope = 1, bloqueo = true)) }
        e.pestana = Pestana.PATRIMONIO; e.abrirBoveda(); e.patrimonio!!.alMirar(); e.patrimonio!!.borrar(e.patrimonio!!.patrimonio.activos.first())
        e.mirarFecha()
        assertEquals(guardado, aparato.caja.cosas)
        assertEquals(escrituras, aparato.caja.escrituras)
        assertEquals(fuera, aparato.fuera)
        assertEquals(0, aparato.drives)
        m.salirDelEjemplo()
        assertEquals(mias, m.datos)
        assertNull(m.ejemploAbierto)
    }

    @Test fun seSaleDesdeDentroSinCerrarElAparato() {
        val m = modelo(); m.verEjemplo(); val e = m.ejemploAbierto!!
        e.salirDelEjemplo()
        assertNull(m.ejemploAbierto); assertFalse(aparato.cerrado)
    }

    @Test fun elAvisoDeLosSaldosSacaDelEjemplo() {
        val m = modelo(); m.verEjemplo()
        m.verSaldos()
        assertNull(m.ejemploAbierto)
    }

    @Test fun cadaVezEmpiezaDeNuevo() {
        val m = modelo(); m.verEjemplo()
        val cuantas = m.ejemploAbierto!!.datos.subs.size
        m.ejemploAbierto!!.cambiar { it.copy(subs = emptyList()) }
        m.salirDelEjemplo(); m.verEjemplo()
        assertEquals(cuantas, m.ejemploAbierto!!.datos.subs.size)
    }

    @Test fun conservaElTemaYNoPideAvisos() {
        val m = modelo(); m.cambiar { it.copy(ajustes = Ajustes(tema = Tema.OSCURO)) }; m.verEjemplo()
        val e = m.ejemploAbierto!!
        assertEquals(Tema.OSCURO, e.datos.ajustes.tema)
        assertEquals(Permiso.SI, e.permiso)
        e.nueva(gimnasio); e.escribir(e.formulario!!.copy(importe = "9")); e.guardarFormulario()
        assertFalse(e.pedir)
    }

    @Test fun suPatrimonioNoPideLlaveNiPreguntaPrecios() {
        val m = modelo(); m.verEjemplo(); val e = m.ejemploAbierto!!
        e.pestana = Pestana.PATRIMONIO; e.abrirBoveda()
        assertFalse(e.privado); assertFalse(e.tapada)
        val antes = e.patrimonio!!.mercado
        assertNotNull(antes.cotizaciones.values.firstOrNull())
        e.patrimonio!!.actualizar()
        assertEquals(antes, e.patrimonio!!.mercado)
        assertFalse(e.patrimonio!!.sinPrecios); assertFalse(e.patrimonio!!.actualizando)
    }
}

/** Varias de golpe, desde el buscador. */
class VariasModeloTest {
    private val aparato = AparatoReal(CifradorDePrueba())
    private val m = Modelo(aparato, CoroutineScope(Dispatchers.Unconfined))
    private val uno = Inicio("Música", Categoria.MUSICA, Aspecto(dibujo = "music"))
    private val dos = Inicio("Gimnasio", Categoria.DEPORTE, Aspecto(dibujo = "dumbbell"))

    @Test fun seGuardanTodasALaVez() {
        m.abrir(Abierta.Buscar); m.marcar(uno); m.marcar(dos); m.seguirConLasMarcadas()
        assertEquals(Abierta.Varias, m.abierta)
        m.varias.forEachIndexed { i, r -> m.escribirRapida(i, r.copy(importe = "1$i")) }
        m.guardarVarias()
        assertEquals(listOf("Música", "Gimnasio"), m.datos.subs.map { it.nombre })
        assertEquals(2, m.datos.subs.map { it.id }.distinct().size)
        assertTrue(m.cerrando); assertTrue(m.pedir)
    }

    @Test fun siFaltaUnImporteNoSeGuardaNinguna() {
        m.abrir(Abierta.Buscar); m.marcar(uno); m.marcar(dos); m.seguirConLasMarcadas()
        m.escribirRapida(0, m.varias[0].copy(importe = "5"))
        m.guardarVarias()
        assertTrue(m.datos.subs.isEmpty()); assertEquals(1, m.intentosVarias); assertFalse(m.cerrando)
    }

    @Test fun marcarOtraVezLaQuitaYAbrirElBuscadorEmpiezaDeCero() {
        m.abrir(Abierta.Buscar); m.elegirVarias(true); m.marcar(uno); m.marcar(uno)
        assertEquals(emptyList<Inicio>(), m.marcadas)
        m.marcar(dos); m.abrir(Abierta.Buscar)
        assertNull(m.marcadas)
    }

    @Test fun quitarLaUltimaCierra() {
        m.abrir(Abierta.Buscar); m.marcar(uno); m.seguirConLasMarcadas()
        m.quitarRapida(0)
        assertTrue(m.cerrando)
    }
}
