package com.suscripciones.calendario.sitio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.patrimonio.Plazo
import java.time.LocalDate
import java.time.YearMonth

enum class Orden { NOMBRE, PROXIMO, CATEGORIA, IMPORTE }

/** Lo recién pagado, para poder deshacerlo. */
class Hecho(val texto: String, val deshacer: () -> Unit)

/** Por dónde se va dentro de la web y que no hace falta guardar. */
class Vista(hoy: LocalDate) {
    var mes by mutableStateOf(YearMonth.from(hoy))
    var categoria by mutableStateOf<Categoria?>(null)
    var orden by mutableStateOf(Orden.PROXIMO)
    var alReves by mutableStateOf(false)
    var filtro by mutableStateOf("")
    var hecho by mutableStateOf<Hecho?>(null)
    var relevada by mutableStateOf(false)
    var apartado by mutableStateOf(Apartado.RESUMEN)
    var soloInversiones by mutableStateOf(false)
    var plazo by mutableStateOf(Plazo.ANO)
    var vendidas by mutableStateOf(false)
    var exportando by mutableStateOf(false)
    fun ordenar(por: Orden) { if (orden == por) alReves = !alReves else { orden = por; alReves = por == Orden.IMPORTE } }
}
