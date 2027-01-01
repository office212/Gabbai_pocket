package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class EntryType {
    ALIYAH,
    PLEDGE,
    DONATION
}

enum class AnnouncementCategory {
    MINYAN,
    KIDDUSH,
    CLASS,
    SIMCHA,
    COMMUNITY
}

@Entity(tableName = "congregants")
data class CongregantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameEn: String,
    val nameHe: String = "",
    val hebrewTitle: String = "", // e.g., "David ben Avraham" / "דוד בן אברהם"
    val phone: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "pledges",
    foreignKeys = [
        ForeignKey(
            entity = CongregantEntity::class,
            parentColumns = ["id"],
            childColumns = ["congregantId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("congregantId")]
)
data class PledgeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val congregantId: Long,
    val type: String = EntryType.ALIYAH.name,
    val aliyahLabel: String = "", // e.g., "Shlishi", "Maftir", "Petichat HaHeichal"
    val parasha: String = "",
    val amountCents: Long = 0, // stored in cents to avoid floating-point errors
    val dedication: String = "",
    val isPaid: Boolean = false,
    val paidAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "announcements")
data class AnnouncementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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

@Entity(tableName = "schedule_overrides")
data class ScheduleOverrideEntity(
    @PrimaryKey val key: String, // e.g. "weekday_shacharit", "erev_shabbat_mincha"
    val timeText: String // e.g. "6:45 AM" or "06:45"
)
