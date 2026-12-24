package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** El gimnasio se cobra cada día 5 y avisa 3 días antes, a las 10:00. */
class AvisosTest {
    private val subs = leerSubs(analizar("""[{"id":"a","name":"Gimnasio","category":"sport","look":{"color":"#111111"},"remind":3,"terms":[{"from":"2026-10-05","anchor":"2026-10-05","every":"month","cents":3000}],"gaps":[],"marks":{}}]"""))!!
    private fun t(s: String) = LocalDateTime.parse(s)
    private fun titulos(visto: String, ahora: String) = avisosPorDar(subs, t(visto), t(ahora)).map { it.titulo }

    @Test fun aSuHora() { assertEquals(listOf("En 3 días se cobra Gimnasio"), titulos("2026-12-01T18:00", "2026-12-02T10:00")); assertEquals(emptyList<String>(), titulos("2026-12-01T18:00", "2026-12-02T09:59")) }
    @Test fun noSeRepite() = assertEquals(emptyList<String>(), titulos("2026-12-02T10:00", "2026-12-02T10:01"))
    @Test fun tardeDiceLoQueFalta() {
        assertEquals(listOf("Mañana se cobra Gimnasio"), titulos("2026-12-01T18:00", "2026-12-04T08:00"))
        assertEquals(listOf("Hoy se cobra Gimnasio"), titulos("2026-12-01T18:00", "2026-12-05T23:00"))
    }
    @Test fun loYaCobradoNoAvisa() = assertEquals(emptyList<String>(), titulos("2026-12-01T18:00", "2026-12-06T08:00"))
    @Test fun trasMesesApagadoSoloLoQueViene() = assertEquals(listOf(LocalDate.parse("2027-03-05")), avisosPorDar(subs, t("2026-10-20T09:00"), t("2027-03-03T09:00")).map { it.dia })
    @Test fun elMismoNumeroTardeOATiempo() = assertEquals(planearAvisos(subs, LocalDate.parse("2026-12-02"), t("2026-12-02T09:00"))[0].id, avisosPorDar(subs, t("2026-12-01T18:00"), t("2026-12-04T08:00"))[0].id)
}
