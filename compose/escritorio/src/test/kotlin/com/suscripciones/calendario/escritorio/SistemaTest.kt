package com.suscripciones.calendario.escritorio

import com.suscripciones.calendario.cobros.Respuesta
import java.nio.file.Paths
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SistemaTest {
    @get:Rule val temporal = TemporaryFolder()

    @Test fun laRespuestaDeWindowsHello() {
        assertEquals(Respuesta.SI, leerHello("Verified"))
        assertEquals(Respuesta.SI, leerHello("aviso cualquiera\r\nVerified\r\n"))
        for (sin in listOf("DeviceNotPresent", "NotConfiguredForUser", "DisabledByPolicy")) assertEquals(Respuesta.SIN_LLAVE, leerHello("SinLlave:$sin"))
        for (no in listOf("Canceled", "RetriesExhausted", "DeviceBusy", "SinLlave:DeviceBusy", "", "error: algo")) assertEquals(no, Respuesta.NO, leerHello(no))
    }
    @Test fun laSegundaVezAvisaALaPrimeraYNoSeAbre() {
        val carpeta = temporal.root.toPath(); val llamada = CountDownLatch(1)
        val primera = UnaSola.tomar(carpeta) { llamada.countDown() }!!
        assertNull(UnaSola.tomar(carpeta) { })
        assertTrue(llamada.await(5, TimeUnit.SECONDS))
        primera.close()
        UnaSola.tomar(carpeta) { }!!.close()
    }
    @Test fun laCarpetaDeDatosNoEsLaDeInstalacion() {
        // Caudal se instala en %LOCALAPPDATA%\Caudal: desinstalar no debe llevarse los datos
        // se comparan rutas y no texto: Windows las escribe con la otra barra
        assertEquals(Paths.get("C:\\Users\\A\\AppData\\Roaming", "Caudal"), carpetaDeDatos(mapOf("APPDATA" to "C:\\Users\\A\\AppData\\Roaming"), "/casa"))
        assertEquals(Paths.get("/casa", ".caudal"), carpetaDeDatos(emptyMap(), "/casa"))
    }
    @Test fun arrancarConWindows() {
        val registro = mutableMapOf<String, String>()
        val a = Arranque("C:\\x\\Caudal.exe", { registro[it] }, { c, v -> if (v == null) registro.remove(c) else registro[c] = v })
        assertFalse(a.puesto)
        a.puesto = true
        assertEquals("\"C:\\x\\Caudal.exe\" --oculto", registro["Caudal"]); assertTrue(a.puesto)
        a.puesto = false
        assertTrue(registro.isEmpty())
    }
}
