package com.pocketshul.gabbai.core

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import java.time.ZoneId
import java.time.ZoneOffset

enum class PlaceSource { GPS, CITY, MAP, MANUAL }

/** A saved location. Everything the calendar needs is stored here, so no lookup is needed later. */
@Serializable
@Entity(tableName = "places")
data class Place(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nameHe: String = "",
    val latitude: Double,
    val longitude: Double,
    val elevation: Double = 0.0,
    val zoneId: String,
    val source: PlaceSource = PlaceSource.MANUAL,
    /** Move this place along with the device whenever the app is opened. */
    val followDevice: Boolean = false,
    /** Local candle-lighting custom (for example 40 minutes in Jerusalem); null uses the personal default. */
    val candleMinutes: Int? = null,
) {
    /** The zone for [zoneId], or plain solar time if the id is unknown on this device. */
    val zone: ZoneId
        get() = runCatching { ZoneId.of(zoneId) }
            .getOrElse { ZoneOffset.ofTotalSeconds((longitude * 240).toInt()) }

    val isInIsrael: Boolean get() = zoneId in ISRAEL_ZONES

    fun displayName(hebrew: Boolean): String = if (hebrew && nameHe.isNotBlank()) nameHe else name

    companion object {
        private val ISRAEL_ZONES = setOf("Asia/Jerusalem", "Asia/Tel_Aviv", "Israel", "Asia/Hebron", "Asia/Gaza")

        fun isValid(latitude: Double, longitude: Double): Boolean =
            latitude.isFinite() && longitude.isFinite() && latitude in -90.0..90.0 && longitude in -180.0..180.0

        fun isValidZone(id: String): Boolean = id.isNotBlank() && runCatching { ZoneId.of(id) }.isSuccess
    }
}

enum class Nusach { SEPHARDI, ASHKENAZ, SEFARD, CHABAD, YEMENITE }

enum class RegionRule { BY_LOCATION, ISRAEL, DIASPORA }

enum class OpinionKind { MINUTES, ZMANIYOT, DEGREES }

/** A distance from sunrise/sunset: clock minutes, proportional minutes, or degrees below the horizon. */
@Serializable
data class Opinion(val kind: OpinionKind, val value: Double)

/** The day the proportional hours of Mincha and Plag are measured over. */
enum class DayLength { GRA, MAGEN_AVRAHAM }

@Serializable
data class AnchorRule(val anchor: Anchor, val offset: Int)

@Serializable
data class Minhag(
    val nusach: Nusach = Nusach.SEPHARDI,
    val candleMinutes: Int = 18,
    val shabbatEnd: Opinion = Opinion(OpinionKind.MINUTES, 42.0),
    val nightfall: Opinion = Opinion(OpinionKind.DEGREES, 7.083),
    val dawn: Opinion = Opinion(OpinionKind.ZMANIYOT, 72.0),
    val misheyakir: Opinion = Opinion(OpinionKind.DEGREES, 11.0),
    val plagDay: DayLength = DayLength.GRA,
    val useElevation: Boolean = false,
    val mincha: AnchorRule = AnchorRule(Anchor.SUNSET, -20),
    val fridayMincha: AnchorRule = AnchorRule(Anchor.CANDLES, 0),
    val maariv: AnchorRule = AnchorRule(Anchor.NIGHTFALL, 0),
    /** Zmanim-based prayer times are rounded to this many minutes (1 = exact). */
    val roundTo: Int = 5,
    val holidays: RegionRule = RegionRule.BY_LOCATION,
    val parasha: RegionRule = RegionRule.BY_LOCATION,
    val adarYahrzeit: AdarCustom = AdarCustom.SECOND,
    val modernHolidays: Boolean = true,
) {
    fun israelHolidays(place: Place): Boolean = holidays.resolve(place)
    fun israelParasha(place: Place): Boolean = parasha.resolve(place)
    fun candleMinutesAt(place: Place): Int = place.candleMinutes ?: candleMinutes

    private fun RegionRule.resolve(place: Place) = when (this) {
        RegionRule.BY_LOCATION -> place.isInIsrael
        RegionRule.ISRAEL -> true
        RegionRule.DIASPORA -> false
    }

    companion object {
        /** Starting point for each nusach. Everything stays editable. */
        fun defaultsFor(nusach: Nusach): Minhag = when (nusach) {
            Nusach.SEPHARDI, Nusach.YEMENITE -> Minhag(nusach = nusach)
            Nusach.ASHKENAZ, Nusach.SEFARD -> Minhag(
                nusach = nusach,
                shabbatEnd = Opinion(OpinionKind.DEGREES, 8.5),
                dawn = Opinion(OpinionKind.DEGREES, 16.1),
                adarYahrzeit = AdarCustom.FIRST,
            )
            Nusach.CHABAD -> Minhag(
                nusach = nusach,
                shabbatEnd = Opinion(OpinionKind.DEGREES, 8.5),
                nightfall = Opinion(OpinionKind.DEGREES, 6.0),
                dawn = Opinion(OpinionKind.DEGREES, 16.9),
                misheyakir = Opinion(OpinionKind.DEGREES, 10.2),
                adarYahrzeit = AdarCustom.FIRST,
            )
        }

        /** Cities with a well-known candle-lighting custom of their own. */
        fun localCandleMinutes(place: Place): Int? {
            if (!place.isInIsrael) return null
            fun near(lat: Double, lon: Double, degrees: Double) =
                kotlin.math.abs(place.latitude - lat) < degrees && kotlin.math.abs(place.longitude - lon) < degrees
            return when {
                near(31.778, 35.215, 0.07) -> 40 // Jerusalem
                near(32.089, 34.886, 0.035) -> 40 // Petah Tikva
                near(32.800, 34.990, 0.06) -> 30 // Haifa
                else -> null
            }
        }
    }
}

