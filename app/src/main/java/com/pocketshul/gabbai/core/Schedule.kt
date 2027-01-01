package com.pocketshul.gabbai.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** One prayer on one day. [time] is null when its zman does not occur (far north or south). */
data class PrayerTime(
    val rule: PrayerRule,
    val date: LocalDate,
    val time: ZonedDateTime?,
    val changedThisWeek: Boolean = false,
    val cancelled: Boolean = false,
)

data class CandleLighting(val time: Instant?, val afterNightfall: Boolean, val forDate: LocalDate)

/** A run of consecutive days of Shabbat and Yom Tov. */
data class RestSpan(
    val days: List<LocalDate>,
    val lightings: List<CandleLighting>,
    val end: Instant?,
    val israel: Boolean,
) {
    val first: LocalDate get() = days.first()
    val last: LocalDate get() = days.last()
    val start: Instant? get() = lightings.first().time
    val hasShabbat: Boolean get() = days.any { Holidays.isShabbat(it.toEpochDay()) }

    /** Yom Tov names in this span, without repeats. */
    fun holidays(): List<Holiday> = days
        .flatMap { Holidays.on(it.toEpochDay(), israel) }
        .filter { it.kind == HolidayKind.YOM_TOV || it.kind == HolidayKind.CHOL_HAMOED }
        .map { it.holiday }.distinct()
}

data class NextPrayer(val prayer: PrayerTime, val at: Instant)

/**
 * The complete calendar for one place and one set of customs. Cheap to create and holds no mutable state besides a
 * small cache, so switching place simply means creating a new one: nothing can be left over from the old location.
 */
