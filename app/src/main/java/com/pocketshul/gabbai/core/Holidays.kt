package com.pocketshul.gabbai.core

import com.pocketshul.gabbai.core.HebrewDate.Companion.ADAR
import com.pocketshul.gabbai.core.HebrewDate.Companion.AV
import com.pocketshul.gabbai.core.HebrewDate.Companion.ELUL
import com.pocketshul.gabbai.core.HebrewDate.Companion.IYAR
import com.pocketshul.gabbai.core.HebrewDate.Companion.KISLEV
import com.pocketshul.gabbai.core.HebrewDate.Companion.NISAN
import com.pocketshul.gabbai.core.HebrewDate.Companion.SHEVAT
import com.pocketshul.gabbai.core.HebrewDate.Companion.SIVAN
import com.pocketshul.gabbai.core.HebrewDate.Companion.TAMMUZ
import com.pocketshul.gabbai.core.HebrewDate.Companion.TEVET
import com.pocketshul.gabbai.core.HebrewDate.Companion.TISHREI

enum class HolidayKind { YOM_TOV, CHOL_HAMOED, FAST, MINOR, MODERN, ROSH_CHODESH }

enum class Holiday(val kind: HolidayKind, val en: String, val he: String) {
    ROSH_HASHANAH(HolidayKind.YOM_TOV, "Rosh Hashanah", "ראש השנה"),
    FAST_OF_GEDALIAH(HolidayKind.FAST, "Fast of Gedaliah", "צום גדליה"),
    YOM_KIPPUR(HolidayKind.YOM_TOV, "Yom Kippur", "יום הכיפורים"),
    SUKKOT(HolidayKind.YOM_TOV, "Sukkot", "סוכות"),
    CHOL_HAMOED_SUKKOT(HolidayKind.CHOL_HAMOED, "Chol HaMoed Sukkot", "חול המועד סוכות"),
    HOSHANA_RABBAH(HolidayKind.CHOL_HAMOED, "Hoshana Rabbah", "הושענא רבה"),
    SHEMINI_ATZERET(HolidayKind.YOM_TOV, "Shemini Atzeret", "שמיני עצרת"),
    SIMCHAT_TORAH(HolidayKind.YOM_TOV, "Simchat Torah", "שמחת תורה"),
    CHANUKAH(HolidayKind.MINOR, "Chanukah", "חנוכה"),
    TENTH_OF_TEVET(HolidayKind.FAST, "Fast of 10 Tevet", "עשרה בטבת"),
    TU_BISHVAT(HolidayKind.MINOR, "Tu BiShvat", "ט״ו בשבט"),
    PURIM_KATAN(HolidayKind.MINOR, "Purim Katan", "פורים קטן"),
    FAST_OF_ESTHER(HolidayKind.FAST, "Fast of Esther", "תענית אסתר"),
    PURIM(HolidayKind.MINOR, "Purim", "פורים"),
    SHUSHAN_PURIM(HolidayKind.MINOR, "Shushan Purim", "שושן פורים"),
    PESACH(HolidayKind.YOM_TOV, "Pesach", "פסח"),
    CHOL_HAMOED_PESACH(HolidayKind.CHOL_HAMOED, "Chol HaMoed Pesach", "חול המועד פסח"),
    PESACH_SHENI(HolidayKind.MINOR, "Pesach Sheni", "פסח שני"),
    LAG_BAOMER(HolidayKind.MINOR, "Lag BaOmer", "ל״ג בעומר"),
    SHAVUOT(HolidayKind.YOM_TOV, "Shavuot", "שבועות"),
    SEVENTEENTH_OF_TAMMUZ(HolidayKind.FAST, "Fast of 17 Tammuz", "שבעה עשר בתמוז"),
    TISHA_BAV(HolidayKind.FAST, "Tisha B'Av", "תשעה באב"),
    TU_BAV(HolidayKind.MINOR, "Tu B'Av", "ט״ו באב"),
    YOM_HASHOAH(HolidayKind.MODERN, "Yom HaShoah", "יום השואה"),
    YOM_HAZIKARON(HolidayKind.MODERN, "Yom HaZikaron", "יום הזיכרון"),
    YOM_HAATZMAUT(HolidayKind.MODERN, "Yom HaAtzmaut", "יום העצמאות"),
    YOM_YERUSHALAYIM(HolidayKind.MODERN, "Yom Yerushalayim", "יום ירושלים"),
    ROSH_CHODESH(HolidayKind.ROSH_CHODESH, "Rosh Chodesh", "ראש חודש"),
}

