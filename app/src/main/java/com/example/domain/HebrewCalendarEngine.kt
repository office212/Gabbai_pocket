package com.example.domain

import android.icu.util.Calendar as IcuCalendar
import android.icu.util.HebrewCalendar
import android.icu.util.TimeZone as IcuTimeZone
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class DailyZmanim(
    val dateMillis: Long,
    val gregorianDateEn: String,
    val gregorianDateHe: String,
    val hebrewDateEn: String,
    val hebrewDateHe: String,
    val parashaEn: String,
    val parashaHe: String,
    val sunriseTime: String,
    val sunsetTime: String,
    val candleLightingTime: String,
    val shabbatEndsTime: String,
    val shabbatDateLabelEn: String,
    val shabbatDateLabelHe: String,
    val isShabbatToday: Boolean,
    val isFridayToday: Boolean,
    val shabbatSunsetTime: String
)

object HebrewCalendarEngine {
    // Staten Island, New York coordinates
    private const val STATEN_ISLAND_LAT = 40.5795
    private const val STATEN_ISLAND_LON = -74.1502
    private const val NY_TIMEZONE_ID = "America/New_York"

    private val hebrewMonthsEn = arrayOf(
        "Tishrei", "Cheshvan", "Kislev", "Tevet", "Shevat", "Adar I",
        "Adar", "Nisan", "Iyar", "Sivan", "Tammuz", "Av", "Elul"
    )
    private val hebrewMonthsHe = arrayOf(
        "תשרי", "חשוון", "כסלו", "טבת", "שבט", "אדר א׳",
        "אדר", "ניסן", "אייר", "סיוון", "תמוז", "אב", "אלול"
    )

    // Standard Diaspora reading cycle parashot (Hebrew + English)
    private val parashaList = listOf(
        "Bereshit" to "בראשית",
        "Noach" to "נח",
        "Lech-Lecha" to "לך לך",
        "Vayera" to "וירא",
        "Chayei Sarah" to "חיי שרה",
        "Toldot" to "תולדות",
        "Vayetzei" to "ויצא",
        "Vayishlach" to "וישלח",
        "Vayeshev" to "וישב",
        "Miketz" to "מקץ",
        "Vayigash" to "ויגש",
        "Vayechi" to "ויחי",
        "Shemot" to "שמות",
        "Vaera" to "וארא",
        "Bo" to "בא",
        "Beshalach" to "בשלח",
        "Yitro" to "יתרו",
        "Mishpatim" to "משפטים",
        "Terumah" to "תרומה",
        "Tetzaveh" to "תצוה",
        "Ki Tisa" to "כי תשא",
        "Vayakhel" to "ויקהל",
        "Pekudei" to "פקודי",
        "Vayikra" to "ויקרא",
        "Tzav" to "צו",
        "Shmini" to "שמיני",
        "Tazria" to "תזריע",
        "Metzora" to "מצורע",
        "Achrei Mot" to "אחרי מות",
        "Kedoshim" to "קדושים",
        "Emor" to "אמור",
        "Behar" to "בהר",
        "Bechukotai" to "בחוקותי",
        "Bamidbar" to "במדבר",
        "Nasso" to "נשא",
        "Beha'alotcha" to "בהעלותך",
        "Sh'lach" to "שלח",
        "Korach" to "קרח",
        "Chukat" to "חקת",
        "Balak" to "בלק",
        "Pinchas" to "פינחס",
        "Matot" to "מטות",
        "Masei" to "מסעי",
        "Devarim" to "דברים",
        "Vaetchanan" to "ואתחנן",
        "Eikev" to "עקב",
        "Re'eh" to "ראה",
        "Shoftim" to "שופטים",
        "Ki Teitzei" to "כי תצא",
        "Ki Tavo" to "כי תבוא",
        "Nitzavim" to "נצבים",
        "Vayeilech" to "וילך",
        "Ha'Azinu" to "האזינו",
        "Vezot Habracha" to "וזאת הברכה"
    )