class ShulCalendar(
    val place: Place,
    val minhag: Minhag,
    rules: List<PrayerRule> = emptyList(),
    overrides: List<PrayerOverride> = emptyList(),
) {
    val rules = rules.filter { it.placeId == place.id && it.enabled }
    private val overrides = overrides.associateBy { it.ruleId to it.weekStart }
    private val israel = minhag.israelHolidays(place)
    private val zmanimCache = object : LinkedHashMap<LocalDate, DayZmanim>(16, .75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<LocalDate, DayZmanim>) = size > 24
    }

    fun zmanim(date: LocalDate): DayZmanim =
        synchronized(zmanimCache) { zmanimCache.getOrPut(date) { DayZmanim(date, place, minhag) } }

    fun today(now: Instant): LocalDate = now.atZone(place.zone).toLocalDate()

    /** The Hebrew date at [now]; it changes at sunset (at 18:00 where there is no sunset). */
    fun hebrewDate(now: Instant): HebrewDate {
        val date = today(now)
        val turn = zmanim(date).sunset ?: date.atTime(18, 0).atZone(place.zone).toInstant()
        return HebrewDate.of(date.toEpochDay() + if (now >= turn) 1 else 0)
    }

    fun isAfterSunset(now: Instant): Boolean = hebrewDate(now).epochDay != today(now).toEpochDay()

    fun holidays(date: LocalDate): List<HolidayDay> = Holidays.on(date.toEpochDay(), israel)
        .filter { minhag.modernHolidays || it.kind != HolidayKind.MODERN }

    fun isRestDay(date: LocalDate): Boolean = Holidays.isRestDay(date.toEpochDay(), israel)

    /** The reading for the current or coming Shabbat; moves on once Shabbat is over. */
    fun reading(now: Instant): Pair<LocalDate, Parasha.Reading> {
        val date = today(now)
        val over = Holidays.isShabbat(date.toEpochDay()) && zmanim(date).shabbatEnd?.let { now >= it } == true
        val (day, reading) = Parasha.upcoming(date.toEpochDay() + if (over) 1 else 0, minhag.israelParasha(place))
        return LocalDate.ofEpochDay(day) to reading
    }

    fun readingOn(date: LocalDate): Parasha.Reading? = Parasha.on(date.toEpochDay(), minhag.israelParasha(place))

    /** The Shabbat/Yom Tov in progress at [now], or the next one. */
    fun restSpan(now: Instant): RestSpan {
        var day = today(now)
        // Nightfall can come after midnight far north, so yesterday's span may still be running.
        if (isRestDay(day.minusDays(1))) spanContaining(day.minusDays(1)).let { if (it.end != null && now < it.end) return it }
        while (true) {
            if (isRestDay(day)) {
                val span = spanContaining(day)
                val end = span.end ?: span.last.plusDays(1).atStartOfDay(place.zone).toInstant()
                if (now < end) return span
                day = span.last
            }
            day = day.plusDays(1)
        }
    }

    fun isRestTime(now: Instant): Boolean {
        val span = restSpan(now)
        val start = span.start ?: span.first.atStartOfDay(place.zone).toInstant()
        return now >= start
    }

    fun spanContaining(date: LocalDate): RestSpan {
        var first = date
        while (isRestDay(first.minusDays(1))) first = first.minusDays(1)
        val days = generateSequence(first) { it.plusDays(1) }.takeWhile { isRestDay(it) }.toList()
        val lightings = days.mapIndexed { index, day ->
            val eve = zmanim(day.minusDays(1))
            val afterNightfall = index > 0 && !Holidays.isShabbat(day.toEpochDay())
            CandleLighting(if (afterNightfall) eve.shabbatEnd else eve.candles, afterNightfall, day)
        }
        return RestSpan(days, lightings, zmanim(days.last()).shabbatEnd, israel)
    }

    /** The next moment to light, looking past lightings that have gone by. */
    fun nextLighting(now: Instant): CandleLighting? {
        var span = restSpan(now)
        repeat(3) {
            span.lightings.firstOrNull { it.time != null && it.time > now }?.let { return it }
            span = restSpan((span.end ?: now).plusSeconds(1).coerceAtLeast(span.last.plusDays(1).atStartOfDay(place.zone).toInstant()))
        }
        return null
    }

    // ---- Prayer times ------------------------------------------------------------------------------------------

    fun prayers(date: LocalDate): List<PrayerTime> {
        val scopes = scopes(date)
        val weekStart = weekStart(date)
        return Service.entries.flatMap { service ->
            val candidates = rules.filter { it.service == service }
            // The most specific kind of day that has a rule for this service wins outright.
            val scope = scopes(service, scopes).firstOrNull { flag -> candidates.any { it.days and flag != 0 } }
            if (scope == null) emptyList() else candidates.filter { it.days and scope != 0 }
        }.map { rule ->
            val override = overrides[rule.id to weekStart]
            when {
                override == null -> PrayerTime(rule, date, time(rule, date))
                override.minuteOfDay == null ->
                    PrayerTime(rule, date, time(rule, date), changedThisWeek = true, cancelled = true)
                else -> PrayerTime(rule, date, clock(date, override.minuteOfDay), changedThisWeek = true)
            }
        }.sortedWith(compareBy(nullsLast()) { it.time })
    }

    fun nextPrayer(now: Instant): NextPrayer? {
        val today = today(now)
        for (offset in 0L..8L) {
            prayers(today.plusDays(offset)).forEach { prayer ->
                val at = prayer.time?.toInstant()
                if (at != null && !prayer.cancelled && at > now) return NextPrayer(prayer, at)
            }
        }
        return null
    }

    fun time(rule: PrayerRule, date: LocalDate): ZonedDateTime? {
        if (rule.anchor == Anchor.FIXED) return clock(date, rule.minutes)
        val zmanim = zmanim(date)
        val base = if (rule.anchor == Anchor.MINCHA_RULE && isEveOfRest(date)) zmanim[minhag.fridayMincha] else zmanim[rule.anchor]
        return base?.plus(Duration.ofMinutes(rule.minutes.toLong()))?.atZone(place.zone)?.let { round(it, rule.anchor) }
    }

    private fun isEveOfRest(date: LocalDate) = !isRestDay(date) && isRestDay(date.plusDays(1))

    /** Rounded towards earlier, except prayers that wait for nightfall, which are rounded towards later. */
    private fun round(time: ZonedDateTime, anchor: Anchor): ZonedDateTime {
        val step = minhag.roundTo.coerceIn(1, 30)
        val waits = when (anchor) {
            Anchor.MAARIV_RULE -> minhag.maariv.anchor
            else -> anchor
        } in setOf(Anchor.NIGHTFALL, Anchor.SHABBAT_END, Anchor.RABBENU_TAM)
        val minute = if (waits) ZmanRounding.up(time) else ZmanRounding.down(time)
        val excess = minute.minute % step
        return when {
            excess == 0 -> minute
            waits -> minute.plusMinutes((step - excess).toLong())
            else -> minute.minusMinutes(excess.toLong())
        }
    }

    private fun clock(date: LocalDate, minuteOfDay: Int): ZonedDateTime =
        date.atTime(LocalTime.ofSecondOfDay(Math.floorMod(minuteOfDay, 1440) * 60L)).atZone(place.zone)

    private fun scopes(date: LocalDate): List<Int> {
        val kinds = Holidays.on(date.toEpochDay(), israel).map { it.kind }
        val weekday = 1 shl Holidays.weekday(date.toEpochDay())
        return when {
            HolidayKind.YOM_TOV in kinds -> listOf(Days.YOM_TOV, Days.SHABBAT)
            weekday == Days.SHABBAT -> listOf(Days.SHABBAT)
            else -> buildList {
                if (HolidayKind.CHOL_HAMOED in kinds) add(Days.CHOL_HAMOED)
                if (HolidayKind.FAST in kinds) add(Days.FAST)
                if (isEveOfRest(date) && weekday != Days.FRIDAY) add(Days.EREV_YOM_TOV)
                if (HolidayKind.ROSH_CHODESH in kinds) add(Days.ROSH_CHODESH)
                add(weekday)
            }
        }
    }

    /** On a weekday eve of Yom Tov the evening prayers follow Friday's rules unless the eve has its own. */
    private fun scopes(service: Service, scopes: List<Int>): List<Int> =
        if (Days.EREV_YOM_TOV in scopes && (service == Service.MINCHA || service == Service.ARVIT)) {
            listOf(Days.EREV_YOM_TOV, Days.FRIDAY) + scopes
        } else {
            scopes
        }

    companion object {
        /** Epoch day of the Sunday that starts the week of [date]. */
        fun weekStart(date: LocalDate): Long = date.toEpochDay() - Holidays.weekday(date.toEpochDay())

        /** A complete, editable starting schedule. Everything but Shacharit follows the sun. */
        fun suggestedRules(placeId: Long): List<PrayerRule> {
            fun rule(service: Service, days: Int, anchor: Anchor, minutes: Int) =
                PrayerRule(placeId = placeId, service = service, days = days, anchor = anchor, minutes = minutes)
            return listOf(
                rule(Service.SHACHARIT, Days.WEEKDAYS, Anchor.FIXED, 7 * 60),
                rule(Service.SHACHARIT, Days.SHABBAT or Days.YOM_TOV, Anchor.FIXED, 8 * 60 + 30),
                rule(Service.MINCHA, Days.WEEKDAYS, Anchor.MINCHA_RULE, 0),
                rule(Service.ARVIT, Days.SUN_TO_THU, Anchor.MAARIV_RULE, 0),
                rule(Service.KABBALAT_SHABBAT, Days.FRIDAY, Anchor.SUNSET, 0),
                rule(Service.MINCHA, Days.SHABBAT or Days.YOM_TOV, Anchor.SUNSET, -60),
                rule(Service.ARVIT, Days.SHABBAT or Days.YOM_TOV, Anchor.SHABBAT_END, 0),
            )
        }
    }
}
