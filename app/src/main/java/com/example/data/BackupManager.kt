package com.example.data

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val formatVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val shulNameEn: String = "Kehilat Magen David",
    val shulNameHe: String = "קהילת מגן דוד",
    val candleLightingOffsetMinutes: Int = 18,
    val shabbatEndsOffsetMinutes: Int = 42,
    val congregants: List<BackupCongregant> = emptyList(),
    val pledges: List<BackupPledge> = emptyList(),
    val announcements: List<BackupAnnouncement> = emptyList(),
    val scheduleOverrides: List<BackupScheduleOverride> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackupCongregant(
    val id: Long,
    val nameEn: String,
    val nameHe: String = "",
    val hebrewTitle: String = "",
    val phone: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class BackupPledge(
    val id: Long,
    val congregantId: Long,
    val type: String,
    val aliyahLabel: String = "",
    val parasha: String = "",
    val amountCents: Long = 0,
    val dedication: String = "",
    val isPaid: Boolean = false,
    val paidAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class BackupAnnouncement(
    val id: Long,
    val titleEn: String,
    val bodyEn: String,
    val titleHe: String = "",
    val bodyHe: String = "",
    val category: String = AnnouncementCategory.COMMUNITY.name,
    val isPinned: Boolean = false,
    val showOnShabbat: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class BackupScheduleOverride(
    val key: String,
    val timeText: String
)

class BackupManager {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(BackupPayload::class.java).indent("  ")

    fun encode(payload: BackupPayload): String = adapter.toJson(payload)

    fun decode(json: String): BackupPayload? {
        return runCatching { adapter.fromJson(json) }.getOrNull()
    }
}
