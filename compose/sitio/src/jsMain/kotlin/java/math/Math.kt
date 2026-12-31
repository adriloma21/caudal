package java.math

/*
 * Los decimales exactos de Java, para el navegador: un entero tan grande como haga falta (el BigInt de JavaScript)
 * y cuántas de sus cifras van detrás de la coma. Las reglas son las de java.math.BigDecimal.
 */

private fun grande(t: String): JsAny = js("BigInt(t)")
private fun suma(a: JsAny, b: JsAny): JsAny = js("a + b")
private fun resta(a: JsAny, b: JsAny): JsAny = js("a - b")
private fun por(a: JsAny, b: JsAny): JsAny = js("a * b")
/** Hacia el cero, como en Java. */
private fun entre(a: JsAny, b: JsAny): JsAny = js("a / b")
private fun resto(a: JsAny, b: JsAny): JsAny = js("a % b")
private fun signo(a: JsAny): Int = js("a > BigInt(0) ? 1 : a < BigInt(0) ? -1 : 0")
private fun compara(a: JsAny, b: JsAny): Int = js("a > b ? 1 : a < b ? -1 : 0")
private fun opuesto(a: JsAny): JsAny = js("-a")
private fun diez(n: Int): JsAny = js("BigInt('1' + '0'.repeat(n))")
private fun cinco(n: Int): JsAny = potencia(grande("5"), n)
private fun dos(n: Int): JsAny = potencia(grande("2"), n)
private fun potencia(base: JsAny, n: Int): JsAny { var r = grande("1"); repeat(n) { r = por(r, base) }; return r }
private fun texto(a: JsAny): String = js("a.toString()")
/** Al más cercano: el `toDouble` de Kotlin en el navegador a veces se queda a un bit. */
private fun alDoble(t: String): Double = js("Number(t)")
/** El `toFloat` de Kotlin en el navegador no quita nada. */
private fun alFloat(d: Double): Float = js("Math.fround(d)")
private fun impar(a: JsAny): Boolean = js("(a % BigInt(2)) !== BigInt(0)")
private fun bajos(a: JsAny): String = js("BigInt.asIntN(64, a).toString()")
/** Exacto mientras quepa en 53 bits, que es casi siempre. */
private fun corto(a: JsAny): Double = js("Number(a)")

enum class RoundingMode { UP, DOWN, CEILING, FLOOR, HALF_UP, HALF_DOWN, HALF_EVEN, UNNECESSARY }

class MathContext(val precision: Int, val roundingMode: RoundingMode = RoundingMode.HALF_UP) {
    companion object { val DECIMAL128 = MathContext(34, RoundingMode.HALF_EVEN) }
}

class BigInteger internal constructor(private val n: JsAny) {
    fun signum() = signo(n)
    fun abs() = if (signo(n) < 0) BigInteger(opuesto(n)) else this
    override fun toString() = texto(n)
    override fun equals(other: Any?) = other is BigInteger && compara(n, other.n) == 0
    override fun hashCode() = texto(n).hashCode()
}

/** `a / b` redondeado a un entero. */
private fun cociente(a: JsAny, b: JsAny, modo: RoundingMode, sobraAlgo: Boolean = false): JsAny {
    val q = entre(a, b); val r = resto(a, b)
    if (signo(r) == 0 && !sobraAlgo) return q
    val sentido = signo(a) * signo(b)
    val doble = por(if (signo(r) < 0) opuesto(r) else r, grande("2")); val divisor = if (signo(b) < 0) opuesto(b) else b
    var mitad = compara(doble, divisor)
    if (mitad == 0 && sobraAlgo) mitad = 1
    val sube = when (modo) {
        RoundingMode.UP -> true
        RoundingMode.DOWN -> false
        RoundingMode.CEILING -> sentido > 0
        RoundingMode.FLOOR -> sentido < 0
        RoundingMode.HALF_UP -> mitad >= 0
        RoundingMode.HALF_DOWN -> mitad > 0
        RoundingMode.HALF_EVEN -> mitad > 0 || mitad == 0 && impar(q)
        RoundingMode.UNNECESSARY -> throw ArithmeticException("Rounding necessary")
    }
    return if (sube) suma(q, grande(sentido.toString())) else q
}

private fun cifras(n: JsAny): Int = texto(n).let { if (it.startsWith("-")) it.length - 1 else it.length }
private fun escalaValida(e: Long): Int = if (e in -100_000L..100_000L) e.toInt() else throw ArithmeticException("Scale out of range")

