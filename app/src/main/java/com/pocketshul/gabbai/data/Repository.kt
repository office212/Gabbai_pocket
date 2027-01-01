package com.pocketshul.gabbai.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.room.withTransaction
import com.pocketshul.gabbai.core.Anchor
import com.pocketshul.gabbai.core.Days
import com.pocketshul.gabbai.core.Place
import com.pocketshul.gabbai.core.PlaceSource
import com.pocketshul.gabbai.core.PrayerOverride
import com.pocketshul.gabbai.core.PrayerRule
import com.pocketshul.gabbai.core.Service
import com.pocketshul.gabbai.core.ShulCalendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** Settings together with the calendar for the active place. They always change together. */
data class Board(val settings: Settings, val calendar: ShulCalendar?, val places: List<Place>)

class Repository(
    private val context: Context,
    val db: ShulDatabase,
    private val store: DataStore<Settings>,
    val images: ImageStore = ImageStore(context),
) {
    private val dao = db.dao()

    val settings: Flow<Settings> = store.data
    val people = dao.people()
    val ledger = dao.ledger()
    val announcements = dao.announcements()
    val events = dao.events()
    val places = dao.places()
    val rules = dao.rules()

    /**
     * The one source of every time shown in the app, the TV display and the widgets. The calendar is rebuilt whenever
     * the place, customs or prayer rules change, so nothing calculated for an old location can survive a switch.
     */
    val board: Flow<Board> = combine(settings, places, rules, dao.overrides()) { settings, places, rules, overrides ->
        val place = places.firstOrNull { it.id == settings.activePlaceId } ?: places.firstOrNull { it.id == settings.homePlaceId } ?: places.firstOrNull()
        Inputs(settings, places, place, rules, overrides)
    }.distinctUntilChanged().map { it.board() }

    private data class Inputs(
        val settings: Settings, val places: List<Place>, val place: Place?, val rules: List<PrayerRule>, val overrides: List<PrayerOverride>,
    ) {
        fun board() = Board(settings, place?.let { ShulCalendar(it, settings.minhag, rules, overrides) }, places)
    }

    suspend fun update(change: (Settings) -> Settings) { store.updateData(change) }

    // ---- Ledger and boards -----------------------------------------------------------------------------------

    suspend fun save(person: Person): Long = dao.save(person).let { if (it == -1L) person.id else it }
    suspend fun save(entry: LedgerEntry) { dao.save(entry) }
    suspend fun save(announcement: Announcement) { dao.save(announcement) }
    suspend fun save(event: LifeEvent) { dao.save(event) }
    suspend fun delete(entry: LedgerEntry) = dao.delete(entry)
    suspend fun delete(announcement: Announcement) = dao.delete(announcement)
    suspend fun delete(event: LifeEvent) = dao.delete(event)

    /** Deletes a congregant and returns everything needed to bring him back with his history. */
    suspend fun delete(person: Person): suspend () -> Unit = db.withTransaction {
        val entries = dao.ledger().first().filter { it.congregantId == person.id }
        val linked = dao.events().first().filter { it.personId == person.id }
        dao.delete(person)
        suspend {
            db.withTransaction {
                dao.insertPeople(listOf(person))
                dao.insertLedger(entries)
                linked.forEach { dao.save(it) }
            }
        }
    }

    // ---- Places and prayer times -----------------------------------------------------------------------------

    /** Saves a place. A new one becomes active, gets a starting schedule if asked, and is home if it is the first. */
    suspend fun save(place: Place, suggestTimes: Boolean = false): Long {
        val id = db.withTransaction {
            val id = dao.save(place).let { if (it == -1L) place.id else it }
            val legacy = dao.legacyTimes()
            when {
                place.id != 0L -> Unit
                legacy.isNotEmpty() -> {
                    dao.insertRules(LegacyTimes.toRules(legacy.associate { it.key to it.timeText }, id))
                    dao.clearLegacyTimes()
                }
                suggestTimes -> dao.insertRules(ShulCalendar.suggestedRules(id))
            }
            id
        }
        if (place.id == 0L) update { it.copy(activePlaceId = id, homePlaceId = if (it.homePlaceId == 0L) id else it.homePlaceId) }
        return id
    }

    suspend fun delete(place: Place) {
        dao.delete(place)
        val left = dao.places().first()
        update { settings ->
            val home = settings.homePlaceId.takeIf { id -> left.any { it.id == id } } ?: left.firstOrNull()?.id ?: 0
            settings.copy(homePlaceId = home, activePlaceId = settings.activePlaceId.takeIf { id -> left.any { it.id == id } } ?: home)
        }
    }

    suspend fun copySchedule(from: Long, to: Long) = db.withTransaction {
        val source = dao.rules().first().filter { it.placeId == from }
        dao.clearRules(to)
        dao.insertRules(source.map { it.copy(id = 0, placeId = to) })
    }

    suspend fun suggestSchedule(placeId: Long) = db.withTransaction {
        dao.clearRules(placeId)
        dao.insertRules(ShulCalendar.suggestedRules(placeId))
    }

    suspend fun save(rule: PrayerRule) { dao.save(rule) }
    suspend fun delete(rule: PrayerRule) = dao.delete(rule)
    suspend fun override(change: PrayerOverride) = dao.save(change)
    suspend fun clearOverride(ruleId: Long, weekStart: Long) = dao.clearOverride(ruleId, weekStart)

    /** Removes changes for weeks that are over everywhere on earth. */
    suspend fun expireOverrides(today: LocalDate) = dao.expireOverrides(ShulCalendar.weekStart(today.minusDays(1)))

    /** Moves the active place along with the device. Returns true if it changed. */
    suspend fun follow(location: DeviceLocation, index: () -> CityIndex): Boolean {
        val settings = settings.first()
        val place = places.first().firstOrNull { it.id == settings.activePlaceId && it.followDevice } ?: return false
        val fix = location.current() ?: return false
        if (CityIndex.distanceKm(place.latitude, place.longitude, fix.latitude, fix.longitude) < 2 && place.zoneId == ZoneId.systemDefault().id) return false
        val moved = withContext(Dispatchers.Default) { index().describe(fix.latitude, fix.longitude, PlaceSource.GPS, ZoneId.systemDefault().id) }
        dao.save(moved.copy(id = place.id, followDevice = true))
        return true
    }

    // ---- Backup ----------------------------------------------------------------------------------------------

    suspend fun createBackup(now: Long): Backup {
        val settings = settings.first()
        return db.withTransaction {
            Backup(
                exportedAt = now, settings = settings, people = dao.people().first(), ledger = dao.ledger().first(),
                announcements = dao.announcements().first(), events = dao.events().first(), places = dao.places().first(), rules = dao.rules().first(),
                overrides = dao.overrides().first(), legacyTimes = dao.legacyTimes().associate { it.key to it.timeText },
                images = images.export(settings.design.custom.flatMap { it.images }),
            )
        }
    }

    /**
     * Replaces everything with [backup]. The current data is first written to a safety copy, and the replacement is a
     * single transaction: it either happens completely or not at all.
     */
    suspend fun restore(backup: Backup, now: Long) {
        writeSafetyCopy(createBackup(now))
        replaceAll(backup)
    }

    private suspend fun replaceAll(backup: Backup) {
        withContext(Dispatchers.IO) { images.restore(backup.images) }
        db.withTransaction {
            dao.clearLedger(); dao.clearEvents(); dao.clearPeople(); dao.clearAnnouncements(); dao.clearPlaces(); dao.clearLegacyTimes()
            dao.insertPeople(backup.people)
            dao.insertLedger(backup.ledger)
            dao.insertEvents(backup.events)
            dao.insertAnnouncements(backup.announcements)
            dao.insertPlaces(backup.places)
            dao.insertRules(backup.rules)
            dao.insertOverrides(backup.overrides)
            backup.legacyTimes.forEach { (key, text) ->
                db.openHelper.writableDatabase.execSQL("INSERT INTO schedule_overrides (`key`, timeText) VALUES (?, ?)", arrayOf(key, text))
            }
            // Inside the transaction on purpose: if this fails, the database rolls back with it.
            update { backup.settings.copy(onboarded = backup.places.isNotEmpty() && backup.settings.onboarded) }
        }
    }

    private val safetyFile get() = File(context.filesDir, "before-restore.json")
    val safetyCopyTime: Long get() = safetyFile.takeIf { it.exists() }?.lastModified() ?: 0

    private suspend fun writeSafetyCopy(backup: Backup) = withContext(Dispatchers.IO) {
        val temporary = File(context.filesDir, "before-restore.tmp")
        temporary.writeText(BackupCodec.encode(backup))
        check(temporary.renameTo(safetyFile)) { "Could not write the safety copy" }
    }

    /** Swaps the current data with the copy made before the last restore, so undoing can itself be undone. */
    suspend fun undoRestore(now: Long) {
        val previous = withContext(Dispatchers.IO) { BackupCodec.decode(safetyFile.readText()) }
        restore(previous, now)
    }

    suspend fun eraseEverything(now: Long) {
        val settings = settings.first()
        restore(Backup(exportedAt = now, settings = Settings(language = settings.language)), now)
    }
}

