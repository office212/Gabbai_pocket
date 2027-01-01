package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

object ScheduleKeys {
    const val WEEKDAY_SHACHARIT = "weekday_shacharit"
    const val WEEKDAY_MINCHA = "weekday_mincha"
    const val WEEKDAY_ARVIT = "weekday_arvit"
    const val FRIDAY_MINCHA = "friday_mincha"
    const val SHABBAT_SHACHARIT = "shabbat_shacharit"
    const val SHABBAT_MINCHA = "shabbat_mincha"
    const val SHABBAT_SEUDAH = "shabbat_seudah"
    const val SHABBAT_ARVIT = "shabbat_arvit"
    const val SUNDAY_SHACHARIT = "sunday_shacharit"

    val defaultTimes = mapOf(
        WEEKDAY_SHACHARIT to "6:45 AM",
        WEEKDAY_MINCHA to "4:25 PM",
        WEEKDAY_ARVIT to "4:55 PM",
        FRIDAY_MINCHA to "4:20 PM",
        SHABBAT_SHACHARIT to "8:30 AM",
        SHABBAT_MINCHA to "4:05 PM",
        SHABBAT_SEUDAH to "4:35 PM",
        SHABBAT_ARVIT to "5:18 PM",
        SUNDAY_SHACHARIT to "8:00 AM"
    )
}

