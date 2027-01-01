package com.pocketshul.gabbai.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pocketshul.gabbai.core.Place
import com.pocketshul.gabbai.core.PrayerOverride
import com.pocketshul.gabbai.core.PrayerRule
import kotlinx.coroutines.flow.Flow

/**
 * Saving always goes through @Upsert. INSERT OR REPLACE deletes the old row first, which would cascade and silently
 * wipe a congregant's whole history whenever his name was edited.
 */
@Dao
interface ShulDao {
    @Query("SELECT * FROM congregants") fun people(): Flow<List<Person>>
    @Upsert suspend fun save(person: Person): Long
    @Insert suspend fun insertPeople(people: List<Person>)
    @Delete suspend fun delete(person: Person)
    @Query("DELETE FROM congregants") suspend fun clearPeople()

    @Query("SELECT * FROM ledger ORDER BY day DESC, createdAt DESC") fun ledger(): Flow<List<LedgerEntry>>
    @Upsert suspend fun save(entry: LedgerEntry): Long
    @Insert suspend fun insertLedger(entries: List<LedgerEntry>)
    @Delete suspend fun delete(entry: LedgerEntry)
    @Query("DELETE FROM ledger") suspend fun clearLedger()

    @Query("SELECT * FROM announcements") fun announcements(): Flow<List<Announcement>>
    @Upsert suspend fun save(announcement: Announcement): Long
    @Insert suspend fun insertAnnouncements(announcements: List<Announcement>)
    @Delete suspend fun delete(announcement: Announcement)
    @Query("DELETE FROM announcements") suspend fun clearAnnouncements()

    @Query("SELECT * FROM life_events") fun events(): Flow<List<LifeEvent>>
    @Upsert suspend fun save(event: LifeEvent): Long
    @Insert suspend fun insertEvents(events: List<LifeEvent>)
    @Delete suspend fun delete(event: LifeEvent)
    @Query("DELETE FROM life_events") suspend fun clearEvents()

    @Query("SELECT * FROM places ORDER BY id") fun places(): Flow<List<Place>>
    @Upsert suspend fun save(place: Place): Long
    @Insert suspend fun insertPlaces(places: List<Place>)
    @Delete suspend fun delete(place: Place)
    @Query("DELETE FROM places") suspend fun clearPlaces()

    @Query("SELECT * FROM prayer_rules ORDER BY id") fun rules(): Flow<List<PrayerRule>>
    @Upsert suspend fun save(rule: PrayerRule): Long
    @Insert suspend fun insertRules(rules: List<PrayerRule>)
    @Delete suspend fun delete(rule: PrayerRule)
    @Query("DELETE FROM prayer_rules WHERE placeId = :placeId") suspend fun clearRules(placeId: Long)

    @Query("SELECT * FROM prayer_overrides") fun overrides(): Flow<List<PrayerOverride>>
    @Upsert suspend fun save(override: PrayerOverride)
    @Insert suspend fun insertOverrides(overrides: List<PrayerOverride>)
    @Query("DELETE FROM prayer_overrides WHERE ruleId = :ruleId AND weekStart = :weekStart")
    suspend fun clearOverride(ruleId: Long, weekStart: Long)
    @Query("DELETE FROM prayer_overrides WHERE weekStart < :weekStart") suspend fun expireOverrides(weekStart: Long)

    @Query("SELECT * FROM schedule_overrides") suspend fun legacyTimes(): List<LegacyTime>
    @Query("DELETE FROM schedule_overrides") suspend fun clearLegacyTimes()
}

/** Free-text prayer times from version 1, kept until the first place is set up and then turned into rules. */
@androidx.room.Entity(tableName = "schedule_overrides")
data class LegacyTime(@androidx.room.PrimaryKey val key: String, val timeText: String)

@Database(
    entities = [
        Person::class, LedgerEntry::class, Announcement::class, LifeEvent::class, Place::class, PrayerRule::class,
        PrayerOverride::class, LegacyTime::class,
    ],
    version = 2,
)
abstract class ShulDatabase : RoomDatabase() {
    abstract fun dao(): ShulDao

    companion object {
        const val FILE = "pocket_shul_gabbai.db"

        fun open(context: Context): ShulDatabase =
            Room.databaseBuilder(context.applicationContext, ShulDatabase::class.java, FILE).addMigrations(MIGRATION_1_2).build()

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `congregants` ADD COLUMN `tribe` TEXT NOT NULL DEFAULT 'ISRAEL'")
                db.execSQL("ALTER TABLE `announcements` ADD COLUMN `startDay` INTEGER")
                db.execSQL("ALTER TABLE `announcements` ADD COLUMN `endDay` INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ledger` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `congregantId` INTEGER NOT NULL, " +
                        "`type` TEXT NOT NULL, `honor` TEXT NOT NULL, `parasha` TEXT NOT NULL, `amountCents` INTEGER NOT NULL, " +
                        "`paidCents` INTEGER NOT NULL, `dedication` TEXT NOT NULL, `day` INTEGER NOT NULL, `paidAt` INTEGER, " +
                        "`createdAt` INTEGER NOT NULL, FOREIGN KEY(`congregantId`) REFERENCES `congregants`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ledger_congregantId` ON `ledger` (`congregantId`)")
                db.execSQL(
                    "INSERT INTO `ledger` (id, congregantId, type, honor, parasha, amountCents, paidCents, dedication, day, paidAt, createdAt) " +
                        "SELECT id, congregantId, type, aliyahLabel, parasha, amountCents, CASE WHEN isPaid THEN amountCents ELSE 0 END, " +
                        "dedication, createdAt / 86400000, paidAt, createdAt FROM `pledges`",
                )
                db.execSQL("DROP TABLE `pledges`")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `life_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `kind` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, `nameHe` TEXT NOT NULL, `personId` INTEGER, `relation` TEXT NOT NULL, `year` INTEGER NOT NULL, " +
                        "`month` INTEGER NOT NULL, `day` INTEGER NOT NULL, `remind` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`personId`) REFERENCES `congregants`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_life_events_personId` ON `life_events` (`personId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `places` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                        "`nameHe` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `elevation` REAL NOT NULL, " +
                        "`zoneId` TEXT NOT NULL, `source` TEXT NOT NULL, `followDevice` INTEGER NOT NULL, `candleMinutes` INTEGER)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `prayer_rules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `placeId` INTEGER NOT NULL, " +
                        "`service` TEXT NOT NULL, `label` TEXT NOT NULL, `labelHe` TEXT NOT NULL, `days` INTEGER NOT NULL, `anchor` TEXT NOT NULL, " +
                        "`minutes` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`placeId`) REFERENCES `places`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_prayer_rules_placeId` ON `prayer_rules` (`placeId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `prayer_overrides` (`ruleId` INTEGER NOT NULL, `weekStart` INTEGER NOT NULL, `minuteOfDay` INTEGER, " +
                        "PRIMARY KEY(`ruleId`, `weekStart`), FOREIGN KEY(`ruleId`) REFERENCES `prayer_rules`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
            }
        }
    }
}
