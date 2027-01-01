package com.pocketshul.gabbai.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.pocketshul.gabbai.core.Minhag
import com.pocketshul.gabbai.core.Opinion
import com.pocketshul.gabbai.core.OpinionKind
import com.pocketshul.gabbai.core.Tr
import com.pocketshul.gabbai.design.BuiltInThemes
import com.pocketshul.gabbai.design.Surface
import com.pocketshul.gabbai.design.ThemeMode
import com.pocketshul.gabbai.design.ThemeSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.util.Currency
import java.util.Locale

enum class Language { ENGLISH, HEBREW }

enum class DateStyle(val title: Tr) {
    HEBREW_FIRST(Tr("Hebrew date first", "תאריך עברי תחילה")),
    CIVIL_FIRST(Tr("Civil date first", "תאריך לועזי תחילה")),
    HEBREW_ONLY(Tr("Hebrew date only", "תאריך עברי בלבד")),
}

enum class BoardLayout(val title: Tr) {
    CARDS(Tr("Cards", "כרטיסים")),
    COMPACT(Tr("Compact list", "רשימה צפופה")),
    LARGE(Tr("Large print", "אותיות גדולות")),
}

enum class TvLayout(val title: Tr) {
    BALANCED(Tr("Times and notices", "זמנים והודעות")),
    TIMES(Tr("Times first", "דגש על זמנים")),
    NOTICES(Tr("Notices first", "דגש על הודעות")),
}

enum class HomeBlockType(val title: Tr) {
    HEADER(Tr("Date and parasha", "תאריך ופרשה")),
    NEXT_PRAYER(Tr("Next prayer", "התפילה הבאה")),
    SHABBAT(Tr("Shabbat and Yom Tov times", "זמני שבת וחג")),
    PRAYERS(Tr("Today's prayers", "תפילות היום")),
    SHABBAT_MODE(Tr("Shabbat Mode button", "כפתור מצב שבת")),
    NOTICES(Tr("Announcements", "הודעות")),
    ZMANIM(Tr("Today's zmanim", "זמני היום")),
    EVENTS(Tr("Upcoming yahrzeits", "ימי זיכרון קרובים")),
    LEDGER(Tr("Ledger summary", "סיכום הנדרים")),
}

@Serializable
data class HomeBlock(val type: HomeBlockType, val visible: Boolean = true)

@Serializable
data class Design(
    val mode: ThemeMode = ThemeMode.THEME,
    val highContrast: Boolean = false,
    val textScale: Float = 1f,
    /** Theme id per surface. Surfaces that are missing use the [Surface.APP] theme. */
    val themes: Map<Surface, String> = mapOf(Surface.APP to BuiltInThemes.DEFAULT),
    val custom: List<ThemeSpec> = emptyList(),
    val boardLayout: BoardLayout = BoardLayout.CARDS,
    val tvLayout: TvLayout = TvLayout.BALANCED,
    val shabbatDark: Boolean = true,
    val home: List<HomeBlock> = HomeBlockType.entries.map { HomeBlock(it, visible = it != HomeBlockType.LEDGER) },
) {
    val allThemes: List<ThemeSpec> get() = custom + BuiltInThemes.all

    fun theme(surface: Surface): ThemeSpec {
        fun find(id: String?) = id?.let { wanted -> allThemes.firstOrNull { it.id == wanted } }
        return find(themes[surface]) ?: find(themes[Surface.APP]) ?: BuiltInThemes.all.first()
    }

    /** Saved order, plus any block added in a later version, without duplicates. */
    val homeBlocks: List<HomeBlock>
        get() = home.distinctBy { it.type }.let { saved -> saved + HomeBlockType.entries.filter { t -> saved.none { it.type == t } }.map { HomeBlock(it, false) } }

    fun withTheme(surface: Surface, id: String?): Design =
        copy(themes = if (id == null && surface != Surface.APP) themes - surface else themes + (surface to (id ?: BuiltInThemes.DEFAULT)))

    fun withSaved(spec: ThemeSpec): Design =
        copy(custom = if (custom.any { it.id == spec.id }) custom.map { if (it.id == spec.id) spec else it } else custom + spec)

    fun without(id: String): Design = copy(
        custom = custom.filterNot { it.id == id },
        themes = themes.filter { (surface, theme) -> theme != id || surface == Surface.APP }
            .mapValues { if (it.value == id) BuiltInThemes.DEFAULT else it.value },
    )
}

