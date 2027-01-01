package com.pocketshul.gabbai.core

/** Hebrew numerals and Hebrew/English month names. */
object HebrewText {
    private val ONES = arrayOf("", "א", "ב", "ג", "ד", "ה", "ו", "ז", "ח", "ט")
    private val TENS = arrayOf("", "י", "כ", "ל", "מ", "נ", "ס", "ע", "פ", "צ")
    private val MONTHS_EN = arrayOf(
        "", "Nisan", "Iyar", "Sivan", "Tammuz", "Av", "Elul", "Tishrei", "Cheshvan", "Kislev", "Tevet", "Shevat", "Adar", "Adar II",
    )
    private val MONTHS_HE = arrayOf(
        "", "ניסן", "אייר", "סיון", "תמוז", "אב", "אלול", "תשרי", "חשוון", "כסלו", "טבת", "שבט", "אדר", "אדר ב׳",
    )

    fun monthName(year: Int, month: Int, hebrew: Boolean): String = when {
        month == HebrewDate.ADAR && HebrewDate.isLeap(year) -> if (hebrew) "אדר א׳" else "Adar I"
        else -> if (hebrew) MONTHS_HE[month] else MONTHS_EN[month]
    }

    fun format(date: HebrewDate, hebrew: Boolean, withYear: Boolean = true): String {
        val month = monthName(date.year, date.month, hebrew)
        return if (hebrew) {
            "${numeral(date.day)} ב$month" + if (withYear) " ${year(date.year)}" else ""
        } else {
            "${date.day} $month" + if (withYear) " ${date.year}" else ""
        }
    }

    /** 5787 -> תשפ״ז. The thousands are left out, as is customary. */
    fun year(year: Int): String {
        val rest = year % 1000
        return if (rest == 0) "${ONES[year / 1000 % 10]}׳ אלפים" else numeral(rest)
    }

    fun numeral(number: Int): String {
        require(number in 1..999) { "Out of range: $number" }
        val text = buildString {
            var hundreds = number / 100
            while (hundreds >= 4) {
                append('ת')
                hundreds -= 4
            }
            append(arrayOf("", "ק", "ר", "ש")[hundreds])
            when (val rest = number % 100) {
                15 -> append("טו")
                16 -> append("טז")
                else -> append(TENS[rest / 10]).append(ONES[rest % 10])
            }
        }
        return if (text.length == 1) "$text׳" else text.dropLast(1) + "״" + text.last()
    }
}
