package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

// --- Room Entities ---

@Entity(tableName = "care_messages")
data class CareMessageEntity(
    @PrimaryKey val id: String,
    val deviceId: String,
    val senderId: String,
    val senderName: String,
    val senderRole: String,
    val text: String,
    val audioBase64: String?,
    val audioDurationSeconds: Int,
    val imageBase64: String? = null,
    val isAutoPlay: Boolean,
    val timestamp: Long,
    val isRead: Boolean
)

@Entity(tableName = "medicine_schedules")
data class MedicineEntity(
    @PrimaryKey val id: String,
    val deviceId: String,
    val name: String,
    val dosage: String,
    val timeHour: Int,
    val timeMinute: Int,
    val isAutoSpeech: Boolean,
    val isTakenToday: Boolean,
    val notes: String
)

@Entity(tableName = "care_logs")
data class CareLogEntity(
    @PrimaryKey val id: String,
    val deviceId: String,
    val eventType: String,
    val title: String,
    val details: String,
    val timestamp: Long,
    val isSynced: Boolean
)

// --- DAOs ---

@Dao
interface CareMessageDao {
    @Query("SELECT * FROM care_messages WHERE deviceId = :deviceId ORDER BY timestamp DESC")
    fun getMessagesForDevice(deviceId: String): Flow<List<CareMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: CareMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<CareMessageEntity>)

    @Query("UPDATE care_messages SET isRead = 1 WHERE id = :messageId")
    suspend fun markAsRead(messageId: String)
}

@Dao
interface MedicineDao {
    @Query("SELECT * FROM medicine_schedules WHERE deviceId = :deviceId ORDER BY timeHour ASC, timeMinute ASC")
    fun getMedicinesForDevice(deviceId: String): Flow<List<MedicineEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedicine(medicine: MedicineEntity)

    @Update
    suspend fun updateMedicine(medicine: MedicineEntity)

    @Query("DELETE FROM medicine_schedules WHERE id = :id")
    suspend fun deleteMedicine(id: String)

    @Query("UPDATE medicine_schedules SET isTakenToday = :taken WHERE id = :id")
    suspend fun markTaken(id: String, taken: Boolean)
}

@Dao
interface CareLogDao {
    @Query("SELECT * FROM care_logs WHERE deviceId = :deviceId ORDER BY timestamp DESC LIMIT 200")
    fun getLogsForDevice(deviceId: String): Flow<List<CareLogEntity>>

    @Query("SELECT * FROM care_logs WHERE isSynced = 0 ORDER BY timestamp ASC")
    suspend fun getUnsyncedLogs(): List<CareLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: CareLogEntity)

    @Query("UPDATE care_logs SET isSynced = 1 WHERE id = :id")
    suspend fun markSynced(id: String)
}

// --- Room Database ---

@Database(
    entities = [
        CareMessageEntity::class,
        MedicineEntity::class,
        CareLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CareDatabase : RoomDatabase() {
    abstract fun messageDao(): CareMessageDao
    abstract fun medicineDao(): MedicineDao
    abstract fun logDao(): CareLogDao
}
