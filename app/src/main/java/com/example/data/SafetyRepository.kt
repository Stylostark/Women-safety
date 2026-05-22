package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SafetyRepository(private val context: Context) {
    private val database = AppDatabase.getDatabase(context)
    private val contactDao = database.contactDao()
    private val safeZoneDao = database.safeZoneDao()
    private val safetyLogDao = database.safetyLogDao()

    private val prefs = context.getSharedPreferences("women_safety_prefs", Context.MODE_PRIVATE)

    // Contacts
    val allContacts: Flow<List<Contact>> = contactDao.getAllContacts()

    suspend fun insertContact(contact: Contact) {
        contactDao.insertContact(contact)
    }

    suspend fun deleteContact(contact: Contact) {
        contactDao.deleteContact(contact)
    }

    suspend fun deleteContactById(id: Int) {
        contactDao.deleteById(id)
    }

    // Safe Zones
    val allSafeZones: Flow<List<SafeZone>> = safeZoneDao.getAllSafeZones()

    suspend fun insertSafeZone(safeZone: SafeZone) {
        safeZoneDao.insertSafeZone(safeZone)
    }

    suspend fun deleteSafeZone(safeZone: SafeZone) {
        safeZoneDao.deleteSafeZone(safeZone)
    }

    suspend fun deleteSafeZoneById(id: Int) {
        safeZoneDao.deleteById(id)
    }

    suspend fun updateSafeZone(safeZone: SafeZone) {
        safeZoneDao.updateSafeZone(safeZone)
    }

    // Safety Logs
    val allLogs: Flow<List<SafetyLog>> = safetyLogDao.getAllLogs()

    suspend fun insertLog(log: SafetyLog) {
        safetyLogDao.insertLog(log)
    }

    suspend fun clearLogs() {
        safetyLogDao.clearLogs()
    }

    // Custom SOS Message
    fun getCustomMessage(): String {
        return prefs.getString("custom_sos_message", "I am in danger! Please track me and help. My current location is attached.")
            ?: "I am in danger! Please track me and help. My current location is attached."
    }

    fun saveCustomMessage(message: String) {
        prefs.edit().putString("custom_sos_message", message).apply()
    }

    // Simulated / Last Saved Coordinates
    fun getSimulatedLocation(): Pair<Double, Double> {
        val lat = prefs.getFloat("sim_lat", 34.0522f).toDouble()
        val lng = prefs.getFloat("sim_lng", -118.2437f).toDouble()
        return Pair(lat, lng)
    }

    fun saveSimulatedLocation(lat: Double, lng: Double) {
        prefs.edit()
            .putFloat("sim_lat", lat.toFloat())
            .putFloat("sim_lng", lng.toFloat())
            .apply()
    }

    // Safety Settings
    fun isShakeEnabled(): Boolean {
        return prefs.getBoolean("shake_enabled", true)
    }

    fun setShakeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("shake_enabled", enabled).apply()
    }

    fun isVolumeShortcutEnabled(): Boolean {
        return prefs.getBoolean("volume_enabled", true)
    }

    fun setVolumeShortcutEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("volume_enabled", enabled).apply()
    }

    // Prepopulate some default locations and contacts if DB is empty
    suspend fun prepopulateDefaultsIfEmpty(contactsCount: Int, safeZonesCount: Int) {
        if (contactsCount == 0) {
            insertContact(Contact(name = "Mom (Primary)", phone = "+155501992", isPrimary = true))
            insertContact(Contact(name = "Dad", phone = "+155502931", isPrimary = false))
            insertContact(Contact(name = "Sister Lily", phone = "+155503884", isPrimary = false))
        }
        if (safeZonesCount == 0) {
            insertSafeZone(SafeZone(name = "Home Sanctuary", latitude = 34.0522, longitude = -118.2437, radiusMeters = 200.0, isEntered = true))
            insertZoneWithOffset("Office District", 0.005, -0.003, 300.0)
            insertZoneWithOffset("Uni Campus", -0.008, 0.006, 400.0)
        }
    }

    private suspend fun insertZoneWithOffset(name: String, latOffset: Double, lngOffset: Double, radius: Double) {
        val (lat, lng) = getSimulatedLocation()
        insertSafeZone(SafeZone(name = name, latitude = lat + latOffset, longitude = lng + lngOffset, radiusMeters = radius, isEntered = true))
    }
}
