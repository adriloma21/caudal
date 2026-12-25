package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.runtime.Composable
import com.suscripciones.calendario.patrimonio.Contrasena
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
        HojaPatrimonio.Inflacion -> ContraLaInflacion(m)
    }
}
fun tituloDe(h: HojaPatrimonio, m: Mesa): String = when (h) {
    is HojaPatrimonio.Inversion -> m.patrimonio.activos.find { it.id == h.id }?.nombre.orEmpty()
    HojaPatrimonio.Buscar -> "Nueva inversión"
    is HojaPatrimonio.Apuntar -> h.titulo
    is HojaPatrimonio.Precio -> "Poner precio"
    HojaPatrimonio.Ventas -> "Ventas por año"
    HojaPatrimonio.Traspaso -> "¿A qué fondo llegó?"
    HojaPatrimonio.Bancos -> "Elige tu banco"
    is HojaPatrimonio.Saldo -> if (h.id == null) "Dinero en un banco" else "Tu saldo"
    HojaPatrimonio.Contrasena -> "Contraseña de la copia"
    HojaPatrimonio.Versiones -> "Versiones anteriores"
    HojaPatrimonio.Inflacion -> "Comparar con la inflación"
}
