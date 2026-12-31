package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Periodo
import com.suscripciones.calendario.cobros.Repaso
import com.suscripciones.calendario.cobros.Persona
import com.suscripciones.calendario.cobros.cobrosEntre
import com.suscripciones.calendario.cobros.Reparto
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.Tipo
import com.suscripciones.calendario.cobros.Tramo
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Datos
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.patrimonio.Boveda
import com.suscripciones.calendario.patrimonio.Cifrador
import com.suscripciones.calendario.patrimonio.SinCifrar
import com.suscripciones.calendario.datos.Ajustes
import com.suscripciones.calendario.patrimonio.Clave
import com.suscripciones.calendario.patrimonio.mercadoParaVer
import com.suscripciones.calendario.patrimonio.patrimonioParaVer
import java.time.LocalDate
import java.time.YearMonth
import kotlin.coroutines.CoroutineContext

/** Lo que se enseña en «Ver un ejemplo»: inventado y sin marcas. */
fun suscripcionesParaVer(hoy: LocalDate): List<Suscripcion> {
    val inicio = YearMonth.from(hoy).minusMonths(14)
    // no todos los meses tienen 29, 30 o 31: se empieza en el primero que lo tenga, contando hacia atrás
    fun primero(dia: Int) = generateSequence(inicio) { it.minusMonths(1) }.first { dia <= it.lengthOfMonth() }.atDay(dia)
    fun sub(id: String, nombre: String, dibujo: String, color: String, dia: Int, centimos: Long, cada: String = "month", tipo: Tipo = Tipo.RENUEVA,
            desde: LocalDate = primero(dia), categoria: Categoria = Categoria.OTROS, reparto: Reparto? = null, pago: String? = "Visa", repaso: Repaso? = null) =
        Suscripcion(id, nombre, Aspecto(null, dibujo, color), listOf(Tramo(desde, desde, Periodo.de(cada), centimos, tipo, reparto)), categoria = categoria, pago = pago, repaso = repaso, aviso = when (tipo) { Tipo.UNICO -> 7; Tipo.PRUEBA -> 2; Tipo.RENUEVA -> 1 })
    return listOf(
        sub("gimnasio", "Gimnasio", "dumbbell", "#0b7a6f", 1, 2990, categoria = Categoria.DEPORTE),
        sub("internet", "Internet y móvil", "wifi", "#1b64c8", 2, 3900, categoria = Categoria.CASA, pago = "Cuenta nómina", repaso = Repaso(hoy, true)),
        sub("perro", "Seguro del perro", "pet", "#9a4f22", 5, 1450, categoria = Categoria.CASA, pago = "Cuenta nómina"),
        sub("diario", "Periódico", "news", "#3a4a5e", 8, 899, pago = null),
        sub("juegos", "Videojuegos", "game", "#6b3fc0", 12, 6999, "year", categoria = Categoria.JUEGOS),
        sub("nube", "Nube de fotos", "cloud", "#3f56d6", 15, 299, categoria = Categoria.APPS),
        sub("portatil", "Plazos del portátil", "card", "#1f1f27", 18, 4500, pago = "Cuenta nómina", repaso = Repaso(hoy, true)),
        // hay siempre un cobro hoy, para que se vea cómo es
        sub("musica", "Música", "music", "#f59a13", hoy.dayOfMonth, 1099, categoria = Categoria.MUSICA),
        sub("series", "Series y cine", "tv", "#d4213d", 28, 500, categoria = Categoria.VIDEO, reparto = Reparto(1499, 3)).copy(notas = "La pago yo y me devuelven su parte.").let { it.copy(gente = genteDelEjemplo(it, hoy), laPago = true) },
        sub("coche", "Seguro del coche", "car", "#1c7c3c", 30, 32000, "year", categoria = Categoria.CASA, pago = "Cuenta nómina"),
        sub("antivirus", "Antivirus", "shield", "#2d6a4f", 1, 5900, "3y", Tipo.UNICO, hoy.plusDays(18).minusYears(3), categoria = Categoria.APPS),
        sub("idiomas", "Idiomas", "study", "#0d8ac0", 1, 799, tipo = Tipo.PRUEBA, desde = hoy.plusDays(10), categoria = Categoria.APPS),
    )
}

/** Una está al día y el otro debe los dos últimos cobros, para que se vea cómo es. */
private fun genteDelEjemplo(sub: Suscripcion, hoy: LocalDate): List<Persona> {
    val ultimos = cobrosEntre(sub, sub.tramos[0].desde, hoy, hoy).takeLast(2).map { it.dia }
    return listOf(Persona("Ana", ultimos.first(), ultimos.toSet()), Persona("Luis", ultimos.first()))
}

/** Lo guardado del ejemplo: solo mientras está abierto. */
private class CajaEnMemoria : Caja {
    private val cosas = LinkedHashMap<String, String>()
    override fun leer(clave: String) = cosas[clave]
    override fun escribir(clave: String, valor: String?): Boolean { if (valor == null) cosas.remove(clave) else cosas[clave] = valor; return true }
}

/**
 * El aparato del ejemplo: todo en memoria y nada fuera, ni avisos, ni widget, ni Drive.
 * Del de verdad solo usa lo que no guarda ni enseña nada: sus hilos y su reloj.
 */
class AparatoEjemplo(private val real: Aparato, hoy: LocalDate, tema: Tema) : Aparato {
    override val ejemplo = true
    override val prueba = false
    override val version get() = real.version
    private val mercado by lazy { mercadoParaVer(hoy) }
    override val preciosFijos: Set<Clave> get() = mercado.cotizaciones.keys
    override val caja = object : Caja {
        private val cuotas = CajaEnMemoria().also { Almacen(it).guardar(Datos(suscripcionesParaVer(hoy), Ajustes(tema, tope = 20_000))) }
        // son dos años de precios: se inventan al mirar el patrimonio, para que el ejemplo se abra antes
        private val patrimonio by lazy { CajaEnMemoria().also { Boveda(it, SinCifrar).run { guardar(patrimonioParaVer(hoy)); guardarMercado(mercado) } } }
        private fun donde(clave: String) = if (clave.startsWith("wealth")) patrimonio else cuotas
        override fun leer(clave: String) = donde(clave).leer(clave)
        override fun escribir(clave: String, valor: String?) = donde(clave).escribir(clave, valor)
    }
    override fun cifrador(nombre: String): Cifrador = SinCifrar
    override fun enDisco(hacer: () -> Unit) = real.enDisco(hacer)
    override val disco: CoroutineContext get() = real.disco
    override fun enPantalla(hacer: () -> Unit) = real.enPantalla(hacer)
    override val red: CoroutineContext get() = real.red
    override fun reloj() = real.reloj()
    override fun ponerFuera(): String? = null
    override fun quitarAviso(id: Int) {}
    override fun permisoDrive(correo: String): suspend (caducado: String?) -> String = { throw FalloNube(Motivo.SIN_PERMISO) }
    override fun drive(permiso: suspend (caducado: String?) -> String): Drive = throw FalloNube(Motivo.SIN_PERMISO)
    override fun alVolverLaRed(hacer: () -> Unit) {}
    override fun notas() = real.notas()
    override fun cerrar() {}
}
