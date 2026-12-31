package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Ajustes
import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Datos
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.datos.analizar
import com.suscripciones.calendario.datos.objetoDe
import com.suscripciones.calendario.datos.leerJson
import com.suscripciones.calendario.patrimonio.Cifrador
import java.time.LocalDate
import java.time.LocalTime
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test

private class CajaDeRepaso : Caja {
    val cosas = LinkedHashMap<String, String>()
    override fun leer(clave: String) = cosas[clave]
    override fun escribir(clave: String, valor: String?): Boolean { if (valor == null) cosas.remove(clave) else cosas[clave] = valor; return true }
}

private class AparatoDeRepaso : Aparato {
    override val caja = CajaDeRepaso()
    override val prueba = false
    override val version = "0"
    override fun cifrador(nombre: String): Cifrador = CifradorDePrueba()
    override fun enDisco(hacer: () -> Unit) = hacer()
    override val disco: CoroutineContext = Dispatchers.Unconfined
    override fun enPantalla(hacer: () -> Unit) = hacer()
    override val red: CoroutineContext = Dispatchers.Unconfined
    override fun reloj() = 0L
    override fun ponerFuera(): String? = null
    override fun quitarAviso(id: Int) {}
    override fun permisoDrive(correo: String): suspend (caducado: String?) -> String = { "" }
    override fun drive(permiso: suspend (caducado: String?) -> String): Drive = throw IllegalStateException("sin Drive")
    override fun alVolverLaRed(hacer: () -> Unit) {}
    override fun notas() = "[]"
    override fun cerrar() {}
}

/** El repaso de cada pocos meses: a cuáles se pregunta, cuándo toca y cuánto se ahorra. */
class RepasoTest {
    private fun dia(mes: Int, d: Int, ano: Int = 2026) = LocalDate.of(ano, mes, d)
    private val hoy = dia(12, 20)
    private val diez = LocalTime.of(10, 0)
    private fun sub(id: String, centimos: Long, cada: String = "month", tipo: Tipo = Tipo.RENUEVA, repaso: Repaso? = null, pausas: List<Pausa> = emptyList()) =
        Suscripcion(id, id, Aspecto(), listOf(Tramo(dia(1, 1), dia(1, 1), Periodo.de(cada), centimos, tipo)), pausas = pausas, repaso = repaso)
    private fun parada(desde: LocalDate, tipo: Situacion) = listOf(Pausa(desde, null, tipo))

    // a cuáles se pregunta

    @Test fun seRepasanLasActivasDeLaMasCaraALaMasBarata() {
        val subs = listOf(
            sub("barata", 100), sub("anual", 6000, "year"), sub("cara", 2000), sub("unico", 9000, "3y", Tipo.UNICO),
            sub("pausa", 900, pausas = parada(dia(6, 1), Situacion.PAUSADA)), sub("baja", 900, pausas = parada(dia(6, 1), Situacion.CANCELADA)),
        )
        assertEquals(listOf("cara", "anual", "barata"), repasables(subs).map { it.id })
    }

    @Test fun loContestadoHaceMenosDeUnMesNoSeVuelveAPreguntar() {
        val subs = listOf(sub("reciente", 100, repaso = Repaso(dia(12, 1), true)), sub("vieja", 100, repaso = Repaso(dia(9, 1), false)), sub("nunca", 100))
        assertEquals(listOf("vieja", "nunca"), porRepasar(subs, hoy).map { it.id })
    }

    // cuándo toca

    @Test fun tocaUnosMesesDespuesDeEmpezarAContar() {
        val subs = listOf(sub("a", 100))
        assertEquals(dia(12, 5), tocaRepaso(subs, 3, dia(9, 5), null))
        assertEquals(dia(3, 5, 2027), tocaRepaso(subs, 6, dia(9, 5), null))
    }

    @Test fun apagadoSinEmpezarOSinNadaQuePreguntarNoTocaNunca() {
        assertNull(tocaRepaso(listOf(sub("a", 100)), 0, dia(1, 1), null))
        assertNull(tocaRepaso(listOf(sub("a", 100)), 3, null, null))
        assertNull(tocaRepaso(listOf(sub("a", 100, pausas = parada(dia(6, 1), Situacion.CANCELADA))), 3, dia(1, 1), null))
    }

