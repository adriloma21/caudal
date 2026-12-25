package com.suscripciones.calendario.cobros

/** Lo que sale al mantener pulsado el icono. Los nombres son fijos: en ese menú no se enseña ningún dato. */
enum class Acceso(val id: String, val corto: String, val largo: String) {
    SUSCRIPCION("suscripcion", "Suscripción", "Añadir suscripción"),
    COMPRA("compra", "Compra", "Apuntar una compra"),
    PATRIMONIO("patrimonio", "Patrimonio", "Patrimonio");

    val accion get() = "acceso:$id"
}

fun accesoDe(accion: String?): Acceso? = Acceso.entries.find { it.accion == accion }
