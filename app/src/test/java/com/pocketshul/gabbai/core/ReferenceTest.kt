package com.pocketshul.gabbai.core

import com.kosherjava.zmanim.ComplexZmanimCalendar
import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar
import com.kosherjava.zmanim.util.GeoLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.TimeZone
import kotlin.math.abs

/** Compares every calculation with KosherJava, an independent and widely trusted implementation. */
class ReferenceTest {

    private val places = listOf(
        place("Jerusalem", 31.778, 35.235, 754.0, "Asia/Jerusalem"),
        place("Eilat", 29.558, 34.952, 12.0, "Asia/Jerusalem"),
        place("Staten Island", 40.5795, -74.1502, 20.0, "America/New_York"),
        place("Los Angeles", 34.052, -118.244, 89.0, "America/Los_Angeles"),
        place("London", 51.509, -0.126, 25.0, "Europe/London"),
        place("Moscow", 55.752, 37.616, 144.0, "Europe/Moscow"),
        place("Melbourne", -37.814, 144.963, 25.0, "Australia/Melbourne"),
        place("Buenos Aires", -34.613, -58.377, 25.0, "America/Argentina/Buenos_Aires"),
        place("Mexico City", 19.428, -99.128, 2240.0, "America/Mexico_City"),
        place("Quito", -0.230, -78.525, 2850.0, "America/Guayaquil"),
        place("Auckland", -36.849, 174.763, 26.0, "Pacific/Auckland"),
        place("Honolulu", 21.307, -157.858, 18.0, "Pacific/Honolulu"),
    )

    @Test
    fun `zmanim match the reference within 20 seconds at every place through the year`() {
        val minhag = Minhag(
            candleMinutes = 18,
            shabbatEnd = Opinion(OpinionKind.DEGREES, 8.5),
            nightfall = Opinion(OpinionKind.DEGREES, 7.083),
            dawn = Opinion(OpinionKind.MINUTES, 72.0),
            misheyakir = Opinion(OpinionKind.DEGREES, 11.0),
        )
        var checked = 0
        for (place in places) for (elevated in listOf(false, true)) {
            var date = LocalDate.of(2026, 1, 1)
            while (date.year < 2028) {
                val reference = reference(place, date, elevated)
                val ours = DayZmanim(date, place, minhag.copy(useElevation = elevated))
                fun check(name: String, expected: Date?, actual: Instant?) {
                    assertEquals("$name existence, ${place.name} $date", expected == null, actual == null)
                    if (expected == null || actual == null) return
                    val seconds = abs(expected.time - actual.toEpochMilli()) / 1000.0
                    assertTrue("$name ${place.name} $date: off by $seconds s", seconds <= 20)
                    checked++
                }
                check("sunrise", if (elevated) reference.sunrise else reference.seaLevelSunrise, ours.sunrise)
                check("sunset", if (elevated) reference.sunset else reference.seaLevelSunset, ours.sunset)
                check("noon", reference.chatzos, ours.midday)
                check("misheyakir", reference.misheyakir11Degrees, ours.misheyakir)
                check("7.083", reference.tzaisGeonim7Point083Degrees, ours.nightfall)
                check("8.5", reference.tzaisGeonim8Point5Degrees, ours.shabbatEnd)
                check("candles", reference.candleLighting, ours.candles)
                check("72 minutes", reference.tzais72, ours.rabbenuTam)
                check("dawn", reference.alos72, ours.dawn)
                check("shema GRA", reference.sofZmanShmaGRA, ours[Anchor.SHEMA_GRA])
                check("shema MGA", reference.sofZmanShmaMGA72Minutes, ours[Anchor.SHEMA_MGA])
                check("tefila GRA", reference.sofZmanTfilaGRA, ours[Anchor.TEFILA_GRA])
                check("tefila MGA", reference.sofZmanTfilaMGA72Minutes, ours[Anchor.TEFILA_MGA])
                check("mincha gedola", reference.minchaGedolaGreaterThan30, ours[Anchor.MINCHA_GEDOLA])
                check("mincha ketana", reference.minchaKetana, ours[Anchor.MINCHA_KETANA])
                check("plag", reference.plagHamincha, ours[Anchor.PLAG])
                date = date.plusDays(9)
            }
        }
        assertTrue("Only $checked comparisons ran", checked > 25_000)
    }

    @Test
    fun `Hebrew dates match the reference for every day of three centuries`() {
        val reference = JewishCalendar()
        var date = LocalDate.of(1850, 1, 1)
        while (date.year < 2150) {
            reference.setDate(GregorianCalendar(date.year, date.monthValue - 1, date.dayOfMonth))
            val ours = HebrewDate.of(date)
            assertEquals(date.toString(), HebrewDate(reference.jewishYear, reference.jewishMonth, reference.jewishDayOfMonth), ours)
            assertEquals(date, ours.toLocalDate())
            date = date.plusDays(1)
        }
    }

    @Test
    fun `parasha matches the reference for a century in Israel and the diaspora`() {
        for (israel in listOf(true, false)) {
            val reference = JewishCalendar().apply { inIsrael = israel }
            var date = LocalDate.of(2000, 1, 1) // a Shabbat
            while (date.year < 2100) {
                reference.setDate(GregorianCalendar(date.year, date.monthValue - 1, date.dayOfMonth))
                val expected = reference.parshah
                val actual = Parasha.on(date.toEpochDay(), israel)
                if (expected == JewishCalendar.Parsha.NONE) {
                    assertEquals("$date israel=$israel", null, actual)
                } else {
                    assertNotNull("$date israel=$israel expected $expected", actual)
                    assertEquals("$date israel=$israel", PARSHIOT.getValue(expected.name), actual!!.first to actual.second)
                }
                date = date.plusDays(7)
            }
        }
    }

