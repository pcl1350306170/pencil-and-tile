package com.simplegamegen.sudoku.calc

import java.math.BigInteger

/** Why the calculator refused an operation: dividing by zero, or an answer past 24 significant digits. */
enum class CalcError { DIV0, OVER }

/** The four operations, with the symbol drawn on screen. */
enum class CalcOp(val symbol: String) {
    ADD("+"), SUBTRACT("−"), MULTIPLY("×"), DIVIDE("÷"),
}

/**
 * An exact fixed-point number: (if [negative] then −1 else 1) × [digits] / 10^[scale].
 * Values are always normalised: no trailing zeros below the decimal point, and zero is
 * unsigned with scale 0.
 */
data class Fixed(val negative: Boolean, val digits: BigInteger, val scale: Int) {
    init {
        require(digits.signum() >= 0 && scale >= 0) { "Digits and scale can't be negative" }
        if (digits.signum() == 0) require(!negative && scale == 0) { "Zero has no sign or scale" }
        else require(scale == 0 || digits.remainder(BigInteger.TEN).signum() != 0) { "Trailing zeros are removed" }
    }

    val isZero: Boolean get() = digits.signum() == 0

    /** Plain decimal text without grouping, e.g. "-1234.5". */
    val plain: String get() {
        val ds = digits.toString()
        val body = when {
            scale == 0 -> ds
            ds.length > scale -> ds.substring(0, ds.length - scale) + "." + ds.substring(ds.length - scale)
            else -> "0." + "0".repeat(scale - ds.length) + ds
        }
        return if (negative && digits.signum() != 0) "-$body" else body
    }

    /** [plain] with commas every three digits of the whole part. */
    val grouped: String get() = Calculator.group(plain)

    companion object {
        val ZERO = Fixed(false, BigInteger.ZERO, 0)

        /** Normalises [digits] / 10^[scale] into a [Fixed]. */
        fun make(negative: Boolean, digits: BigInteger, scale: Int): Fixed {
            var d = digits
            var s = scale
            while (s > 0 && d.signum() != 0 && d.remainder(BigInteger.TEN).signum() == 0) {
                d = d.divide(BigInteger.TEN)
                s -= 1
            }
            if (d.signum() == 0) return ZERO
            return Fixed(negative, d, s)
        }

        /** Reads typed text like "-12.50"; empty text counts as zero. */
        fun parse(raw: String): Fixed {
            val text = raw.ifEmpty { "0" }
            val neg = text.startsWith("-")
            val body = if (neg) text.substring(1) else text
            val dot = body.indexOf('.')
            val whole = (if (dot < 0) body else body.substring(0, dot)).ifEmpty { "0" }
            val fraction = if (dot < 0) "" else body.substring(dot + 1)
            return make(neg, (whole + fraction).toBigInteger(), fraction.length)
        }
    }
}

/** A value shown on the display; [exact] is false when a division was cut to 24 significant digits. */
data class CalcResult(val value: Fixed, val exact: Boolean)

/** What one calculation produced. */
sealed interface CalcOutcome {
    data class Ok(val result: CalcResult) : CalcOutcome
    data class Err(val error: CalcError) : CalcOutcome
}

/** Exact fixed-point arithmetic, cut to [MAX_SIG] significant digits. */
object Calculator {
    /** Most significant digits an answer may hold. */
    const val MAX_SIG = 24

    /** Most characters one typed number may use, so leading zeros can't run on forever. */
    const val MAX_TYPED = 30

    /** Longest answer text, e.g. a tiny fraction that needs many zeros. */
    const val MAX_OUT = 56

    private val TEN = BigInteger.TEN
    private fun pow10(n: Int): BigInteger = TEN.pow(n)
    private fun digitCount(d: BigInteger): Int = if (d.signum() == 0) 1 else d.toString().length

    /** Commas every three digits of the whole part; the fraction stays as written. */
    fun group(text: String): String {
        val neg = text.startsWith("-")
        val body = if (neg) text.substring(1) else text
        val dot = body.indexOf('.')
        val whole = if (dot < 0) body else body.substring(0, dot)
        val tail = if (dot < 0) "" else body.substring(dot)
        val head = buildString {
            for (i in whole.indices) {
                if (i > 0 && (whole.length - i) % 3 == 0) append(',')
                append(whole[i])
            }
        }
        return (if (neg) "-" else "") + head + tail
    }

