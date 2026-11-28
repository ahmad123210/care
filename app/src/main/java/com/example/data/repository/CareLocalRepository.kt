package com.example.data.repository

import android.content.Context
import androidx.room.Room
import com.example.data.local.CareDatabase
import com.example.data.local.CareLogEntity
import com.example.data.local.CareMessageEntity
import com.example.data.local.MedicineEntity
import com.example.data.model.CareLogEntry
import com.example.data.model.CareMessage
import com.example.data.model.MedicineSchedule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Repository abstracting Room Database operations according to clean architecture.
 */
class CareLocalRepository(context: Context) {

    private val db = Room.databaseBuilder(
        context.applicationContext,
        CareDatabase::class.java,
        "care_monitor.db"
    ).fallbackToDestructiveMigration().build()

    private val messageDao = db.messageDao()
    private val medicineDao = db.medicineDao()
    private val logDao = db.logDao()

    // --- Messages ---

    fun getMessages(deviceId: String): Flow<List<CareMessage>> {
        return messageDao.getMessagesForDevice(deviceId).map { entities ->
            entities.map { it.toModel() }
        }
    }

    suspend fun saveMessage(message: CareMessage) {
        messageDao.insertMessage(message.toEntity())
    }

    suspend fun markMessageRead(messageId: String) {
        messageDao.markAsRead(messageId)
    }

    // --- Medicines ---

    fun getMedicines(deviceId: String): Flow<List<MedicineSchedule>> {
        return medicineDao.getMedicinesForDevice(deviceId).map { entities ->
            entities.map { it.toModel() }
        }
    }

    suspend fun saveMedicine(medicine: MedicineSchedule) {
        medicineDao.insertMedicine(medicine.toEntity())
    }

    suspend fun deleteMedicine(id: String) {
        medicineDao.deleteMedicine(id)
    }

    suspend fun markMedicineTaken(id: String, taken: Boolean) {
        medicineDao.markTaken(id, taken)
    }

    // --- Event Logs ---

    fun getLogs(deviceId: String): Flow<List<CareLogEntry>> {
        return logDao.getLogsForDevice(deviceId).map { entities ->
            entities.map { it.toModel() }
        }
    }

    suspend fun logEvent(log: CareLogEntry) {
        logDao.insertLog(log.toEntity())
    }

    suspend fun getUnsyncedLogs(): List<CareLogEntry> {
        return logDao.getUnsyncedLogs().map { it.toModel() }
    }

    suspend fun markLogSynced(id: String) {
        logDao.markSynced(id)
    }

    // --- Mappers ---

    private fun CareMessageEntity.toModel(): CareMessage = CareMessage(
        id = id,
        deviceId = deviceId,
        senderId = senderId,
        senderName = senderName,
        senderRole = senderRole,
        text = text,
        audioBase64 = audioBase64,
        audioDurationSeconds = audioDurationSeconds,
        imageBase64 = imageBase64,
        isAutoPlay = isAutoPlay,
        timestamp = timestamp,
        isRead = isRead
    )

    private fun CareMessage.toEntity(): CareMessageEntity = CareMessageEntity(
        id = id.ifBlank { "msg_${System.currentTimeMillis()}" },
        deviceId = deviceId,
        senderId = senderId,
        senderName = senderName,
        senderRole = senderRole,
        text = text,
        audioBase64 = audioBase64,
        audioDurationSeconds = audioDurationSeconds,
        imageBase64 = imageBase64,
        isAutoPlay = isAutoPlay,
        timestamp = timestamp,
        isRead = isRead
    )

    private fun MedicineEntity.toModel(): MedicineSchedule = MedicineSchedule(
        id = id,
        deviceId = deviceId,
        name = name,
        dosage = dosage,
        timeHour = timeHour,
        timeMinute = timeMinute,
        isAutoSpeech = isAutoSpeech,
        isTakenToday = isTakenToday,
        notes = notes
    )

    private fun MedicineSchedule.toEntity(): MedicineEntity = MedicineEntity(
        id = id.ifBlank { "med_${System.currentTimeMillis()}" },
        deviceId = deviceId,
        name = name,
        dosage = dosage,
        timeHour = timeHour,
        timeMinute = timeMinute,
        isAutoSpeech = isAutoSpeech,
        isTakenToday = isTakenToday,
        notes = notes
    )

    private fun CareLogEntity.toModel(): CareLogEntry = CareLogEntry(
        id = id,
        deviceId = deviceId,
        eventType = eventType,
        title = title,
        details = details,
        timestamp = timestamp,
        isSynced = isSynced
    )

    private fun CareLogEntry.toEntity(): CareLogEntity = CareLogEntity(
        id = id.ifBlank { "log_${System.currentTimeMillis()}" },
        deviceId = deviceId,
        eventType = eventType,
        title = title,
        details = details,
        timestamp = timestamp,
        isSynced = isSynced
    )
}
