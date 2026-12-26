package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Contenido
import com.suscripciones.calendario.pantallas.PARADAS
import com.suscripciones.calendario.pantallas.patrimonio.comparar
import com.suscripciones.calendario.pantallas.patrimonio.contenidoDe
import com.suscripciones.calendario.pantallas.patrimonio.escalaDe
import com.suscripciones.calendario.pantallas.patrimonio.repartoCon
import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class PatrimonioDeudasTest {
    private val hoy = LocalDate.parse("2026-12-26")
    private fun cuenta(saldo: Long, dia: LocalDate, vararg antes: Saldo) = Cuenta("b", null, "Banco", saldo, dia, antes = antes.toList())
    private fun deuda(pendiente: Long, dia: LocalDate, vararg antes: Saldo, id: String = "d") = Deuda(id, TipoDeuda.HIPOTECA, null, pendiente, dia, antes.toList())
    private fun total(p: Patrimonio, plazo: Plazo = Plazo.TODO) = totalEnElTiempo(p, Mercado(), null, hoy, plazo)
    private fun resumen(p: Patrimonio) = resumenDe(p, Mercado(), null, hoy)
    private fun List<DiaTotal>.el(dia: LocalDate) = single { it.dia == dia }
    private val conBanco = Patrimonio(cuentas = listOf(cuenta(9_000_00, hoy, Saldo(hoy.minusMonths(6), 7_000_00))))

    @Test fun elResultadoEsLoQueSeTieneMenosLoQueSeDebe() {
        val p = conBanco.copy(deudas = listOf(deuda(2_000_00, hoy), deuda(500_00, hoy, id = "e")))
        assertEquals(2_500_00L, p.debe)
        assertEquals(9_000_00L, tieneDe(resumen(p), p)); assertEquals(6_500_00L, netoDe(resumen(p), p))
        // sin deudas, lo de siempre
        assertEquals(tieneDe(resumen(conBanco), conBanco), netoDe(resumen(conBanco), conBanco))
    }

    @Test fun unaDeudaMayorQueLoQueSeTieneDaUnResultadoNegativo() {
        val p = conBanco.copy(deudas = listOf(deuda(100_000_00, hoy)))
        assertEquals(-91_000_00L, netoDe(resumen(p), p))
    }

    @Test fun apuntarUnaDeudaAntiguaNoBajaLaGraficaEnElPasado() {
        val p = conBanco.copy(deudas = listOf(deuda(2_000_00, hoy)))
        // de antes de hoy no se sabe cuánto se debía: no se pinta, en vez de fingir que no se debía nada
        assertEquals(hoy, completoDesde(p.cuentas, p.deudas))
        assertTrue(total(p).isEmpty())
    }

    @Test fun laGraficaRestaLoQueSeDebiaCadaDia() {
        val apuntada = hoy.minusDays(60); val pagado = hoy.minusDays(20)
        val p = conBanco.copy(deudas = listOf(deuda(1_500_00, pagado, Saldo(apuntada, 2_000_00))))
        val d = total(p)
        assertEquals(apuntada, d.first().dia)
        assertEquals(2_000_00L, d.first().deudas); assertEquals(5_000_00L, d.first().total)
        assertEquals(1_500_00L, d.el(pagado).deudas)
        assertTrue(d.filter { it.dia < pagado }.all { it.deudas == 2_000_00L })
        assertEquals(netoDe(resumen(p), p), d.last().total)
    }

    @Test fun conDeudasYSinBancosTambienHayGrafica() {
        val p = Patrimonio(deudas = listOf(deuda(800_00, hoy, Saldo(hoy.minusDays(30), 1_000_00))))
        val d = total(p)
        assertEquals(hoy.minusDays(30), d.first().dia); assertEquals(-1_000_00L, d.first().total); assertEquals(-800_00L, d.last().total)
    }

    @Test fun laEscalaDejaDentroLosTotalesPorDebajoDeCero() {
        for (valores in listOf(listOf(-90_000_00L, -89_000_00L), listOf(-500_00L, 500_00L), listOf(-700_00L, -700_00L), listOf(-700_00L, 0L))) {
            val e = escalaDe(valores.mapIndexed { i, v -> Dia(hoy.minusDays((1 - i).toLong()), v, v) })
            for (v in valores) assertTrue("$v en $valores", e.y(v) > 0f && e.y(v) < 1f)
        }
    }

    @Test fun alPonerAlDiaUnaDeudaSeRecuerdaLoQueSeDebia() {
        val vieja = conDeuda(null, "d", TipoDeuda.PRESTAMO, "Coche", 5_000_00, hoy.minusMonths(1))
        assertEquals(emptyList<Saldo>(), vieja.antes)
        val nueva = conDeuda(vieja, "d", TipoDeuda.PRESTAMO, "Coche", 4_800_00, hoy)
        assertEquals(listOf(Saldo(hoy.minusMonths(1), 5_000_00)), nueva.antes); assertEquals(4_800_00L, nueva.pendiente)
        // dos veces el mismo día: no se guarda lo de en medio
        assertEquals(nueva.antes, conDeuda(nueva, "d", TipoDeuda.PRESTAMO, "Coche", 4_700_00, hoy).antes)
    }

    @Test fun unaDeudaNoCambiaLasCuentasDeLasInversiones() {
        val base = patrimonioDeEjemplo(hoy)
        val con = base.copy(deudas = listOf(deuda(50_000_00, hoy, Saldo(hoy.minusYears(2), 60_000_00))))
        assertEquals(resumen(base).valor, resumen(con).valor); assertEquals(resumen(base).puesto, resumen(con).puesto)
        assertEquals(resumen(base).ganancia, resumen(con).ganancia); assertEquals(resumen(base).alAno, resumen(con).alAno)
        assertEquals(ritmoDeAhorro(base, hoy), ritmoDeAhorro(con, hoy))
        assertEquals(aporteDe(base, hoy), aporteDe(con, hoy))
        assertEquals(repartoCon(resumen(base).reparto, base.enBancos), repartoCon(resumen(con).reparto, con.enBancos))
        assertEquals(hojasDelPatrimonio(base).map { it.filas }, hojasDelPatrimonio(con).map { it.filas })
    }

    @Test fun conSoloUnaDeudaElPatrimonioNoEstaVacio() {
        assertFalse(Patrimonio(deudas = listOf(deuda(1_00, hoy))).vacio)
    }

    @Test fun seGuardanYSeLeen() {
        val p = conBanco.copy(deudas = listOf(
            deuda(2_000_00, hoy, Saldo(hoy.minusDays(30), 2_100_00)),
            Deuda("e", TipoDeuda.OTRA, "A mi hermano", 0, hoy),
        ))
        val texto = escribirPatrimonio(p)
        assertEquals(p, leerPatrimonio(texto))
        // una versión anterior las perdería al guardar: mejor que no lo lea
        assertTrue(texto, texto.startsWith("{\"format\":6"))
    }

    @Test fun sinDeudasSeGuardaComoAntes() {
        val texto = escribirPatrimonio(conBanco)
        assertFalse(texto, "debts" in texto); assertTrue(texto, texto.startsWith("{\"format\":5"))
        assertEquals(emptyList<Deuda>(), leerPatrimonio(texto)!!.deudas)
    }

    @Test fun unaDeudaMalEscritaNoSeLeeAMedias() {
        val bien = escribirPatrimonio(Patrimonio(deudas = listOf(deuda(2_000_00, hoy))))
        assertEquals(null, leerPatrimonio(bien.replace("mortgage", "otra-cosa")))
        assertEquals(null, leerPatrimonio(bien.replace("200000", "-1")))
    }

    @Test fun vanEnLaCopia() {
        val p = conBanco.copy(deudas = listOf(deuda(2_000_00, hoy)))
        val c = Contenido("s", "2026-12-26T10:00:00Z", null, p)
        assertEquals(p, leerContenido(escribirContenido(c))!!.patrimonio)
    }

    @Test fun laCopiaDiceQueDeudasTraeYCualesCambian() {
        val p = conBanco.copy(deudas = listOf(deuda(2_000_00, hoy)))
        assertEquals("0 inversiones y 1 cuenta", contenidoDe(conBanco))
        assertEquals("0 inversiones, 1 cuenta y 1 deuda", contenidoDe(p))
        assertEquals("0 inversiones y 2 deudas", contenidoDe(Patrimonio(deudas = listOf(deuda(1_00, hoy), deuda(1_00, hoy, id = "e")))))
        assertEquals(listOf("d"), comparar(conBanco, p).vuelven.map { it.id })
        assertEquals(listOf("d"), comparar(p, conBanco).seVan.map { it.id })
        assertEquals(listOf("d"), comparar(p, p.copy(deudas = listOf(deuda(1_900_00, hoy)))).cambian.map { it.id })
    }

    @Test fun elEjemploEnsenaUnaDeudaSinAcortarLaGrafica() {
        val p = patrimonioParaVer(hoy)
        assertTrue(p.deudas.isNotEmpty())
        assertEquals(completoDesde(p.cuentas), completoDesde(p.cuentas, p.deudas))
        assertTrue(netoDe(resumenDe(p, mercadoParaVer(hoy), null, hoy), p) > 0)
    }

    @Test fun elTourEnsenaLasDeudas() {
        assertTrue(PARADAS.any { "deudas" in it.senala && it.dentro == 1 })
    }
}
