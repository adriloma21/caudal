package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.objetoDe
import com.suscripciones.calendario.datos.leerJson
import java.time.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lo compartido: a quién le toca cuánto, quién ha pagado y el mensaje para pedírselo. */
class GenteTest {
    private val hoy = LocalDate.of(2026, 9, 28)
    private fun dia(mes: Int, d: Int = 28) = LocalDate.of(2026, mes, d)
    private fun sub(reparto: Reparto? = Reparto(1499, 3), centimos: Long = 500, vararg gente: Persona) = Suscripcion(
        "n", "Netflix", Aspecto(dibujo = "tv"), listOf(Tramo(dia(1), dia(1), Periodo.de("month"), centimos, reparto = reparto)), gente = gente.toList(),
    )
    private val ana = Persona("Ana", dia(7))

    @Test fun aCadaUnoLeTocaSuParte() {
        assertEquals(500, cuotaDe(sub().tramo, 2))
        // sin nombres para todos, a cada uno lo suyo igualmente
        assertEquals(500, cuotaDe(sub().tramo, 1))
        // si hay más apuntados que huecos, se reparte lo que no pagas tú
        assertEquals(300, cuotaDe(sub(Reparto(1200, 2), 600).tramo, 2))
        // con «otra parte», lo que no pagas tú, entre los apuntados
        assertEquals(500, cuotaDe(sub(Reparto(1500), 500).tramo, 2))
        assertEquals(1000, cuotaDe(sub(Reparto(1500), 500).tramo, 1))
        assertEquals(0, cuotaDe(sub(Reparto(1500), 500).tramo, 0))
        assertEquals(0, cuotaDe(sub(null).tramo, 2))
    }

    @Test fun debeLoCobradoDesdeQueSeApunta() {
        val s = sub(gente = arrayOf(ana))
        assertEquals(listOf(Deuda(dia(7), 500), Deuda(dia(8), 500), Deuda(dia(9), 500)), deudasDe(s, ana, hoy))
    }

    @Test fun niLoPagadoNiLoFallidoNiLoPausado() {
        val p = ana.copy(desde = dia(5), pagados = setOf(dia(5)))
        val s = sub(gente = arrayOf(p)).copy(marcas = mapOf(dia(6) to Estado.FALLIDO), pausas = listOf(Pausa(dia(7, 1), dia(9, 1))))
        assertEquals(listOf(Deuda(dia(9), 500)), deudasDe(s, p, hoy))
    }

    @Test fun loPagadoPorAdelantadoTambienSeLePide() {
        val p = ana.copy(desde = dia(9))
        val s = sub(gente = arrayOf(p)).copy(marcas = mapOf(dia(10) to Estado.PAGADO))
        assertEquals(listOf(Deuda(dia(9), 500), Deuda(dia(10), 500)), deudasDe(s, p, hoy))
    }

    @Test fun cadaCobroConElPrecioQueTenia() {
        val s = sub(gente = arrayOf(ana)).let { it.copy(tramos = it.tramos + it.tramo.copy(desde = dia(9, 1), centimos = 700, reparto = Reparto(2100, 3))) }
        assertEquals(listOf(500L, 500L, 700L), deudasDe(s, ana, hoy).map { it.centimos })
    }

    @Test fun marcarYDeshacer() {
        val s = sub(gente = arrayOf(ana, Persona("Luis", dia(9))))
        val pagado = cobrar(s, 0, listOf(dia(7), dia(8)), true)
        assertEquals(listOf(Deuda(dia(9), 500)), deudasDe(pagado, pagado.gente[0], hoy))
        assertEquals(s.gente[1], pagado.gente[1])
        assertEquals(s, cobrar(pagado, 0, listOf(dia(7), dia(8)), false))
    }

    @Test fun elMensajeDiceCuantoYDeQue() {
        val s = sub(gente = arrayOf(ana))
        assertEquals(
            "Hola, Ana: me debes 5,00\u00a0€ de Netflix, del cobro del 28 de septiembre. ¿Me los pasas cuando puedas? ¡Gracias!\nCuentas llevadas con Caudal.",
            mensajePara(s, "Ana", listOf(Deuda(dia(9), 500)), hoy),
        )
        assertTrue(mensajePara(s, "Ana", listOf(Deuda(dia(8), 500), Deuda(dia(9), 500)), hoy).startsWith("Hola, Ana: me debes 10,00\u00a0€ de Netflix, de los cobros del 28 de agosto y del 28 de septiembre."))
        assertTrue(mensajePara(s, "Ana", (4..9).map { Deuda(dia(it), 500) }, hoy).startsWith("Hola, Ana: me debes 30,00\u00a0€ de Netflix, de 6 cobros desde el 28 de abril."))
    }

