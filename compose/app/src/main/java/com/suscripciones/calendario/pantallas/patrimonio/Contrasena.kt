package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.patrimonio.ConContrasena
import com.suscripciones.calendario.patrimonio.Contrasena
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Enlace
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.estiloDe
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.suscripciones.calendario.ui.APARATO
import com.suscripciones.calendario.ui.OTRO_APARATO
import com.suscripciones.calendario.ui.OTROS_APARATOS

/** Hace algo con la copia y devuelve qué ha fallado, dicho para la persona; null si ha ido bien. */
internal suspend fun probar(ilegible: String = Motivo.ILEGIBLE.texto, f: suspend () -> String?): String? =
    try { f() } catch (e: CancellationException) { throw e } catch (e: FalloNube) { if (e.motivo == Motivo.ILEGIBLE) ilegible else e.motivo.texto } catch (_: Exception) { Motivo.OTRO.texto }

private enum class Paso { MIRANDO, PRIMERA, ABRIR, CAMBIAR }

/** Lo que se explica en cada paso. `olvido`: qué se pierde al borrar la copia que no se puede abrir. */
internal class TextosContrasena(val primera: String, val abrir: String, val cambiar: String, val olvido: String)

@Composable
internal fun PonerContrasena(m: Mesa) {
    if (m.cuenta == null) return Suave("Conecta antes tu cuenta de Google en Ajustes.", tamano = 16.sp)
    PonerContrasena(m.nube, TextosContrasena(
        "Con ella se cifra tu patrimonio antes de subirlo a tu Drive. Te la pedirá al recuperarlo en ${OTRO_APARATO}.",
        "En tu Drive ya hay una copia de tu patrimonio. Escribe la contraseña que le pusiste.",
        "La copia se volverá a cifrar con la nueva. En tus ${OTROS_APARATOS} te la pedirá.",
        "Sin la contraseña nadie puede abrir esa copia. Si la borras, se perderá para siempre con sus versiones anteriores y podrás empezar otra. Lo de este ${APARATO} no se toca.",
    ), m::cerrar)
}

