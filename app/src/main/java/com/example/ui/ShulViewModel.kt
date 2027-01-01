package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AnnouncementCategory
import com.example.data.AnnouncementEntity
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.data.CongregantEntity
import com.example.data.EntryType
import com.example.data.PledgeEntity
import com.example.data.PreferencesStore
import com.example.data.ScheduleKeys
import com.example.data.ShabbatContrastMode
import com.example.data.ShulDatabase
import com.example.data.ShulPreferences
import com.example.data.ShulRepository
import com.example.domain.DailyZmanim
import com.example.domain.HebrewCalendarEngine
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppRoute {
    HOME,
    GABBAI,
    ANNOUNCEMENTS,
    SETTINGS,
    SHABBAT_MODE,
    TV_DISPLAY
}

data class CongregantSummary(
    val congregant: CongregantEntity,
    val pledges: List<PledgeEntity>,
    val totalPledgedCents: Long,
    val totalPaidCents: Long,
    val totalOpenCents: Long,
    val entryCount: Int
)

data class ShulUiState(
    val isReady: Boolean = false,
    val prefs: ShulPreferences = ShulPreferences(),
    val zmanim: DailyZmanim = HebrewCalendarEngine.computeForNow(),
    val scheduleTimes: Map<String, String> = ScheduleKeys.defaultTimes,
    val congregants: List<CongregantEntity> = emptyList(),
    val pledges: List<PledgeEntity> = emptyList(),
    val congregantSummaries: List<CongregantSummary> = emptyList(),
    val totalPledgedCents: Long = 0L,
    val totalPaidCents: Long = 0L,
    val totalOpenCents: Long = 0L,
    val announcements: List<AnnouncementEntity> = emptyList(),
    val shabbatAnnouncements: List<AnnouncementEntity> = emptyList()
)

class ShulViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ShulRepository(
        db = ShulDatabase.getInstance(application),
        preferencesStore = PreferencesStore(application)
    )

    private val _currentRoute = MutableStateFlow(AppRoute.HOME)
    val currentRoute: StateFlow<AppRoute> = _currentRoute

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    val uiState: StateFlow<ShulUiState> = combine(
        repository.preferencesFlow,
        repository.congregantsFlow,
        repository.pledgesFlow,
        repository.announcementsFlow,
        repository.scheduleOverridesFlow
    ) { prefs, congregants, pledges, announcements, overrides ->
        val zmanim = HebrewCalendarEngine.computeForNow(
            candleOffsetMinutes = prefs.candleLightingOffsetMinutes,
            shabbatEndsOffsetMinutes = prefs.shabbatEndsOffsetMinutes
        )

        val mergedTimes = ScheduleKeys.defaultTimes.toMutableMap()
        overrides.forEach { if (it.timeText.isNotBlank()) mergedTimes[it.key] = it.timeText }

        val grouped = pledges.groupBy { it.congregantId }
        val summaries = congregants.map { c ->
            val list = grouped[c.id].orEmpty().sortedByDescending { it.createdAt }
            val paid = list.filter { it.isPaid }.sumOf { it.amountCents }
            val open = list.filter { !it.isPaid }.sumOf { it.amountCents }
            CongregantSummary(
                congregant = c,
                pledges = list,
                totalPledgedCents = paid + open,
                totalPaidCents = paid,
                totalOpenCents = open,
                entryCount = list.size
            )
        }

        val totalPaid = pledges.filter { it.isPaid }.sumOf { it.amountCents }
        val totalOpen = pledges.filter { !it.isPaid }.sumOf { it.amountCents }

        val sortedAnnouncements = announcements.sortedWith(
            compareByDescending<AnnouncementEntity> { it.isPinned }
                .thenByDescending { it.updatedAt }
        )
        val shabbatList = sortedAnnouncements.filter { it.showOnShabbat }

        ShulUiState(
            isReady = true,
            prefs = prefs,
            zmanim = zmanim,
            scheduleTimes = mergedTimes,
            congregants = congregants,
            pledges = pledges,
            congregantSummaries = summaries,
            totalPledgedCents = totalPaid + totalOpen,
            totalPaidCents = totalPaid,
            totalOpenCents = totalOpen,
            announcements = sortedAnnouncements,
            shabbatAnnouncements = shabbatList
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ShulUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureDemoDataIfFirstLaunch()
        }
    }

    fun navigateTo(route: AppRoute) {
        _currentRoute.value = route
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val current = uiState.value.prefs.language
            repository.setLanguage(if (current == AppLanguage.EN) AppLanguage.HE else AppLanguage.EN)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { repository.setLanguage(language) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun toggleShabbatContrastMode() {
        viewModelScope.launch {
            val next = if (uiState.value.prefs.shabbatContrastMode == ShabbatContrastMode.DARK_OLED) {
                ShabbatContrastMode.LIGHT_PAPER
            } else {
                ShabbatContrastMode.DARK_OLED
            }
            repository.setShabbatContrastMode(next)
        }
    }

    fun setShabbatContrastMode(mode: ShabbatContrastMode) {
        viewModelScope.launch { repository.setShabbatContrastMode(mode) }
    }

    fun completeOnboarding(nameEn: String, nameHe: String) {
        viewModelScope.launch {
            repository.updateShulIdentity(nameEn, nameHe)
            repository.setOnboardingCompleted(true)
        }
    }

    fun updateShulIdentity(nameEn: String, nameHe: String) {
        viewModelScope.launch {
            repository.updateShulIdentity(nameEn, nameHe)
            emitMessage("Congregation profile saved")
        }
    }

    fun setOffsets(candleMinutes: Int, shabbatEndsMinutes: Int) {
        viewModelScope.launch { repository.setOffsets(candleMinutes, shabbatEndsMinutes) }
    }

    fun setShabbatDisplayOptions(lockOrientation: Boolean, keepScreenOn: Boolean) {
        viewModelScope.launch {
            repository.setShabbatDisplayOptions(lockOrientation, keepScreenOn)
        }
    }

    fun saveCongregant(
        existing: CongregantEntity?,
        nameEn: String,
        nameHe: String,
        hebrewTitle: String,
        phone: String,
        notes: String
    ) {
        if (nameEn.isBlank() && nameHe.isBlank()) return
        viewModelScope.launch {
            val entity = if (existing == null) {
                CongregantEntity(
                    nameEn = nameEn.ifBlank { nameHe }.trim(),
                    nameHe = nameHe.trim(),
                    hebrewTitle = hebrewTitle.trim(),
                    phone = phone.trim(),
                    notes = notes.trim()
                )
            } else {
                existing.copy(
                    nameEn = nameEn.ifBlank { nameHe }.trim(),
                    nameHe = nameHe.trim(),
                    hebrewTitle = hebrewTitle.trim(),
                    phone = phone.trim(),
                    notes = notes.trim()
                )
            }
            repository.upsertCongregant(entity)
            emitMessage(if (existing == null) "Congregant added" else "Congregant updated")
        }
    }

    fun deleteCongregant(entity: CongregantEntity) {
        viewModelScope.launch {
            repository.deleteCongregant(entity)
            emitMessage("Congregant removed")
        }
    }

    fun savePledge(
        existing: PledgeEntity?,
        congregantId: Long,
        type: EntryType,
        aliyahLabel: String,
        amountDollarsText: String,
        dedication: String,
        isPaid: Boolean
    ) {
        val cleaned = amountDollarsText.replace("$", "").replace(",", "").trim()
        val cents = ((cleaned.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(0L)
        val now = System.currentTimeMillis()
        val currentParasha = uiState.value.zmanim.parashaEn

        viewModelScope.launch {
            val entity = if (existing == null) {
                PledgeEntity(
                    congregantId = congregantId,
                    type = type.name,
                    aliyahLabel = aliyahLabel.trim(),
                    parasha = currentParasha,
                    amountCents = cents,
                    dedication = dedication.trim(),
                    isPaid = isPaid,
                    paidAt = if (isPaid) now else null,
                    createdAt = now
                )
            } else {
                existing.copy(
                    type = type.name,
                    aliyahLabel = aliyahLabel.trim(),
                    amountCents = cents,
                    dedication = dedication.trim(),
                    isPaid = isPaid,
                    paidAt = if (isPaid) existing.paidAt ?: now else null
                )
            }
            repository.upsertPledge(entity)
            emitMessage(if (existing == null) "Entry recorded" else "Entry updated")
        }
    }

    fun togglePledgePaid(pledge: PledgeEntity) {
        viewModelScope.launch {
            val nowPaid = !pledge.isPaid
            repository.updatePledge(
                pledge.copy(
                    isPaid = nowPaid,
                    paidAt = if (nowPaid) System.currentTimeMillis() else null
                )
            )
            emitMessage(if (nowPaid) "Marked as paid" else "Marked as open")
        }
    }

    fun deletePledge(pledge: PledgeEntity) {
        viewModelScope.launch {
            repository.deletePledge(pledge)
            emitMessage("Entry deleted")
        }
    }

    fun saveAnnouncement(
        existing: AnnouncementEntity?,
        titleEn: String,
        bodyEn: String,
        titleHe: String,
        bodyHe: String,
        category: AnnouncementCategory,
        isPinned: Boolean,
        showOnShabbat: Boolean
    ) {
        if (titleEn.isBlank() && titleHe.isBlank()) return
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            val entity = if (existing == null) {
                AnnouncementEntity(
                    titleEn = titleEn.ifBlank { titleHe }.trim(),
                    bodyEn = bodyEn.ifBlank { bodyHe }.trim(),
                    titleHe = titleHe.trim(),
                    bodyHe = bodyHe.trim(),
                    category = category.name,
                    isPinned = isPinned,
                    showOnShabbat = showOnShabbat,
                    createdAt = now,
                    updatedAt = now
                )
            } else {
                existing.copy(
                    titleEn = titleEn.ifBlank { titleHe }.trim(),
                    bodyEn = bodyEn.ifBlank { bodyHe }.trim(),
                    titleHe = titleHe.trim(),
                    bodyHe = bodyHe.trim(),
                    category = category.name,
                    isPinned = isPinned,
                    showOnShabbat = showOnShabbat,
                    updatedAt = now
                )
            }
            repository.upsertAnnouncement(entity)
            emitMessage(if (existing == null) "Announcement posted" else "Announcement updated")
        }
    }

    fun toggleAnnouncementPinned(entity: AnnouncementEntity) {
        viewModelScope.launch {
            repository.updateAnnouncement(
                entity.copy(isPinned = !entity.isPinned, updatedAt = System.currentTimeMillis())
            )
        }
    }

    fun toggleAnnouncementShabbat(entity: AnnouncementEntity) {
        viewModelScope.launch {
            repository.updateAnnouncement(
                entity.copy(
                    showOnShabbat = !entity.showOnShabbat,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteAnnouncement(entity: AnnouncementEntity) {
        viewModelScope.launch {
            repository.deleteAnnouncement(entity)
            emitMessage("Announcement removed")
        }
    }

    fun updateScheduleTime(key: String, timeText: String) {
        if (timeText.isBlank()) return
        viewModelScope.launch {
            repository.upsertScheduleOverride(key, timeText)
            emitMessage("Schedule updated")
        }
    }

    fun resetScheduleDefaults() {
        viewModelScope.launch {
            repository.resetScheduleDefaults()
            emitMessage("Minyan times reset to defaults")
        }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun importBackupJson(json: String) {
        viewModelScope.launch {
            repository.importBackupJson(json)
                .onSuccess { payload ->
                    emitMessage(
                        "Imported ${payload.congregants.size} congregants & ${payload.announcements.size} announcements"
                    )
                }
                .onFailure {
                    emitMessage("Could not read backup file. Please choose a valid JSON backup.")
                }
        }
    }

    fun restoreDemoData() {
        viewModelScope.launch {
            repository.restoreDemoData()
            emitMessage("Demo congregation data restored")
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            emitMessage("All local data cleared")
        }
    }

    fun showMessage(text: String) {
        _messages.tryEmit(text)
    }

    private fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }
}