/** What a prayer time is counted from. [FIXED] is a clock time. */
enum class Anchor {
    FIXED, DAWN, MISHEYAKIR, SUNRISE, SHEMA_MGA, SHEMA_GRA, TEFILA_MGA, TEFILA_GRA, MIDDAY, MINCHA_GEDOLA, MINCHA_KETANA,
    PLAG, CANDLES, SUNSET, NIGHTFALL, SHABBAT_END, RABBENU_TAM, MIDNIGHT,

    /** The personal Mincha and Maariv rules from [Minhag]. */
    MINCHA_RULE, MAARIV_RULE,
}

enum class Service { SELICHOT, SHACHARIT, MUSAF, MINCHA, KABBALAT_SHABBAT, SEUDAH_SHLISHIT, ARVIT, SHIUR, TEHILLIM, KIDDUSH, OTHER }

/** Bit flags for the days a [PrayerRule] applies to. */
object Days {
    const val SUNDAY = 1
    const val MONDAY = 1 shl 1
    const val TUESDAY = 1 shl 2
    const val WEDNESDAY = 1 shl 3
    const val THURSDAY = 1 shl 4
    const val FRIDAY = 1 shl 5
    const val SHABBAT = 1 shl 6
    const val ROSH_CHODESH = 1 shl 7
    const val CHOL_HAMOED = 1 shl 8
    const val YOM_TOV = 1 shl 9
    const val EREV_YOM_TOV = 1 shl 10
    const val FAST = 1 shl 11
    const val SUN_TO_THU = SUNDAY or MONDAY or TUESDAY or WEDNESDAY or THURSDAY
    const val WEEKDAYS = SUN_TO_THU or FRIDAY
    val ALL = List(12) { 1 shl it }
}

@Serializable
@Entity(
    tableName = "prayer_rules",
    foreignKeys = [ForeignKey(Place::class, ["id"], ["placeId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("placeId")],
)
data class PrayerRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val placeId: Long,
    val service: Service,
    val label: String = "",
    val labelHe: String = "",
    val days: Int,
    val anchor: Anchor = Anchor.FIXED,
    /** Minutes after midnight for [Anchor.FIXED], otherwise signed minutes from the anchor. */
    val minutes: Int,
    val enabled: Boolean = true,
)

/** A change to one rule for the single week beginning on Sunday [weekStart]. Null [minuteOfDay] cancels the prayer. */
@Serializable
@Entity(
    tableName = "prayer_overrides",
    primaryKeys = ["ruleId", "weekStart"],
    foreignKeys = [ForeignKey(PrayerRule::class, ["id"], ["ruleId"], onDelete = ForeignKey.CASCADE)],
)
data class PrayerOverride(val ruleId: Long, val weekStart: Long, val minuteOfDay: Int?)
