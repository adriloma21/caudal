package com.suscripciones.calendario.ui

import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Inicio
import java.text.Normalizer

/** Todo lo que sale en el buscador. */
val SERVICIOS: List<Inicio> = COMUNES + MARCAS.map { (clave, m) -> Inicio(m.nombre, m.categoria, Aspecto(clave, color = "#%06x".format(m.fondo and 0xFFFFFF))) }

private val TILDES = Regex("[\u0300-\u036f]")
/** Sin tildes ni mayúsculas: «movil» encuentra «Móvil». */
internal fun simple(texto: String) = Normalizer.normalize(texto, Normalizer.Form.NFD).replace(TILDES, "").lowercase().trim()
fun buscarServicios(texto: String): List<Inicio> = simple(texto).let { t -> SERVICIOS.filter { t in simple(it.nombre) } }
