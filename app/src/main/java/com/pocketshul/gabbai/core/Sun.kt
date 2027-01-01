package com.pocketshul.gabbai.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.tan

/**
 * Sun position after Jean Meeus / NOAA, accurate to a few seconds between the polar circles.
 * Every event is null where the sun does not reach the requested altitude on that day.
 */
class Sun(
    private val latitude: Double,
    private val longitude: Double,
    private val elevation: Double,
    private val zone: ZoneId,
) {
    init {
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0) { "Bad coordinates" }
    }

    fun noon(date: LocalDate): Instant = toInstant(solarDay(date), noonMinutes(julianDay(solarDay(date))))

    /** When the sun's centre is [degrees] below the geometric horizon, ignoring elevation. */
    fun below(date: LocalDate, degrees: Double, rising: Boolean): Instant? = event(date, 90.0 + degrees, rising)

    /** Visible sunrise/sunset: refraction 34′ and solar radius 16′, plus the dip of the horizon at [elevation]. */
    fun horizon(date: LocalDate, rising: Boolean): Instant? {
        val dip = Math.toDegrees(acos(EARTH_RADIUS_M / (EARTH_RADIUS_M + elevation.coerceAtLeast(0.0))))
        return event(date, 90.0 + (34.0 + 16.0) / 60.0 + dip, rising)
    }

    private fun event(date: LocalDate, zenith: Double, rising: Boolean): Instant? {
        val day = solarDay(date)
        val jd = julianDay(day)
        var minutes = noonMinutes(jd)
        repeat(4) {
            val t = centuries(jd + minutes / 1440.0)
            val hourAngle = hourAngle(declination(t), zenith) ?: return null
            minutes = 720.0 - 4.0 * (longitude + if (rising) hourAngle else -hourAngle) - equationOfTime(t)
        }
        return toInstant(day, minutes)
    }

    private fun noonMinutes(jd: Double): Double {
        var minutes = 720.0 - 4.0 * longitude
        repeat(2) { minutes = 720.0 - 4.0 * longitude - equationOfTime(centuries(jd + minutes / 1440.0)) }
        return minutes
    }

    private fun hourAngle(declination: Double, zenith: Double): Double? {
        val cosine = cosd(zenith) / (cosd(latitude) * cosd(declination)) - tand(latitude) * tand(declination)
        return if (cosine in -1.0..1.0) Math.toDegrees(acos(cosine)) else null
    }

    /**
     * Near the date line the civil date can differ from the UTC date the formulas work in; pick the solar day
     * whose noon falls on the civil [date].
     */
    private fun solarDay(date: LocalDate): LocalDate {
        val noonDate = toInstant(date, 720.0 - 4.0 * longitude).atZone(zone).toLocalDate()
        return date.plusDays(date.toEpochDay() - noonDate.toEpochDay())
    }

    private fun toInstant(day: LocalDate, minutes: Double): Instant =
        Instant.ofEpochMilli(day.toEpochDay() * 86_400_000L + (minutes * 60_000.0).roundToLong())

    private fun julianDay(day: LocalDate) = day.toEpochDay() + 2_440_587.5

    private companion object {
        const val EARTH_RADIUS_M = 6_356_900.0

        fun sind(d: Double) = sin(Math.toRadians(d))
        fun cosd(d: Double) = cos(Math.toRadians(d))
        fun tand(d: Double) = tan(Math.toRadians(d))

        fun centuries(julianDay: Double) = (julianDay - 2_451_545.0) / 36_525.0

        fun meanLongitude(t: Double): Double {
            val l = 280.46646 + t * (36_000.76983 + 0.0003032 * t)
            return l - 360.0 * floor(l / 360.0)
        }

        fun meanAnomaly(t: Double) = 357.52911 + t * (35_999.05029 - 0.0001537 * t)
        fun eccentricity(t: Double) = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)

        fun obliquity(t: Double): Double {
            val seconds = 21.448 - t * (46.8150 + t * (0.00059 - t * 0.001813))
            return 23.0 + (26.0 + seconds / 60.0) / 60.0 + 0.00256 * cosd(125.04 - 1934.136 * t)
        }

        fun declination(t: Double): Double {
            val m = meanAnomaly(t)
            val centre = sind(m) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
                sind(2 * m) * (0.019993 - 0.000101 * t) + sind(3 * m) * 0.000289
            val apparent = meanLongitude(t) + centre - 0.00569 - 0.00478 * sind(125.04 - 1934.136 * t)
            return Math.toDegrees(asin(sind(obliquity(t)) * sind(apparent)))
        }

        /** Minutes by which the sundial is ahead of the clock. */
        fun equationOfTime(t: Double): Double {
            val l = meanLongitude(t)
            val e = eccentricity(t)
            val m = meanAnomaly(t)
            val y = tand(obliquity(t) / 2.0).let { it * it }
            val radians = y * sind(2 * l) - 2 * e * sind(m) + 4 * e * y * sind(m) * cosd(2 * l) -
                0.5 * y * y * sind(4 * l) - 1.25 * e * e * sind(2 * m)
            return Math.toDegrees(radians) * 4.0
        }
    }
}