    private fun guardado(f: Formulario, subs: List<Suscripcion>) = vistaDe(f, subs, null, null, hoy).borrador!!

    /** 15 € de los que pagas 5: los otros 10 se reparten entre los apuntados. */
    private fun entre(vararg gente: Persona) = sub(Reparto(1500), 500, *gente)
    private fun conCasilla(s: Suscripcion, casilla: Int, nombre: String) = editar(s, guardado(formularioDe(s, false, hoy).conNombre(casilla, nombre), listOf(s)), hoy)
    private fun cuanto(s: Suscripcion, quien: String, dia: LocalDate = hoy) = deudasDe(s, s.gente.first { it.nombre == quien }, dia).map { it.centimos }

    @Test fun apuntarAOtroNoCambiaLoQueDebianLosDeAntes() {
        val s = conCasilla(entre(ana), 1, "Luis")
        assertEquals(listOf(1000L, 1000L, 500L), cuanto(s, "Ana"))
        assertEquals(listOf(500L), cuanto(s, "Luis"))
    }

    @Test fun quitarAAlguienNoCambiaLoQueYaDebianLosDemas() {
        val s = conCasilla(entre(ana, Persona("Luis", dia(7))), 1, "")
        assertEquals(listOf("Ana"), s.gente.map { it.nombre })
        assertEquals(listOf(500L, 500L, 500L), cuanto(s, "Ana"))
        // desde el siguiente cobro, todo lo de los demás es suyo
        assertEquals(listOf(500L, 500L, 500L, 1000L), cuanto(s, "Ana", dia(10)))
        assertEquals(s, leerJson<Suscripcion>(objetoDe(s)))
    }

    @Test fun unNombreApuntadoPorErrorSeQuitaSinDejarRastro() {
        val s = conCasilla(entre(ana, Persona("Luis", dia(9))), 1, "")
        assertEquals(listOf(1000L, 1000L, 1000L), cuanto(s, "Ana"))
    }

    @Test fun quienEntraDondeOtroSaleNoCuentaDoble() {
        val s = conCasilla(conCasilla(entre(ana, Persona("Luis", dia(7))), 1, ""), 1, "Marta")
        assertEquals(listOf(500L, 500L, 500L), cuanto(s, "Ana"))
        assertEquals(listOf(500L), cuanto(s, "Marta"))
    }

    @Test fun ponerNombresNoCambiaElPrecioNiElPasado() {
        val s = sub()
        val f = formularioDe(s, false, hoy).copy(paga = QuienPaga.YO)
        assertEquals(listOf(""), camposDeNombre(f))
        val con = f.conNombre(0, "Ana ").conNombre(1, "Luis")
        // entre 3 son dos además de ti: no se ofrece un tercero
        assertEquals(listOf("Ana ", "Luis"), camposDeNombre(con))
        val nueva = editar(s, guardado(con, listOf(s)), hoy)
        assertEquals(s.tramos, nueva.tramos)
        // se empieza a contar por el último cobro
        assertEquals(listOf(Persona("Ana", dia(9)), Persona("Luis", dia(9))), nueva.gente)
    }

    @Test fun cambiarUnNombreConservaLoQueHabiaPagadoYBorrarloLoQuita() {
        val s = sub(gente = arrayOf(ana.copy(pagados = setOf(dia(7))), Persona("Luis", dia(8))))
        val nueva = editar(s, guardado(formularioDe(s, false, hoy).conNombre(0, "Ana María").conNombre(1, " "), listOf(s)), hoy)
        assertEquals(listOf(Persona("Ana María", dia(7), setOf(dia(7)))), nueva.gente)
    }

