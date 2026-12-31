package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Ajustes
import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Datos
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.patrimonio.*
import java.time.LocalDate
import java.time.LocalTime
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test

internal class CajaDeSaldos : Caja {
    private val cosas = LinkedHashMap<String, String>()
    override fun leer(clave: String) = cosas[clave]
    override fun escribir(clave: String, valor: String?): Boolean { if (valor == null) cosas.remove(clave) else cosas[clave] = valor; return true }
}

internal class AparatoDeSaldos(override val caja: Caja, private val cifra: Cifrador) : Aparato {
    var puestos = 0
    override val prueba = false
    override val version = "0"
    override fun cifrador(nombre: String) = cifra
    override fun enDisco(hacer: () -> Unit) = hacer()
    override val disco: CoroutineContext = Dispatchers.Unconfined
    override fun enPantalla(hacer: () -> Unit) = hacer()
    override val red: CoroutineContext = Dispatchers.Unconfined
    override fun reloj() = 0L
    override fun ponerFuera(): String? { puestos++; return null }
    override fun quitarAviso(id: Int) {}
    override fun permisoDrive(correo: String): suspend (caducado: String?) -> String = { "" }
    override fun drive(permiso: suspend (caducado: String?) -> String): Drive = throw IllegalStateException("sin Drive")
    override fun alVolverLaRed(hacer: () -> Unit) {}
    override fun notas() = "[]"
    override fun cerrar() {}
}

internal class MovilQueAbre : Movil {
    override fun pedirPermiso() {}
    override fun pintarBarras(arriba: Boolean, abajo: Boolean) {}
    override fun pedirLlave(titulo: String, alResponder: (Respuesta) -> Unit) = alResponder(Respuesta.SI)
    override fun ocultar(si: Boolean) {}
    override fun guardarExcel() {}
    override fun compartirExcel() {}
    override fun guardarCopia() {}
    override fun compartirCopia() {}
    override fun abrirCopia() {}
    override fun pedirGoogle() {}
    override fun irse() {}
}

/** El recordatorio de poner al día lo que hay en los bancos. */
class PatrimonioSaldosTest {
    private fun dia(mes: Int, d: Int, ano: Int = 2026) = LocalDate.of(ano, mes, d)
    private val diez = LocalTime.of(10, 0)
    private fun cuenta(id: String, dia: LocalDate, saldo: Long = 100_00) = Cuenta(id, "ing", null, saldo, dia)

    // cuándo toca

    @Test fun sinBancosNoTocaNunca() {
        assertNull(tocaSaldos(emptyList(), null))
        assertNull(proximoAvisoDeSaldos(emptyList(), diez, dia(12, 1), null, null))
    }

    @Test fun tocaUnMesDespuesDelSaldoMasViejo() {
        assertEquals(dia(11, 3), tocaSaldos(listOf(cuenta("a", dia(12, 1)), cuenta("b", dia(10, 3))), null))
        assertEquals("en un mes corto, el último día", dia(2, 28), tocaSaldos(listOf(cuenta("a", dia(1, 31))), null))
    }

    @Test fun ahoraNoLoAplazaUnMes() {
        val cuentas = listOf(cuenta("a", dia(9, 1)))
        assertEquals(dia(1, 20, 2027), tocaSaldos(cuentas, dia(12, 20)))
        assertEquals("aplazar hace mucho ya no cuenta", dia(10, 1), tocaSaldos(cuentas, dia(8, 1)))
    }

    @Test fun elAvisoEsElDiaQueTocaASuHora() =
        assertEquals(dia(12, 20).atTime(diez), proximoAvisoDeSaldos(listOf(cuenta("a", dia(11, 20))), diez, dia(12, 1), null, null))

    @Test fun siYaTocabaEsHoy() =
        assertEquals(dia(12, 1).atTime(diez), proximoAvisoDeSaldos(listOf(cuenta("a", dia(3, 1))), diez, dia(12, 1), null, null))

    @Test fun despuesDeAvisarNoSeRepiteHastaElMesSiguiente() {
        val cuentas = listOf(cuenta("a", dia(3, 1)))
        assertEquals(dia(1, 1, 2027).atTime(diez), proximoAvisoDeSaldos(cuentas, diez, dia(12, 1), dia(12, 1), null))
        assertEquals("con el reloj atrasado no se queda para dentro de años", dia(1, 1, 2027).atTime(diez), proximoAvisoDeSaldos(cuentas, diez, dia(12, 1), dia(5, 1, 2030), null))
    }

    // lo que se guarda en ajustes

    @Test fun elAvisoVienePuestoYApagarloSeRecuerda() {
        val caja = CajaDeSaldos()
        assertTrue(Ajustes().avisarSaldos)
        Almacen(caja).guardar(Datos(ajustes = Ajustes(avisarSaldos = false), saldosAplazados = dia(12, 5)))
        val d = Almacen(caja).leer().datos
        assertFalse(d.ajustes.avisarSaldos); assertEquals(dia(12, 5), d.saldosAplazados)
    }