private val ESCRITO = Regex("""([+-]?)(\d*)(?:\.(\d*))?(?:[eE]([+-]?\d{1,9}))?""")

private fun deTexto(t: String): Pair<JsAny, Int> {
    val m = ESCRITO.matchEntire(t) ?: throw NumberFormatException("Character array is missing a number: $t")
    val (s, entera, decimal, exponente) = m.destructured
    if (entera.isEmpty() && decimal.isEmpty()) throw NumberFormatException("No digits: $t")
    val n = grande((entera + decimal).ifEmpty { "0" })
    return (if (s == "-") opuesto(n) else n) to escalaValida(decimal.length - (exponente.ifEmpty { "0" }.toLong()))
}

/** El valor exacto de un número de coma flotante, con todas sus cifras. */
private fun deDoble(d: Double): Pair<JsAny, Int> {
    if (d.isNaN() || d.isInfinite()) throw NumberFormatException("Infinite or NaN")
    if (d == 0.0) return grande("0") to 0
    val bits = d.toRawBits()
    var exponente = ((bits ushr 52) and 0x7ffL).toInt()
    var parte = bits and 0xfffffffffffffL
    if (exponente == 0) exponente = 1 else parte = parte or (1L shl 52)
    exponente -= 1075
    while (parte and 1L == 0L) { parte = parte shr 1; exponente++ }
    var n = grande(parte.toString()); if (bits < 0) n = opuesto(n)
    return if (exponente >= 0) por(n, dos(exponente)) to 0 else por(n, cinco(-exponente)) to -exponente
}

class BigDecimal private constructor(private val n: JsAny, private val escala: Int) : Comparable<BigDecimal> {
    private constructor(par: Pair<JsAny, Int>) : this(par.first, par.second)
    constructor(t: String) : this(deTexto(t))
    constructor(d: Double) : this(deDoble(d))
    constructor(v: Int) : this(grande(v.toString()), 0)
    constructor(v: Long) : this(grande(v.toString()), 0)

    private fun alineado(e: Int): JsAny = if (e == escala) n else por(n, diez(e - escala))

    fun scale() = escala
    fun signum() = signo(n)
    fun precision() = if (signo(n) == 0) 1 else cifras(n)

    fun add(o: BigDecimal): BigDecimal { val e = maxOf(escala, o.escala); return BigDecimal(suma(alineado(e), o.alineado(e)), e) }
    fun subtract(o: BigDecimal): BigDecimal { val e = maxOf(escala, o.escala); return BigDecimal(resta(alineado(e), o.alineado(e)), e) }
    fun multiply(o: BigDecimal) = BigDecimal(por(n, o.n), escalaValida(escala.toLong() + o.escala))
    fun negate() = BigDecimal(opuesto(n), escala)
    fun abs() = if (signo(n) < 0) negate() else this

    operator fun plus(o: BigDecimal) = add(o)
    operator fun minus(o: BigDecimal) = subtract(o)
    operator fun times(o: BigDecimal) = multiply(o)
    operator fun unaryMinus() = negate()
    /** Como el «/» de Kotlin: con las decimales del de la izquierda y al par más cercano. */
    operator fun div(o: BigDecimal) = divide(o, escala, RoundingMode.HALF_EVEN)

    fun divide(o: BigDecimal, decimales: Int, modo: RoundingMode): BigDecimal {
        if (signo(o.n) == 0) throw ArithmeticException("/ by zero")
        val sube = decimales - escala + o.escala
        return BigDecimal(if (sube >= 0) cociente(por(n, diez(sube)), o.n, modo) else cociente(n, por(o.n, diez(-sube)), modo), decimales)
    }

    fun divide(o: BigDecimal, mc: MathContext): BigDecimal {
        if (signo(o.n) == 0) throw ArithmeticException("/ by zero")
        val preferida = escala - o.escala
        if (signo(n) == 0) return BigDecimal(grande("0"), preferida)
        // con al menos dos cifras de más que las que se piden, y sabiendo si queda resto
        val sube = maxOf(0, mc.precision + 2 - cifras(n) + cifras(o.n))
        val a = por(n, diez(sube)); var q = entre(a, o.n)
        val sobra = signo(resto(a, o.n)) != 0
        var e = preferida + sube
        val quita = cifras(q) - mc.precision
        if (quita > 0) {
            q = cociente(q, diez(quita), mc.roundingMode, sobra); e -= quita
            if (cifras(q) > mc.precision) { q = entre(q, diez(1)); e-- }
        } else if (sobra) q = cociente(a, o.n, mc.roundingMode)
        while (e > preferida && signo(resto(q, diez(1))) == 0) { q = entre(q, diez(1)); e-- }
        return BigDecimal(q, e)
    }