/** A holiday on one specific day. [day] is the day number for multi-day holidays, otherwise 0. */
data class HolidayDay(val holiday: Holiday, val day: Int = 0, val detailEn: String = "", val detailHe: String = "") {
    val kind: HolidayKind get() = holiday.kind

    fun label(hebrew: Boolean): String {
        val name = if (hebrew) holiday.he else holiday.en
        val detail = if (hebrew) detailHe else detailEn
        return when {
            detail.isNotEmpty() -> "$name $detail"
            day > 0 -> if (hebrew) "$name, יום ${HebrewText.numeral(day)}" else "$name, day $day"
            else -> name
        }
    }
}

object Holidays {
    private const val SATURDAY = 6

    /** 0 = Sunday … 6 = Saturday. */
    fun weekday(epochDay: Long): Int = Math.floorMod(epochDay + 4, 7L).toInt()

    fun isShabbat(epochDay: Long): Boolean = weekday(epochDay) == SATURDAY

    fun isYomTov(epochDay: Long, israel: Boolean): Boolean = on(epochDay, israel).any { it.kind == HolidayKind.YOM_TOV }

    /** Shabbat or Yom Tov: days on which melacha is forbidden. */
    fun isRestDay(epochDay: Long, israel: Boolean): Boolean = isShabbat(epochDay) || isYomTov(epochDay, israel)

    fun on(epochDay: Long, israel: Boolean): List<HolidayDay> {
        val date = HebrewDate.of(epochDay)
        val weekday = weekday(epochDay)
        val d = date.day
        val result = ArrayList<HolidayDay>(2)
        fun add(holiday: Holiday, day: Int = 0) { result += HolidayDay(holiday, day) }

        if (date.isRoshChodesh) {
            val monthStart = if (d == 30) HebrewDate.of(epochDay + 1) else date
            result += HolidayDay(
                Holiday.ROSH_CHODESH,
                detailEn = HebrewText.monthName(monthStart.year, monthStart.month, false),
                detailHe = HebrewText.monthName(monthStart.year, monthStart.month, true),
            )
        }
        val lastAdar = HebrewDate.monthsIn(date.year)
        when (date.month) {
            TISHREI -> when {
                d <= 2 -> add(Holiday.ROSH_HASHANAH, d)
                d == 3 && weekday != SATURDAY || d == 4 && weekday == 0 -> add(Holiday.FAST_OF_GEDALIAH)
                d == 10 -> add(Holiday.YOM_KIPPUR)
                d == 15 -> add(Holiday.SUKKOT, if (israel) 0 else 1)
                d == 16 && !israel -> add(Holiday.SUKKOT, 2)
                d in 16..20 -> add(Holiday.CHOL_HAMOED_SUKKOT, if (israel) d - 15 else d - 16)
                d == 21 -> add(Holiday.HOSHANA_RABBAH)
                d == 22 -> {
                    add(Holiday.SHEMINI_ATZERET)
                    if (israel) add(Holiday.SIMCHAT_TORAH)
                }
                d == 23 && !israel -> add(Holiday.SIMCHAT_TORAH)
            }
            KISLEV, TEVET -> {
                val night = epochDay - HebrewDate.epochDay(date.year, KISLEV, 25) + 1
                if (night in 1..8) add(Holiday.CHANUKAH, night.toInt())
                if (date.month == TEVET && d == 10) add(Holiday.TENTH_OF_TEVET)
            }
            SHEVAT -> if (d == 15) add(Holiday.TU_BISHVAT)
            NISAN -> when {
                d == 15 -> add(Holiday.PESACH, 1)
                d == 16 && !israel -> add(Holiday.PESACH, 2)
                d in 16..20 -> add(Holiday.CHOL_HAMOED_PESACH, if (israel) d - 15 else d - 16)
                d == 21 -> add(Holiday.PESACH, 7)
                d == 22 && !israel -> add(Holiday.PESACH, 8)
                // 27 Nisan, moved off Friday (to Thursday) and Sunday (to Monday).
                epochDay == yomHaShoah(date.year) -> add(Holiday.YOM_HASHOAH)
            }
            IYAR -> {
                val independence = yomHaAtzmaut(date.year)
                if (epochDay == independence - 1) add(Holiday.YOM_HAZIKARON)
                if (epochDay == independence) add(Holiday.YOM_HAATZMAUT)
                if (d == 14) add(Holiday.PESACH_SHENI)
                if (d == 18) add(Holiday.LAG_BAOMER)
                if (d == 28) add(Holiday.YOM_YERUSHALAYIM)
            }
            SIVAN -> {
                if (d == 6) add(Holiday.SHAVUOT, if (israel) 0 else 1)
                if (d == 7 && !israel) add(Holiday.SHAVUOT, 2)
            }
            TAMMUZ -> if (d == 17 && weekday != SATURDAY || d == 18 && weekday == 0) add(Holiday.SEVENTEENTH_OF_TAMMUZ)
            AV -> {
                if (d == 9 && weekday != SATURDAY || d == 10 && weekday == 0) add(Holiday.TISHA_BAV)
                if (d == 15) add(Holiday.TU_BAV)
            }
            else -> Unit
        }
        if (date.month == lastAdar) when {
            d == 13 && weekday != SATURDAY || d == 11 && weekday == 4 -> add(Holiday.FAST_OF_ESTHER)
            d == 14 -> add(Holiday.PURIM)
            d == 15 -> add(Holiday.SHUSHAN_PURIM)
        } else if (date.month == ADAR && d == 14) {
            add(Holiday.PURIM_KATAN)
        }
        return result
    }

