package com.pocketshul.gabbai.core

import java.time.LocalDate

/**
 * A date in the fixed (arithmetical) Hebrew calendar.
 *
 * Months use the biblical numbering: Nisan = 1 … Elul = 6, Tishrei = 7 … Adar (or Adar I) = 12, Adar II = 13.
 * The day begins at nightfall; [HebrewDate.of] returns the Hebrew date of the daylight part of a civil date.
 */
data class HebrewDate(val year: Int, val month: Int, val day: Int) : Comparable<HebrewDate> {

    val epochDay: Long get() = epochDay(year, month, day)
    val isRoshChodesh: Boolean get() = day == 30 || (day == 1 && month != TISHREI)

    fun toLocalDate(): LocalDate = LocalDate.ofEpochDay(epochDay)
    fun plusDays(days: Long): HebrewDate = of(epochDay + days)
    override fun compareTo(other: HebrewDate): Int = epochDay.compareTo(other.epochDay)

    companion object {
        const val NISAN = 1
        const val IYAR = 2
        const val SIVAN = 3
        const val TAMMUZ = 4
        const val AV = 5
        const val ELUL = 6
        const val TISHREI = 7
        const val CHESHVAN = 8
        const val KISLEV = 9
        const val TEVET = 10
        const val SHEVAT = 11
        const val ADAR = 12
        const val ADAR_II = 13

        /** Days from 1 Tishrei of year 1 back to the Unix epoch. */
        private const val EPOCH = -1_373_427L - 719_163L

        fun isLeap(year: Int): Boolean = Math.floorMod(7 * year + 1, 19) < 7

        fun monthsIn(year: Int): Int = if (isLeap(year)) 13 else 12

        /** Month numbers of [year] in the order they occur, starting from Tishrei. */
        fun monthsInOrder(year: Int): List<Int> = (TISHREI..monthsIn(year)) + (NISAN..ELUL)

        private fun elapsedDays(year: Int): Long {
            val months = Math.floorDiv(235L * year - 234L, 19L)
            val parts = 12_084L + 13_753L * months
            val day = 29L * months + Math.floorDiv(parts, 25_920L)
            return if (Math.floorMod(3L * (day + 1L), 7L) < 3L) day + 1L else day
        }

        /** Epoch day of 1 Tishrei, with all four postponement rules applied. */
        fun newYear(year: Int): Long {
            val previous = elapsedDays(year - 1)
            val current = elapsedDays(year)
            val next = elapsedDays(year + 1)
            val delay = when {
                next - current == 356L -> 2L
                current - previous == 382L -> 1L
                else -> 0L
            }
            return EPOCH + current + delay
        }

        fun daysInYear(year: Int): Int = (newYear(year + 1) - newYear(year)).toInt()

        fun daysInMonth(year: Int, month: Int): Int = when (month) {
            IYAR, TAMMUZ, ELUL, TEVET, ADAR_II -> 29
            ADAR -> if (isLeap(year)) 30 else 29
            CHESHVAN -> if (daysInYear(year) % 10 == 5) 30 else 29
            KISLEV -> if (daysInYear(year) % 10 == 3) 29 else 30
            else -> 30
        }

        fun epochDay(year: Int, month: Int, day: Int): Long {
            var result = newYear(year) + day - 1
            for (m in monthsInOrder(year)) {
                if (m == month) return result
                result += daysInMonth(year, m)
            }
            // Adar II requested in a common year: treat it as Adar.
            return epochDay(year, ADAR, day)
        }

        fun of(date: LocalDate): HebrewDate = of(date.toEpochDay())

        fun of(epochDay: Long): HebrewDate {
            var year = ((epochDay - EPOCH) * 98_496L / 35_975_351L).toInt()
            while (newYear(year + 1) <= epochDay) year++
            while (newYear(year) > epochDay) year--
            var remaining = (epochDay - newYear(year)).toInt()
            for (m in monthsInOrder(year)) {
                val length = daysInMonth(year, m)
                if (remaining < length) return HebrewDate(year, m, remaining + 1)
                remaining -= length
            }
            error("Unreachable: $epochDay")
        }
    }
}

/** Which Adar a yahrzeit from a common year's Adar moves to in a leap year. */
enum class AdarCustom { FIRST, SECOND }

/** Rules for when a Hebrew anniversary falls in another year. All results are epoch days. */
object Anniversaries {

    /** Yahrzeit of a death on [origin], observed in Hebrew [year]. */
    fun yahrzeit(origin: HebrewDate, year: Int, adar: AdarCustom): Long = with(HebrewDate) {
        val firstYear = origin.year + 1
        when {
            // 30 Cheshvan / 30 Kislev: if the first anniversary had no such day, keep the last day of the month.
            origin.month == CHESHVAN && origin.day == 30 && daysInMonth(firstYear, CHESHVAN) < 30 ->
                epochDay(year, KISLEV, 1) - 1
            origin.month == KISLEV && origin.day == 30 && daysInMonth(firstYear, KISLEV) < 30 ->
                epochDay(year, TEVET, 1) - 1
            origin.month == ADAR_II -> epochDay(year, monthsIn(year), origin.day)
            origin.month == ADAR && isLeap(origin.year) ->
                // A death in Adar I. 30 Adar I has no counterpart in a common year; it is kept on 30 Shevat.
                if (!isLeap(year) && origin.day == 30) epochDay(year, SHEVAT, 30) else epochDay(year, ADAR, origin.day)
            origin.month == ADAR ->
                epochDay(year, if (isLeap(year) && adar == AdarCustom.SECOND) ADAR_II else ADAR, origin.day)
            else -> epochDay(year, origin.month, 1) + origin.day - 1
        }
    }

    /** Hebrew birthday or wedding anniversary of [origin] in Hebrew [year]. */
    fun birthday(origin: HebrewDate, year: Int): Long = with(HebrewDate) {
        val lastMonth = origin.month == monthsIn(origin.year)
        if (lastMonth) epochDay(year, monthsIn(year), origin.day)
        else epochDay(year, origin.month, 1) + origin.day - 1
    }

    /** First occurrence on or after [fromEpochDay]. */
    fun next(fromEpochDay: Long, originYear: Int, occurrence: (year: Int) -> Long): Long {
        var year = maxOf(HebrewDate.of(fromEpochDay).year - 1, originYear + 1)
        while (true) {
            val day = occurrence(year)
            if (day >= fromEpochDay) return day
            year++
        }
    }
}
