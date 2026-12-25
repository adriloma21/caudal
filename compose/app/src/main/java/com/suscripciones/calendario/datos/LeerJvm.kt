package com.suscripciones.calendario.datos

/** El texto de un archivo, sin cargar más de `tope` bytes. */
fun leerHasta(entrada: java.io.InputStream, tope: Int): String {
    val todo = java.io.ByteArrayOutputStream(); val trozo = ByteArray(65536)
    while (true) {
        val n = entrada.read(trozo); if (n < 0) break
        if (todo.size() + n > tope) throw java.io.IOException("demasiado grande")
        todo.write(trozo, 0, n)
    }
    return todo.toByteArray().decodeToString()
}