    private fun yomHaShoah(year: Int): Long {
        val day = HebrewDate.epochDay(year, NISAN, 27)
        return when (weekday(day)) {
            5 -> day - 1
            0 -> day + 1
            else -> day
        }
    }

    /** 5 Iyar, moved so that neither it nor the day before touches Shabbat. */
    private fun yomHaAtzmaut(year: Int): Long {
        val day = HebrewDate.epochDay(year, IYAR, 5)
        return when (weekday(day)) {
            5 -> day - 1
            6 -> day - 2
            1 -> day + 1
            else -> day
        }
    }

    /** Day of the Omer counted on the evening that begins this Hebrew date, or 0. */
    fun omer(epochDay: Long): Int {
        val year = HebrewDate.of(epochDay).year
        val day = epochDay - HebrewDate.epochDay(year, NISAN, 15)
        return if (day in 1..49) day.toInt() else 0
    }

    /** Named Shabbatot (Zachor, HaGadol, Shuva …) plus Shabbat Mevarchim. Empty when [epochDay] is not Shabbat. */
    fun specialShabbat(epochDay: Long): List<Pair<String, String>> {
        if (!isShabbat(epochDay)) return emptyList()
        val date = HebrewDate.of(epochDay)
        val result = ArrayList<Pair<String, String>>(2)
        val adarStart = HebrewDate.epochDay(date.year, HebrewDate.monthsIn(date.year), 1)
        val purim = adarStart + 13
        val nisanStart = HebrewDate.epochDay(date.year, NISAN, 1)
        val pesach = nisanStart + 14
        val lastBefore = { day: Long -> epochDay in day - 6..day }
        when {
            lastBefore(adarStart) -> result += "Shekalim" to "שקלים"
            epochDay in purim - 7..purim - 1 -> result += "Zachor" to "זכור"
            epochDay in nisanStart - 13..nisanStart - 7 -> result += "Parah" to "פרה"
            lastBefore(nisanStart) -> result += "HaChodesh" to "החודש"
            epochDay in pesach - 7..pesach - 1 -> result += "HaGadol" to "הגדול"
        }
        val fast = HebrewDate.epochDay(date.year, AV, 9)
        if (lastBefore(fast)) result += "Chazon" to "חזון"
        if (epochDay in fast + 1..fast + 7) result += "Nachamu" to "נחמו"
        if (date.month == TISHREI && date.day in 3..9) result += "Shuva" to "שובה"
        // Announced on the Shabbat before Rosh Chodesh, except before Tishrei.
        if (date.month != ELUL && date.day in 23..29) {
            val next = HebrewDate.of(epochDay + 30 - date.day + 1)
            val en = HebrewText.monthName(next.year, next.month, false)
            val he = HebrewText.monthName(next.year, next.month, true)
            result += "Mevarchim $en" to "מברכים $he"
        }
        return result
    }

}