    /** Digits once leading zeros are ignored: "0.00120" has 3. */
    fun significantCount(raw: String): Int = raw.replace("-", "").replace(".", "").trimStart('0').length

    /** Characters typed as a number, without sign or point. */
    fun typedCount(raw: String): Int = raw.replace("-", "").replace(".", "").length

    /** Exact arithmetic; division is cut (toward zero) to [MAX_SIG] significant digits. */
    fun compute(a: Fixed, op: CalcOp, b: Fixed): CalcOutcome {
        var exact = true
        val v = when (op) {
            CalcOp.ADD -> add(a, b)
            CalcOp.SUBTRACT -> add(a, Fixed.make(!b.negative, b.digits, b.scale))
            CalcOp.MULTIPLY -> Fixed.make(a.negative != b.negative, a.digits.multiply(b.digits), a.scale + b.scale)
            CalcOp.DIVIDE -> when (val r = divide(a, b)) {
                is CalcOutcome.Err -> return r
                is CalcOutcome.Ok -> { exact = r.result.exact; r.result.value }
            }
        }
        if (digitCount(v.digits) > MAX_SIG) return CalcOutcome.Err(CalcError.OVER)
        if (v.plain.length > MAX_OUT) return CalcOutcome.Err(CalcError.OVER)
        return CalcOutcome.Ok(CalcResult(v, exact))
    }

    private fun add(a: Fixed, b: Fixed): Fixed {
        val s = maxOf(a.scale, b.scale)
        val x = a.digits.multiply(pow10(s - a.scale)).let { if (a.negative) it.negate() else it }
        val y = b.digits.multiply(pow10(s - b.scale)).let { if (b.negative) it.negate() else it }
        val sum = x.add(y)
        return Fixed.make(sum.signum() < 0, sum.abs(), s)
    }

    private fun divide(a: Fixed, b: Fixed): CalcOutcome {
        if (b.isZero) return CalcOutcome.Err(CalcError.DIV0)
        if (a.isZero) return CalcOutcome.Ok(CalcResult(Fixed.ZERO, true))
        val neg = a.negative != b.negative
        val num = a.digits.multiply(pow10(b.scale))
        val den = b.digits.multiply(pow10(a.scale))
        // q = floor(num × 10^p / den) / 10^p, with p chosen so q carries MAX_SIG significant digits.
        val p: Int
        if (num >= den) {
            val l = digitCount(num) - digitCount(den)
            var intDigits = l + 1
            if (num < den.multiply(pow10(l))) intDigits = l
            if (intDigits > MAX_SIG) return CalcOutcome.Err(CalcError.OVER)
            p = MAX_SIG - intDigits
        } else {
            var t = digitCount(den) - digitCount(num)
            if (num.multiply(pow10(t)) < den) t += 1
            p = t + MAX_SIG - 1
        }
        val scaled = num.multiply(pow10(p))
        val q = scaled.divide(den)
        val rem = scaled.remainder(den)
        return CalcOutcome.Ok(CalcResult(Fixed.make(neg, q, p), rem.signum() == 0))
    }
}

/**
 * The calculator's immutable state. [left] and [op] hold a pending operation, [buffer] is
 * the number being typed, [result] a finished answer and [error] the last refusal. [expression]
 * is the line above the display; [lastOp] and [lastOperand] repeat the last operation on "=".
 */
