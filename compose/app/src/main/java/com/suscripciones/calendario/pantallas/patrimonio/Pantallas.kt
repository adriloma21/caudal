package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.runtime.Composable
import com.suscripciones.calendario.patrimonio.Contrasena
import com.suscripciones.calendario.patrimonio.FormularioInversion
import com.suscripciones.calendario.patrimonio.Movimiento
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa

/** Lo de dentro de cada hoja, salvo Inversion, que va en un Pliego del color de `colorDe`. Buscar se desplaza solo: su Hoja va con `desplaza = false`. */
@Composable
fun ContenidoHoja(h: HojaPatrimonio, m: Mesa) {
    fun activo(id: String) = m.patrimonio.activos.find { it.id == id }
    when (h) {
        is HojaPatrimonio.Inversion -> activo(h.id)?.let { DetalleInversion(it, m) }
        HojaPatrimonio.Buscar -> Buscar(m)
        is HojaPatrimonio.Apuntar -> m.formulario?.let { Apuntar(it, m) }
        is HojaPatrimonio.Precio -> activo(h.id)?.let { PonerPrecio(it, m) }
        HojaPatrimonio.Ventas -> VentasPorAno(m)
        HojaPatrimonio.Traspaso -> ElegirDestino(m)
        HojaPatrimonio.Bancos -> ElegirBanco(m)
        is HojaPatrimonio.Saldo -> PonerSaldo(h, m)
        HojaPatrimonio.Contrasena -> PonerContrasena(m)
        HojaPatrimonio.Versiones -> VersionesPatrimonio(m)
        is HojaPatrimonio.Dividendo -> activo(h.activo)?.let { HojaDividendo(it, h.id, m) }
        is HojaPatrimonio.Mudanza -> activo(h.activo)?.let { HojaMudanza(it, h.id, m) }
        is HojaPatrimonio.Plan -> activo(h.activo)?.let { HojaPlan(it, m) }
        HojaPatrimonio.Objetivo -> HojaObjetivo(m)
        HojaPatrimonio.Meta -> HojaMeta(m)
        HojaPatrimonio.Comparar -> HojaComparar(m)
        HojaPatrimonio.Proyeccion -> HojaProyeccion(m)
        is HojaPatrimonio.Simular -> activo(h.activo)?.let { HojaSimular(it, m) }
        HojaPatrimonio.Inflacion -> ContraLaInflacion(m)
    }
}
