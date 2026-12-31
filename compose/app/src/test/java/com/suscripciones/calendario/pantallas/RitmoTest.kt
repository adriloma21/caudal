package com.suscripciones.calendario.pantallas

import com.suscripciones.calendario.*
import com.suscripciones.calendario.ui.ritmo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RitmoTest {
    @Test fun nuncaFallaNiRetrocede() {
        for (r in listOf(ritmo(.12f, .8f, .16f, 1f), ritmo(.36f, .1f, .3f, 1f), ritmo(.3f, .15f, .3f, 1f), ritmo(.3f, .1f, .2f, 1f), ritmo(.22f, 1f, .36f, 1f), ritmo(.16f, 1f, .3f, 1f))) {
            var antes = 0f
            for (i in 0..100_000) { val v = r.transform(i / 100_000f); assertTrue(v >= antes - 1e-5f && v in 0f..1.00001f); antes = v }
            assertEquals(1f, r.transform(Math.nextDown(1f)), 1e-4f); assertEquals(1f, r.transform(1f), 0f)
        }
    }
    @Test fun esLaMismaCurvaQueCss() = assertEquals(.8024f, ritmo(.25f, .1f, .25f, 1f).transform(.5f), .001f)
}
