package com.pocketshul.gabbai.core

/** The weekly Torah reading, derived from the structural rules of the annual cycle. */
object Parasha {
    private val NAMES = listOf(
        "Bereshit" to "בראשית", "Noach" to "נח", "Lech Lecha" to "לך לך", "Vayera" to "וירא", "Chayei Sarah" to "חיי שרה",
        "Toldot" to "תולדות", "Vayetzei" to "ויצא", "Vayishlach" to "וישלח", "Vayeshev" to "וישב", "Miketz" to "מקץ",
        "Vayigash" to "ויגש", "Vayechi" to "ויחי", "Shemot" to "שמות", "Vaera" to "וארא", "Bo" to "בא",
        "Beshalach" to "בשלח", "Yitro" to "יתרו", "Mishpatim" to "משפטים", "Terumah" to "תרומה", "Tetzaveh" to "תצוה",
        "Ki Tisa" to "כי תשא", "Vayakhel" to "ויקהל", "Pekudei" to "פקודי", "Vayikra" to "ויקרא", "Tzav" to "צו",
        "Shemini" to "שמיני", "Tazria" to "תזריע", "Metzora" to "מצורע", "Acharei Mot" to "אחרי מות", "Kedoshim" to "קדושים",
        "Emor" to "אמור", "Behar" to "בהר", "Bechukotai" to "בחוקותי", "Bamidbar" to "במדבר", "Nasso" to "נשא",
        "Behaalotcha" to "בהעלותך", "Shelach" to "שלח לך", "Korach" to "קורח", "Chukat" to "חוקת", "Balak" to "בלק",
        "Pinchas" to "פינחס", "Matot" to "מטות", "Masei" to "מסעי", "Devarim" to "דברים", "Vaetchanan" to "ואתחנן",
        "Ekev" to "עקב", "Re'eh" to "ראה", "Shoftim" to "שופטים", "Ki Teitzei" to "כי תצא", "Ki Tavo" to "כי תבוא",
        "Nitzavim" to "נצבים", "Vayelech" to "וילך", "Haazinu" to "האזינו",
    )
    const val COUNT = 53
    private const val TZAV = 24
    private const val BAMIDBAR = 33
    private const val DEVARIM = 43
    private const val HAAZINU = 52

    data class Reading(val first: Int, val second: Int? = null) {
        val last: Int get() = second ?: first

        fun name(hebrew: Boolean): String {
            fun one(i: Int) = if (hebrew) NAMES[i].second else NAMES[i].first
            return second?.let { "${one(first)}–${one(it)}" } ?: one(first)
        }
    }

    /** Regular Shabbat reading, or null when Shabbat is Yom Tov or Chol HaMoed (or the date is not Shabbat). */
    fun on(epochDay: Long, israel: Boolean): Reading? {
        if (!Holidays.isShabbat(epochDay)) return null
        val date = HebrewDate.of(epochDay)
        // The cycle restarts after Simchat Torah, so early Tishrei belongs to the previous cycle.
        val cycle = if (date.month == HebrewDate.TISHREI && date.day <= lastDayOfSukkot(israel)) date.year - 1 else date.year
        return cycle(cycle, israel)[epochDay]
    }

    /** The reading of the coming Shabbat that has a regular portion, starting from [epochDay] itself. */
    fun upcoming(epochDay: Long, israel: Boolean): Pair<Long, Reading> {
        var day = epochDay + Math.floorMod(6 - Holidays.weekday(epochDay), 7)
        while (true) {
            on(day, israel)?.let { return day to it }
            day += 7
        }
    }

    private fun lastDayOfSukkot(israel: Boolean) = if (israel) 22 else 23

    @Volatile
    private var cached: Triple<Int, Boolean, Map<Long, Reading>>? = null

    private fun cycle(year: Int, israel: Boolean): Map<Long, Reading> {
        cached?.let { (y, i, map) -> if (y == year && i == israel) return map }
        return build(year, israel).also { cached = Triple(year, israel, it) }
    }

    private fun build(year: Int, israel: Boolean): Map<Long, Reading> {
        val start = HebrewDate.epochDay(year, HebrewDate.TISHREI, lastDayOfSukkot(israel)) + 1
        val end = HebrewDate.epochDay(year + 1, HebrewDate.TISHREI, 14)
        val shabbatot = generateSequence(start + Math.floorMod(6 - Holidays.weekday(start), 7)) { it + 7 }
            .takeWhile { it <= end }
            .filter { day ->
                Holidays.on(day, israel).none { it.kind == HolidayKind.YOM_TOV || it.kind == HolidayKind.CHOL_HAMOED }
            }
            .toList()
        val pesach = HebrewDate.epochDay(year, HebrewDate.NISAN, 15)
        val shavuot = HebrewDate.epochDay(year, HebrewDate.SIVAN, 6)
        val fast = HebrewDate.epochDay(year, HebrewDate.AV, 9)
        val leap = HebrewDate.isLeap(year)
        val result = HashMap<Long, Reading>()
        var next = 0

        // Reads from [next] up to [target] over [days], combining just enough of [pairs] (in order of preference) to fit.
        fun fill(days: List<Long>, target: Int, pairs: List<Int>) {
            val combined = pairs.take((target - next + 1 - days.size).coerceAtLeast(0)).toSet()
            for (day in days) {
                val reading = if (next in combined) Reading(next, next + 1) else Reading(next)
                result[day] = reading
                next = reading.last + 1
            }
        }

        val beforePesach = shabbatot.filter { it < pesach }
        val beforeShavuot = shabbatot.filter { it in pesach..<shavuot }
        // In a leap year nothing is combined before Shavuot, so the portions simply run on.
        if (leap) {
            fill(beforePesach + beforeShavuot, next + beforePesach.size + beforeShavuot.size - 1, emptyList())
        } else {
            fill(beforePesach, TZAV, pairs = listOf(21))
            fill(beforeShavuot, BAMIDBAR, pairs = listOf(26, 28, 31))
        }
        fill(shabbatot.filter { it in shavuot..fast }, DEVARIM, pairs = listOf(41, 38))
        fill(shabbatot.filter { it > fast }, HAAZINU, pairs = listOf(50))
        return result
    }
}
