package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "emergency_contacts")
data class Contact(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val phone: String,
    val isPrimary: Boolean
)

@Entity(tableName = "safe_zones")
data class SafeZone(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Double,
    val isEntered: Boolean = true
)

@Entity(tableName = "safety_logs")
data class SafetyLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val triggerType: String, // "Shake", "Volume Key Shortcut", "Discreet Widget", "Panic Button"
    val locationDetails: String,
    val contactsAlerted: String,
    val status: String // "Alert Dispatched", "Resolved", "Ongoing"
)
