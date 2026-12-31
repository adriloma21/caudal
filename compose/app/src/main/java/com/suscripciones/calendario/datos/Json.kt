package com.suscripciones.calendario.datos

import com.suscripciones.calendario.cobros.Cambios
import com.suscripciones.calendario.cobros.Periodo
import com.suscripciones.calendario.cobros.Suscripcion
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.encodeToJsonElement
import java.math.BigDecimal
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.Base64

/*
 * Cómo se guarda cada cosa lo dicen los propios tipos (@SerialName). Leer es estricto: ante algo que no se entiende
 * se avisa, nunca se adivina. @Required: va siempre escrito, y sin él no se lee.
 */

/** Las claves que sobran se pasan por alto. */
internal val JSON = Json { ignoreUnknownKeys = true; allowStructuredMapKeys = true }

/** null si no se entiende. */
internal inline fun <T> intentar(leer: () -> T): T? = try { leer() } catch (_: IllegalArgumentException) { null }
internal inline fun <reified T> leerJson(texto: String?): T? = texto?.let { intentar { JSON.decodeFromString<T>(it) } }
internal inline fun <reified T> leerJson(e: JsonElement?): T? = e?.let { intentar { JSON.decodeFromJsonElement<T>(it) } }
internal inline fun <reified T> objetoDe(valor: T): JsonObject = JSON.encodeToJsonElement(valor) as JsonObject

/** Un valor que en JSON es un texto. */
internal abstract class EnTexto<T : Any>(nombre: String, private val leer: (String) -> T?, private val escribir: (T) -> String = { "$it" }) : KSerializer<T> {
    override val descriptor = PrimitiveSerialDescriptor("caudal.$nombre", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: T) = encoder.encodeString(escribir(value))
    override fun deserialize(decoder: Decoder): T = leer(decoder.decodeString()) ?: throw SerializationException(descriptor.serialName)
}
private inline fun <T> deFecha(leer: () -> T): T? = try { leer() } catch (_: DateTimeException) { null }
internal fun leerDia(texto: String): LocalDate? = texto.takeIf { it.length == 10 }?.let { deFecha { LocalDate.parse(it) } }
private val HORA_VALIDA = Regex("([01]\\d|2[0-3]):[0-5]\\d")
/** Sin exponentes y con un largo razonable: «1E+999999999» llenaría la memoria. */
private val DECIMAL = Regex("\\d{1,100}(\\.\\d{1,100})?")

internal object EnDia : EnTexto<LocalDate>("dia", ::leerDia)
internal object EnHora : EnTexto<LocalTime>("hora", { t -> t.takeIf(HORA_VALIDA::matches)?.let(LocalTime::parse) }, { "$it".take(5) })
/** Un instante, que se guarda tal como se leyó. */
internal object EnMomento : EnTexto<String>("momento", { t -> t.takeIf { deFecha { Instant.parse(it) } != null } })
/** Va como texto, porque un número de JSON podría perder cifras. */
internal object EnDecimal : EnTexto<BigDecimal>("decimal", { t -> t.takeIf(DECIMAL::matches)?.let(::BigDecimal) }, { it.toPlainString() })
internal object EnPeriodo : EnTexto<Periodo>("periodo", Periodo::leer, Periodo::texto)
/** Solo se acepta la forma exacta que se escribe: base64 permite varias para los mismos bytes. */
internal object EnBase64 : EnTexto<ByteArray>("bytes", { t -> intentar { Base64.getDecoder().decode(t) }?.takeIf { enBase64(it) == t } }, ::enBase64)
internal fun enBase64(b: ByteArray): String = Base64.getEncoder().encodeToString(b)
/** Un importe en céntimos que no puede ser negativo. */
internal object SinSigno : KSerializer<Long> {
    override val descriptor = PrimitiveSerialDescriptor("caudal.centimos", PrimitiveKind.LONG)
    override fun serialize(encoder: Encoder, value: Long) = encoder.encodeLong(value)
    override fun deserialize(decoder: Decoder): Long = decoder.decodeLong().also { if (it < 0) throw SerializationException(descriptor.serialName) }
}

// Para leer lo que mandan otros, que puede traer cualquier cosa
internal fun analizar(texto: String?): JsonElement? = texto?.let { intentar { JSON.parseToJsonElement(it) } }
internal fun JsonElement?.objeto() = this as? JsonObject
internal fun JsonElement?.lista() = this as? JsonArray
internal fun JsonElement?.texto() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
internal fun JsonElement?.numero() = (this as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull?.takeIf { it.isFinite() }
internal fun JsonElement?.entero() = numero()?.takeIf { it == Math.floor(it) && Math.abs(it) < 9e15 }?.toLong()
internal fun JsonElement?.dia() = texto()?.let(::leerDia)

fun escribirSubs(subs: List<Suscripcion>): String = JSON.encodeToString(subs)
/** Todas o ninguna. */
fun leerSubs(texto: String?): List<Suscripcion>? = leerJson(texto)

private val FECHA = Regex("""time=['"](\d{4}-\d{2}-\d{2})['"]"""); private val CAMBIO = Regex("""currency=['"]([A-Z]{3})['"]\s+rate=['"]([\d.]+)['"]""")
/** Lee la respuesta del BCE (XML) o de Frankfurter (JSON); null si no es lo que se esperaba. */
fun leerRespuesta(texto: String, ahora: Long): Cambios? {
    val o = analizar(texto).objeto()
    val dia = if (o != null) o["date"].dia() else FECHA.find(texto)?.let { leerDia(it.groupValues[1]) }
    val cambios = if (o != null) o["rates"].objeto().orEmpty().takeIf { o["base"].texto() == "EUR" }.orEmpty().mapValues { it.value.numero() }
        else CAMBIO.findAll(texto).associate { it.groupValues[1] to it.groupValues[2].toDoubleOrNull() }
    val porEuro = cambios.mapNotNull { (moneda, cambio) -> cambio?.takeIf { it > 0 }?.let { moneda to it } }.toMap()
    return if (dia == null || "USD" !in porEuro) null else Cambios(dia, ahora, porEuro)
}