data class CalcState(
    val left: Fixed? = null,
    val op: CalcOp? = null,
    val buffer: String = "0",
    val result: CalcResult? = null,
    val error: CalcError? = null,
    val expression: String = "",
    val lastOp: CalcOp? = null,
    val lastOperand: Fixed? = null,
) {
    /** The number to copy: the answer or what is being typed; empty while an error shows. */
    val plain: String get() = when {
        error != null -> ""
        result != null -> result.value.plain
        else -> buffer.ifEmpty { "0" }
    }

    private fun pendingExpression(): String {
        val l = left
        val o = op
        return if (l != null && o != null) "${l.grouped} ${o.symbol}" else ""
    }

    /** Types a digit or decimal point; past the precision or length limit the key is ignored. */
    fun digit(ch: Char): CalcState {
        val base = when {
            error != null -> copy(error = null, buffer = "0")
            result != null -> copy(result = null, left = null, op = null, buffer = "0", expression = "")
            else -> this
        }
        val b = base.buffer.ifEmpty { "0" }
        val next = when {
            b == "0" -> if (ch == '.') "0." else ch.toString()
            b == "-0" -> if (ch == '.') "-0." else "-$ch"
            ch == '.' -> if ('.' in b) return base else "$b."
            else -> b + ch
        }
        if (Calculator.significantCount(next) > Calculator.MAX_SIG || Calculator.typedCount(next) > Calculator.MAX_TYPED) return base
        return base.copy(buffer = next, expression = base.pendingExpression())
    }

    fun dot(): CalcState = digit('.')

    /** Starts, replaces or chains an operation, working left to right. */
    fun operator(next: CalcOp): CalcState {
        if (error != null) return this
        result?.let { r ->
            return copy(left = r.value, result = null, buffer = "", op = next, expression = "${r.value.grouped} ${next.symbol}")
        }
        val l = left
        val current = op
        if (l != null && current != null) {
            if (buffer.isEmpty()) return copy(op = next, expression = "${l.grouped} ${next.symbol}")
            return when (val outcome = Calculator.compute(l, current, Fixed.parse(buffer))) {
                is CalcOutcome.Err -> copy(error = outcome.error, expression = "${l.grouped} ${current.symbol} ${Calculator.group(buffer)} =")
                is CalcOutcome.Ok -> copy(left = outcome.result.value, buffer = "", op = next, result = null,
                    expression = "${outcome.result.value.grouped} ${next.symbol}")
            }
        }
        val a = Fixed.parse(buffer.ifEmpty { "0" })
        return copy(left = a, op = next, buffer = "", result = null, expression = "${a.grouped} ${next.symbol}")
    }

    /** Finishes the pending operation; pressed again it repeats the last one. */
    fun equals(): CalcState {
        if (error != null) return this
        val current = op
        val l = left
        if (current != null && l != null) {
            val hasB = buffer.isNotEmpty()
            val b = if (hasB) Fixed.parse(buffer) else l
            val bText = if (hasB) Calculator.group(buffer) else l.grouped
            val exp = "${l.grouped} ${current.symbol} $bText ="
            return when (val outcome = Calculator.compute(l, current, b)) {
                is CalcOutcome.Err -> copy(error = outcome.error, expression = exp)
                is CalcOutcome.Ok -> copy(lastOp = current, lastOperand = b, result = outcome.result, left = null, op = null,
                    buffer = "", expression = exp)
            }
        }
        result?.let { r ->
            val lop = lastOp ?: return this
            val b2 = lastOperand ?: return this
            val a2 = r.value
            val exp2 = "${a2.grouped} ${lop.symbol} ${b2.grouped} ="
            return when (val outcome = Calculator.compute(a2, lop, b2)) {
                is CalcOutcome.Err -> copy(error = outcome.error, expression = exp2)
                is CalcOutcome.Ok -> copy(result = outcome.result, expression = exp2)
            }
        }
        return copy(result = CalcResult(Fixed.parse(buffer.ifEmpty { "0" }), true), buffer = "", expression = "")
    }

    /** Deletes the last digit; with an empty operand it takes the operation back to the left number. */
    fun backspace(): CalcState {
        if (error != null) return copy(error = null, buffer = buffer.ifEmpty { "0" }, expression = pendingExpression())
        if (result != null) return CalcState()
        if (buffer.isEmpty()) {
            val l = left
            if (op != null && l != null) return copy(buffer = l.plain, left = null, op = null, expression = "")
            return copy(expression = "")
        }
        val dropped = buffer.dropLast(1)
        return copy(buffer = if (dropped.isEmpty() || dropped == "-") "0" else dropped, expression = pendingExpression())
    }

    /** Flips the sign of the typed number or the shown answer. */
    fun sign(): CalcState {
        if (error != null) return this
        result?.let { r -> return copy(result = r.copy(value = Fixed.make(!r.value.negative, r.value.digits, r.value.scale))) }
        val b = buffer.ifEmpty { "0" }
        return copy(buffer = if (b.startsWith("-")) b.substring(1) else "-$b", expression = pendingExpression())
    }

    /** Clears everything, including the repeated operation. */
    fun clear(): CalcState = CalcState()
}
