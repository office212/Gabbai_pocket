package com.pocketshul.gabbai.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class CalendarTest {
    private val jerusalem = Place(1, "Jerusalem", "ירושלים", 31.778, 35.235, 754.0, "Asia/Jerusalem", candleMinutes = 40)
    private val newYork = Place(2, "Brooklyn", "ברוקלין", 40.650, -73.950, 15.0, "America/New_York")
    private val london = Place(3, "London", "לונדון", 51.509, -0.126, 25.0, "Europe/London")
    private val tromso = Place(4, "Tromsø", "", 69.649, 18.956, 0.0, "Europe/Oslo")

    private fun Place.at(text: String): Instant = LocalDateTime.parse(text).atZone(zone).toInstant()
    private fun Instant?.clock(place: Place): String = this!!.atZone(place.zone).let { "%02d:%02d".format(it.hour, it.minute) }
    private fun day(text: String): LocalDate = LocalDate.parse(text)

    // ---- Published times (hebcal.com), to the minute ---------------------------------------------------------

    @Test
    fun `candle lighting agrees with published times`() {
        val minhag = Minhag()
        assertEquals("16:06", DayZmanim(day("2027-01-01"), jerusalem, minhag).candles.clock(jerusalem))
        assertEquals("16:21", DayZmanim(day("2027-01-01"), newYork, minhag).candles.clock(newYork))
        assertEquals("15:43", DayZmanim(day("2027-01-01"), london, minhag).candles.clock(london))
    }

    @Test
    fun `daylight saving is taken from the place, not the device`() {
        // The United States and Israel change clocks on different dates.
        assertEquals(-5 * 3600, newYork.zone.rules.getOffset(newYork.at("2027-03-13T12:00")).totalSeconds)
        val before = DayZmanim(day("2027-03-13"), newYork, Minhag()).sunset!!.atZone(newYork.zone).toLocalTime()
        val after = DayZmanim(day("2027-03-14"), newYork, Minhag()).sunset!!.atZone(newYork.zone).toLocalTime()
        assertEquals(61, java.time.Duration.between(before, after).toMinutes())
    }

    @Test
    fun `polar night and midnight sun give no time instead of a wrong one`() {
        assertNull(DayZmanim(day("2027-01-01"), tromso, Minhag()).sunset)
        assertNull(DayZmanim(day("2027-06-21"), tromso, Minhag()).candles)
        val calendar = ShulCalendar(tromso, Minhag(), ShulCalendar.suggestedRules(4))
        assertTrue(calendar.prayers(day("2027-06-21")).any { it.time == null })
        assertEquals(day("2027-06-26"), calendar.restSpan(tromso.at("2027-06-21T12:00")).first)
        calendar.nextPrayer(tromso.at("2027-06-21T12:00"))
        calendar.nextLighting(tromso.at("2027-06-21T12:00"))
    }

    @Test
    fun `places beside the date line get the right civil day`() {
        for ((lat, lon, zone) in listOf(Triple(-13.83, -171.77, "Pacific/Apia"), Triple(1.87, -157.4, "Pacific/Kiritimati"), Triple(-21.13, -175.2, "Pacific/Tongatapu"), Triple(51.88, -176.65, "America/Adak"))) {
            val place = Place(name = zone, latitude = lat, longitude = lon, zoneId = zone)
            val date = day("2027-05-05")
            val zmanim = DayZmanim(date, place, Minhag())
            listOf(zmanim.sunrise, zmanim.midday, zmanim.sunset).forEach { assertEquals(zone, date, it!!.atZone(place.zone).toLocalDate()) }
        }
    }

    // ---- Hebrew date -----------------------------------------------------------------------------------------

    @Test
    fun `the Hebrew date changes at sunset`() {
        val calendar = ShulCalendar(newYork, Minhag())
        assertEquals(HebrewDate(5787, HebrewDate.TEVET, 22), calendar.hebrewDate(newYork.at("2027-01-01T12:00")))
        assertEquals(HebrewDate(5787, HebrewDate.TEVET, 23), calendar.hebrewDate(newYork.at("2027-01-01T17:30")))
        assertEquals("כ״ב בטבת תשפ״ז", HebrewText.format(HebrewDate(5787, 10, 22), hebrew = true))
    }

    @Test
    fun `numerals avoid the divine name and mark single letters`() {
        assertEquals("ט״ו", HebrewText.numeral(15))
        assertEquals("ט״ז", HebrewText.numeral(16))
        assertEquals("א׳", HebrewText.numeral(1))
        assertEquals("ל׳", HebrewText.numeral(30))
        assertEquals("תשפ״ז", HebrewText.year(5787))
        assertEquals("תת״א", HebrewText.year(5801))
        assertEquals("ו׳ אלפים", HebrewText.year(6000))
    }

    @Test
    fun `yahrzeits follow the rules for short months and leap years`() {
        fun yahrzeit(origin: HebrewDate, year: Int, custom: AdarCustom = AdarCustom.SECOND) =
            HebrewDate.of(Anniversaries.yahrzeit(origin, year, custom)).let { it.month to it.day }
        val leap = 5787
        val common = 5788
        assertTrue(HebrewDate.isLeap(leap) && !HebrewDate.isLeap(common))
        // Died in a common year's Adar.
        assertEquals(12 to 7, yahrzeit(HebrewDate(5786, 12, 7), leap, AdarCustom.FIRST))
        assertEquals(13 to 7, yahrzeit(HebrewDate(5786, 12, 7), leap, AdarCustom.SECOND))
        // Died in Adar II: the last month of the year.
        assertEquals(12 to 7, yahrzeit(HebrewDate(leap, 13, 7), common))
        // Died in Adar I: Adar I again in a leap year, Adar otherwise; the 30th falls back to 30 Shevat.
        assertEquals(12 to 7, yahrzeit(HebrewDate(leap, 12, 7), 5790))
        assertEquals(11 to 30, yahrzeit(HebrewDate(leap, 12, 30), common))
        // Died 30 Kislev and the next year had no such day: the last day of Kislev from then on.
        val year = (5780..5830).first { HebrewDate.daysInMonth(it, 9) == 30 && HebrewDate.daysInMonth(it + 1, 9) == 29 }
        assertEquals(9 to 29, yahrzeit(HebrewDate(year, 9, 30), year + 1))
        val longAgain = (year + 2..year + 20).first { HebrewDate.daysInMonth(it, 9) == 30 }
        assertEquals(9 to 30, yahrzeit(HebrewDate(year, 9, 30), longAgain))
        // Died 30 Kislev and the next year did have one: in short years it moves on to 1 Tevet.
        val other = (5780..5830).first { HebrewDate.daysInMonth(it, 9) == 30 && HebrewDate.daysInMonth(it + 1, 9) == 30 }
        val short = (other + 2..other + 20).first { HebrewDate.daysInMonth(it, 9) == 29 }
        assertEquals(10 to 1, yahrzeit(HebrewDate(other, 9, 30), short))
    }

    // ---- Parasha, Israel and diaspora ------------------------------------------------------------------------

    @Test
    fun `parasha in 5787, including weeks where Israel is ahead`() {
        val dates = mapOf("2027-01-02" to "Shemot", "2027-01-30" to "Yitro", "2027-10-09" to "Haazinu")
        dates.forEach { (date, name) -> assertEquals(name, Parasha.on(day(date).toEpochDay(), israel = false)!!.name(false)) }
        // 8th day of Pesach 5786 was not Shabbat, but in 5782 it was: Israel read Acharei Mot a week early.
        assertNull(Parasha.on(day("2022-04-23").toEpochDay(), israel = false))
        assertEquals("Acharei Mot", Parasha.on(day("2022-04-23").toEpochDay(), israel = true)!!.name(false))
    }

    @Test
    fun `reading moves on when Shabbat ends`() {
        val calendar = ShulCalendar(newYork, Minhag())
        assertEquals("Shemot", calendar.reading(newYork.at("2027-01-02T12:00")).second.name(false))
        assertEquals("Vaera", calendar.reading(newYork.at("2027-01-02T20:00")).second.name(false))
    }

    // ---- Shabbat and Yom Tov spans ---------------------------------------------------------------------------

    @Test
    fun `an ordinary Shabbat has one lighting and ends Saturday night`() {
        val calendar = ShulCalendar(newYork, Minhag())
        for (moment in listOf("2026-12-27T10:00", "2027-01-01T17:00", "2027-01-02T17:00")) {
            val span = calendar.restSpan(newYork.at(moment))
            assertEquals(listOf(day("2027-01-02")), span.days)
            assertEquals("16:21", span.start.clock(newYork))
            assertEquals("17:22", span.end.clock(newYork))
        }
        assertEquals(day("2027-01-09"), calendar.restSpan(newYork.at("2027-01-02T17:30")).first)
        assertTrue(calendar.isRestTime(newYork.at("2027-01-01T16:30")))
        assertFalse(calendar.isRestTime(newYork.at("2027-01-01T16:00")))
    }

    @Test
    fun `a three day Yom Tov lights after nightfall, except for Shabbat`() {
        // Rosh Hashanah 5785: Thursday and Friday, running into Shabbat.
        val span = ShulCalendar(newYork, Minhag()).restSpan(newYork.at("2024-10-01T12:00"))
        assertEquals(listOf("2024-10-03", "2024-10-04", "2024-10-05").map(::day), span.days)
        assertEquals(listOf(false, true, false), span.lightings.map { it.afterNightfall })
        val sunsetFriday = DayZmanim(day("2024-10-04"), newYork, Minhag()).sunset!!
        assertEquals(sunsetFriday.minusSeconds(18 * 60), span.lightings[2].time)
        assertEquals(listOf(Holiday.ROSH_HASHANAH), span.holidays())
    }

    @Test
    fun `one day of Yom Tov in Israel, two in the diaspora`() {
        val moment = "2027-06-09T12:00" // eve of Shavuot 5787
        assertEquals(1, ShulCalendar(jerusalem, Minhag()).restSpan(jerusalem.at(moment)).days.count { Holidays.isYomTov(it.toEpochDay(), true) })
        assertEquals(2, ShulCalendar(newYork, Minhag()).restSpan(newYork.at(moment)).days.count { Holidays.isYomTov(it.toEpochDay(), false) })
        assertEquals(1, ShulCalendar(newYork, Minhag(holidays = RegionRule.ISRAEL)).let { c -> c.restSpan(newYork.at(moment)).days.count { Holidays.isYomTov(it.toEpochDay(), true) } })
    }

    // ---- Switching location ----------------------------------------------------------------------------------

    @Test
    fun `switching place changes every time and leaves nothing behind`() {
        val rules = ShulCalendar.suggestedRules(1) + ShulCalendar.suggestedRules(2)
        val now = Instant.parse("2027-01-01T10:00:00Z")
        val here = ShulCalendar(jerusalem, Minhag(), rules)
        val there = ShulCalendar(newYork, Minhag(), rules)
        assertNotEquals(here.restSpan(now).start, there.restSpan(now).start)
        assertEquals("16:06", here.restSpan(now).start.clock(jerusalem))
        assertEquals("16:21", there.restSpan(now).start.clock(newYork))
        assertTrue(here.rules.all { it.placeId == 1L } && there.rules.all { it.placeId == 2L })
        // The same instant can be a different civil day.
        val late = Instant.parse("2027-01-01T23:30:00Z")
        assertEquals(day("2027-01-02"), here.today(late))
        assertEquals(day("2027-01-01"), there.today(late))
        // And returning gives exactly the first answer again.
        assertEquals(here.restSpan(now), ShulCalendar(jerusalem, Minhag(), rules).restSpan(now))
    }

    // ---- Prayer rules ----------------------------------------------------------------------------------------

    private fun rule(id: Long, service: Service, days: Int, minutes: Int, anchor: Anchor = Anchor.FIXED) =
        PrayerRule(id, 2, service, days = days, anchor = anchor, minutes = minutes)

    private fun List<PrayerTime>.of(service: Service) =
        filter { it.rule.service == service && !it.cancelled }.map { it.time!!.toLocalTime().toString() }

    @Test
    fun `special days replace the weekday rule of the same service only`() {
        val calendar = ShulCalendar(
            newYork, Minhag(),
            listOf(
                rule(1, Service.SHACHARIT, Days.WEEKDAYS, 7 * 60), rule(2, Service.SHACHARIT, Days.ROSH_CHODESH, 6 * 60 + 30),
                rule(3, Service.SHACHARIT, Days.SHABBAT, 8 * 60 + 30), rule(4, Service.ARVIT, Days.WEEKDAYS, 20 * 60),
                rule(5, Service.MINCHA, Days.FRIDAY, 0, Anchor.CANDLES), rule(6, Service.MINCHA, Days.SUN_TO_THU, 13 * 60),
            ),
        )
        assertEquals(listOf("07:00"), calendar.prayers(day("2027-01-04")).of(Service.SHACHARIT))
        val roshChodesh = calendar.prayers(day("2027-02-08")) // 1 Adar I
        assertEquals(listOf("06:30"), roshChodesh.of(Service.SHACHARIT))
        assertEquals(listOf("20:00"), roshChodesh.of(Service.ARVIT))
        // Yom Tov on a weekday falls back to Shabbat; its eve prays Mincha like a Friday.
        assertEquals(listOf("08:30"), calendar.prayers(day("2027-06-11")).of(Service.SHACHARIT))
        assertEquals(listOf("20:05"), calendar.prayers(day("2027-06-10")).of(Service.MINCHA))
    }

    @Test
    fun `zmanim based prayers follow the sun and round to the safe side`() {
        val calendar = ShulCalendar(newYork, Minhag(), ShulCalendar.suggestedRules(2).mapIndexed { i, r -> r.copy(id = i + 1L) })
        val winter = calendar.prayers(day("2027-01-06"))
        val summer = calendar.prayers(day("2027-07-07"))
        assertEquals(listOf("16:20"), winter.of(Service.MINCHA)) // sunset 16:43, less 20, rounded down
        assertEquals(listOf("20:05"), summer.of(Service.MINCHA)) // sunset 20:30
        val end = DayZmanim(day("2027-01-02"), newYork, Minhag()).shabbatEnd!!
        val arvit = calendar.prayers(day("2027-01-02")).first { it.rule.service == Service.ARVIT }.time!!.toInstant()
        assertTrue(arvit >= end && arvit < end.plusSeconds(5 * 60 + 60))
    }

    @Test
    fun `a one-week change lasts exactly one week`() {
        val rules = listOf(rule(1, Service.SHACHARIT, Days.WEEKDAYS, 7 * 60), rule(2, Service.MINCHA, Days.WEEKDAYS, 13 * 60))
        val week = ShulCalendar.weekStart(day("2027-01-05"))
        assertEquals(day("2027-01-03"), LocalDate.ofEpochDay(week))
        val calendar = ShulCalendar(newYork, Minhag(), rules, listOf(PrayerOverride(1, week, 6 * 60), PrayerOverride(2, week, null)))
        assertEquals(listOf("07:00"), calendar.prayers(day("2027-01-01")).of(Service.SHACHARIT))
        for (date in 3..8) assertEquals(listOf("06:00"), calendar.prayers(day("2027-01-0$date")).of(Service.SHACHARIT))
        assertEquals(listOf("07:00"), calendar.prayers(day("2027-01-10")).of(Service.SHACHARIT))
        assertEquals(emptyList<String>(), calendar.prayers(day("2027-01-05")).of(Service.MINCHA))
        assertEquals(listOf("13:00"), calendar.prayers(day("2027-01-10")).of(Service.MINCHA))
        // A cancelled prayer is never announced as the next one.
        assertEquals(Service.SHACHARIT, calendar.nextPrayer(newYork.at("2027-01-05T10:00"))!!.prayer.rule.service)
    }

    @Test
    fun `an unknown zone falls back to solar time instead of crashing`() {
        val place = Place(name = "X", latitude = 10.0, longitude = 30.0, zoneId = "Mars/Olympus")
        assertEquals(7200, place.zone.rules.getOffset(Instant.now()).totalSeconds)
        assertTrue(ZoneId.of("UTC").rules.isFixedOffset)
    }
}
