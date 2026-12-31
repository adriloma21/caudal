package com.suscripciones.calendario

import java.io.File
import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.security.MessageDigest
import java.time.LocalDate
import java.util.zip.ZipInputStream

class ExcelTest {
    private val completo = recurso("completo.json"); private val hoy = completo["today"].dia()!!
    private val grupos = completo["groups"].lista()!!.map { leerJson<List<Suscripcion>>(it.objeto()!!["subs"])!! }
    private val casos = analizar(File("src/test/resources/excel.json").readText()).lista()!!

    /** Letra por letra lo mismo que escribe la app web, leído del propio archivo. */
    @Test fun mismoArchivo() = casos.forEachIndexed { n, e ->
        val o = e.objeto()!!; val subs = o["group"].entero()?.let { grupos[it.toInt()] } ?: leerJson<List<Suscripcion>>(o["subs"])!!
        val dentro = LinkedHashMap<String, String>()
        ZipInputStream(libroDe(subs, hoy).inputStream()).use { z -> generateSequence { z.nextEntry }.forEach { dentro[it.name] = MessageDigest.getInstance("SHA-256").digest(z.readBytes()).joinToString("") { b -> "%02x".format(b) } } }
        assertEquals("caso $n", o["files"].objeto()!!.mapValues { it.value.texto() }, dentro)
    }
    @Test fun fechas() = assertEquals(listOf(61L, 46379L), listOf(LocalDate.of(1900, 3, 1), LocalDate.of(2026, 12, 23)).map(::numeroDeDia))
}
