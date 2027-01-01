package com.pocketshul.gabbai.data

import com.pocketshul.gabbai.core.HebrewDate
import com.pocketshul.gabbai.core.Opinion
import com.pocketshul.gabbai.core.OpinionKind
import com.pocketshul.gabbai.core.Place
import com.pocketshul.gabbai.core.PrayerOverride
import com.pocketshul.gabbai.core.PrayerRule
import com.pocketshul.gabbai.core.Tr
import com.pocketshul.gabbai.design.ThemeSpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.security.MessageDigest

/** Everything the app stores, in one readable JSON file. */
@Serializable
data class Backup(
    val app: String = APP,
    val formatVersion: Int = VERSION,
    val exportedAt: Long,
    val settings: Settings,
    val people: List<Person> = emptyList(),
    val ledger: List<LedgerEntry> = emptyList(),
    val announcements: List<Announcement> = emptyList(),
    val events: List<LifeEvent> = emptyList(),
    val places: List<Place> = emptyList(),
    val rules: List<PrayerRule> = emptyList(),
    val overrides: List<PrayerOverride> = emptyList(),
    val legacyTimes: Map<String, String> = emptyMap(),
    /** Theme images by name, Base64. */
    val images: Map<String, String> = emptyMap(),
) {
    companion object {
        const val APP = "pocket-shul-gabbai"
        const val VERSION = 2
    }
}

/** A theme on its own, for sharing. */
@Serializable
data class ThemeFile(
    val app: String = Backup.APP,
    val theme: ThemeSpec,
    val images: Map<String, String> = emptyMap(),
)

class BackupError(val text: Tr) : Exception(text.en)

object BackupCodec {
    const val MAX_BYTES = 64 * 1024 * 1024

    fun encode(backup: Backup): String = AppJson.encodeToString(Backup.serializer(), backup)

    /** Parses and fully validates a backup. Nothing is written anywhere until this has succeeded. */
    fun decode(text: String): Backup {
        val root = runCatching { AppJson.parseToJsonElement(text) as JsonObject }
            .getOrElse { throw BackupError(Tr("This file is damaged or is not a backup.", "הקובץ פגום או שאינו גיבוי.")) }
        val version = runCatching { root["formatVersion"]?.jsonPrimitive?.intOrNull }.getOrNull()
        val app = runCatching { root["app"]?.jsonPrimitive?.content }.getOrNull()
        val backup = when {
            version == 1 && "congregants" in root -> runCatching { AppJson.decodeFromJsonElement(BackupV1.serializer(), root).upgrade() }
            app != Backup.APP || version == null -> throw BackupError(Tr("This is not a Pocket Shul Gabbai backup.", "זה אינו קובץ גיבוי של גבאי כיס."))
            version > Backup.VERSION -> throw BackupError(Tr("This backup was made by a newer version. Update the app first.", "הגיבוי נוצר בגרסה חדשה יותר. יש לעדכן את האפליקציה תחילה."))
            else -> runCatching { AppJson.decodeFromJsonElement(Backup.serializer(), root) }
        }.getOrElse { throw BackupError(Tr("Part of this backup is missing or unreadable.", "חלק מהגיבוי חסר או אינו קריא.")) }
        validate(backup)
        return backup.copy(settings = backup.settings.copy(design = backup.settings.design.copy(custom = backup.settings.design.custom.map { it.sanitized() })))
    }