    @Test fun ahoraNoLoAplazaUnMes() {
        val subs = listOf(sub("a", 100))
        assertEquals(dia(1, 20, 2027), tocaRepaso(subs, 3, dia(9, 5), dia(12, 20)))
        assertEquals("aplazar hace mucho ya no cuenta", dia(12, 5), tocaRepaso(subs, 3, dia(9, 5), dia(3, 1)))
    }

    @Test fun siEnOtroMovilYaSeContestoTodoSeCuentaDesdeEntonces() {
        val subs = listOf(sub("a", 100, repaso = Repaso(dia(11, 1), true)), sub("b", 100, repaso = Repaso(dia(11, 8), true)))
        assertEquals(dia(2, 1, 2027), tocaRepaso(subs, 3, dia(9, 5), null))
    }

    // el aviso del móvil

    @Test fun elAvisoEsElDiaQueTocaASuHora() {
        assertEquals(dia(12, 25).atTime(diez), proximoAvisoDeRepaso(dia(12, 25), 3, diez, hoy, null, emptyList()))
        assertEquals("atrasado: hoy", hoy.atTime(diez), proximoAvisoDeRepaso(dia(11, 1), 3, diez, hoy, null, emptyList()))
    }

    @Test fun dadoUnaVezNoInsisteHastaPasadosOtrosTantosMeses() {
        assertEquals(dia(3, 20, 2027).atTime(diez), proximoAvisoDeRepaso(dia(12, 20), 3, diez, hoy, hoy, emptyList()))
        assertEquals("aplazado después de avisar: el día nuevo", dia(1, 22, 2027).atTime(diez), proximoAvisoDeRepaso(dia(1, 22, 2027), 3, diez, hoy, hoy, emptyList()))
    }

    @Test fun noCaeJuntoAlDeLosSaldos() {
        fun cuando(vararg saldos: LocalDate) = proximoAvisoDeRepaso(dia(12, 25), 3, diez, hoy, null, saldos.toList()).toLocalDate()
        assertEquals("el mismo día", dia(12, 28), cuando(dia(12, 25)))
        assertEquals("dos días antes", dia(12, 26), cuando(dia(12, 23)))
        assertEquals("dos días después", dia(12, 30), cuando(dia(12, 27)))
        assertEquals("con sitio de sobra", dia(12, 25), cuando(dia(12, 28), dia(11, 25)))
        assertEquals("y al apartarse tampoco cae junto al otro", dia(12, 31), cuando(dia(12, 25), dia(12, 28)))
    }

    // el ahorro

    @Test fun sumaAlAnoLasDadasDeBaja() {
        val subs = listOf(
            sub("sigue", 100), sub("mes", 1000, pausas = parada(dia(6, 1), Situacion.CANCELADA)), sub("ano", 6000, "year", pausas = parada(dia(6, 1), Situacion.CANCELADA)),
            sub("pausa", 900, pausas = parada(dia(6, 1), Situacion.PAUSADA)), sub("unico", 9000, "3y", Tipo.UNICO, pausas = parada(dia(6, 1), Situacion.CANCELADA)),
        )
        val a = bajas(subs)
        assertEquals(listOf("mes", "ano"), a.subs.map { it.first.id })
        assertEquals(18_000L, a.total)
    }

    @Test fun lasQueNoSeUsanYSiguenCobrandoVanAparte() {
        val subs = listOf(sub("si", 100, repaso = Repaso(hoy, true)), sub("no", 500, repaso = Repaso(hoy, false)), sub("baja", 500, repaso = Repaso(hoy, false), pausas = parada(hoy, Situacion.CANCELADA)))
        assertEquals(listOf("no"), porDarDeBaja(subs).subs.map { it.first.id })
        assertEquals(6_000L, porDarDeBaja(subs).total)
    }