    fun round(mc: MathContext): BigDecimal {
        var q = n; var e = escala
        val quita = precision() - mc.precision
        if (mc.precision == 0 || quita <= 0) return this
        q = cociente(q, diez(quita), mc.roundingMode); e -= quita
        if (cifras(q) > mc.precision) { q = entre(q, diez(1)); e-- }
        return BigDecimal(q, e)
    }

    fun setScale(decimales: Int, modo: RoundingMode = RoundingMode.UNNECESSARY): BigDecimal =
        if (decimales >= escala) BigDecimal(alineado(decimales), decimales) else BigDecimal(cociente(n, diez(escala - decimales), modo), decimales)

    fun movePointLeft(lugares: Int): BigDecimal = BigDecimal(n, escalaValida(escala.toLong() + lugares)).let { if (it.escala < 0) it.setScale(0) else it }
    fun movePointRight(lugares: Int): BigDecimal = movePointLeft(-lugares)

    fun stripTrailingZeros(): BigDecimal {
        if (signo(n) == 0) return ZERO
        var q = n; var e = escala
        while (signo(resto(q, diez(1))) == 0) { q = entre(q, diez(1)); e-- }
        return BigDecimal(q, e)
    }

    override fun compareTo(other: BigDecimal): Int {
        val s = signo(n); val t = signo(other.n)
        if (s != t) return s.compareTo(t)
        if (s == 0) return 0
        val e = maxOf(escala, other.escala)
        return compara(alineado(e), other.alineado(e))
    }
    fun max(o: BigDecimal) = if (compareTo(o) >= 0) this else o
    fun min(o: BigDecimal) = if (compareTo(o) <= 0) this else o

    /** Como en Java, 2.0 y 2.00 no son iguales. */
    override fun equals(other: Any?) = other is BigDecimal && escala == other.escala && compara(n, other.n) == 0
    override fun hashCode() = 31 * texto(n).hashCode() + escala

    fun toBigInteger() = BigInteger(if (escala > 0) entre(n, diez(escala)) else alineado(0))
    fun toLong(): Long {
        val entero = if (escala > 0) entre(n, diez(escala)) else alineado(0)
        val d = corto(entero)
        // pasar por el texto es mucho más lento: solo para lo que no cabe exacto
        return if (d > -9e15 && d < 9e15) d.toLong() else bajos(entero).toLong()
    }
    fun toInt(): Int = toLong().toInt()
    fun toDouble(): Double = alDoble("${texto(n)}e${-escala}")
    fun toFloat(): Float = alFloat(toDouble())

    fun toPlainString(): String {
        val t = texto(n); val menos = t.startsWith("-"); val d = if (menos) t.substring(1) else t
        val sin = when {
            escala == 0 -> d
            escala < 0 -> if (signo(n) == 0) "0" else d + "0".repeat(-escala)
            d.length > escala -> d.substring(0, d.length - escala) + "." + d.substring(d.length - escala)
            else -> "0." + "0".repeat(escala - d.length) + d
        }
        return if (menos) "-$sin" else sin
    }

    /** Con notación científica para lo muy grande o muy pequeño, como en Java. */
    override fun toString(): String {
        val t = texto(n); val menos = t.startsWith("-"); val d = if (menos) t.substring(1) else t
        val exponente = d.length - 1L - escala
        if (escala >= 0 && exponente >= -6) return toPlainString()
        val sin = (if (d.length > 1) "${d[0]}.${d.substring(1)}" else d) + "E" + (if (exponente >= 0) "+" else "") + exponente
        return if (menos) "-$sin" else sin
    }

    companion object {
        val ZERO = BigDecimal(0)
        val ONE = BigDecimal(1)
        val TEN = BigDecimal(10)
        fun valueOf(sinComa: Long, decimales: Int) = BigDecimal(grande(sinComa.toString()), decimales)
        fun valueOf(v: Long) = BigDecimal(v)
        fun valueOf(d: Double) = BigDecimal(d.toString())
    }
}
