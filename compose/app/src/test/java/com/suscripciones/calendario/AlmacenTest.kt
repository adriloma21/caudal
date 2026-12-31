package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class AlmacenTest {
    private val gimnasio = """{"id":"a","name":"Gimnasio","category":"sport","look":{"color":"#111111"},"remind":1,"terms":[{"from":"2026-10-05","anchor":"2026-10-05","every":"month","cents":3000}],"gaps":[],"marks":{"2026-12-05":"failed"}}"""

    @Test fun vacio() { val l = Almacen(CajaFalsa()).leer(); assertFalse(l.danados); assertEquals(Datos(), l.datos) }
    @Test fun loQueGuardabaLaAppWeb() {
        val l = Almacen(CajaFalsa("data" to """{"subs":[$gimnasio],"theme":"dark","time":"21:30","budget":5000,"lock":true}""")).leer()
        assertFalse(l.danados); assertEquals(listOf(Tema.OSCURO, LocalTime.of(21, 30), 5000L, true, 1), listOf(l.datos.ajustes.tema, l.datos.ajustes.hora, l.datos.ajustes.tope, l.datos.ajustes.bloqueo, l.datos.subs.size))
        assertEquals(mapOf(LocalDate.parse("2026-12-05") to Estado.FALLIDO), l.datos.subs[0].marcas)
        val m = CajaFalsa(); Almacen(m).guardar(l.datos); assertEquals(l.datos, Almacen(m).leer().datos)
    }
    @Test fun versionesAntiguasSinHoraNiTope() { val l = Almacen(CajaFalsa("data" to """{"subs":[$gimnasio],"theme":"auto"}""")).leer(); assertFalse(l.danados); assertEquals(Datos(l.datos.subs), l.datos) }
    @Test fun loQueNoSeEntiendeSeApartaEntero() {
        for (malo in listOf("""{"subs":[$gimnasio,{"id":1}]}""", "no es json", """{"subs":3}""", """{"subs":[${gimnasio.replace("month", "siglo")}]}""", """{"subs":[${gimnasio.replace("sport", "otra")}]}""")) {
            val m = CajaFalsa("data" to malo); val l = Almacen(m).leer(7); assertTrue(malo, l.danados); assertEquals(malo, m.cosas["data-damaged-7"])
            val n = m.cosas.size; assertEquals(l.datos, Almacen(m).mirar()); assertEquals(n, m.cosas.size)
        }
    }
    @Test fun unAjusteRaroNoSeLlevaLosDemas() {
        val raros = """"theme":"otro","time":"25:00","budget":5000,"lock":true"""; val queda = Ajustes(tope = 5000, bloqueo = true)
        assertEquals(queda, Almacen(CajaFalsa("data" to """{"subs":[],$raros}""")).leer().datos.ajustes)
        assertEquals(queda, Almacen(CajaFalsa("backup" to """{"email":"x@example.com","settings":{$raros}}""")).enlace!!.ajustes)
        assertEquals(queda, leerContenido("""{"format":2,"stamp":"s","savedAt":"2026-12-24T10:00:00.000Z","subs":[],"settings":{$raros}}""")!!.ajustes)
    }
    @Test fun mirarSinEstrenar() = assertNull(Almacen(CajaFalsa()).mirar())
    @Test fun cambiosYEnlace() {
        val m = CajaFalsa("backup" to """{"email":"ana@ejemplo.es","stamp":null,"base":null,"savedAt":null}""", "rates" to "roto"); val a = Almacen(m)
        assertEquals(Enlace("ana@ejemplo.es", null, null, null), a.enlace); assertNull(a.cambios)
        val e = Enlace("ana@ejemplo.es", "s", "[]", "d"); a.enlace = e; assertEquals(e, a.enlace); a.enlace = null; assertNull(a.enlace)
    }

    private val subs = leerSubs("[$gimnasio]")!!
    @Test fun decideComoAntes() {
        val otra = subs.map { it.copy(nombre = "Otro") }; val otra2 = subs.map { it.copy(nombre = "Más") }
        fun d(remota: List<Suscripcion>?, local: List<Suscripcion>?, base: List<Suscripcion>?) = decidir(remota, local, base, { it.isEmpty() }, { x, y -> x == y })
        assertEquals(Manda.AQUI, d(null, subs, subs)); assertEquals(Manda.AQUI, d(subs, subs, null)); assertEquals(Manda.AQUI, d(subs, null, otra))
        assertEquals(Manda.DRIVE, d(subs, emptyList(), null)); assertEquals(Manda.AQUI, d(emptyList(), subs, null)); assertEquals(Manda.NADIE, d(otra, subs, null))
        assertEquals(Manda.AQUI, d(subs, otra, subs)); assertEquals(Manda.DRIVE, d(otra, subs, subs)); assertEquals(Manda.NADIE, d(otra, otra2, subs))
    }
    @Test fun unaCopiaRaraNoSeToca() {
        for (t in listOf("", "{}", """{"format":3,"stamp":"s","savedAt":"2026-12-24T10:00:00.000Z","subs":[]}""", """{"format":1,"stamp":"s","savedAt":"2026-12-24T10:00:00.000Z","subs":[{}]}""", """{"format":1,"stamp":"s","savedAt":"2026-12-24T10:00:00.000Z"}""")) assertNull(t, leerContenido(t))
    }
    @Test fun diferencias() { val b = subs[0].copy(id = "b"); val d = comparar(subs + b, listOf(subs[0].copy(nombre = "x"), b.copy(id = "c"))); assertEquals(listOf("c", "b", "a"), listOf(d.vuelven[0].id, d.seVan[0].id, d.cambian[0].id)) }
    @Test fun laPuerta() {
        assertEquals(Puerta.Abierta, entrar(salir(Puerta.Abierta, 1000), 60_999)); assertEquals(Puerta.Cerrada, entrar(Puerta.Fuera(1000), 61_000)); assertEquals(Puerta.Cerrada, entrar(Puerta.Fuera(1000), 999)); assertEquals(Puerta.Cerrada, salir(Puerta.Cerrada, 5))
        assertEquals(listOf(true, false, true), Respuesta.entries.map(::abre))
    }
}
