package com.pocketshul.gabbai.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import com.pocketshul.gabbai.MainActivity
import com.pocketshul.gabbai.ShulApp
import com.pocketshul.gabbai.core.Place
import com.pocketshul.gabbai.core.PlaceSource
import com.pocketshul.gabbai.data.Announcement
import com.pocketshul.gabbai.data.EntryType
import com.pocketshul.gabbai.data.Language
import com.pocketshul.gabbai.data.LedgerEntry
import com.pocketshul.gabbai.data.LifeEvent
import com.pocketshul.gabbai.data.LifeEventKind
import com.pocketshul.gabbai.data.NoticeCategory
import com.pocketshul.gabbai.data.Person
import com.pocketshul.gabbai.data.Repository
import com.pocketshul.gabbai.data.ShulDatabase
import com.pocketshul.gabbai.data.Tribe
import com.pocketshul.gabbai.data.openSettings
import java.io.File
import java.time.Instant

/** The real app on a throw-away database, at a fixed moment: Thursday noon in Jerusalem, two days before Shabbat. */
class TestShulApp : ShulApp() {
    var time: Instant = Instant.parse("2027-01-07T10:00:00Z")
    override fun now(): Instant = time
    override val repository: Repository by lazy { Repository(this, Room.inMemoryDatabaseBuilder(this, ShulDatabase::class.java).allowMainThreadQueries().build(), openSettings(this)) }
    override fun watchForChanges() = Unit
}

object TestShul {
    val jerusalem = Place(name = "Jerusalem", nameHe = "ירושלים", latitude = 31.778, longitude = 35.235, elevation = 754.0, zoneId = "Asia/Jerusalem", source = PlaceSource.CITY, candleMinutes = 40)
    val brooklyn = Place(name = "Brooklyn", nameHe = "ברוקלין", latitude = 40.65, longitude = -73.95, zoneId = "America/New_York", source = PlaceSource.CITY)

    suspend fun fill(repository: Repository, hebrew: Boolean) {
        repository.save(brooklyn, suggestTimes = true)
        repository.save(jerusalem, suggestTimes = true)
        repository.update {
            it.copy(
                onboarded = true, language = if (hebrew) Language.HEBREW else Language.ENGLISH, clock24 = hebrew, currency = if (hebrew) "₪" else "$",
                shulName = "Ohel Yosef Sephardic Congregation", shulNameHe = "קהילת אוהל יוסף",
            )
        }
        val david = repository.save(Person(nameEn = "David Cohen", nameHe = "דוד כהן", hebrewTitle = "דוד בן אברהם", phone = "+972 50-123-4567", tribe = Tribe.KOHEN, createdAt = 1))
        val moshe = repository.save(Person(nameEn = "Moshe Azoulay", nameHe = "משה אזולאי", hebrewTitle = "משה בן יעקב", createdAt = 2))
        repository.save(Person(nameEn = "Yosef Levi", nameHe = "יוסף לוי", tribe = Tribe.LEVI, createdAt = 3))
        repository.save(LedgerEntry(congregantId = david, honor = "שלישי", amountCents = 18_000, paidCents = 5_000, day = 20_823, parasha = "וארא", dedication = "לעילוי נשמת אביו", createdAt = 3))
        repository.save(LedgerEntry(congregantId = david, type = EntryType.DONATION, amountCents = 52_050, paidCents = 52_050, paidAt = 9, day = 20_800, createdAt = 4))
        repository.save(LedgerEntry(congregantId = moshe, honor = "מפטיר", amountCents = 101_000, paidCents = 101_000, paidAt = 9, day = 20_824, createdAt = 5))
        repository.save(LifeEvent(kind = LifeEventKind.YAHRZEIT, name = "Avraham Cohen", nameHe = "אברהם כהן", relation = "אביו של דוד", personId = david, year = 5770, month = 11, day = 3))
        repository.save(LifeEvent(kind = LifeEventKind.BIRTHDAY, name = "Yosef Levi", nameHe = "יוסף לוי", year = 5750, month = 12, day = 10))
        repository.save(Announcement(titleEn = "Kiddush this Shabbat", bodyEn = "Sponsored by the Azoulay family in honor of the birth of their daughter. Everyone is welcome after Musaf.", titleHe = "קידוש השבת", bodyHe = "בחסות משפחת אזולאי לרגל הולדת הבת. הציבור מוזמן לאחר מוסף.", category = NoticeCategory.KIDDUSH, isPinned = true, createdAt = 1, updatedAt = 1))
        repository.save(Announcement(titleEn = "Daily Halacha class", bodyEn = "With Rabbi Mizrahi, between Mincha and Arvit.", titleHe = "שיעור הלכה יומי", bodyHe = "עם הרב מזרחי, בין מנחה לערבית.", category = NoticeCategory.CLASS, createdAt = 2, updatedAt = 2))
        repository.save(Announcement(titleEn = "Roof fund meeting", bodyEn = "Tuesday evening.", titleHe = "אסיפת קרן הגג", bodyHe = "יום שלישי בערב.", showOnShabbat = false, startDay = 20_830, createdAt = 3, updatedAt = 3))
    }

    fun model(activity: MainActivity): AppModel = ViewModelProvider(activity, AppModel.Factory)[AppModel::class.java]

    /** Saves what is on screen to build/screens, for looking at. */
    fun snap(activity: ComponentActivity, name: String): Bitmap = snap(activity.window.decorView, name)

    fun snap(view: View, name: String): Bitmap {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        save(bitmap, name)
        return bitmap
    }

    fun save(bitmap: Bitmap, name: String) {
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