/** Turns the nine free-text times of version 1 into prayer rules. Anything unreadable is skipped. */
object LegacyTimes {
    private val TIME = Regex("""^\s*(\d{1,2})[:.](\d{2})\s*([AaPp])?""")

    fun minuteOfDay(text: String): Int? {
        val (h, m, half) = TIME.find(text)?.destructured ?: return null
        var hour = h.toInt()
        if (half.isNotEmpty()) {
            if (hour !in 1..12) return null
            hour = hour % 12 + if (half.equals("p", true)) 12 else 0
        }
        return if (hour in 0..23 && m.toInt() in 0..59) hour * 60 + m.toInt() else null
    }

    fun toRules(times: Map<String, String>, placeId: Long): List<PrayerRule> {
        val sunday = "sunday_shacharit" in times
        val targets = mapOf(
            "weekday_shacharit" to (Service.SHACHARIT to if (sunday) Days.WEEKDAYS and Days.SUNDAY.inv() else Days.WEEKDAYS),
            "sunday_shacharit" to (Service.SHACHARIT to Days.SUNDAY),
            "weekday_mincha" to (Service.MINCHA to Days.SUN_TO_THU), "weekday_arvit" to (Service.ARVIT to Days.SUN_TO_THU),
            "friday_mincha" to (Service.MINCHA to Days.FRIDAY), "shabbat_shacharit" to (Service.SHACHARIT to (Days.SHABBAT or Days.YOM_TOV)),
            "shabbat_mincha" to (Service.MINCHA to (Days.SHABBAT or Days.YOM_TOV)), "shabbat_seudah" to (Service.SEUDAH_SHLISHIT to Days.SHABBAT),
            "shabbat_arvit" to (Service.ARVIT to (Days.SHABBAT or Days.YOM_TOV)),
        )
        val converted = times.mapNotNull { (key, text) ->
            val (service, days) = targets[key] ?: return@mapNotNull null
            minuteOfDay(text)?.let { PrayerRule(placeId = placeId, service = service, days = days, anchor = Anchor.FIXED, minutes = it) }
        }
        // Version 1 stored only edited times; the suggestions fill in the rest.
        return converted + ShulCalendar.suggestedRules(placeId).filter { s -> converted.none { it.service == s.service && it.days and s.days != 0 } }
    }
}
