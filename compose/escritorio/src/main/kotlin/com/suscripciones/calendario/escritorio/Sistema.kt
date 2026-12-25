package com.suscripciones.calendario.escritorio

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg.HKEY_CURRENT_USER
import java.io.IOException
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

val enWindows = System.getProperty("os.name").startsWith("Windows")

/** En %APPDATA%, y no junto al programa: desinstalar o actualizar no se lleva los datos. */
fun carpetaDeDatos(entorno: Map<String, String> = System.getenv(), casa: String = System.getProperty("user.home")): Path =
    entorno["APPDATA"]?.let { Paths.get(it, "Caudal") } ?: Paths.get(casa, ".caudal")

/** Como la respuesta de la huella en el móvil (`cobros.Respuesta`). */
enum class Hello { SI, NO, SIN_LLAVE }

fun leerHello(salida: String): Hello = when (salida.trim().lines().last().trim()) {
    "Verified" -> Hello.SI
    // este ordenador no tiene PIN ni huella con que preguntar
    "SinLlave:DeviceNotPresent", "SinLlave:NotConfiguredForUser", "SinLlave:DisabledByPolicy" -> Hello.SIN_LLAVE
    else -> Hello.NO
}

// Java no llega a Windows Hello, y PowerShell sí. El título va por una variable de entorno, no dentro del guion.
private val GUION = """
${'$'}ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Runtime.WindowsRuntime
${'$'}comoTarea = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { ${'$'}_.Name -eq 'AsTask' -and ${'$'}_.GetParameters().Count -eq 1 -and ${'$'}_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
function Esperar(${'$'}op, ${'$'}tipo) { ${'$'}t = ${'$'}comoTarea.MakeGenericMethod(${'$'}tipo).Invoke(${'$'}null, @(${'$'}op)); ${'$'}t.Wait() | Out-Null; ${'$'}t.Result }
[Windows.Security.Credentials.UI.UserConsentVerifier,Windows.Security.Credentials.UI,ContentType=WindowsRuntime] | Out-Null
${'$'}hay = Esperar ([Windows.Security.Credentials.UI.UserConsentVerifier]::CheckAvailabilityAsync()) ([Windows.Security.Credentials.UI.UserConsentVerifierAvailability])
if (${'$'}hay -ne 'Available') { Write-Output "SinLlave:${'$'}hay"; exit }
Write-Output (Esperar ([Windows.Security.Credentials.UI.UserConsentVerifier]::RequestVerificationAsync(${'$'}env:CAUDAL_TITULO)) ([Windows.Security.Credentials.UI.UserConsentVerificationResult]))
""".trim()

/** La ventana de Windows Hello: huella, cara o PIN. Espera a la persona: fuera de la pantalla. */
fun preguntarHello(titulo: String): Hello = try {
    val orden = Base64.getEncoder().encodeToString(GUION.toByteArray(Charsets.UTF_16LE))
    val powershell = Paths.get(System.getenv("SystemRoot") ?: "C:\\Windows", "System32", "WindowsPowerShell", "v1.0", "powershell.exe")
    val p = ProcessBuilder(powershell.toString(), "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-EncodedCommand", orden)
        .redirectError(ProcessBuilder.Redirect.DISCARD).apply { environment()["CAUDAL_TITULO"] = titulo }.start()
    if (p.waitFor(3, TimeUnit.MINUTES)) leerHello(p.inputStream.bufferedReader().readText()) else { p.destroy(); Hello.NO }
} catch (_: IOException) { Hello.NO }

/** Solo una Caudal abierta: dos guardarían una encima de otra. La segunda pide a la primera que salga a la vista. */
object UnaSola {
    fun tomar(carpeta: Path, alLlamar: () -> Unit): AutoCloseable? {
        Files.createDirectories(carpeta)
        val puerto = carpeta.resolve("abierta.puerto")
        val archivo = RandomAccessFile(carpeta.resolve("abierta.bloqueo").toFile(), "rw")
        val cerrojo: FileLock? = try { archivo.channel.tryLock() } catch (_: OverlappingFileLockException) { null }
        if (cerrojo == null) {
            archivo.close()
            try { Socket(InetAddress.getByName("127.0.0.1"), Files.readString(puerto).toInt()).close() } catch (_: Exception) { }
            return null
        }
        val escucha = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        Files.writeString(puerto, "${escucha.localPort}")
        thread(isDaemon = true) { while (!escucha.isClosed) try { escucha.accept().close(); alLlamar() } catch (_: IOException) { } }
        return AutoCloseable { escucha.close(); cerrojo.release(); archivo.close() }
    }
}

private const val CLAVE_ARRANQUE = "Software\\Microsoft\\Windows\\CurrentVersion\\Run"

/** Que Caudal se abra, sin ventana, al entrar en Windows: es lo que permite avisar de los cobros con la app cerrada. */
class Arranque(
    private val programa: String,
    private val leer: (String) -> String? = { n -> if (Advapi32Util.registryValueExists(HKEY_CURRENT_USER, CLAVE_ARRANQUE, n)) Advapi32Util.registryGetStringValue(HKEY_CURRENT_USER, CLAVE_ARRANQUE, n) else null },
    private val escribir: (String, String?) -> Unit = { n, v ->
        if (v != null) Advapi32Util.registrySetStringValue(HKEY_CURRENT_USER, CLAVE_ARRANQUE, n, v)
        else if (Advapi32Util.registryValueExists(HKEY_CURRENT_USER, CLAVE_ARRANQUE, n)) Advapi32Util.registryDeleteValue(HKEY_CURRENT_USER, CLAVE_ARRANQUE, n)
    },
) {
    var puesto: Boolean
        get() = leer(NOMBRE) != null
        set(si) = escribir(NOMBRE, if (si) "\"$programa\" --oculto" else null)
    private companion object { const val NOMBRE = "Caudal" }
}
