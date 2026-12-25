package com.suscripciones.calendario.escritorio

import com.suscripciones.calendario.cobros.Aviso
import com.suscripciones.calendario.cobros.avisosPorDar
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.Caja
import java.time.LocalDateTime

/**
 * Los avisos de cobro. En el móvil hay una alarma; aquí Caudal sigue junto al reloj y mira cada poco, que así no se descuadra
 * al suspender el ordenador. Se llama desde el disco.
 */
class Avisos(private val caja: Caja, private val mostrar: (Aviso) -> Unit, private val ahora: () -> LocalDateTime = LocalDateTime::now) {
    fun poner() {
        val datos = Almacen(caja).mirar() ?: return
        val ya = ahora()
        // si se atrasa el reloj, lo visto no puede quedar en el futuro
        val visto = caja.leer(VISTO)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }?.coerceAtMost(ya) ?: ya
        for (a in avisosPorDar(datos.subs, visto, ya, datos.hora)) mostrar(a)
        caja.escribir(VISTO, ya.toString())
    }
    private companion object { const val VISTO = "avisos-visto" }
}