    @Test fun alDejarDeCompartirNoSePierdeLoQueTeDeben() {
        val s = sub(gente = arrayOf(ana))
        val f = formularioDe(s, false, hoy).conNombre(1, "Luis").copy(comparte = Comparte.NO)
        assertEquals(emptyList<String>(), camposDeNombre(f))
        val nueva = editar(s, guardado(f, listOf(s)), hoy)
        assertEquals(listOf(ana), nueva.gente)
        // el de hoy ya no se comparte: los cambios valen desde hoy
        assertEquals(listOf(dia(7), dia(8)), deudasDe(nueva, ana, hoy).map { it.dia })
    }

    @Test fun unaNuevaConFechaPasadaCuentaDesdeSuUltimoCobro() {
        val f = formularioNuevo(Inicio("Netflix", Categoria.VIDEO, Aspecto(dibujo = "tv")), hoy)
            .copy(importe = "14,99", comparte = Comparte.ENTRE3, paga = QuienPaga.YO, dia = dia(7, 3)).conNombre(0, "Ana")
        assertEquals(listOf(Persona("Ana", dia(9, 3))), crear("x", guardado(f, emptyList())).gente)
        // y con el primer cobro por llegar, desde hoy
        assertEquals(listOf(Persona("Ana", hoy)), crear("x", guardado(f.copy(dia = dia(10, 3)), emptyList())).gente)
    }

    @Test fun conOtraParteSePuedenApuntarHastaDiez() {
        var f = formularioDe(sub(Reparto(1500), 500), false, hoy).copy(paga = QuienPaga.YO)
        for (i in 0 until 12) if (i < camposDeNombre(f).size) f = f.conNombre(i, "P$i")
        assertEquals(MAXIMO_GENTE, camposDeNombre(f).size)
    }

    @Test fun sinDecirQuienLaPagaNoSePidenNombres() {
        val f = formularioDe(sub(), false, hoy)
        assertNull(f.paga)
        assertEquals(emptyList<String>(), camposDeNombre(f))
        assertNull(editar(sub(), guardado(f, listOf(sub())), hoy).laPago)
        // con nombres ya apuntados se entiende que la pagas tú
        assertEquals(QuienPaga.YO, formularioDe(sub(gente = arrayOf(ana)), false, hoy).paga)
        assertTrue(sub(gente = arrayOf(ana)).pagoYo)
        assertTrue(!sub().pagoYo)
    }

    @Test fun siLaPagaOtraPersonaNoHayNombresNiDeudas() {
        val s = sub(gente = arrayOf(ana))
        val f = formularioDe(s, false, hoy).copy(paga = QuienPaga.OTRO)
        assertEquals(emptyList<String>(), camposDeNombre(f))
        val nueva = editar(s, guardado(f, listOf(s)), hoy)
        assertEquals(false, nueva.laPago)
        assertEquals(emptyList<Persona>(), nueva.gente)
        assertEquals(s.tramos, nueva.tramos)
        assertTrue(!nueva.pagoYo)
    }

    @Test fun alDejarDeCompartirSeOlvidaQuienLaPaga() {
        val s = sub().copy(laPago = false)
        assertNull(editar(s, guardado(formularioDe(s, false, hoy).copy(comparte = Comparte.NO), listOf(s)), hoy).laPago)
    }

    @Test fun quienPagaSeGuardaYSeLee() {
        for (p in listOf(true, false)) assertEquals(p, leerJson<Suscripcion>(objetoDe(sub().copy(laPago = p)))!!.laPago)
        assertTrue("mine" !in objetoDe(sub()))
        assertNull(leerJson<Suscripcion>(JsonObject(objetoDe(sub()) + ("mine" to JsonPrimitive("yes")))))
    }

    @Test fun seGuardaYSeLeeIgual() {
        val s = sub(gente = arrayOf(ana.copy(pagados = setOf(dia(8), dia(7))), Persona("Luis", dia(9))))
        assertEquals(s, leerJson<Suscripcion>(objetoDe(s)))
        // quien no apunta a nadie guarda lo mismo que antes
        assertTrue("friends" !in objetoDe(sub()))
        assertEquals(emptyList<Persona>(), leerJson<Suscripcion>(objetoDe(sub()))!!.gente)
        assertNull(leerJson<Suscripcion>(JsonObject(objetoDe(s) + ("friends" to JsonPrimitive("Ana")))))
    }
}
