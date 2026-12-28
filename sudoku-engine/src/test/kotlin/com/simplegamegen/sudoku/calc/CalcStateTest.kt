package com.simplegamegen.sudoku.calc

import java.math.BigInteger
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CalcStateTest {
    private fun CalcState.typed(text: String): CalcState =
        text.fold(this) { s, ch -> if (ch == '.') s.dot() else s.digit(ch) }

    @Test
    fun `addition and subtraction are exact past double precision`() {
        val sum = CalcState().typed("9007199254740993").operator(CalcOp.ADD).typed("1").equals()
        assertNull(sum.error)
        assertEquals("9007199254740994", sum.result!!.value.plain)
        assertTrue(sum.result!!.exact)
        assertEquals("9,007,199,254,740,993 + 1 =", sum.expression)

        val diff = CalcState().typed("5").operator(CalcOp.SUBTRACT).typed("8").equals()
        assertEquals("-3", diff.result!!.value.plain)
        assertTrue(diff.result!!.exact)
        assertEquals("5 − 8 =", diff.expression)

        val tenths = Calculator.compute(Fixed.parse("0.1"), CalcOp.ADD, Fixed.parse("0.2")) as CalcOutcome.Ok
        assertEquals("0.3", tenths.result.value.plain)
        assertTrue(tenths.result.exact)
    }

    @Test
    fun `division keeps 24 significant digits and marks cut answers`() {
        val third = Calculator.compute(Fixed.parse("1"), CalcOp.DIVIDE, Fixed.parse("3")) as CalcOutcome.Ok
        assertEquals("0." + "3".repeat(24), third.result.value.plain)
        assertFalse(third.result.exact)

        val twoThirds = Calculator.compute(Fixed.parse("2"), CalcOp.DIVIDE, Fixed.parse("3")) as CalcOutcome.Ok
        assertEquals("0." + "6".repeat(24), twoThirds.result.value.plain)
        assertFalse(twoThirds.result.exact)

        val tens = Calculator.compute(Fixed.parse("100"), CalcOp.DIVIDE, Fixed.parse("3")) as CalcOutcome.Ok
        assertEquals("33." + "3".repeat(22), tens.result.value.plain)
        assertFalse(tens.result.exact)

        val exact = Calculator.compute(Fixed.parse("10"), CalcOp.DIVIDE, Fixed.parse("4")) as CalcOutcome.Ok
        assertEquals("2.5", exact.result.value.plain)
        assertTrue(exact.result.exact)

        val tiny = Calculator.compute(Fixed.parse("1"), CalcOp.DIVIDE, Fixed.parse("3000000")) as CalcOutcome.Ok
        assertEquals("0.000000" + "3".repeat(24), tiny.result.value.plain)
        assertFalse(tiny.result.exact)
        assertEquals(24, Calculator.significantCount(tiny.result.value.plain))
    }

    @Test
    fun `negative numbers keep the right sign`() {
        val neg = Calculator.compute(Fixed.parse("-1"), CalcOp.DIVIDE, Fixed.parse("3")) as CalcOutcome.Ok
        assertEquals("-0." + "3".repeat(24), neg.result.value.plain)
        assertFalse(neg.result.exact)

        val pos = Calculator.compute(Fixed.parse("-1"), CalcOp.DIVIDE, Fixed.parse("-3")) as CalcOutcome.Ok
        assertEquals("0." + "3".repeat(24), pos.result.value.plain)

        val product = Calculator.compute(Fixed.parse("-2.5"), CalcOp.MULTIPLY, Fixed.parse("4")) as CalcOutcome.Ok
        assertEquals("-10", product.result.value.plain)
        assertTrue(product.result.exact)
    }

    @Test
    fun `dividing by zero is refused and typing resumes`() {
        var s = CalcState().typed("5").operator(CalcOp.DIVIDE).typed("0").equals()
        assertEquals(CalcError.DIV0, s.error)
        assertEquals("5 ÷ 0 =", s.expression)
        assertEquals("", s.plain)

        // Typing a new divisor clears the error but keeps the pending operation.
        s = s.typed("7")
        assertNull(s.error)
        assertEquals("7", s.buffer)
        assertEquals("5 ÷", s.expression)
        s = s.equals()
        assertNull(s.error)
        assertEquals("5 ÷ 7 =", s.expression)
        assertEquals("0.714285714285714285714285", s.result!!.value.plain)
        assertFalse(s.result!!.exact)

        val zero = Calculator.compute(Fixed.parse("0"), CalcOp.DIVIDE, Fixed.parse("5")) as CalcOutcome.Ok
        assertEquals("0", zero.result.value.plain)
        assertTrue(zero.result.exact)
        assertEquals(CalcOutcome.Err(CalcError.DIV0), Calculator.compute(Fixed.parse("1"), CalcOp.DIVIDE, Fixed.ZERO))
    }

    @Test
    fun `answers past 24 significant digits are refused`() {
        val nines = "9".repeat(24)
        val over = CalcState().typed(nines).operator(CalcOp.ADD).typed("1").equals()
        assertEquals(CalcError.OVER, over.error)
        assertEquals("999,999,999,999,999,999,999,999 + 1 =", over.expression)

        // 24 nines is still inside the limit; one more digit is not.
        val fits = Calculator.compute(Fixed.parse("1000000000001"), CalcOp.MULTIPLY, Fixed.parse("999999999999")) as CalcOutcome.Ok
        assertEquals(nines, fits.result.value.plain)
        assertTrue(fits.result.exact)
        val justOver = Calculator.compute(Fixed.parse("1000000000001"), CalcOp.MULTIPLY, Fixed.parse("1000000000001"))
        assertEquals(CalcOutcome.Err(CalcError.OVER), justOver)

        // 10^23 ÷ 0.1 is 10^24, which has 25 digits.
        val wide = CalcState().typed("1" + "0".repeat(23)).operator(CalcOp.DIVIDE).typed("0.1").equals()
        assertEquals(CalcError.OVER, wide.error)
    }

    @Test
    fun `tiny fractions past the output limit are refused`() {
        // 1e-28 × 1e-28 = 1e-56 needs 58 characters; an answer may use 56.
        val micro = "0." + "0".repeat(27) + "1"
        assertEquals(29, Calculator.typedCount(micro))
        val over = CalcState().typed(micro).operator(CalcOp.MULTIPLY).typed(micro).equals()
        assertEquals(CalcError.OVER, over.error)

        // 1 ÷ 10^23 ÷ 10^6 is 1e-29: "0." plus 28 zeros and a 1, well inside the limit.
        val fits = CalcState().typed("1").operator(CalcOp.DIVIDE).typed("1" + "0".repeat(23))
            .operator(CalcOp.DIVIDE).typed("1000000").equals()
        assertNull(fits.error)
        assertEquals("0." + "0".repeat(28) + "1", fits.result!!.value.plain)
        assertTrue(fits.result!!.exact)

        // Exactly 56 characters is accepted; 57 is refused.
        val limitOk = Calculator.compute(Fixed.parse("1"), CalcOp.DIVIDE, Fixed.parse("1" + "0".repeat(54))) as CalcOutcome.Ok
        assertEquals(56, limitOk.result.value.plain.length)
        val limitOver = Calculator.compute(Fixed.parse("1"), CalcOp.DIVIDE, Fixed.parse("1" + "0".repeat(55)))
        assertEquals(CalcOutcome.Err(CalcError.OVER), limitOver)
    }

    @Test
    fun `operations chain left to right and repeated equals repeats`() {
        val chained = CalcState().typed("2").operator(CalcOp.ADD).typed("3").operator(CalcOp.MULTIPLY).typed("4").equals()
        assertEquals("20", chained.result!!.value.plain)
        assertEquals("5 × 4 =", chained.expression)

        val repeated = CalcState().typed("7").operator(CalcOp.ADD).typed("8").equals()
        assertEquals("15", repeated.result!!.value.plain)
        val twice = repeated.equals()
        assertEquals("23", twice.result!!.value.plain)
        assertEquals("15 + 8 =", twice.expression)
        assertEquals("31", twice.equals().result!!.value.plain)

        // After an answer, an operator works on the answer.
        val continued = repeated.operator(CalcOp.MULTIPLY).typed("2").equals()
        assertEquals("30", continued.result!!.value.plain)
        assertEquals("15 × 2 =", continued.expression)

        // Changing the operator before typing only replaces it.
        val replaced = CalcState().typed("9").operator(CalcOp.ADD).operator(CalcOp.SUBTRACT).typed("4").equals()
        assertEquals("5", replaced.result!!.value.plain)
        assertEquals("9 − 4 =", replaced.expression)
    }

    @Test
    fun `equals without a second number uses the left number`() {
        val doubled = CalcState().typed("7").operator(CalcOp.ADD).equals()
        assertEquals("14", doubled.result!!.value.plain)
        assertEquals("7 + 7 =", doubled.expression)
        val again = doubled.equals()
        assertEquals("21", again.result!!.value.plain)
        assertEquals("14 + 7 =", again.expression)

        val plain = CalcState().typed("42").equals()
        assertEquals("42", plain.result!!.value.plain)
        assertTrue(plain.result!!.exact)
        assertEquals("", plain.expression)
        assertEquals("42", plain.plain)
    }

    @Test
    fun `typing handles leading zeros, signs and limits`() {
        assertEquals("0", CalcState().typed("00").buffer)
        assertEquals("0.", CalcState().typed("0.").buffer)
        assertEquals("0.50", CalcState().typed("0.50").buffer)
        assertEquals("0.50", CalcState().typed("0.5.0").buffer)
        assertEquals("-0.", CalcState().typed("0").sign().typed(".").buffer)
        assertEquals("-0.5", CalcState().typed("0").sign().typed(".5").buffer)

        val full = CalcState().typed("123456789012345678901234")
        assertEquals(24, Calculator.significantCount(full.buffer))
        assertEquals(full.buffer, full.typed("9").buffer, "a 25th significant digit is ignored")

        // Leading zeros after the point don't count as significant but do count as typed.
        val zeros = CalcState().typed("0." + "0".repeat(30))
        assertEquals("0." + "0".repeat(29), zeros.buffer)
        assertEquals(30, Calculator.typedCount(zeros.buffer))

        assertEquals("-5", CalcState().typed("5").sign().buffer)
        assertEquals("5", CalcState().typed("5").sign().sign().buffer)
    }

    @Test
    fun `backspace edits the number, the operation and the error`() {
        val two = CalcState().typed("52")
        assertEquals("5", two.backspace().buffer)
        assertEquals("0", two.backspace().backspace().buffer)
        assertEquals("0", CalcState().typed("5").sign().backspace().buffer)

        val pending = CalcState().typed("9").operator(CalcOp.ADD)
        assertEquals("", pending.buffer)
        val back = pending.backspace()
        assertEquals("9", back.buffer)
        assertNull(back.left)
        assertNull(back.op)
        assertEquals("", back.expression)

        val done = CalcState().typed("7").operator(CalcOp.ADD).typed("8").equals()
        assertEquals(CalcState(), done.backspace(), "backspace on an answer starts fresh")

        val err = CalcState().typed("5").operator(CalcOp.DIVIDE).typed("0").equals()
        val editing = err.backspace()
        assertNull(editing.error)
        assertEquals("0", editing.buffer)
        assertEquals("5 ÷", editing.expression)
    }

    @Test
    fun `sign flips a shown answer and keeps the repeat`() {
        val negative = CalcState().typed("3").operator(CalcOp.SUBTRACT).typed("5").equals()
        assertEquals("-2", negative.result!!.value.plain)
        val flipped = negative.sign()
        assertEquals("2", flipped.result!!.value.plain)
        assertTrue(flipped.result!!.exact)
        val next = flipped.equals()
        assertEquals("-3", next.result!!.value.plain)
        assertEquals("2 − 5 =", next.expression)
    }

    @Test
    fun `clear resets the machine`() {
        val messy = CalcState().typed("5").operator(CalcOp.DIVIDE).typed("0").equals().clear()
        assertEquals(CalcState(), messy)
        val zero = messy.equals()
        assertEquals("0", zero.result!!.value.plain)
        assertTrue(zero.result!!.exact)
    }

    @Test
    fun `grouping adds commas to the whole part only`() {
        assertEquals("1,234,567.8901", Calculator.group("1234567.8901"))
        assertEquals("-1,234.5", Calculator.group("-1234.5"))
        assertEquals("0.", Calculator.group("0."))
        assertEquals("-0.", Calculator.group("-0."))
        assertEquals("999", Calculator.group("999"))
        assertEquals("1,000", Calculator.group("1000"))
        assertEquals("0.000000", Calculator.group("0.000000"))
        assertEquals(3, Calculator.significantCount("0.00120"))
        assertEquals(0, Calculator.significantCount("-0.0"))
        assertEquals(24, Calculator.significantCount("123456789012345678901234"))
    }

    @Test
    fun `fixed values normalize and round trip`() {
        val trailing = Fixed.parse("1.20")
        assertEquals(BigInteger.valueOf(12), trailing.digits)
        assertEquals(1, trailing.scale)
        assertFalse(trailing.negative)
        assertEquals("1.2", trailing.plain)
        assertEquals(Fixed.ZERO, Fixed.parse("-0.0"))
        assertEquals("0", Fixed.parse("").plain)
        assertEquals("0", Fixed.parse("-").plain)
        assertEquals("12.5", Fixed.parse("0012.50").plain)
        assertEquals("0.5", Fixed.parse(".5").plain)
        assertEquals("5", Fixed.parse("5.").plain)
        assertEquals("123456789012345678901234.5", Fixed.parse("123456789012345678901234.5").plain)

        val big = Fixed.make(true, BigInteger("123456789012345678901234"), 0)
        assertEquals("-123,456,789,012,345,678,901,234", big.grouped)
    }
}