    @Test
    fun `holidays match the reference for a century in Israel and the diaspora`() {
        for (israel in listOf(true, false)) {
            val reference = JewishCalendar().apply { inIsrael = israel; isUseModernHolidays = true }
            var date = LocalDate.of(2000, 1, 1)
            while (date.year < 2100) {
                reference.setDate(GregorianCalendar(date.year, date.monthValue - 1, date.dayOfMonth))
                val ours = Holidays.on(date.toEpochDay(), israel)
                val kinds = ours.map { it.kind }
                val message = "$date israel=$israel $ours"
                assertEquals(message, reference.isYomTovAssurBemelacha, HolidayKind.YOM_TOV in kinds)
                assertEquals(message, reference.isCholHamoed, HolidayKind.CHOL_HAMOED in kinds)
                assertEquals(message, reference.isTaanis && reference.yomTovIndex != JewishCalendar.YOM_KIPPUR, HolidayKind.FAST in kinds)
                assertEquals(message, reference.isRoshChodesh, HolidayKind.ROSH_CHODESH in kinds)
                assertEquals(message, reference.isChanukah, ours.any { it.holiday == Holiday.CHANUKAH })
                assertEquals(message, reference.isPurim, ours.any { it.holiday == Holiday.PURIM })
                val modern = when (reference.yomTovIndex) {
                    JewishCalendar.YOM_HASHOAH -> Holiday.YOM_HASHOAH
                    JewishCalendar.YOM_HAZIKARON -> Holiday.YOM_HAZIKARON
                    JewishCalendar.YOM_HAATZMAUT -> Holiday.YOM_HAATZMAUT
                    JewishCalendar.YOM_YERUSHALAYIM -> Holiday.YOM_YERUSHALAYIM
                    else -> null
                }
                assertEquals(message, modern, ours.firstOrNull { it.kind == HolidayKind.MODERN }?.holiday)
                assertEquals(message, reference.dayOfOmer.coerceAtLeast(0), Holidays.omer(date.toEpochDay()))
                date = date.plusDays(1)
            }
        }
    }

    @Test
    fun `special Shabbatot match the reference for a century`() {
        val reference = JewishCalendar()
        var date = LocalDate.of(2000, 1, 1)
        while (date.year < 2100) {
            reference.setDate(GregorianCalendar(date.year, date.monthValue - 1, date.dayOfMonth))
            val expected = when (reference.specialShabbos.name) {
                "SHKALIM" -> "Shekalim"; "ZACHOR" -> "Zachor"; "PARA" -> "Parah"; "HACHODESH" -> "HaChodesh"
                "HAGADOL" -> "HaGadol"; "CHAZON" -> "Chazon"; "NACHAMU" -> "Nachamu"; "SHUVA" -> "Shuva"
                else -> null
            }
            val ours = Holidays.specialShabbat(date.toEpochDay()).map { it.first }
            assertEquals("$date $ours", expected, ours.firstOrNull { !it.startsWith("Mevarchim") })
            assertEquals("$date $ours", reference.isShabbosMevorchim, ours.any { it.startsWith("Mevarchim") })
            date = date.plusDays(7)
        }
    }

    private fun place(name: String, lat: Double, lon: Double, elevation: Double, zone: String) =
        Place(name = name, latitude = lat, longitude = lon, elevation = elevation, zoneId = zone)

    private fun reference(place: Place, date: LocalDate, elevated: Boolean): ComplexZmanimCalendar {
        val zone = TimeZone.getTimeZone(place.zoneId)
        return ComplexZmanimCalendar(GeoLocation(place.name, place.latitude, place.longitude, place.elevation, zone)).apply {
            isUseElevation = elevated
            calendar = Calendar.getInstance(zone).apply { clear(); set(date.year, date.monthValue - 1, date.dayOfMonth, 12, 0) }
        }
    }

    private companion object {
        /** KosherJava's names in cycle order, doubles included, mapped to our indices. */
        val PARSHIOT: Map<String, Pair<Int, Int?>> = buildMap {
            listOf(
                "BERESHIS", "NOACH", "LECH_LECHA", "VAYERA", "CHAYEI_SARA", "TOLDOS", "VAYETZEI", "VAYISHLACH", "VAYESHEV", "MIKETZ",
                "VAYIGASH", "VAYECHI", "SHEMOS", "VAERA", "BO", "BESHALACH", "YISRO", "MISHPATIM", "TERUMAH", "TETZAVEH", "KI_SISA",
                "VAYAKHEL", "PEKUDEI", "VAYIKRA", "TZAV", "SHMINI", "TAZRIA", "METZORA", "ACHREI_MOS", "KEDOSHIM", "EMOR", "BEHAR",
                "BECHUKOSAI", "BAMIDBAR", "NASSO", "BEHAALOSCHA", "SHLACH", "KORACH", "CHUKAS", "BALAK", "PINCHAS", "MATOS", "MASEI",
                "DEVARIM", "VAESCHANAN", "EIKEV", "REEH", "SHOFTIM", "KI_SEITZEI", "KI_SAVO", "NITZAVIM", "VAYEILECH", "HAAZINU",
            ).forEachIndexed { index, name -> put(name, index to null) }
            listOf(
                "VAYAKHEL_PEKUDEI" to 21, "TAZRIA_METZORA" to 26, "ACHREI_MOS_KEDOSHIM" to 28, "BEHAR_BECHUKOSAI" to 31,
                "CHUKAS_BALAK" to 38, "MATOS_MASEI" to 41, "NITZAVIM_VAYEILECH" to 50,
            ).forEach { (name, first) -> put(name, first to first + 1) }
        }
    }
}
