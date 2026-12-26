package com.edubuddy.app.core

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * SGPA / CGPA arithmetic on the 10-point scale used by most Indian universities.
 *
 * Credits are stored in tenths (1.5 credits = 15) and grade points in hundredths (8.35 = 835), so
 * averages are exact until the final rounding. A course with 0 points (a fail) still counts its
 * credits, which is the standard credit-weighted formula.
 */
object GradeMath {
    const val MAX_POINTS = 1000
    const val MAX_CREDITS = 5000

    /** Letter grades of the UGC 10-point scale, best first. */
    enum class Letter(val label: String, val points: Int) {
        O("O", 1000), A_PLUS("A+", 900), A("A", 800), B_PLUS("B+", 700),
        B("B", 600), C("C", 500), P("P", 400), F("F", 0);

        companion object {
            fun of(points: Int): Letter? = entries.firstOrNull { it.points == points }
        }
    }

    /** One graded item: a course, or a whole semester entered as a single line. */
    data class Entry(val creditTenths: Int, val points: Int)

    data class Average(val creditTenths: Int, val weighted: Long) {
        /** Average in hundredths rounded half-up (8.346 → 835), or null when nothing is graded. */
        val points: Int? get() =
            if (creditTenths == 0) null
            else BigDecimal(weighted).divide(BigDecimal(creditTenths), 0, RoundingMode.HALF_UP).toInt()
    }

    fun average(entries: List<Entry>): Average =
        Average(entries.sumOf { it.creditTenths }, entries.sumOf { it.creditTenths.toLong() * it.points })

    sealed interface Target {
        /** Already guaranteed, even with zero points in everything that's left. */
        data object Secured : Target
        /** Needs this average (hundredths) over the remaining credits. */
        data class Needs(val points: Int) : Target
        /** Out of reach: [best] is the highest CGPA still possible. */
        data class OutOfReach(val best: Int) : Target
    }

    /** What the next [remainingTenths] credits must average for the CGPA to reach [target]. */
    fun toReach(target: Int, current: Average, remainingTenths: Int): Target {
        require(remainingTenths > 0) { "remaining credits must be positive" }
        val total = current.creditTenths + remainingTenths
        val missing = target.toLong() * total - current.weighted
        if (missing <= 0) return Target.Secured
        // Round up: rounding down would promise a target that then narrowly fails.
        val needed = (missing + remainingTenths - 1) / remainingTenths
        if (needed > MAX_POINTS) {
            val best = (current.weighted + remainingTenths.toLong() * MAX_POINTS) / total
            return Target.OutOfReach(best.toInt())
        }
        return Target.Needs(needed.toInt())
    }

    /** "8.35" */
    fun formatPoints(points: Int): String = BigDecimal.valueOf(points.toLong(), 2).toPlainString()

    /** "4" or "1.5" */
    fun formatCredits(tenths: Int): String =
        if (tenths % 10 == 0) (tenths / 10).toString() else BigDecimal.valueOf(tenths.toLong(), 1).toPlainString()

    /** Parses credits such as "4" or "1.5". Null when not between 0.1 and 500 with one decimal. */
    fun parseCredits(input: String): Int? = parseScaled(input, 1)?.takeIf { it in 1..MAX_CREDITS }

    /** Parses grade points such as "8" or "8.35". Null when not between 0 and 10 with two decimals. */
    fun parsePoints(input: String): Int? = parseScaled(input, 2)?.takeIf { it in 0..MAX_POINTS }

    private fun parseScaled(input: String, scale: Int): Int? {
        val value = input.trim().replace(',', '.').takeIf { it.length <= 8 }?.toBigDecimalOrNull() ?: return null
        return runCatching { value.movePointRight(scale).setScale(0, RoundingMode.UNNECESSARY).intValueExact() }.getOrNull()
    }
}
