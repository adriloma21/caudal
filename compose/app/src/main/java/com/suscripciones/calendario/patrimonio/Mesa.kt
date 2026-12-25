package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.cobros.Cambios
import java.math.BigDecimal
import java.time.LocalDate

/** Las hojas de Patrimonio. */
sealed interface HojaPatrimonio {
    data class Inversion(val id: String) : HojaPatrimonio
    data object Buscar : HojaPatrimonio
    data class Apuntar(val titulo: String) : HojaPatrimonio
    data class Precio(val id: String) : HojaPatrimonio
    data object Ventas : HojaPatrimonio
    /** Elegir el fondo al que llegó un traspaso. */
    data object Traspaso : HojaPatrimonio
    /** Elegir el banco. */
    data object Bancos : HojaPatrimonio
    /** El saldo en un banco: nuevo si `id` es null. */
    data class Saldo(val banco: String?, val id: String? = null) : HojaPatrimonio
    data object Contrasena : HojaPatrimonio
    data object Versiones : HojaPatrimonio
    /** Cuánto pierde al año el dinero quieto. */
    data object Inflacion : HojaPatrimonio
}

/** Lo que las pantallas de Patrimonio leen y piden. Lo cumple el modelo de la app; todo es estado de Compose. */
interface Mesa {
    val patrimonio: Patrimonio; val mercado: Mercado; val cambios: Cambios?; val hoy: LocalDate
    val actualizando: Boolean
    /** El último intento de poner al día los precios falló. */
    val sinPrecios: Boolean
    /** Los importes se ven como «•••», por si alguien mira. Los porcentajes no se tapan. */
    val tapado: Boolean
    val nube: NubePatrimonio
    /** Correo de la cuenta de Google conectada; null si no hay. */
    val cuenta: String?
    val formulario: FormularioInversion?
    /** Los precios con los que comparar lo que se escribe; null si aún no se saben. */
    val serieDelFormulario: Serie?
    /** null: aún no se ha buscado. */
    val hallazgos: List<Hallazgo>?
    val buscando: Boolean; val sinBusqueda: Boolean
    /** El último dato de inflación que ha dado el INE; null si no se ha podido traer. */
    val ipc: Ipc?

    fun actualizar(); fun tapar(si: Boolean)
    fun abrir(h: HojaPatrimonio); fun cerrar()
    /** Se llama con cada letra; espera sola a que se deje de escribir. */
    fun buscar(texto: String)
    /** Elegir uno de los encontrados, o uno propio con ese nombre, abre el formulario. */
    fun elegir(h: Hallazgo); fun elegirPropio(nombre: String)
    fun apuntarEn(a: Activo, tipo: Movimiento, corrige: Operacion? = null)
    /** Se está buscando el fondo al que llegó un traspaso. */
    val traspasando: Boolean
    /** Apuntar un traspaso que llegó a ese fondo; null: a uno que aún no está, y hay que buscarlo. */
    fun traspasarA(a: Activo?)
    fun escribir(f: FormularioInversion); fun guardarFormulario()
    /** Un traspaso se borra de los dos fondos. false: no se puede, porque se habría vendido más de lo que se tenía. */
    fun borrar(a: Activo, o: Operacion): Boolean
    fun borrar(a: Activo)
    fun ponerPrecio(a: Activo, precio: BigDecimal)
    /** Guarda el saldo con la fecha de hoy. `id`: la cuenta que ya hay, o null si es nueva. */
    fun ponerSaldo(id: String?, banco: String?, nombre: String?, saldo: Long)
    fun borrar(c: Cuenta)
}