    @Test fun alReactivarlaSeOlvidaQueNoSeUsaba() {
        val parado = sub("a", 100, repaso = Repaso(dia(12, 1), false), pausas = parada(dia(12, 1), Situacion.CANCELADA))
        assertNull(situar(parado, Situacion.ACTIVA, hoy).repaso)
        val usada = parado.copy(repaso = Repaso(dia(12, 1), true))
        assertEquals(usada.repaso, situar(usada, Situacion.ACTIVA, hoy).repaso)
    }

    // lo guardado

    @Test fun laRespuestaSeGuardaConLaSuscripcion() {
        for (s in listOf(sub("a", 100, repaso = Repaso(dia(12, 1), false)), sub("b", 100, repaso = Repaso(dia(12, 1), true)), sub("c", 100)))
            assertEquals(s, leerJson<Suscripcion>(objetoDe(s)))
        assertNull("lo de antes se abre igual", leerJson<Suscripcion>(objetoDe(sub("c", 100)))!!.repaso)
        val mala = objetoDe(sub("a", 100)).toString().dropLast(1) + ""","review":{"day":"ayer","used":true}}"""
        assertNull(leerJson<Suscripcion>(analizar(mala)!!))
    }

    @Test fun losAjustesDelRepasoSeGuardan() {
        assertEquals(3, Ajustes().repasoCada)
        val caja = CajaDeRepaso()
        val d = Datos(ajustes = Ajustes(repasoCada = 6), repasoDesde = dia(12, 1), repasoAplazado = dia(12, 5))
        Almacen(caja).guardar(d)
        assertEquals(d, Almacen(caja).leer().datos)
        caja.cosas["data"] = """{"subs":[]}"""
        assertEquals(Datos(), Almacen(caja).leer().datos)
        Almacen(caja).guardar(Datos(ajustes = Ajustes(repasoCada = 0)))
        assertEquals(0, Almacen(caja).leer().datos.ajustes.repasoCada)
    }

    // el modelo

    private fun modelo(vararg subs: Suscripcion, datos: Datos = Datos()): Modelo {
        val aparato = AparatoDeRepaso()
        Almacen(aparato.caja).guardar(datos.copy(subs = subs.toList()))
        return Modelo(aparato, CoroutineScope(Dispatchers.Unconfined))
    }

    @Test fun empiezaAContarAlAbrirLaAppConAlgoQuePreguntar() {
        val m = modelo(sub("a", 100)); m.alVolver(com.suscripciones.calendario.fuera.Permiso.SI)
        assertEquals(LocalDate.now(), m.datos.repasoDesde)
        assertFalse(m.tocaRepaso)
        val vacio = modelo(); vacio.alVolver(com.suscripciones.calendario.fuera.Permiso.SI)
        assertNull(vacio.datos.repasoDesde)
    }

    @Test fun contestarApuntaYSoloLaBajaConfirmadaLaDaDeBaja() {
        val m = modelo(sub("si", 100), sub("no", 100), sub("fuera", 100), datos = Datos(repasoDesde = LocalDate.now().minusMonths(4)))
        assertTrue(m.tocaRepaso)
        m.repasar("si", usa = true); m.repasar("no", usa = false); m.repasar("fuera", usa = false, baja = true)
        val s = m.datos.subs.associateBy { it.id }
        assertEquals(Repaso(m.hoy, true), s.getValue("si").repaso)
        assertEquals("sin confirmar, sigue activa", Situacion.ACTIVA, s.getValue("no").situacion)
        assertEquals(Situacion.CANCELADA, s.getValue("fuera").situacion)
        m.acabarRepaso()
        assertEquals(m.hoy, m.datos.repasoDesde)
        assertFalse(m.tocaRepaso)
    }

    @Test fun ahoraNoQuitaLaTarjeta() {
        val m = modelo(sub("a", 100), datos = Datos(repasoDesde = LocalDate.now().minusMonths(4)))
        m.aplazarRepaso()
        assertFalse(m.tocaRepaso)
        assertEquals(m.hoy, m.datos.repasoAplazado)
    }

    @Test fun elAvisoTocadoAbreElRepasoEnCuotas() {
        val m = modelo(sub("a", 100))
        m.verRepaso()
        assertEquals(Pestana.LISTA, m.pestana)
        assertEquals(Abierta.Repaso, m.abierta)
    }
}
