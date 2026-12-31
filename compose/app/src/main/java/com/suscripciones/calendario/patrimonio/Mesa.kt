package com.suscripciones.calendario.patrimonio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
    /** Apuntar o corregir un dividendo de `activo`. */
    data class Dividendo(val activo: String, val id: String? = null) : HojaPatrimonio
    /** Pasar criptos de `activo` de un sitio a otro. */
    data class Mudanza(val activo: String, val id: String? = null) : HojaPatrimonio
    /** La aportación de cada mes a `activo`. */
    data class Plan(val activo: String) : HojaPatrimonio
    /** Cuánto se quiere que pese cada inversión y dónde meter lo siguiente. */
    data object Objetivo : HojaPatrimonio
    data object Meta : HojaPatrimonio
    /** Lo que habría pasado metiendo lo mismo en un índice. */
    data object Comparar : HojaPatrimonio
    data object Proyeccion : HojaPatrimonio
    /** Cuánto se ganaría y se pagaría vendiendo hoy `activo`. */
    data class Simular(val activo: String) : HojaPatrimonio
    /** Cuánto pierde al año el dinero quieto. */
    data object Inflacion : HojaPatrimonio
    /** Poner al día todos los bancos seguidos. */
    data object Saldos : HojaPatrimonio
    /** Apuntar una deuda, o la que ya hay si viene su `id`. */
    data class Deuda(val id: String? = null) : HojaPatrimonio
}

/** Las partes de la pestaña: así cada una cabe en poco más de una pantalla. */
enum class Apartado(val nombre: String) { RESUMEN("Resumen"), TENGO("Lo que tengo"), ANALIZAR("Analizar") }
/** Por dónde se va en la pestaña. No se guarda. */
class VistaPatrimonio {
    var apartado by mutableStateOf(Apartado.RESUMEN)
    var soloInversiones by mutableStateOf(false)
    var plazo by mutableStateOf(Plazo.ANO)
    var vendidas by mutableStateOf(false)
}

/** Lo que las pantallas de Patrimonio leen y piden. Lo cumple el modelo de la app; todo es estado de Compose. */
interface Mesa {
    val patrimonio: Patrimonio; val mercado: Mercado; val cambios: Cambios?; val hoy: LocalDate
    val vista: VistaPatrimonio
    val actualizando: Boolean
    /** El último intento de poner al día los precios falló. */
    val sinPrecios: Boolean
    /** Los importes se ven como «•••», por si alguien mira. Los porcentajes no se tapan. */
    val tapado: Boolean
    /** Algún saldo lleva un mes sin ponerse al día y no se ha apagado ni aplazado el recordatorio. */
    val tocanSaldos: Boolean
    /** «Ahora no»: se vuelve a recordar dentro de un mes. */
    fun aplazarSaldos()
    /** En Drive hay una copia que este aparato aún no sabe abrir. */
    val copiaPorRecuperar: Boolean
    fun recuperarCopia()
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
    fun ponerSaldo(id: String?, banco: String?, nombre: String?, saldo: Long, tae: BigDecimal? = null)
    /** Guarda con la fecha de hoy el saldo de cada cuenta que venga, por su `id`, y cierra. Las demás se quedan como estaban. */
    fun ponerSaldos(saldos: Map<String, Long>)
    /** Cambia el patrimonio y lo guarda; para lo que no tiene su propia orden. No cierra la hoja. */
    fun guardar(cambio: (Patrimonio) -> Patrimonio)
    fun borrar(c: Cuenta)
    /** Guarda con la fecha de hoy lo que queda por pagar. `id`: la deuda que ya hay, o null si es nueva. */
    fun ponerDeuda(id: String?, tipo: TipoDeuda, nombre: String?, pendiente: Long)
    fun borrar(d: Deuda)
}