    // en la app

    private val caja = CajaDeSaldos(); private val cifrador = CifradorDePrueba()
    private val aparato = AparatoDeSaldos(caja, cifrador)
    private fun abrirLaApp(): Modelo = Modelo(aparato, CoroutineScope(Dispatchers.Unconfined)).also { it.abrirBoveda() }
    private fun con(vararg cuentas: Cuenta): Modelo = abrirLaApp().also { m -> m.patrimonio!!.guardar { it.copy(cuentas = cuentas.toList()) } }
    private val hoy = LocalDate.now()

    @Test fun conSaldosRecientesNoMolesta() = assertFalse(con(cuenta("a", hoy.minusDays(10))).patrimonio!!.tocanSaldos)
    @Test fun sinBancosNoMolesta() = assertFalse(abrirLaApp().patrimonio!!.tocanSaldos)

    @Test fun ponerTodosSeguidos() {
        val m = con(cuenta("a", hoy.minusMonths(2), 100_00), cuenta("b", hoy.minusMonths(3), 200_00), cuenta("c", hoy.minusMonths(2), 300_00))
        val p = m.patrimonio!!
        assertTrue(p.tocanSaldos)
        p.ponerSaldos(mapOf("a" to 150_00L, "b" to 200_00L))
        val (a, b, c) = p.patrimonio.cuentas
        assertEquals(listOf(150_00L, hoy), listOf(a.saldo, a.dia))
        assertEquals("el que sigue igual queda al día", hoy, b.dia)
        assertEquals("el de antes se guarda", listOf(Saldo(hoy.minusMonths(2), 100_00)), a.antes)
        assertEquals("el que no se toca se queda como estaba", cuenta("c", hoy.minusMonths(2), 300_00), c)
        assertTrue(p.tocanSaldos)
        m.cerrada() // la hoja ha terminado de bajar
        p.ponerSaldos(mapOf("c" to 300_00L))
        assertFalse(p.tocanSaldos)
    }

    @Test fun ahoraNoEscondeElAviso() {
        val m = con(cuenta("a", hoy.minusMonths(2)))
        m.patrimonio!!.aplazarSaldos()
        assertFalse(m.patrimonio!!.tocanSaldos)
        assertEquals(hoy, m.datos.saldosAplazados)
        assertFalse("y al volver a abrir sigue escondido", abrirLaApp().patrimonio!!.tocanSaldos)
    }

    @Test fun apagadoNoSale() {
        val m = con(cuenta("a", hoy.minusMonths(2)))
        m.cambiar { it.copy(ajustes = Ajustes(avisarSaldos = false)) }
        assertFalse(m.patrimonio!!.tocanSaldos)
    }

    @Test fun alCambiarLosBancosSeVuelveAProgramarElAviso() {
        val m = abrirLaApp(); val antes = aparato.puestos
        m.patrimonio!!.guardar { it.copy(cuentas = listOf(cuenta("a", hoy))) }
        assertTrue(aparato.puestos > antes)
    }

    @Test fun tocarElAvisoLlevaALosSaldosDespuesDeLaHuella() {
        con(cuenta("a", hoy.minusMonths(2)))
        val m = Modelo(aparato, CoroutineScope(Dispatchers.Unconfined))
        m.verSaldos()
        assertEquals(Pestana.PATRIMONIO, m.pestana)
        assertNull("con la puerta cerrada no se abre nada", m.abierta)
        m.desbloquear(MovilQueAbre())
        assertEquals(Abierta.DePatrimonio(HojaPatrimonio.Saldos), m.abierta)
    }

    @Test fun unaDeudaSeApuntaSeCorrigeYSeQuita() {
        val m = abrirLaApp(); val p = m.patrimonio!!
        p.ponerDeuda(null, TipoDeuda.PRESTAMO, "  Coche ", 5_000_00)
        val d = p.patrimonio.deudas.single()
        assertEquals(listOf("Coche", 5_000_00L, hoy), listOf(d.nombre, d.pendiente, d.dia))
        assertEquals("se guarda", listOf(d), abrirLaApp().patrimonio!!.patrimonio.deudas)
        m.cerrada() // la hoja ha terminado de bajar
        p.ponerDeuda(d.id, TipoDeuda.PRESTAMO, " ", 4_000_00)
        assertEquals(listOf(null, 4_000_00L), p.patrimonio.deudas.single().let { listOf(it.nombre, it.pendiente) })
        m.cerrada()
        p.borrar(p.patrimonio.deudas.single())
        assertTrue(p.patrimonio.deudas.isEmpty())
    }

    @Test fun tocarElAvisoSinBancosSoloVaAPatrimonio() {
        val m = Modelo(aparato, CoroutineScope(Dispatchers.Unconfined))
        m.verSaldos(); m.desbloquear(MovilQueAbre())
        assertEquals(Pestana.PATRIMONIO, m.pestana); assertNull(m.abierta)
    }
}
