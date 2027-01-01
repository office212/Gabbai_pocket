package com.pocketshul.gabbai.data

import com.pocketshul.gabbai.core.AdarCustom
import com.pocketshul.gabbai.core.HebrewDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LedgerTest {
    private fun entry(amount: Long, paid: Long = 0) = LedgerEntry(congregantId = 1, amountCents = amount, paidCents = paid, day = 0, createdAt = 0)

    @Test
    fun `totals add up with partial payments`() {
        val totals = Totals.of(listOf(entry(18_000), entry(10_100, 10_100), entry(3_333, 1_111), entry(0)))
        assertEquals(Totals(pledged = 31_433, paid = 11_211, open = 20_222, count = 4), totals)
        assertEquals(totals.pledged, totals.paid + totals.open)
        assertEquals(0f, Totals.of(emptyList()).paidFraction)
        assertFalse(entry(0).isOpen)
        assertTrue(entry(2, 1).isOpen)
    }

    @Test
    fun `a million small amounts do not drift`() {
        assertEquals(1_000_000L * 1999, Totals.of(List(1_000_000) { entry(1999) }).pledged)
    }

    @Test
    fun `amounts are parsed the way people write them`() {
        val good = mapOf(
            "19.99" to 1999L, "1,234.50" to 123_450L, "1.234,50" to 123_450L, "12,5" to 1250L, "1,800" to 180_000L, "₪ 180" to 18_000L,
            "$52" to 5200L, "0.29" to 29L, "" to 0L, "1.15" to 115L, "1,234,567" to 123_456_700L,
        )
        good.forEach { (text, cents) -> assertEquals(text, cents, Money.parse(text)) }
        listOf("abc", "-5", "1.2.3", "12x", "$", "99999999999999").forEach { assertNull(it, Money.parse(it)) }
        for (cents in 0L..20_000L) assertEquals(cents, Money.parse(Money.plain(cents)))
    }

    @Test
    fun `amounts are shown with grouping and without losing cents`() {
        assertEquals("\u2066$1,234,567.05\u2069", Money.format(123_456_705, "$"))
        assertEquals("\u2066₪180\u2069", Money.format(18_000, "₪"))
    }

    @Test
    fun `search matches any word in either language`() {
        val person = Person(1, "David Cohen", "דוד כהן", "David ben Shlomo", "555-0117", createdAt = 0)
        listOf("cohen", "דוד", "david 0117", "Shlomo coh", "").forEach { assertTrue(it, person.matches(it)) }
        assertFalse(person.matches("david levi"))
    }

    // ---- Shabbat filtering and scheduling --------------------------------------------------------------------

    private fun notice(id: Long, shabbat: Boolean = true, pinned: Boolean = false, start: Long? = null, end: Long? = null) =
        Announcement(id, "T$id", "", showOnShabbat = shabbat, isPinned = pinned, startDay = start, endDay = end, createdAt = 0, updatedAt = id)

    @Test
    fun `Shabbat shows marked and scheduled notices, pinned first`() {
        val all = listOf(
            notice(1), notice(2, shabbat = false, pinned = true), notice(3, pinned = true), notice(4, start = 101), notice(5, end = 99), notice(6, start = 100, end = 100), notice(7, end = 101, start = 101),
        )
        assertEquals(listOf(3L, 6L, 1L), Notices.forShabbat(all, listOf(100)).map { it.id })
        // A two-day span includes what is scheduled for either day.
        assertEquals(listOf(3L, 7L, 6L, 4L, 1L), Notices.forShabbat(all, listOf(100, 101)).map { it.id })
        assertEquals(listOf(3L, 2L, 6L, 1L), Notices.on(all, 100).map { it.id })
    }

    @Test
    fun `a notice in one language still shows in the other`() {
        val notice = Announcement(1, "", "", "קידוש", "מוזמנים", createdAt = 0, updatedAt = 0)
        assertEquals("קידוש", notice.title(hebrew = false))
        assertEquals("מוזמנים", notice.body(hebrew = false))
    }

    // ---- Yahrzeits -------------------------------------------------------------------------------------------

    @Test
    fun `upcoming events are sorted and count the years`() {
        val today = LocalDate.of(2027, 1, 1).toEpochDay() // 22 Tevet 5787
        val events = listOf(
            LifeEvent(1, LifeEventKind.YAHRZEIT, "A", year = 5770, month = 10, day = 21),
            LifeEvent(2, LifeEventKind.YAHRZEIT, "B", year = 5780, month = 10, day = 22),
            LifeEvent(3, LifeEventKind.BIRTHDAY, "C", year = 5787, month = 10, day = 1),
        )
        val upcoming = LifeEvents.upcoming(events, today, AdarCustom.SECOND)
        assertEquals(listOf(2L, 3L, 1L), upcoming.map { it.event.id })
        assertEquals(listOf(7, 1, 18), upcoming.map { it.years })
        assertEquals(today, upcoming.first().day)
        assertEquals(HebrewDate(5788, 10, 21), HebrewDate.of(upcoming.last().day))
    }

    @Test
    fun `version 1 times become rules`() {
        assertEquals(405, LegacyTimes.minuteOfDay("6:45 AM"))
        assertEquals(16 * 60 + 25, LegacyTimes.minuteOfDay("4:25 PM"))
        assertEquals(0, LegacyTimes.minuteOfDay("12:00 am"))
        assertEquals(18 * 60 + 5, LegacyTimes.minuteOfDay("18:05"))
        listOf("after Musaf", "25:00", "13:00 PM", "").forEach { assertNull(it, LegacyTimes.minuteOfDay(it)) }
        val rules = LegacyTimes.toRules(mapOf("weekday_shacharit" to "6:15 AM", "shabbat_seudah" to "soon"), 7)
        assertEquals(6 * 60 + 15, rules.first().minutes)
        assertTrue(rules.all { it.placeId == 7L })
        assertEquals(1, rules.count { it.service == com.pocketshul.gabbai.core.Service.SHACHARIT && it.days and 1 != 0 })
    }
}
