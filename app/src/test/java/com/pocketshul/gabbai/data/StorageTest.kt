package com.pocketshul.gabbai.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.pocketshul.gabbai.core.Anchor
import com.pocketshul.gabbai.core.Place
import com.pocketshul.gabbai.core.PlaceSource
import com.pocketshul.gabbai.core.PrayerOverride
import com.pocketshul.gabbai.core.ShulCalendar
import com.pocketshul.gabbai.design.Surface
import com.pocketshul.gabbai.design.ThemeSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StorageTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var db: ShulDatabase
    private lateinit var repository: Repository

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(context, ShulDatabase::class.java).build()
        repository = Repository(context, db, openSettings(context, scope))
    }

    @After
    fun close() {
        db.close()
        scope.cancel()
    }

    private val brooklyn = Place(name = "Brooklyn", nameHe = "ברוקלין", latitude = 40.65, longitude = -73.95, zoneId = "America/New_York", source = PlaceSource.CITY)
    private val jerusalem = Place(name = "Jerusalem", nameHe = "ירושלים", latitude = 31.778, longitude = 35.235, elevation = 754.0, zoneId = "Asia/Jerusalem", candleMinutes = 40)

    private suspend fun fill() {
        val david = repository.save(Person(nameEn = "David Cohen", nameHe = "דוד כהן", createdAt = 1))
        val moshe = repository.save(Person(nameEn = "Moshe Levi", createdAt = 2, tribe = Tribe.LEVI))
        repository.save(LedgerEntry(congregantId = david, honor = "Shlishi", amountCents = 18_000, paidCents = 5_000, day = 20_000, createdAt = 3))
        repository.save(LedgerEntry(congregantId = david, type = EntryType.DONATION, amountCents = 3_333, paidCents = 3_333, paidAt = 9, day = 20_001, createdAt = 4))
        repository.save(LedgerEntry(congregantId = moshe, amountCents = 0, day = 20_002, createdAt = 5))
        repository.save(Announcement(titleEn = "Kiddush", bodyEn = "\"Quoted\"\n<b>עברית</b> 🕍", startDay = 5, endDay = 9, createdAt = 6, updatedAt = 7))
        repository.save(LifeEvent(kind = LifeEventKind.YAHRZEIT, name = "Sarah", personId = david, year = 5770, month = 12, day = 7))
        val first = repository.save(brooklyn, suggestTimes = true)
        repository.save(jerusalem, suggestTimes = true)
        val rule = repository.rules.first().first { it.placeId == first }
        repository.override(PrayerOverride(rule.id, 19_996, 400))
        repository.update { it.copy(onboarded = true, shulName = "Magen David") }
    }

    private suspend fun contents() = repository.createBackup(0).copy(exportedAt = 0)

    @Test
    fun `editing a congregant keeps his whole history`() = runBlocking {
        fill()
        val before = repository.ledger.first()
        val david = repository.people.first().first { it.nameEn == "David Cohen" }
        repository.save(david.copy(phone = "555"))
        assertEquals(before, repository.ledger.first())
        assertEquals(david.id, repository.events.first().single().personId)
        assertEquals("555", repository.people.first().first { it.id == david.id }.phone)
    }

    @Test
    fun `deleting a congregant can be undone completely`() = runBlocking {
        fill()
        val before = contents()
        val undo = repository.delete(repository.people.first().first { it.nameEn == "David Cohen" })
        assertEquals(1, repository.ledger.first().size)
        assertNull(repository.events.first().single().personId)
        undo()
        assertEquals(before.copy(ledger = before.ledger.sortedBy { it.id }, people = before.people.sortedBy { it.id }), contents().let { c -> c.copy(ledger = c.ledger.sortedBy { it.id }, people = c.people.sortedBy { it.id }) })
    }

    @Test
    fun `a backup restores exactly what was exported`() = runBlocking {
        fill()
        val image = picture()
        repository.update { s ->
            val mine = ThemeSpec("custom-1", "Mine", "שלי", 0x112233, 0xAABBCC, 0xFFFFFF, headerImage = image)
            s.copy(design = s.design.withSaved(mine).withTheme(Surface.TV, mine.id))
        }
        val original = contents()
        val text = BackupCodec.encode(original)
        repository.eraseEverything(1)
        assertTrue(repository.people.first().isEmpty() && repository.places.first().isEmpty())
        repository.images.file(image).delete()

        repository.restore(BackupCodec.decode(text), 2)
        assertEquals(original, contents())
        assertTrue(repository.images.file(image).exists())
        assertEquals("custom-1", repository.settings.first().design.theme(Surface.TV).id)
    }

    @Test
    fun `a restore can be undone, and a bad file changes nothing`() = runBlocking {
        fill()
        val original = contents()
        val good = BackupCodec.encode(original)
        val bad = listOf(
            "", "{}", "[]", "not json", good.dropLast(200), good.replace("pocket-shul-gabbai", "other-app"), good.replace("\"formatVersion\": 2", "\"formatVersion\": 99"),
            good.replaceFirst("\"congregantId\": 1", "\"congregantId\": 77"), good.replace("\"paidCents\": 5000", "\"paidCents\": 50000000"),
            good.replace("\"latitude\": 31.778", "\"latitude\": 931.778"), good.replace("\"month\": 12", "\"month\": 14"),
        )
        bad.forEach { text -> assertThrows(text.take(60), BackupError::class.java) { BackupCodec.decode(text) } }
        assertEquals(original, contents())

        repository.restore(Backup(exportedAt = 0, settings = Settings(shulName = "Other")), 5)
        assertEquals("Other", repository.settings.first().shulName)
        repository.undoRestore(6)
        assertEquals(original, contents())
    }

    @Test
    fun `a failing restore rolls back completely`() = runBlocking {
        fill()
        val original = contents()
        // Passes no validation here on purpose: two rows with one id make the database itself refuse.
        val broken = original.copy(people = original.people + original.people.first())
        assertTrue(runCatching { repository.restore(broken, 1) }.isFailure)
        assertEquals(original, contents())
    }

    @Test
    fun `version 1 backups can still be restored`() = runBlocking {
        val text = """{"formatVersion":1,"exportedAt":5,"shulNameEn":"Old Shul","shulNameHe":"ישן","candleLightingOffsetMinutes":20,"shabbatEndsOffsetMinutes":50,
            "congregants":[{"id":3,"nameEn":"Ezra","createdAt":86400000}],
            "pledges":[{"id":9,"congregantId":3,"type":"ALIYAH","aliyahLabel":"Maftir","parasha":"Bo","amountCents":1800,"isPaid":true,"paidAt":7,"createdAt":172800000}],
            "announcements":[{"id":1,"titleEn":"A","bodyEn":"B","category":"KIDDUSH","isPinned":true,"showOnShabbat":false,"createdAt":1,"updatedAt":2}],
            "scheduleOverrides":[{"key":"weekday_shacharit","timeText":"6:15 AM"}]}"""
        repository.restore(BackupCodec.decode(text), 1)
        val settings = repository.settings.first()
        assertEquals(listOf("Old Shul", "20", "50.0"), listOf(settings.shulName, "${settings.minhag.candleMinutes}", "${settings.minhag.shabbatEnd.value}"))
        val entry = repository.ledger.first().single()
        assertEquals(listOf<Any?>("Maftir", 1800L, 2L), listOf(entry.honor, entry.paidCents, entry.day))
        assertTrue(!settings.onboarded)
        repository.save(brooklyn)
        assertTrue(repository.rules.first().any { it.anchor == Anchor.FIXED && it.minutes == 375 })
    }

    @Test
    fun `switching place changes the whole board at once`() = runBlocking {
        fill()
        val now = Instant.parse("2027-01-01T10:00:00Z")
        val (home, other) = repository.places.first()
        // A newly added place becomes active; the first stays home.
        assertEquals(other.id, repository.settings.first().activePlaceId)
        assertEquals(home.id, repository.settings.first().homePlaceId)
        val there = repository.board.first().calendar!!
        repository.update { it.copy(activePlaceId = home.id) }
        val here = repository.board.first().calendar!!
        assertEquals(listOf("Jerusalem", "Brooklyn"), listOf(there.place.name, here.place.name))
        assertNotEquals(there.restSpan(now), here.restSpan(now))
        assertNotEquals(there.prayers(LocalDate.of(2027, 1, 1)).map { it.time }, here.prayers(LocalDate.of(2027, 1, 1)).map { it.time })
        assertTrue(here.rules.isNotEmpty() && here.rules.all { it.placeId == home.id })
        // Deleting the active place falls back to home.
        repository.delete(home)
        assertEquals(other.id, repository.board.first().calendar!!.place.id)
        assertTrue(repository.rules.first().none { it.placeId == home.id })
    }

    @Test
    fun `old weekly changes are removed, current ones stay`() = runBlocking {
        fill()
        val rule = repository.rules.first().first()
        val today = LocalDate.of(2027, 1, 5)
        val week = ShulCalendar.weekStart(today)
        repository.override(PrayerOverride(rule.id, week, 300))
        repository.override(PrayerOverride(rule.id, week - 14, 300))
        repository.expireOverrides(today)
        assertEquals(listOf(week), repository.createBackup(0).overrides.map { it.weekStart })
    }

    @Test
    fun `the version 1 database is upgraded without losing anything`() {
        val name = "upgrade.db"
        val old = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE `congregants` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nameEn` TEXT NOT NULL, `nameHe` TEXT NOT NULL, `hebrewTitle` TEXT NOT NULL, `phone` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE `pledges` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `congregantId` INTEGER NOT NULL, `type` TEXT NOT NULL, `aliyahLabel` TEXT NOT NULL, `parasha` TEXT NOT NULL, `amountCents` INTEGER NOT NULL, `dedication` TEXT NOT NULL, `isPaid` INTEGER NOT NULL, `paidAt` INTEGER, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`congregantId`) REFERENCES `congregants`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                    db.execSQL("CREATE INDEX `index_pledges_congregantId` ON `pledges` (`congregantId`)")
                    db.execSQL("CREATE TABLE `announcements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `titleEn` TEXT NOT NULL, `bodyEn` TEXT NOT NULL, `titleHe` TEXT NOT NULL, `bodyHe` TEXT NOT NULL, `category` TEXT NOT NULL, `isPinned` INTEGER NOT NULL, `showOnShabbat` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE `schedule_overrides` (`key` TEXT NOT NULL, `timeText` TEXT NOT NULL, PRIMARY KEY(`key`))")
                    db.execSQL("INSERT INTO congregants VALUES (4,'Ezra','עזרא','','1','n',5)")
                    db.execSQL("INSERT INTO pledges VALUES (8,4,'PLEDGE','Fund','Bo',1999,'for',0,NULL,172800001), (9,4,'ALIYAH','Maftir','Bo',500,'',1,7,172800001)")
                    db.execSQL("INSERT INTO announcements VALUES (2,'T','B','','','CLASS',1,0,1,2)")
                    db.execSQL("INSERT INTO schedule_overrides VALUES ('weekday_mincha','4:25 PM')")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build(),
        )
        old.writableDatabase
        old.close()

        val upgraded = Room.databaseBuilder(context, ShulDatabase::class.java, name).addMigrations(ShulDatabase.MIGRATION_1_2).build()
        runBlocking {
            val dao = upgraded.dao()
            assertEquals("עזרא", dao.people().first().single().nameHe)
            assertEquals(listOf(Triple(1999L, 0L, 2L), Triple(500L, 500L, 2L)), dao.ledger().first().sortedBy { it.id }.map { Triple(it.amountCents, it.paidCents, it.day) })
            assertEquals(NoticeCategory.CLASS, dao.announcements().first().single().category)
            assertEquals("4:25 PM", dao.legacyTimes().single().timeText)
        }
        upgraded.close()
    }

    @Test
    fun `themes can be shared as a file`() {
        val image = picture()
        val theme = ThemeSpec("custom-9", "Gold", "", 1, 2, 3, logoImage = image)
        val text = BackupCodec.encodeTheme(ThemeFile(theme = theme, images = repository.images.export(theme.images)))
        repository.images.file(image).delete()
        val read = BackupCodec.decodeTheme(text)
        assertEquals(theme, read.theme)
        repository.images.restore(read.images)
        assertEquals(20, repository.images.load(image)!!.width)
        // Names are checked, so a crafted file cannot write outside the image folder.
        assertThrows(BackupError::class.java) { BackupCodec.decodeTheme(text.replace(image, "../../databases/x.webp")) }
        assertThrows(BackupError::class.java) { BackupCodec.decodeTheme("{}") }
    }

    private fun picture(): String {
        val file = File(context.cacheDir, "in.png")
        file.outputStream().use { Bitmap.createBitmap(20, 10, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        return repository.images.import(Uri.fromFile(file))!!
    }

    // ---- Offline places --------------------------------------------------------------------------------------

    @Test
    fun `places are found in both languages and by position`() {
        val index = CityIndex.parse(File("src/main/assets/places.bin").readBytes())
        assertTrue(index.size > 60_000)
        assertEquals("Jerusalem", index.search("jerus").first().name)
        assertEquals("Jerusalem", index.search("ירושלים").first().name)
        assertEquals("London", index.search("london").first().name)
        assertEquals("Monsey", index.search("monsey").first().name)
        assertEquals("New York City", index.search("new york").first().name)
        assertEquals(emptyList<City>(), index.search("zzzzqq"))
        assertEquals("America/New_York", index.describe(40.5795, -74.1502, PlaceSource.GPS).zoneId)
        val kotel = index.describe(31.7767, 35.2345, PlaceSource.GPS)
        assertEquals(listOf<Any?>("Asia/Jerusalem", 40), listOf(kotel.zoneId, kotel.candleMinutes))
        assertEquals("Asia/Jerusalem", index.describe(31.655, 35.120, PlaceSource.MAP).zoneId) // Gush Etzion
        val ocean = index.describe(0.0, -140.0, PlaceSource.MAP)
        assertTrue(ocean.name.contains("140.0000°W"))
        for (i in 0 until index.size step 97) assertTrue(index[i].name, Place.isValidZone(index[i].zoneId))
        assertTrue(WorldMap.load(context).rings.size > 1000)
    }
}
