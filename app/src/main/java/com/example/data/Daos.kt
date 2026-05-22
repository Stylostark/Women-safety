package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Query("SELECT * FROM emergency_contacts ORDER BY isPrimary DESC, name ASC")
    fun getAllContacts(): Flow<List<Contact>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: Contact)

    @Update
    suspend fun updateContact(contact: Contact)

    @Delete
    suspend fun deleteContact(contact: Contact)

    @Query("DELETE FROM emergency_contacts WHERE id = :contactId")
    suspend fun deleteById(contactId: Int)
}

@Dao
interface SafeZoneDao {
    @Query("SELECT * FROM safe_zones ORDER BY name ASC")
    fun getAllSafeZones(): Flow<List<SafeZone>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSafeZone(safeZone: SafeZone)

    @Update
    suspend fun updateSafeZone(safeZone: SafeZone)

    @Delete
    suspend fun deleteSafeZone(safeZone: SafeZone)

    @Query("DELETE FROM safe_zones WHERE id = :zoneId")
    suspend fun deleteById(zoneId: Int)
}

@Dao
interface SafetyLogDao {
    @Query("SELECT * FROM safety_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<SafetyLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: SafetyLog)

    @Query("DELETE FROM safety_logs")
    suspend fun clearLogs()
}
