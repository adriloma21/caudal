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
fun tituloDe(h: HojaPatrimonio, m: Mesa): String = when (h) {
    is HojaPatrimonio.Inversion -> m.patrimonio.activos.find { it.id == h.id }?.nombre.orEmpty()
    HojaPatrimonio.Buscar -> "Nueva inversión"
    is HojaPatrimonio.Apuntar -> tituloDelFormulario(h.titulo, m.formulario)
    is HojaPatrimonio.Precio -> "Poner precio"
    HojaPatrimonio.Ventas -> "Ventas por año"
    HojaPatrimonio.Traspaso -> "¿A qué fondo llegó?"
    HojaPatrimonio.Bancos -> "Elige tu banco"
    is HojaPatrimonio.Saldo -> if (h.id == null) "Dinero en un banco" else "Tu saldo"
    HojaPatrimonio.Contrasena -> "Contraseña de la copia"
    HojaPatrimonio.Versiones -> "Versiones anteriores"
    is HojaPatrimonio.Dividendo -> "Dividendo"
    is HojaPatrimonio.Mudanza -> "Mover de sitio"
    is HojaPatrimonio.Plan -> "Aportación cada mes"
    HojaPatrimonio.Objetivo -> "Reparto que quieres"
    HojaPatrimonio.Meta -> "Tu meta"
    HojaPatrimonio.Comparar -> "Comparar con el mundo"
    HojaPatrimonio.Proyeccion -> "Cómo puede crecer"
    is HojaPatrimonio.Simular -> "Si vendes hoy"
    HojaPatrimonio.Inflacion -> "Comparar con la inflación"
}

/** Al cambiar el tipo dentro del formulario, el título le sigue; al corregir se queda como estaba. */
internal fun tituloDelFormulario(alAbrir: String, f: FormularioInversion?): String = if (f == null || f.corrige != null) alAbrir else when (f.tipo) {
    Movimiento.COMPRA -> if (f.activo == null) "Nueva compra" else "Comprar más"
    Movimiento.VENTA -> "Vender"
    Movimiento.ENTRADA, Movimiento.SALIDA -> "Nuevo traspaso"
    Movimiento.REGALO -> "Nuevo regalo"
}
