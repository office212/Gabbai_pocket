package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CongregantDao {
    @Query("SELECT * FROM congregants ORDER BY nameEn COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<CongregantEntity>>

    @Query("SELECT * FROM congregants ORDER BY nameEn COLLATE NOCASE ASC")
    suspend fun getAllSnapshot(): List<CongregantEntity>

    @Query("SELECT COUNT(*) FROM congregants")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CongregantEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<CongregantEntity>): List<Long>

    @Update
    suspend fun update(entity: CongregantEntity)

    @Delete
    suspend fun delete(entity: CongregantEntity)

    @Query("DELETE FROM congregants")
    suspend fun deleteAll()
}

@Dao
interface PledgeDao {
    @Query("SELECT * FROM pledges ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PledgeEntity>>

    @Query("SELECT * FROM pledges ORDER BY createdAt DESC")
    suspend fun getAllSnapshot(): List<PledgeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PledgeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<PledgeEntity>)

    @Update
    suspend fun update(entity: PledgeEntity)

    @Delete
    suspend fun delete(entity: PledgeEntity)

    @Query("DELETE FROM pledges")
    suspend fun deleteAll()
}

@Dao
interface AnnouncementDao {
    @Query("SELECT * FROM announcements ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<AnnouncementEntity>>

    @Query("SELECT * FROM announcements ORDER BY isPinned DESC, updatedAt DESC")
    suspend fun getAllSnapshot(): List<AnnouncementEntity>

    @Query("SELECT COUNT(*) FROM announcements")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AnnouncementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<AnnouncementEntity>)

    @Update
    suspend fun update(entity: AnnouncementEntity)

    @Delete
    suspend fun delete(entity: AnnouncementEntity)

    @Query("DELETE FROM announcements")
    suspend fun deleteAll()
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedule_overrides")
    fun observeAll(): Flow<List<ScheduleOverrideEntity>>

    @Query("SELECT * FROM schedule_overrides")
    suspend fun getAllSnapshot(): List<ScheduleOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScheduleOverrideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ScheduleOverrideEntity>)

    @Query("DELETE FROM schedule_overrides")
    suspend fun deleteAll()
}
