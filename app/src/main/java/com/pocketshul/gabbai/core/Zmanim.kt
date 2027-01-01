package com.pocketshul.gabbai.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

/** All zmanim of one civil day at one place. A time is null where the sun never reaches that point. */
class DayZmanim(val date: LocalDate, val place: Place, private val minhag: Minhag) {
    private val sun = Sun(place.latitude, place.longitude, if (minhag.useElevation) place.elevation else 0.0, place.zone)

    val sunrise: Instant? = sun.horizon(date, rising = true)
    val sunset: Instant? = sun.horizon(date, rising = false)
    val midday: Instant = sun.noon(date)
    val midnight: Instant = midday.plusMillis(Duration.between(midday, sun.noon(date.plusDays(1))).toMillis() / 2)

    /** One proportional hour by the Vilna Gaon: a twelfth of sunrise to sunset. */
    val hour: Duration? = span(sunrise, sunset)?.dividedBy(12)

    val dawn: Instant? by lazy { before(minhag.dawn) }
    val misheyakir: Instant? by lazy { before(minhag.misheyakir) }
    val nightfall: Instant? by lazy { after(minhag.nightfall) }
    val shabbatEnd: Instant? by lazy { after(minhag.shabbatEnd) }
    val rabbenuTam: Instant? by lazy { sunset?.plus(Duration.ofMinutes(72)) }

    /** Counted from sea-level sunset even when elevation is used: a hill makes sunset later, never Shabbat. */
    val candles: Instant? by lazy {
        Sun(place.latitude, place.longitude, 0.0, place.zone).horizon(date, rising = false)
            ?.minus(Duration.ofMinutes(minhag.candleMinutesAt(place).toLong()))
    }

    /** The Magen Avraham's day runs from dawn to an equally defined nightfall. */
    private val mgaEnd by lazy { after(minhag.dawn) }

    operator fun get(anchor: Anchor): Instant? = when (anchor) {
        Anchor.FIXED -> null
        Anchor.DAWN -> dawn
        Anchor.MISHEYAKIR -> misheyakir
        Anchor.SUNRISE -> sunrise
        Anchor.SHEMA_MGA -> proportional(dawn, mgaEnd, 3.0)
        Anchor.SHEMA_GRA -> proportional(sunrise, sunset, 3.0)
        Anchor.TEFILA_MGA -> proportional(dawn, mgaEnd, 4.0)
        Anchor.TEFILA_GRA -> proportional(sunrise, sunset, 4.0)
        Anchor.MIDDAY -> midday
        // Never less than thirty clock minutes after midday.
        Anchor.MINCHA_GEDOLA -> minchaDay(6.5)?.let { maxOf(it, midday.plus(Duration.ofMinutes(30))) }
        Anchor.MINCHA_KETANA -> minchaDay(9.5)
        Anchor.PLAG -> minchaDay(10.75)
        Anchor.CANDLES -> candles
        Anchor.SUNSET -> sunset
        Anchor.NIGHTFALL -> nightfall
        Anchor.SHABBAT_END -> shabbatEnd
        Anchor.RABBENU_TAM -> rabbenuTam
        Anchor.MIDNIGHT -> midnight
        Anchor.MINCHA_RULE -> this[minhag.mincha]
        Anchor.MAARIV_RULE -> this[minhag.maariv]
    }

    operator fun get(rule: AnchorRule): Instant? {
        if (rule.anchor == Anchor.MINCHA_RULE || rule.anchor == Anchor.MAARIV_RULE) return null
        return this[rule.anchor]?.plus(Duration.ofMinutes(rule.offset.toLong()))
    }

    private fun minchaDay(hours: Double) = when (minhag.plagDay) {
        DayLength.GRA -> proportional(sunrise, sunset, hours)
        DayLength.MAGEN_AVRAHAM -> proportional(dawn, mgaEnd, hours)
    }

    private fun before(opinion: Opinion): Instant? = when (opinion.kind) {
        OpinionKind.DEGREES -> sun.below(date, opinion.value, rising = true)
        else -> sunrise?.minus(length(opinion) ?: return null)
    }

    private fun after(opinion: Opinion): Instant? = when (opinion.kind) {
        OpinionKind.DEGREES -> sun.below(date, opinion.value, rising = false)
        else -> sunset?.plus(length(opinion) ?: return null)
    }

    private fun length(opinion: Opinion): Duration? = when (opinion.kind) {
        OpinionKind.ZMANIYOT -> hour?.let { Duration.ofMillis((it.toMillis() * opinion.value / 60.0).roundToLong()) }
        else -> Duration.ofMillis((opinion.value * 60_000).roundToLong())
    }

    private fun proportional(from: Instant?, to: Instant?, hours: Double): Instant? =
        span(from, to)?.let { from!!.plusMillis((it.toMillis() * hours / 12.0).roundToLong()) }

    private fun span(from: Instant?, to: Instant?): Duration? =
        if (from != null && to != null && from < to) Duration.between(from, to) else null
}

/**
 * Seconds are never shown, so each time is rounded to the cautious side: deadlines (candle lighting, Shema, sunset)
 * down, and times one must wait for (dawn, sunrise, nightfall, the end of Shabbat) up.
 */
object ZmanRounding {
    private val WAIT_FOR = setOf(
        Anchor.DAWN, Anchor.MISHEYAKIR, Anchor.SUNRISE, Anchor.MINCHA_GEDOLA, Anchor.NIGHTFALL, Anchor.SHABBAT_END, Anchor.RABBENU_TAM,
    )

    fun round(anchor: Anchor, time: ZonedDateTime): ZonedDateTime = if (anchor in WAIT_FOR) up(time) else down(time)

    fun up(time: ZonedDateTime): ZonedDateTime {
        val floor = down(time)
        return if (floor == time) floor else floor.plusMinutes(1)
    }

    fun down(time: ZonedDateTime): ZonedDateTime = time.truncatedTo(ChronoUnit.MINUTES)
}