class ShulRepository(
    private val db: ShulDatabase,
    private val preferencesStore: PreferencesStore,
    private val backupManager: BackupManager = BackupManager()
) {
    val congregantsFlow: Flow<List<CongregantEntity>> = db.congregantDao().observeAll()
    val pledgesFlow: Flow<List<PledgeEntity>> = db.pledgeDao().observeAll()
    val announcementsFlow: Flow<List<AnnouncementEntity>> = db.announcementDao().observeAll()
    val scheduleOverridesFlow: Flow<List<ScheduleOverrideEntity>> = db.scheduleDao().observeAll()
    val preferencesFlow: Flow<ShulPreferences> = preferencesStore.preferencesFlow

    suspend fun ensureDemoDataIfFirstLaunch() {
        val prefs = preferencesStore.preferencesFlow.first()
        if (!prefs.demoSeeded && db.congregantDao().count() == 0 && db.announcementDao().count() == 0) {
            seedDemoData()
            preferencesStore.setDemoSeeded(true)
        }
    }

    suspend fun seedDemoData() {
        val now = System.currentTimeMillis()
        val hour = 3_600_000L
        val day = 86_400_000L

        val congregants = listOf(
            CongregantEntity(
                nameEn = "Albert Sassoon",
                nameHe = "אברהם ששון",
                hebrewTitle = "Avraham ben Yosef",
                phone = "(718) 555-0142",
                notes = "Always leads Birchot HaShachar on Shabbat",
                createdAt = now - 30 * day
            ),
            CongregantEntity(
                nameEn = "Ezra Mizrahi",
                nameHe = "עזרא מזרחי",
                hebrewTitle = "Ezra ben Eliyahu",
                phone = "(718) 555-0188",
                notes = "Kiddush sponsor committee",
                createdAt = now - 25 * day
            ),
            CongregantEntity(
                nameEn = "David Cohen",
                nameHe = "דוד כהן",
                hebrewTitle = "David ben Shlomo HaKohen",
                phone = "(718) 555-0117",
                notes = "Kohen — Rishon",
                createdAt = now - 22 * day
            ),
            CongregantEntity(
                nameEn = "Moshe Levi",
                nameHe = "משה לוי",
                hebrewTitle = "Moshe ben Yaakov HaLevi",
                phone = "(718) 555-0164",
                notes = "Levi — Sheni",
                createdAt = now - 20 * day
            ),
            CongregantEntity(
                nameEn = "Yitzhak Tawil",
                nameHe = "יצחק טוויל",
                hebrewTitle = "Yitzhak ben Meir",
                phone = "(718) 555-0193",
                notes = "Chazzan for Shabbat Musaf",
                createdAt = now - 16 * day
            ),
            CongregantEntity(
                nameEn = "Nissim Harari",
                nameHe = "נסים הררי",
                hebrewTitle = "Nissim ben Refael",
                phone = "(718) 555-0129",
                notes = "Morning Tehillim group",
                createdAt = now - 12 * day
            ),
            CongregantEntity(
                nameEn = "Rahamim Dayan",
                nameHe = "רחמים דיין",
                hebrewTitle = "Rahamim ben Chaim",
                phone = "(718) 555-0175",
                notes = "Sponsors Seudah Shlishit monthly",
                createdAt = now - 9 * day
            )
        )

        val ids = db.congregantDao().insertAll(congregants)
        if (ids.size >= 7) {
            val pledges = listOf(
                PledgeEntity(
                    congregantId = ids[0],
                    type = EntryType.ALIYAH.name,
                    aliyahLabel = "Petichat HaHeichal",
                    parasha = "Shemot",
                    amountCents = 10_100,
                    dedication = "Refuah Shlema for Sarah bat Leah",
                    isPaid = true,
                    paidAt = now - 2 * day,
                    createdAt = now - 5 * day
                ),
                PledgeEntity(
                    congregantId = ids[0],
                    type = EntryType.PLEDGE.name,
                    aliyahLabel = "Sefer Torah Fund",
                    parasha = "Vayechi",
                    amountCents = 18_000,
                    dedication = "In memory of Yosef ben Eliyahu z\"l",
                    isPaid = false,
                    createdAt = now - 1 * day
                ),
                PledgeEntity(
                    congregantId = ids[1],
                    type = EntryType.ALIYAH.name,
                    aliyahLabel = "Shlishi",
                    parasha = "Shemot",
                    amountCents = 7_200,
                    dedication = "Le'ilui Nishmat Miriam bat Esther",
                    isPaid = true,
                    paidAt = now - 3 * day,
                    createdAt = now - 6 * day
                ),
                PledgeEntity(
                    congregantId = ids[1],
                    type = EntryType.DONATION.name,
                    aliyahLabel = "Kiddush Sponsorship",
                    parasha = "Shemot",
                    amountCents = 26_000,
                    dedication = "In honor of grandson's birth",
                    isPaid = true,
                    paidAt = now - 1 * day,
                    createdAt = now - 2 * day
                ),
                PledgeEntity(
                    congregantId = ids[2],
                    type = EntryType.ALIYAH.name,
                    aliyahLabel = "Rishon (Kohen)",
                    parasha = "Shemot",
                    amountCents = 5_200,
                    dedication = "Success and parnassah for the community",
                    isPaid = false,
                    createdAt = now - 4 * day
                ),
                PledgeEntity(
                    congregantId = ids[3],
                    type = EntryType.ALIYAH.name,
                    aliyahLabel = "Sheni (Levi)",
                    parasha = "Shemot",
                    amountCents = 5_200,
                    dedication = "B'sha'ah Tovah for the family",
                    isPaid = true,
                    paidAt = now - 2 * day,
                    createdAt = now - 4 * day
                ),
                PledgeEntity(
                    congregantId = ids[4],
                    type = EntryType.ALIYAH.name,
                    aliyahLabel = "Maftir",
                    parasha = "Shemot",
                    amountCents = 10_800,
                    dedication = "In honor of Rabbi & Rabbinit",
                    isPaid = false,
                    createdAt = now - 3 * day
                ),
                PledgeEntity(
                    congregantId = ids[5],
                    type = EntryType.ALIYAH.name,
                    aliyahLabel = "Chamishi",
                    parasha = "Vayechi",
                    amountCents = 3_600,
                    dedication = "Peace for all Am Yisrael",
                    isPaid = true,
                    paidAt = now - 7 * day,
                    createdAt = now - 10 * day
                ),
                PledgeEntity(
                    congregantId = ids[6],
                    type = EntryType.DONATION.name,
                    aliyahLabel = "Seudah Shlishit",
                    parasha = "Shemot",
                    amountCents = 12_600,
                    dedication = "Le'ilui Nishmat Chaim ben Nissim",
                    isPaid = false,
                    createdAt = now - 2 * day
                )
            )
            db.pledgeDao().insertAll(pledges)
        }

        val announcements = listOf(
            AnnouncementEntity(
                titleEn = "Shabbat Kiddush & Seudah",
                bodyEn = "Hot Sephardic Kiddush after Musaf generously sponsored by the Mizrahi family in honor of the birth of their grandson. Mazal Tov!",
                titleHe = "קידוש שבת וסעודה",
                bodyHe = "קידוש מפואר לאחר מוסף באדיבות משפחת מזרחי לכבוד הולדת הנכד. מזל טוב!",
                category = AnnouncementCategory.KIDDUSH.name,
                isPinned = true,
                showOnShabbat = true,
                createdAt = now - 1 * hour,
                updatedAt = now - 1 * hour
            ),
            AnnouncementEntity(
                titleEn = "Early Mincha & Pirkei Avot / Halacha",
                bodyEn = "Shabbat afternoon class on Sephardic Halachot of Shabbat begins 35 minutes before Mincha with Rabbi Hakim in the main sanctuary.",
                titleHe = "שיעור הלכה ומנחה של שבת",
                bodyHe = "שיעור בהלכות שבת לפי מנהג ספרד מתחיל 35 דקות לפני מנחה בהיכל המרכזי עם הרב חכים.",
                category = AnnouncementCategory.CLASS.name,
                isPinned = true,
                showOnShabbat = true,
                createdAt = now - 5 * hour,
                updatedAt = now - 4 * hour
            ),
            AnnouncementEntity(
                titleEn = "Minyan Arrival Reminder",
                bodyEn = "Please arrive on time for Hodou at 8:30 AM and Nishmat at 9:05 AM. Remember to keep phones silenced inside the sanctuary.",
                titleHe = "זמני הגעה לתפילת שחרית",
                bodyHe = "נא להגיע בזמן להודו ב-08:30 ולנשמת ב-09:05. נא להשתיק טלפונים בהיכל.",
                category = AnnouncementCategory.MINYAN.name,
                isPinned = false,
                showOnShabbat = true,
                createdAt = now - 1 * day,
                updatedAt = now - 1 * day
            ),
            AnnouncementEntity(
                titleEn = "Sunday Youth Breakfast & Tehillim",
                bodyEn = "Bring the children Sunday morning at 9:00 AM following Shacharit for Tehillim, parasha stories, and warm pastries.",
                titleHe = "ארוחת בוקר ותהילים לילדים",
                bodyHe = "מוזמנים להביא את הילדים ביום ראשון ב-09:00 לאחר שחרית לתהילים, סיפור פרשה ומאפים.",
                category = AnnouncementCategory.COMMUNITY.name,
                isPinned = false,
                showOnShabbat = true,
                createdAt = now - 2 * day,
                updatedAt = now - 2 * day
            ),
            AnnouncementEntity(
                titleEn = "Motzaei Shabbat Arvit & Selichot Prep",
                bodyEn = "Community Arvit followed by Havdalah with aromatic cloves and hot mint tea. Weekday Shacharit continues daily at 6:45 AM.",
                titleHe = "ערבית והבדלה במוצאי שבת",
                bodyHe = "ערבית בציבור והבדלה עם בשמים ותה נענע חם. שחרית בימות החול מדי יום ב-06:45.",
                category = AnnouncementCategory.SIMCHA.name,
                isPinned = false,
                showOnShabbat = false,
                createdAt = now - 3 * day,
                updatedAt = now - 3 * day
            )
        )
        db.announcementDao().insertAll(announcements)
    }

    suspend fun upsertCongregant(entity: CongregantEntity): Long = db.congregantDao().insert(entity)

    suspend fun updateCongregant(entity: CongregantEntity) = db.congregantDao().update(entity)

    suspend fun deleteCongregant(entity: CongregantEntity) = db.congregantDao().delete(entity)

    suspend fun upsertPledge(entity: PledgeEntity): Long = db.pledgeDao().insert(entity)

    suspend fun updatePledge(entity: PledgeEntity) = db.pledgeDao().update(entity)

    suspend fun deletePledge(entity: PledgeEntity) = db.pledgeDao().delete(entity)

    suspend fun upsertAnnouncement(entity: AnnouncementEntity): Long =
        db.announcementDao().insert(entity)

    suspend fun updateAnnouncement(entity: AnnouncementEntity) =
        db.announcementDao().update(entity)

    suspend fun deleteAnnouncement(entity: AnnouncementEntity) =
        db.announcementDao().delete(entity)

    suspend fun upsertScheduleOverride(key: String, timeText: String) {
        db.scheduleDao().upsert(ScheduleOverrideEntity(key, timeText.trim()))
    }

    suspend fun resetScheduleDefaults() {
        db.scheduleDao().deleteAll()
    }

    suspend fun setLanguage(language: AppLanguage) = preferencesStore.setLanguage(language)
    suspend fun setThemeMode(mode: AppThemeMode) = preferencesStore.setThemeMode(mode)
    suspend fun setShabbatContrastMode(mode: ShabbatContrastMode) =
        preferencesStore.setShabbatContrastMode(mode)
    suspend fun setOnboardingCompleted(done: Boolean) =
        preferencesStore.setOnboardingCompleted(done)
    suspend fun updateShulIdentity(nameEn: String, nameHe: String) =
        preferencesStore.updateShulIdentity(nameEn, nameHe)
    suspend fun setOffsets(candleMinutes: Int, shabbatEndsMinutes: Int) =
        preferencesStore.setOffsets(candleMinutes, shabbatEndsMinutes)
    suspend fun setShabbatDisplayOptions(lockOrientation: Boolean, keepScreenOn: Boolean) =
        preferencesStore.setShabbatDisplayOptions(lockOrientation, keepScreenOn)

    suspend fun exportBackupJson(): String {
        val prefs = preferencesStore.preferencesFlow.first()
        val payload = BackupPayload(
            formatVersion = 1,
            exportedAt = System.currentTimeMillis(),
            shulNameEn = prefs.shulNameEn,
            shulNameHe = prefs.shulNameHe,
            candleLightingOffsetMinutes = prefs.candleLightingOffsetMinutes,
            shabbatEndsOffsetMinutes = prefs.shabbatEndsOffsetMinutes,
            congregants = db.congregantDao().getAllSnapshot().map {
                BackupCongregant(it.id, it.nameEn, it.nameHe, it.hebrewTitle, it.phone, it.notes, it.createdAt)
            },
            pledges = db.pledgeDao().getAllSnapshot().map {
                BackupPledge(
                    it.id, it.congregantId, it.type, it.aliyahLabel, it.parasha,
                    it.amountCents, it.dedication, it.isPaid, it.paidAt, it.createdAt
                )
            },
            announcements = db.announcementDao().getAllSnapshot().map {
                BackupAnnouncement(
                    it.id, it.titleEn, it.bodyEn, it.titleHe, it.bodyHe,
                    it.category, it.isPinned, it.showOnShabbat, it.createdAt, it.updatedAt
                )
            },
            scheduleOverrides = db.scheduleDao().getAllSnapshot().map {
                BackupScheduleOverride(it.key, it.timeText)
            }
        )
        return backupManager.encode(payload)
    }

    suspend fun importBackupJson(json: String): Result<BackupPayload> {
        val payload = backupManager.decode(json)
            ?: return Result.failure(IllegalArgumentException("Invalid backup file format."))
        db.pledgeDao().deleteAll()
        db.congregantDao().deleteAll()
        db.announcementDao().deleteAll()
        db.scheduleDao().deleteAll()

        val idMap = mutableMapOf<Long, Long>()
        payload.congregants.forEach { old ->
            val newId = db.congregantDao().insert(
                CongregantEntity(
                    id = 0,
                    nameEn = old.nameEn,
                    nameHe = old.nameHe,
                    hebrewTitle = old.hebrewTitle,
                    phone = old.phone,
                    notes = old.notes,
                    createdAt = old.createdAt
                )
            )
            idMap[old.id] = newId
        }

        val mappedPledges = payload.pledges.mapNotNull { old ->
            val mappedCongregantId = idMap[old.congregantId] ?: return@mapNotNull null
            PledgeEntity(
                id = 0,
                congregantId = mappedCongregantId,
                type = old.type,
                aliyahLabel = old.aliyahLabel,
                parasha = old.parasha,
                amountCents = old.amountCents,
                dedication = old.dedication,
                isPaid = old.isPaid,
                paidAt = old.paidAt,
                createdAt = old.createdAt
            )
        }
        if (mappedPledges.isNotEmpty()) db.pledgeDao().insertAll(mappedPledges)

        val mappedAnnouncements = payload.announcements.map {
            AnnouncementEntity(
                id = 0,
                titleEn = it.titleEn,
                bodyEn = it.bodyEn,
                titleHe = it.titleHe,
                bodyHe = it.bodyHe,
                category = it.category,
                isPinned = it.isPinned,
                showOnShabbat = it.showOnShabbat,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        }
        if (mappedAnnouncements.isNotEmpty()) db.announcementDao().insertAll(mappedAnnouncements)

        val overrides = payload.scheduleOverrides.map {
            ScheduleOverrideEntity(it.key, it.timeText)
        }
        if (overrides.isNotEmpty()) db.scheduleDao().upsertAll(overrides)

        preferencesStore.updateShulIdentity(payload.shulNameEn, payload.shulNameHe)
        preferencesStore.setOffsets(
            payload.candleLightingOffsetMinutes,
            payload.shabbatEndsOffsetMinutes
        )
        preferencesStore.setDemoSeeded(true)
        return Result.success(payload)
    }

    suspend fun clearAllData() {
        db.pledgeDao().deleteAll()
        db.congregantDao().deleteAll()
        db.announcementDao().deleteAll()
        db.scheduleDao().deleteAll()
    }

    suspend fun restoreDemoData() {
        clearAllData()
        seedDemoData()
        preferencesStore.setDemoSeeded(true)
    }
}