/** Poner la contraseña de una copia por primera vez, abrir la que ya hay o cambiarla. */
@Composable
internal fun PonerContrasena(n: ConContrasena, textos: TextosContrasena, alCerrar: () -> Unit) {
    val ambito = rememberCoroutineScope()
    // con `remember` y no `rememberSaveable`: Android guardaría la contraseña fuera de la app
    val una = remember { TextFieldState() }; val otra = remember { TextFieldState() }; var ver by remember { mutableStateOf(false) }
    var trabajando by remember { mutableStateOf(false) }; var hecho by remember { mutableStateOf(false) }; var probado by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf<String?>(null) }; var olvido by remember { mutableStateOf(false) }
    // al acertar cambia lo que hay puesto, pero esta hoja sigue igual mientras baja
    val ultimo = remember { arrayOf(Paso.MIRANDO) }
    val paso = if (trabajando || hecho) ultimo[0] else (if (n.puesta) Paso.CAMBIAR else when (n.hayEnDrive) { null -> Paso.MIRANDO; true -> Paso.ABRIR; false -> Paso.PRIMERA }).also { ultimo[0] = it }
    LaunchedEffect(n.ocupada) { if (!n.puesta && n.hayEnDrive == null && !n.ocupada && n.problema == null) n.mirar() }
    if (paso == Paso.MIRANDO) {
        val problema = n.problema
        if (problema != null && !n.ocupada) { Fallo(problema.texto); Boton("Reintentar", alTocar = n::mirar) }
        else Suave("Mirando si ya hay una copia en tu Drive…", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 16.sp)
        return
    }
    val nueva = paso != Paso.ABRIR; val distintas = nueva && una.text.toString() != otra.text.toString()
    fun hacer(f: suspend () -> String?) { if (trabajando || hecho) return; trabajando = true; fallo = null; ambito.launch { fallo = probar(f = f); trabajando = false } }
    fun guardar() {
        probado = true; fallo = null
        if (una.text.isEmpty() || distintas) return
        val clave = una.text.toString()
        hacer {
            when (if (paso == Paso.CAMBIAR) n.cambiar(clave) else n.poner(clave)) {
                Contrasena.BIEN -> { hecho = true; una.clearText(); otra.clearText(); alCerrar(); null }
                Contrasena.CORTA -> "Es demasiado corta. Usa al menos 10 caracteres."
                Contrasena.NO_ES -> "Esa contraseña no abre la copia de tu Drive."
            }
        }
    }

    Suave(when (paso) {
        Paso.ABRIR -> textos.abrir
        Paso.CAMBIAR -> textos.cambiar
        else -> textos.primera
    }, tamano = 16.sp)
    if (nueva) Aviso()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Secreto(if (nueva) "Contraseña nueva" else "Contraseña", una, ver, probado && una.text.isEmpty(), if (nueva) null else ::guardar)
        if (probado && una.text.isEmpty()) Fallo("Escribe la contraseña")
        if (nueva) {
            Secreto("Repítela", otra, ver, probado && distintas, ::guardar)
            if (probado && distintas) Fallo("No coinciden")
            Suave("Varias palabras que solo tú juntarías valen más que una con símbolos.", tamano = 14.sp)
        }
        Enlace(if (ver) "Ocultar lo escrito" else "Ver lo escrito") { ver = !ver }
    }
    Fallo(fallo)
    Principal(if (trabajando) "Espera…" else when (paso) { Paso.ABRIR -> "Abrir la copia"; Paso.CAMBIAR -> "Cambiar contraseña"; else -> "Poner contraseña" }, Modifier.fillMaxWidth(), puede = !trabajando, alTocar = ::guardar)
    if (paso == Paso.ABRIR) {
        if (olvido) Confirmar(textos.olvido, "Borrar la copia", puede = !trabajando, alNo = { olvido = false }) {
            hacer { if (n.borrarDeDrive()) { olvido = false; probado = false; una.clearText(); null } else "No se ha podido borrar. Inténtalo de nuevo." }
        } else Enlace("He olvidado la contraseña", puede = !trabajando) { olvido = true }
    }
}

@Composable
private fun Aviso() = LocalPaleta.current.let { color ->
    Row(Modifier.fillMaxWidth().clip(CONTROL).background(lerp(color.tarjeta, color.mal, .1f)).padding(16.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(12.dp)) {
        Icono("llave", color.texto, Modifier.padding(top = 2.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) { Texto("Si la olvidas, nadie puede recuperarla", peso = 700); Texto("Ni Google ni esta app la saben. Perderías la copia. Guárdala en un gestor de contraseñas o apúntala en un sitio seguro.", tamano = 15.sp) }
    }
}

/** Donde se escribe una contraseña: no se ve, no se copia y el teclado no la aprende. */
@Composable
private fun Secreto(nombre: String, estado: TextFieldState, ver: Boolean, mal: Boolean, alAcabar: (() -> Unit)?) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val color = LocalPaleta.current; Suave(nombre, Modifier.clearAndSetSemantics { }, 14.sp)
    BasicSecureTextField(
        estado, Modifier.fillMaxWidth().semantics { contentDescription = nombre }, textStyle = estiloDe(17.sp),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = if (alAcabar == null) ImeAction.Next else ImeAction.Done), onKeyboardAction = { seguir -> if (alAcabar == null) seguir() else alAcabar() },
        cursorBrush = SolidColor(color.texto), textObfuscationMode = if (ver) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        decorator = { interior -> Box(Modifier.clip(CONTROL).background(color.superficie).then(if (mal) Modifier.border(2.dp, color.mal, CONTROL) else Modifier).heightIn(min = 54.dp).padding(16.dp, 14.dp), Alignment.CenterStart) { interior() } },
    )
}
