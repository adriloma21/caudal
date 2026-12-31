package com.suscripciones.calendario.comun

import androidx.compose.runtime.Composable
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.ui.Notas

/** Lo que se ve en una de las hojas que el móvil y la web comparten. */
@Composable
fun LoAbierto(que: Abierta.Comun, m: Modelo, movil: Movil) = when (que) {
    is Abierta.Rellenar -> Rellenar(m)
    Abierta.Hoja.BUSCAR -> Buscador(m)
    Abierta.Hoja.VARIAS -> Varias(m)
    Abierta.Hoja.ESTADISTICAS -> LasEstadisticas(m)
    Abierta.Hoja.REPASO -> RepasoDeSubs(m)
    Abierta.Hoja.TOPE -> Topar(m)
    Abierta.Hoja.PAGOS -> Pagos(m)
    Abierta.Hoja.VERSIONES -> Versiones(m)
    Abierta.Hoja.CONTRASENA -> ContrasenaDeCopias(m)
    Abierta.Hoja.GUARDAR_COPIA -> GuardarCopia(m, movil)
    Abierta.Hoja.RESTAURAR -> RestaurarCopia(m)
    Abierta.Hoja.NOTAS -> Notas(m.notas, m.version)
}
