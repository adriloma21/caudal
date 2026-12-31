package com.suscripciones.calendario.comun

import com.suscripciones.calendario.pantallas.patrimonio.Banco
import com.suscripciones.calendario.pantallas.patrimonio.colorNumero
import com.suscripciones.calendario.pantallas.patrimonio.logoDe
import com.suscripciones.calendario.pantallas.patrimonio.selloDe
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Hallazgo

/** Lo que va en el cuadrito con el que empieza una fila. */
sealed interface Emblema {
    /** Lo que se puede hacer, o algo sin marca: un dibujo de `ICONOS`. */
    data class Accion(val icono: String) : Emblema
    /** Una marca. Sin `trazo` va su `sigla`, y sin `color`, el del texto. `ocupa`: cuánto llena de su hueco. */
    data class Logo(val sigla: String, val color: Long? = null, val trazo: String? = null, val ocupa: Float = 1f, val blanca: Boolean = false) : Emblema
}

fun emblemaDe(a: Activo): Emblema.Logo = logoDe(a).let { Emblema.Logo(selloDe(a.sigla, a.nombre), colorNumero(a), it?.trazo, it?.ocupa ?: 1f) }
fun emblemaDe(h: Hallazgo): Emblema.Logo = logoDe(h).let { Emblema.Logo(selloDe(h.sigla, h.nombre), colorNumero(h), it?.trazo, it?.ocupa ?: 1f) }
// el león de ING es blanco sobre naranja: con tinta negra no parecería el suyo
internal fun emblemaDe(b: Banco?, nombre: String): Emblema.Logo =
    if (b == null) Emblema.Logo(selloDe(null, nombre)) else Emblema.Logo(b.iniciales, b.color, b.trazo, b.ocupa, blanca = b == Banco.ING)

/** Lo que se escribe en la casilla que va al lado de algo. */
enum class TipoCasilla(val maximo: Int) { IMPORTE(16), PORCENTAJE(3), NUMERO(2) }
/** El teclado que saca un campo. */
enum class Teclado { FRASE, DECIMAL, CORREO, ENLACE }
/** Algo que se puede pulsar, para las piezas que reciben varios. */
class Pulsador(val texto: String, val icono: String? = null, val fuerte: Boolean = false, val puede: Boolean = true, val alTocar: () -> Unit)
/** Cuánto se tiene que ver una barra entre las demás. */
enum class Realce { NORMAL, FLOJO, FUERTE }