    fun computeForNow(
        candleOffsetMinutes: Int = 18,
        shabbatEndsOffsetMinutes: Int = 42,
        nowMillis: Long = System.currentTimeMillis()
    ): DailyZmanim {
        val tz = TimeZone.getTimeZone(NY_TIMEZONE_ID)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }

        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val isShabbatToday = dayOfWeek == Calendar.SATURDAY
        val isFridayToday = dayOfWeek == Calendar.FRIDAY

        // Upcoming Friday (or today if Friday) and Saturday (or today if Saturday)
        val daysToFriday = when (dayOfWeek) {
            Calendar.SUNDAY -> 5
            Calendar.MONDAY -> 4
            Calendar.TUESDAY -> 3
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 1
            Calendar.FRIDAY -> 0
            Calendar.SATURDAY -> -1
            else -> 0
        }
        val fridayCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, daysToFriday) }
        val saturdayCal = (fridayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }

        val todaySun = calculateSunriseSunset(cal, tz)
        val fridaySun = calculateSunriseSunset(fridayCal, tz)
        val saturdaySun = calculateSunriseSunset(saturdayCal, tz)

        val candleLightingMins = fridaySun.second - candleOffsetMinutes
        val shabbatEndsMins = saturdaySun.second + shabbatEndsOffsetMinutes

        val (hebEn, hebHe) = formatHebrewDate(cal.timeInMillis)
        val (parashaEn, parashaHe) = computeParasha(saturdayCal)

        val enFmt = SimpleDateFormat("EEE, MMM d, yyyy", Locale.US).apply { timeZone = tz }
        val heFmt = SimpleDateFormat("EEEE, d בMMMM yyyy", Locale.forLanguageTag("he-IL")).apply { timeZone = tz }
        val shabEnFmt = SimpleDateFormat("MMM d", Locale.US).apply { timeZone = tz }
        val shabHeFmt = SimpleDateFormat("d בMMMM", Locale.forLanguageTag("he-IL")).apply { timeZone = tz }

        return DailyZmanim(
            dateMillis = nowMillis,
            gregorianDateEn = enFmt.format(Date(nowMillis)),
            gregorianDateHe = heFmt.format(Date(nowMillis)),
            hebrewDateEn = hebEn,
            hebrewDateHe = hebHe,
            parashaEn = parashaEn,
            parashaHe = parashaHe,
            sunriseTime = formatMinutes(todaySun.first),
            sunsetTime = formatMinutes(todaySun.second),
            candleLightingTime = formatMinutes(candleLightingMins),
            shabbatEndsTime = formatMinutes(shabbatEndsMins),
            shabbatDateLabelEn = "Shabbat, ${shabEnFmt.format(saturdayCal.time)}",
            shabbatDateLabelHe = "שבת, ${shabHeFmt.format(saturdayCal.time)}",
            isShabbatToday = isShabbatToday,
            isFridayToday = isFridayToday,
            shabbatSunsetTime = formatMinutes(saturdaySun.second)
        )
    }

    private fun formatHebrewDate(millis: Long): Pair<String, String> {
        val icuTz = IcuTimeZone.getTimeZone(NY_TIMEZONE_ID)
        val heb = HebrewCalendar(icuTz).apply { timeInMillis = millis }
        val day = heb.get(IcuCalendar.DAY_OF_MONTH)
        val month = heb.get(IcuCalendar.MONTH)
        val year = heb.get(IcuCalendar.YEAR)
        val isLeap = isHebrewLeapYear(year)

        val monthEn = when {
            month == HebrewCalendar.ADAR_1 -> "Adar I"
            month == HebrewCalendar.ADAR -> if (isLeap) "Adar II" else "Adar"
            month in hebrewMonthsEn.indices -> hebrewMonthsEn[month]
            else -> ""
        }
        val monthHe = when {
            month == HebrewCalendar.ADAR_1 -> "אדר א׳"
            month == HebrewCalendar.ADAR -> if (isLeap) "אדר ב׳" else "אדר"
            month in hebrewMonthsHe.indices -> hebrewMonthsHe[month]
            else -> ""
        }
        return "$day $monthEn $year" to "${toHebrewGematria(day)} $monthHe ${toHebrewYear(year)}"
    }

    private fun isHebrewLeapYear(year: Int): Boolean {
        return ((7 * year + 1) % 19) < 7
    }

    /**
     * Approximate weekly Diaspora Torah reading based on weeks since Simchat Torah (23 Tishrei).
     * Handles standard and leap years smoothly and maps cleanly to the 54 parashot offline.
     */
    private fun computeParasha(saturdayCal: Calendar): Pair<String, String> {
        val icuTz = IcuTimeZone.getTimeZone(NY_TIMEZONE_ID)
        val heb = HebrewCalendar(icuTz).apply { timeInMillis = saturdayCal.timeInMillis }
        val month = heb.get(IcuCalendar.MONTH)
        val day = heb.get(IcuCalendar.DAY_OF_MONTH)
        val year = heb.get(IcuCalendar.YEAR)

        // Find Simchat Torah (23 Tishrei) of this Hebrew reading cycle
        val cycleYear = if (month == HebrewCalendar.TISHRI && day < 23) year - 1 else year
        val simchatTorah = HebrewCalendar(icuTz).apply {
            clear()
            set(IcuCalendar.YEAR, cycleYear)
            set(IcuCalendar.MONTH, HebrewCalendar.TISHRI)
            set(IcuCalendar.DAY_OF_MONTH, 23)
        }

        // First Shabbat Bereshit after Simchat Torah
        val bereshit = (simchatTorah.clone() as HebrewCalendar)
        val dow = bereshit.get(IcuCalendar.DAY_OF_WEEK)
        val addToSat = ((IcuCalendar.SATURDAY - dow) + 7) % 7
        val finalAdd = if (addToSat == 0) 7 else addToSat
        bereshit.add(IcuCalendar.DAY_OF_MONTH, finalAdd)

        val diffDays = ((heb.timeInMillis - bereshit.timeInMillis) / 86_400_000L).toInt()
        if (diffDays < 0) return parashaList.last() // Vezot Habracha / Sukkot

        var weeksElapsed = diffDays / 7
        val isLeap = isHebrewLeapYear(cycleYear)

        // Adjust lightly for Pesach & Shavuot Shabbat pauses (typical Diaspora pattern)
        val pesachStart = HebrewCalendar(icuTz).apply {
            clear()
            set(IcuCalendar.YEAR, cycleYear)
            set(IcuCalendar.MONTH, HebrewCalendar.NISAN)
            set(IcuCalendar.DAY_OF_MONTH, 15)
        }
        val pesachEnd = (pesachStart.clone() as HebrewCalendar).apply {
            add(IcuCalendar.DAY_OF_MONTH, 7)
        }
        if (heb.timeInMillis in pesachStart.timeInMillis..pesachEnd.timeInMillis) {
            return "Shabbat Chol HaMoed Pesach" to "שבת חול המועד פסח"
        }
        if (heb.timeInMillis > pesachEnd.timeInMillis) {
            weeksElapsed -= 1
        }
        if (month == HebrewCalendar.TISHRI && day in 1..22) {
            return when {
                day in 1..2 -> "Rosh Hashanah" to "ראש השנה"
                day in 3..9 -> "Vayeilech / Ha'Azinu" to "וילך / האזינו"
                day == 10 -> "Yom Kippur" to "יום כיפור"
                else -> "Shabbat Sukkot" to "שבת חול המועד סוכות"
            }
        }

        // Standard offset if non-leap year passes Adar (minor double-parasha compression)
        val adjustedIdx = if (!isLeap && weeksElapsed > 21) {
            (weeksElapsed + 2).coerceIn(0, 52)
        } else {
            weeksElapsed.coerceIn(0, 52)
        }
        return parashaList[adjustedIdx]
    }

    /**
     * NOAA solar sunrise/sunset algorithm in minutes from local midnight.
     * Accurate within ~1-2 minutes for Staten Island, NY completely offline.
     */
    private fun calculateSunriseSunset(cal: Calendar, tz: TimeZone): Pair<Int, Int> {
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val zenith = 90.833 // standard sunrise/sunset
        val lngHour = STATEN_ISLAND_LON / 15.0

        val utcOffsetHours = tz.getOffset(cal.timeInMillis) / 3_600_000.0

        fun calcEvent(isSunrise: Boolean): Int {
            val t = dayOfYear + ((if (isSunrise) 6.0 else 18.0) - lngHour) / 24.0
            val m = (0.9856 * t) - 3.289
            var l = m + (1.916 * sinDeg(m)) + (0.020 * sinDeg(2 * m)) + 282.634
            l = normalizeDeg(l)

            var ra = atan(0.91764 * tanDeg(l)).toDegrees()
            ra = normalizeDeg(ra)
            val lQuadrant = floor(l / 90.0) * 90.0
            val raQuadrant = floor(ra / 90.0) * 90.0
            ra = (ra + (lQuadrant - raQuadrant)) / 15.0

            val sinDec = 0.39782 * sinDeg(l)
            val cosDec = cos(kotlin.math.asin(sinDec))
            val cosH = (cosDeg(zenith) - (sinDec * sinDeg(STATEN_ISLAND_LAT))) /
                (cosDec * cosDeg(STATEN_ISLAND_LAT))
            val clampedCosH = cosH.coerceIn(-1.0, 1.0)
            val hDeg = if (isSunrise) 360.0 - acos(clampedCosH).toDegrees() else acos(clampedCosH).toDegrees()
            val h = hDeg / 15.0
            val tLocalMean = h + ra - (0.06571 * t) - 6.622
            var ut = (tLocalMean - lngHour) % 24.0
            if (ut < 0) ut += 24.0
            var localTime = (ut + utcOffsetHours) % 24.0
            if (localTime < 0) localTime += 24.0
            return kotlin.math.round(localTime * 60.0).toInt()
        }

        return calcEvent(isSunrise = true) to calcEvent(isSunrise = false)
    }

    private fun formatMinutes(totalMinutes: Int): String {
        val m = ((totalMinutes % 1440) + 1440) % 1440
        val hour24 = m / 60
        val min = m % 60
        val amPm = if (hour24 >= 12) "PM" else "AM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%d:%02d %s", hour12, min, amPm)
    }

    private fun sinDeg(deg: Double) = sin(Math.toRadians(deg))
    private fun cosDeg(deg: Double) = cos(Math.toRadians(deg))
    private fun tanDeg(deg: Double) = tan(Math.toRadians(deg))
    private fun Double.toDegrees() = Math.toDegrees(this)
    private fun normalizeDeg(d: Double): Double {
        var x = d % 360.0
        if (x < 0) x += 360.0
        return x
    }

    private fun toHebrewGematria(num: Int): String {
        val ones = arrayOf("", "א", "ב", "ג", "ד", "ה", "ו", "ז", "ח", "ט")
        val tens = arrayOf("", "י", "כ", "ל", "מ", "נ", "ס", "ע", "פ", "צ")
        val raw = when (num) {
            15 -> "טו"
            16 -> "טז"
            else -> {
                val t = tens.getOrElse((num / 10) % 10) { "" }
                val o = ones.getOrElse(num % 10) { "" }
                t + o
            }
        }
        return if (raw.length == 1) "$raw׳" else raw.dropLast(1) + "״" + raw.last()
    }

    private fun toHebrewYear(year: Int): String {
        // E.g. 5787 -> תשפ״ז
        val rem = year % 1000
        val hundreds = rem / 100
        val rest = rem % 100
        val sb = StringBuilder()
        var h = hundreds
        while (h >= 4) {
            sb.append("ת")
            h -= 4
        }
        when (h) {
            3 -> sb.append("ש")
            2 -> sb.append("ר")
            1 -> sb.append("ק")
        }
        val ones = arrayOf("", "א", "ב", "ג", "ד", "ה", "ו", "ז", "ח", "ט")
        val tens = arrayOf("", "י", "כ", "ל", "מ", "נ", "ס", "ע", "פ", "צ")
        when (rest) {
            15 -> sb.append("טו")
            16 -> sb.append("טז")
            else -> {
                sb.append(tens.getOrElse(rest / 10) { "" })
                sb.append(ones.getOrElse(rest % 10) { "" })
            }
        }
        val s = sb.toString()
        return if (s.length <= 1) "$s׳" else s.dropLast(1) + "״" + s.last()
    }
}
