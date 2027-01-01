package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.shulDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pocket_shul_prefs"
)

enum class AppLanguage { EN, HE }

enum class AppThemeMode { LIGHT, DARK, SYSTEM }

enum class ShabbatContrastMode { DARK_OLED, LIGHT_PAPER }

data class ShulPreferences(
    val language: AppLanguage = AppLanguage.EN,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val shabbatContrastMode: ShabbatContrastMode = ShabbatContrastMode.DARK_OLED,
    val onboardingCompleted: Boolean = false,
    val demoSeeded: Boolean = false,
    val shulNameEn: String = "Kehilat Magen David",
    val shulNameHe: String = "קהילת מגן דוד",
    val locationLabelEn: String = "Staten Island, NY",
    val locationLabelHe: String = "סטטן איילנד, ניו יורק",
    val candleLightingOffsetMinutes: Int = 18,
    val shabbatEndsOffsetMinutes: Int = 42,
    val lockOrientationInShabbat: Boolean = true,
    val keepScreenOnInShabbat: Boolean = true
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SHABBAT_CONTRAST = stringPreferencesKey("shabbat_contrast")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DEMO_SEEDED = booleanPreferencesKey("demo_seeded")
        val SHUL_NAME_EN = stringPreferencesKey("shul_name_en")
        val SHUL_NAME_HE = stringPreferencesKey("shul_name_he")
        val CANDLE_OFFSET = intPreferencesKey("candle_offset")
        val SHABBAT_ENDS_OFFSET = intPreferencesKey("shabbat_ends_offset")
        val LOCK_ORIENTATION = booleanPreferencesKey("lock_orientation_shabbat")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on_shabbat")
    }

    val preferencesFlow: Flow<ShulPreferences> = context.shulDataStore.data.map { prefs ->
        val lang = runCatching {
            AppLanguage.valueOf(prefs[Keys.LANGUAGE] ?: AppLanguage.EN.name)
        }.getOrDefault(AppLanguage.EN)
        val theme = runCatching {
            AppThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: AppThemeMode.LIGHT.name)
        }.getOrDefault(AppThemeMode.LIGHT)
        val contrast = runCatching {
            ShabbatContrastMode.valueOf(
                prefs[Keys.SHABBAT_CONTRAST] ?: ShabbatContrastMode.DARK_OLED.name
            )
        }.getOrDefault(ShabbatContrastMode.DARK_OLED)
        ShulPreferences(
            language = lang,
            themeMode = theme,
            shabbatContrastMode = contrast,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            demoSeeded = prefs[Keys.DEMO_SEEDED] ?: false,
            shulNameEn = prefs[Keys.SHUL_NAME_EN] ?: "Kehilat Magen David",
            shulNameHe = prefs[Keys.SHUL_NAME_HE] ?: "קהילת מגן דוד",
            candleLightingOffsetMinutes = prefs[Keys.CANDLE_OFFSET] ?: 18,
            shabbatEndsOffsetMinutes = prefs[Keys.SHABBAT_ENDS_OFFSET] ?: 42,
            lockOrientationInShabbat = prefs[Keys.LOCK_ORIENTATION] ?: true,
            keepScreenOnInShabbat = prefs[Keys.KEEP_SCREEN_ON] ?: true
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.shulDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.shulDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setShabbatContrastMode(mode: ShabbatContrastMode) {
        context.shulDataStore.edit { it[Keys.SHABBAT_CONTRAST] = mode.name }
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.shulDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = done }
    }

    suspend fun setDemoSeeded(seeded: Boolean) {
        context.shulDataStore.edit { it[Keys.DEMO_SEEDED] = seeded }
    }

    suspend fun updateShulIdentity(nameEn: String, nameHe: String) {
        context.shulDataStore.edit {
            it[Keys.SHUL_NAME_EN] = nameEn.ifBlank { "Kehilat Magen David" }
            it[Keys.SHUL_NAME_HE] = nameHe.ifBlank { "קהילת מגן דוד" }
        }
    }

    suspend fun setOffsets(candleMinutes: Int, shabbatEndsMinutes: Int) {
        context.shulDataStore.edit {
            it[Keys.CANDLE_OFFSET] = candleMinutes.coerceIn(10, 45)
            it[Keys.SHABBAT_ENDS_OFFSET] = shabbatEndsMinutes.coerceIn(30, 75)
        }
    }

    suspend fun setShabbatDisplayOptions(lockOrientation: Boolean, keepScreenOn: Boolean) {
        context.shulDataStore.edit {
            it[Keys.LOCK_ORIENTATION] = lockOrientation
            it[Keys.KEEP_SCREEN_ON] = keepScreenOn
        }
    }
}