    private fun validate(backup: Backup) {
        fun require(ok: Boolean, what: Tr) {
            if (!ok) throw BackupError(Tr("The backup has invalid ${what.en}, so nothing was changed.", "בגיבוי יש ${what.he} לא תקינים, ולכן דבר לא שונה."))
        }
        fun unique(ids: List<Long>) = ids.all { it > 0 } && ids.toSet().size == ids.size

        val people = backup.people.map { it.id }.toSet()
        require(unique(backup.people.map { it.id }) && backup.people.all { it.nameEn.isNotBlank() || it.nameHe.isNotBlank() }, Tr("congregants", "מתפללים"))
        require(
            unique(backup.ledger.map { it.id }) && backup.ledger.all { it.congregantId in people && it.amountCents in 0..Money.MAX_CENTS && it.paidCents in 0..it.amountCents },
            Tr("ledger entries", "רישומי נדרים"),
        )
        require(
            unique(backup.announcements.map { it.id }) && backup.announcements.all { (it.startDay ?: Long.MIN_VALUE) <= (it.endDay ?: Long.MAX_VALUE) },
            Tr("announcements", "הודעות"),
        )
        require(
            unique(backup.events.map { it.id }) && backup.events.all {
                (it.personId == null || it.personId in people) && it.year in 5000..6999 && it.month in 1..HebrewDate.monthsIn(it.year) &&
                    it.day in 1..HebrewDate.daysInMonth(it.year, it.month)
            },
            Tr("yahrzeit dates", "תאריכי יארצייט"),
        )
        val places = backup.places.map { it.id }.toSet()
        require(
            unique(backup.places.map { it.id }) && backup.places.all { Place.isValid(it.latitude, it.longitude) && it.elevation.isFinite() && it.zoneId.isNotBlank() },
            Tr("places", "מקומות"),
        )
        val rules = backup.rules.map { it.id }.toSet()
        require(
            unique(backup.rules.map { it.id }) && backup.rules.all { it.placeId in places && it.minutes in -1440..1440 } &&
                backup.overrides.all { it.ruleId in rules && (it.minuteOfDay ?: 0) in 0..1439 } &&
                backup.overrides.distinctBy { it.ruleId to it.weekStart }.size == backup.overrides.size,
            Tr("prayer times", "זמני תפילה"),
        )
        require(backup.images.all { (name, _) -> ImageStore.isValidName(name) }, Tr("images", "תמונות"))
    }

    fun encodeTheme(file: ThemeFile): String = AppJson.encodeToString(ThemeFile.serializer(), file)

    fun decodeTheme(text: String): ThemeFile {
        val file = runCatching { AppJson.decodeFromString(ThemeFile.serializer(), text) }.getOrNull()
        if (file == null || file.app != Backup.APP || !file.images.keys.all(ImageStore::isValidName)) {
            throw BackupError(Tr("This is not a theme file.", "זה אינו קובץ עיצוב."))
        }
        return file.copy(theme = file.theme.sanitized())
    }

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

// ---- Version 1 files ---------------------------------------------------------------------------------------------

@Serializable
private data class BackupV1(
    val formatVersion: Int,
    val exportedAt: Long = 0,
    val shulNameEn: String = "",
    val shulNameHe: String = "",
    val candleLightingOffsetMinutes: Int = 18,
    val shabbatEndsOffsetMinutes: Int = 42,
    val congregants: List<PersonV1>,
    val pledges: List<PledgeV1> = emptyList(),
    val announcements: List<Announcement> = emptyList(),
    val scheduleOverrides: List<TimeV1> = emptyList(),
) {
    fun upgrade() = Backup(
        exportedAt = exportedAt,
        settings = Settings(
            shulName = shulNameEn, shulNameHe = shulNameHe,
        ).let { it.copy(minhag = it.minhag.copy(candleMinutes = candleLightingOffsetMinutes, shabbatEnd = Opinion(OpinionKind.MINUTES, shabbatEndsOffsetMinutes.toDouble()))) },
        people = congregants.map { Person(it.id, it.nameEn, it.nameHe, it.hebrewTitle, it.phone, it.notes, it.createdAt) },
        ledger = pledges.map {
            LedgerEntry(
                it.id, it.congregantId, it.type, it.aliyahLabel, it.parasha, it.amountCents, if (it.isPaid) it.amountCents else 0,
                it.dedication, Math.floorDiv(it.createdAt, 86_400_000L), it.paidAt, it.createdAt,
            )
        },
        announcements = announcements,
        legacyTimes = scheduleOverrides.associate { it.key to it.timeText },
    )
}

@Serializable
private data class PersonV1(
    val id: Long, val nameEn: String, val nameHe: String = "", val hebrewTitle: String = "", val phone: String = "", val notes: String = "", val createdAt: Long = 0,
)

@Serializable
private data class PledgeV1(
    val id: Long, val congregantId: Long, val type: EntryType = EntryType.PLEDGE, val aliyahLabel: String = "", val parasha: String = "", val amountCents: Long = 0,
    val dedication: String = "", val isPaid: Boolean = false, val paidAt: Long? = null, val createdAt: Long = 0,
)

@Serializable
private data class TimeV1(val key: String, val timeText: String)