@Serializable
data class Reminders(
    val enabled: Boolean = false,
    val daysBefore: Int = 3,
    val hour: Int = 9,
    val lockScreen: Boolean = false,
)

@Serializable
data class Settings(
    val onboarded: Boolean = false,
    /** Null until chosen: follow the device. */
    val language: Language? = null,
    val shulName: String = "",
    val shulNameHe: String = "",
    val activePlaceId: Long = 0,
    val homePlaceId: Long = 0,
    val minhag: Minhag = Minhag(),
    val design: Design = Design(),
    val dateStyle: DateStyle = DateStyle.HEBREW_FIRST,
    /** Null: follow the device. */
    val clock24: Boolean? = null,
    val currency: String = defaultCurrency(),
    val haptics: Boolean = true,
    val lockOrientation: Boolean = true,
    val keepAwake: Boolean = true,
    val reminders: Reminders = Reminders(),
    val lastBackupAt: Long = 0,
) {
    val hebrew: Boolean
        get() = when (language) {
            Language.HEBREW -> true
            Language.ENGLISH -> false
            null -> Locale.getDefault().language.let { it == "iw" || it == "he" }
        }

    fun shul(hebrew: Boolean = this.hebrew): String =
        (if (hebrew) shulNameHe.ifBlank { shulName } else shulName.ifBlank { shulNameHe })

    companion object {
        fun defaultCurrency(): String = runCatching { Currency.getInstance(Locale.getDefault()).getSymbol(Locale.getDefault()) }.getOrDefault("$")
    }
}

/** Lenient on reading, so settings written by a newer or older version never fail as a whole. */
val AppJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    encodeDefaults = true
    prettyPrint = true
}

private object SettingsSerializer : Serializer<Settings> {
    override val defaultValue = Settings()

    override suspend fun readFrom(input: InputStream): Settings = try {
        AppJson.decodeFromString(Settings.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unreadable settings", e)
    }

    override suspend fun writeTo(t: Settings, output: OutputStream) =
        output.write(AppJson.encodeToString(Settings.serializer(), t).encodeToByteArray())
}

fun openSettings(context: Context, scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())): DataStore<Settings> =
    DataStoreFactory.create(
        serializer = SettingsSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler { Settings() },
        migrations = listOf(VersionOneSettings(context)),
        scope = scope,
        produceFile = { context.dataStoreFile("settings.json") },
    )

/** Carries the version 1 preferences over, once. */
private class VersionOneSettings(context: Context) : DataMigration<Settings> {
    private val file = context.preferencesDataStoreFile("pocket_shul_prefs")

    override suspend fun shouldMigrate(currentData: Settings): Boolean = file.exists()
    override suspend fun cleanUp() { file.delete() }

    override suspend fun migrate(currentData: Settings): Settings {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val old = PreferenceDataStoreFactory.create(scope = scope) { file }.data.first()
            fun text(key: String) = old[stringPreferencesKey(key)]
            return currentData.copy(
                language = when (text("language")) { "HE" -> Language.HEBREW; "EN" -> Language.ENGLISH; else -> null },
                shulName = text("shul_name_en").orEmpty(),
                shulNameHe = text("shul_name_he").orEmpty(),
                minhag = currentData.minhag.copy(
                    candleMinutes = old[intPreferencesKey("candle_offset")] ?: 18,
                    shabbatEnd = Opinion(OpinionKind.MINUTES, (old[intPreferencesKey("shabbat_ends_offset")] ?: 42).toDouble()),
                ),
                design = currentData.design.copy(
                    mode = when (text("theme_mode")) { "DARK" -> ThemeMode.DARK; "SYSTEM" -> ThemeMode.SYSTEM; "LIGHT" -> ThemeMode.LIGHT; else -> ThemeMode.THEME },
                    shabbatDark = text("shabbat_contrast") != "LIGHT_PAPER",
                ),
                lockOrientation = old[booleanPreferencesKey("lock_orientation_shabbat")] ?: true,
                keepAwake = old[booleanPreferencesKey("keep_screen_on_shabbat")] ?: true,
            )
        } finally {
            scope.cancel()
        }
    }
}
