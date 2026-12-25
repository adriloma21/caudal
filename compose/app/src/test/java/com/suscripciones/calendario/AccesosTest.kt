package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Acceso
import com.suscripciones.calendario.cobros.accesoDe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccesosTest {
    @Test fun cadaAccesoSeReconocePorSuAccion() {
        for (a in Acceso.entries) assertEquals(a, accesoDe(a.accion))
        assertEquals(Acceso.entries.size, Acceso.entries.map { it.accion }.distinct().size)
    }
    @Test fun loDemasNoEsUnAcceso() {
        for (accion in listOf(null, "", "android.intent.action.MAIN", "cobro:x|2026-12-25|false", "acceso:otro", "compra")) assertNull(accesoDe(accion))
    }
    @Test fun losNombresDelMenuSonCortosYSinDatos() {
        assertEquals(listOf("Suscripción", "Compra", "Patrimonio"), Acceso.entries.map { it.corto })
        assertEquals(listOf("Añadir suscripción", "Apuntar una compra", "Patrimonio"), Acceso.entries.map { it.largo })
    }
}
