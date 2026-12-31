/* Lo de JUnit que usan los tests del móvil, sobre kotlin.test. Es un paquete para que valga «import org.junit.Assert.*». */
@file:Suppress("PackageName")

package org.junit.Assert

fun assertEquals(esperado: Any?, real: Any?) = kotlin.test.assertEquals<Any?>(esperado, real)
fun assertEquals(aviso: String?, esperado: Any?, real: Any?) = kotlin.test.assertEquals<Any?>(esperado, real, aviso)
fun assertEquals(esperado: Double, real: Double, margen: Double) = kotlin.test.assertEquals(esperado, real, margen)
fun assertEquals(aviso: String?, esperado: Double, real: Double, margen: Double) = kotlin.test.assertEquals(esperado, real, margen, aviso)
fun assertNotEquals(uno: Any?, otro: Any?) = kotlin.test.assertNotEquals<Any?>(uno, otro)
fun assertTrue(si: Boolean) = kotlin.test.assertTrue(si)
fun assertTrue(aviso: String?, si: Boolean) = kotlin.test.assertTrue(si, aviso)
fun assertFalse(si: Boolean) = kotlin.test.assertFalse(si)
fun assertFalse(aviso: String?, si: Boolean) = kotlin.test.assertFalse(si, aviso)
fun assertNull(x: Any?) = kotlin.test.assertNull(x)
fun assertNull(aviso: String?, x: Any?) = kotlin.test.assertNull(x, aviso)
fun assertNotNull(x: Any?) { kotlin.test.assertNotNull(x) }
fun assertNotNull(aviso: String?, x: Any?) { kotlin.test.assertNotNull(x, aviso) }
fun assertSame(uno: Any?, otro: Any?) = kotlin.test.assertSame(uno, otro)
fun assertEquals(esperado: Float, real: Float, margen: Float) = kotlin.test.assertEquals(esperado.toDouble(), real.toDouble(), margen.toDouble())
fun assertEquals(aviso: String?, esperado: Float, real: Float, margen: Float) = kotlin.test.assertEquals(esperado.toDouble(), real.toDouble(), margen.toDouble(), aviso)
fun assertArrayEquals(esperado: ByteArray, real: ByteArray?) = kotlin.test.assertContentEquals(esperado, real)
fun fail(aviso: String): Nothing = kotlin.test.fail(aviso)
fun assertNotSame(aviso: String?, uno: Any?, otro: Any?) = kotlin.test.assertNotSame(uno, otro, aviso)
fun assertNotSame(uno: Any?, otro: Any?) = kotlin.test.assertNotSame(uno, otro)
fun assertEquals(esperado: Long, real: Long) = kotlin.test.assertEquals(esperado, real)
fun assertEquals(aviso: String?, esperado: Long, real: Long) = kotlin.test.assertEquals(esperado, real, aviso)
