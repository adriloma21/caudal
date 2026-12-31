package com.suscripciones.calendario.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.patrimonio.esCorta
import com.suscripciones.calendario.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Algo que tarda y puede fallar, de uno en uno. */
class Tarea(private val ambito: CoroutineScope) {
    var enMarcha by mutableStateOf(false); private set
    /** Lo que ha salido mal, dicho para la persona. */
    var fallo by mutableStateOf<String?>(null); private set

    /** `f` devuelve lo que ha fallado, o null si ha ido bien. */
    fun hacer(f: suspend () -> String?) {
        if (enMarcha) return
        enMarcha = true; fallo = null
        ambito.launch { fallo = probar(f); enMarcha = false }
    }
    private suspend fun probar(f: suspend () -> String?): String? =
        try { f() } catch (e: CancellationException) { throw e } catch (e: FalloNube) { e.motivo.texto } catch (_: Exception) { Motivo.OTRO.texto }
}
@Composable
fun recordarTarea(): Tarea { val ambito = rememberCoroutineScope(); return remember { Tarea(ambito) } }

/** Una contraseña que se está escribiendo. `nueva`: se escribe dos veces. */
class ClaveEscrita(val nueva: Boolean) {
    val una = Escrito(); val otra = Escrito()
    /** Se ha intentado usar: desde entonces se señala lo que falta. */
    var probada by mutableStateOf(false); private set
    val falta get() = probada && una.texto.isEmpty()
    val distinta get() = probada && nueva && una.texto != otra.texto
    /** null si le falta algo. */
    fun leer(): String? { probada = true; return una.texto.takeUnless { falta || distinta } }
    fun vaciar() { probada = false; una.vaciar(); otra.vaciar() }
}
internal const val CORTA = "Es demasiado corta. Usa al menos 10 caracteres."

/** Una hoja que pide una contraseña y hace algo con ella. `usar` devuelve lo que ha fallado. */
@Composable
internal fun PedirClave(clave: ClaveEscrita, boton: String, tarea: Tarea, usar: suspend (String) -> String?) {
    var ver by remember { mutableStateOf(false) }
    fun mandar() {
        val texto = clave.leer() ?: return
        tarea.hacer { if (clave.nueva && esCorta(texto)) CORTA else usar(texto).also { if (it == null) clave.vaciar() } }
    }
    if (clave.nueva) Ojo("Si la olvidas, nadie puede recuperarla", "Ni Google ni Caudal la saben. Perderías la copia. Guárdala en un gestor de contraseñas o apúntala en un sitio seguro.")
    Formulario(if (tarea.enMarcha) ESPERA else boton, !tarea.enMarcha, ::mandar) {
        Campos {
            Secreto(if (clave.nueva) "Contraseña nueva" else "Contraseña", clave.una, ver, clave.falta, clave.nueva, if (clave.nueva) null else ::mandar)
            if (clave.falta) Fallo("Escribe la contraseña")
            if (clave.nueva) {
                Secreto("Repítela", clave.otra, ver, clave.distinta, true, ::mandar)
                if (clave.distinta) Fallo("No coinciden")
                Pista("Varias palabras que solo tú juntarías valen más que una con símbolos.")
            }
            Enlace(if (ver) "Ocultar lo escrito" else "Ver lo escrito") { ver = !ver }
            Fallo(tarea.fallo)
        }
    }
}
internal const val ESPERA = "Espera…"
