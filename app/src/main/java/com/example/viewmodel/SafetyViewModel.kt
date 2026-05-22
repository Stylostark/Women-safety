package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.network.GeminiSafetyProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.math.*

class SafetyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SafetyRepository(application)

    // Reactive DB States
    val contacts: StateFlow<List<Contact>> = repository.allContacts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val safeZones: StateFlow<List<SafeZone>> = repository.allSafeZones
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val safetyLogs: StateFlow<List<SafetyLog>> = repository.allLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // App Preferences / Settings
    private val _customMessage = MutableStateFlow(repository.getCustomMessage())
    val customMessage = _customMessage.asStateFlow()

    private val _isShakeEnabled = MutableStateFlow(repository.isShakeEnabled())
    val isShakeEnabled = _isShakeEnabled.asStateFlow()

    private val _isVolumeEnabled = MutableStateFlow(repository.isVolumeShortcutEnabled())
    val isVolumeEnabled = _isVolumeEnabled.asStateFlow()

    // Emergency Active State
    private val _isEmergencyActive = MutableStateFlow(false)
    val isEmergencyActive = _isEmergencyActive.asStateFlow()

    private val _activeEmergencyType = MutableStateFlow("")
    val activeEmergencyType = _activeEmergencyType.asStateFlow()

    // Current Simulated/Real Location Coordinates
    private val _currentLocation = MutableStateFlow(repository.getSimulatedLocation())
    val currentLocation = _currentLocation.asStateFlow()

    // Route Simulation
    private val _isTraveling = MutableStateFlow(false)
    val isTraveling = _isTraveling.asStateFlow()

    private var traversalJob: Job? = null

    // Safe Zone Alerts status
    private val _safeZoneStatusMessage = MutableStateFlow<String?>(null)
    val safeZoneStatusMessage = _safeZoneStatusMessage.asStateFlow()

    // AI Safety Co-Pilot Chat Status
    private val _aiResponse = MutableStateFlow("")
    val aiResponse = _aiResponse.asStateFlow()

    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading = _isAiLoading.asStateFlow()

    // UI Toast Messages or Dialog Events
    private val _uiEvent = MutableSharedFlow<String>()
    val uiEvent = _uiEvent.asSharedFlow()

    // Action signals for physical SMS and Dialing triggers
    private val _actionSignal = MutableSharedFlow<SafetyActionSignal>()
    val actionSignal = _actionSignal.asSharedFlow()

    init {
        // Populate default values if empty
        viewModelScope.launch(Dispatchers.IO) {
            val contactsCount = repository.allContacts.firstOrNull()?.size ?: 0
            val safeZonesCount = repository.allSafeZones.firstOrNull()?.size ?: 0
            repository.prepopulateDefaultsIfEmpty(contactsCount, safeZonesCount)
            checkSafeZoneBoundaries(repository.getSimulatedLocation(), silent = true)
        }
    }

    // --- SOS Actions ---

    fun triggerEmergency(triggerType: String) {
        if (_isEmergencyActive.value) return // Already active

        _isEmergencyActive.value = true
        _activeEmergencyType.value = triggerType

        val location = _currentLocation.value
        val locationStr = "Lat: ${String.format("%.4f", location.first)}, Lng: ${String.format("%.4f", location.second)}"

        viewModelScope.launch(Dispatchers.IO) {
            // Fetch contacts to notify
            val contactsList = repository.allContacts.firstOrNull() ?: emptyList()
            val primaryContact = contactsList.firstOrNull { it.isPrimary }
            val secondaryContacts = contactsList.filter { !it.isPrimary }

            val alertedNames = contactsList.joinToString(", ") { it.name }

            // Log this emergency in database
            repository.insertLog(
                SafetyLog(
                    triggerType = triggerType,
                    locationDetails = locationStr,
                    contactsAlerted = if (alertedNames.isEmpty()) "None Saved" else alertedNames,
                    status = "Alert Dispatched"
                )
            )

            // Emit UI alert / SMS broadcast simulation
            val messageBody = "${repository.getCustomMessage()} LOCATION: https://maps.google.com/?q=${location.first},${location.second}"
            _uiEvent.emit("🚨 PANIC MODE ACTIVATED! Dispatching distress alert to contacts: $alertedNames.\nAlert Message: \"$messageBody\"")

            // Emit real action signals for physical sending
            contactsList.forEach { contact ->
                _actionSignal.emit(SafetyActionSignal.SendSms(contact.phone, messageBody))
            }

            if (primaryContact != null) {
                delay(1200)
                _uiEvent.emit("📞 Routing emergency dial to primary guardian: ${primaryContact.name} (${primaryContact.phone})")
                _actionSignal.emit(SafetyActionSignal.MakeCall(primaryContact.phone))
            }
        }
    }

    fun deactivateEmergency() {
        if (!_isEmergencyActive.value) return
        _isEmergencyActive.value = false
        _activeEmergencyType.value = ""
        viewModelScope.launch {
            _uiEvent.emit("❇️ Emergency deactivated. Safety logs kept for review.")
        }
    }

    // --- Contacts Actions ---

    fun addContact(name: String, phone: String, isPrimary: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val processedIsPrimary = if (isPrimary) {
                // If making a new one primary, demote existing primary contacts
                demoteExistingPrimaries()
                true
            } else {
                // If there are no contacts, make this one primary automatically
                val count = repository.allContacts.firstOrNull()?.size ?: 0
                count == 0
            }

            repository.insertContact(Contact(name = name, phone = phone, isPrimary = processedIsPrimary))
            
            val currentLoc = _currentLocation.value
            val messageBody = "Hello $name! You have been added as my Trusted Guardian on SafeHer. My current setup live location is: https://maps.google.com/?q=${currentLoc.first},${currentLoc.second}"
            
            _actionSignal.emit(SafetyActionSignal.SendSms(phone, messageBody))
            _uiEvent.emit("Contact added successfully! Automatic SMS with live location sent to $name.")
        }
    }

    private suspend fun demoteExistingPrimaries() {
        val current = repository.allContacts.firstOrNull() ?: return
        current.forEach {
            if (it.isPrimary) {
                repository.insertContact(it.copy(isPrimary = false))
            }
        }
    }

    fun makeContactPrimary(contact: Contact) {
        viewModelScope.launch(Dispatchers.IO) {
            demoteExistingPrimaries()
            repository.insertContact(contact.copy(isPrimary = true))
            _uiEvent.emit("${contact.name} promoted to Primary Contact")
        }
    }

    fun deleteContact(contact: Contact) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteContact(contact)
            
            // If we deleted the primary, make the first remaining one primary
            val remaining = repository.allContacts.firstOrNull() ?: emptyList()
            if (contact.isPrimary && remaining.isNotEmpty()) {
                repository.insertContact(remaining.first().copy(isPrimary = true))
            }
            _uiEvent.emit("Contact removed")
        }
    }

    // --- Safe Zone Actions ---

    fun addSafeZone(name: String, latitude: Double, longitude: Double, radiusMeters: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            val dist = calculateDistanceMeters(_currentLocation.value.first, _currentLocation.value.second, latitude, longitude)
            val isEntered = dist <= radiusMeters
            repository.insertSafeZone(
                SafeZone(
                    name = name,
                    latitude = latitude,
                    longitude = longitude,
                    radiusMeters = radiusMeters,
                    isEntered = isEntered
                )
            )
            _uiEvent.emit("Safe Zone '$name' registered successfully")
            checkSafeZoneBoundaries(_currentLocation.value)
        }
    }

    fun deleteSafeZone(safeZone: SafeZone) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteSafeZone(safeZone)
            _uiEvent.emit("Safe Zone removed")
        }
    }

    // --- Location & Travel simulation ---

    fun updateCurrentLocation(latitude: Double, longitude: Double) {
        _currentLocation.value = Pair(latitude, longitude)
        repository.saveSimulatedLocation(latitude, longitude)
        viewModelScope.launch(Dispatchers.IO) {
            checkSafeZoneBoundaries(Pair(latitude, longitude))
        }
    }

    fun toggleRouteSimulation() {
        if (_isTraveling.value) {
            // Stop route
            traversalJob?.cancel()
            _isTraveling.value = false
            viewModelScope.launch { _uiEvent.emit("Movement tracking stopped.") }
        } else {
            // Start route that slowly walks out of the safe zones to trigger alerts
            _isTraveling.value = true
            traversalJob = viewModelScope.launch(Dispatchers.IO) {
                var step = 0
                val startLat = 34.0522
                val startLng = -118.2437
                _uiEvent.emit("Starting simulation. Standard position: Safe Zone.")

                while (_isTraveling.value) {
                    step++
                    // Slowly drift away to trigger a boundary alert (safe zone exit)
                    // At step 5, drift starts escalating out of the 200m zone.
                    val latDrift = if (step > 5) 0.001 * (step - 5) else 0.0001 * step
                    val lngDrift = if (step > 5) -0.001 * (step - 5) else -0.0001 * step

                    val newLat = startLat + latDrift
                    val newLng = startLng + lngDrift

                    _currentLocation.value = Pair(newLat, newLng)
                    repository.saveSimulatedLocation(newLat, newLng)

                    checkSafeZoneBoundaries(Pair(newLat, newLng))

                    delay(2000) // update coordinate every 2 seconds
                }
            }
        }
    }

    private suspend fun checkSafeZoneBoundaries(coords: Pair<Double, Double>, silent: Boolean = false) {
        val currentZones = repository.allSafeZones.firstOrNull() ?: return
        var breachLogged = false
        var activeSafeZonesEnteredCount = 0

        currentZones.forEach { zone ->
            val distance = calculateDistanceMeters(coords.first, coords.second, zone.latitude, zone.longitude)
            val isCurrentlyInside = distance <= zone.radiusMeters

            if (zone.isEntered && !isCurrentlyInside) {
                // EXITED safe zone! Trigger warning
                repository.updateSafeZone(zone.copy(isEntered = false))
                if (!silent) {
                    _safeZoneStatusMessage.value = "⚠️ Safe-Zone Alert: You have exited the protection zone: '${zone.name}'"
                    _uiEvent.emit("🔔 Alert: Exited safe zone '${zone.name}'!")
                }
                breachLogged = true
            } else if (!zone.isEntered && isCurrentlyInside) {
                // RE-ENTERED safe zone!
                repository.updateSafeZone(zone.copy(isEntered = true))
                if (!silent) {
                    _safeZoneStatusMessage.value = "✅ Safe-Zone: You are now safely inside '${zone.name}'"
                    _uiEvent.emit("🔔 Welcome back: Entered safe zone '${zone.name}'!")
                }
            }

            if (isCurrentlyInside) {
                activeSafeZonesEnteredCount++
            }
        }

        if (activeSafeZonesEnteredCount > 0 && !breachLogged) {
            _safeZoneStatusMessage.value = "✅ Safely monitored within $activeSafeZonesEnteredCount safe zones."
        } else if (activeSafeZonesEnteredCount == 0 && !breachLogged) {
            _safeZoneStatusMessage.value = "⚠️ Traveling outside defined Safe Zones. Caution advised."
        }
    }

    // --- Help Center & Emergency Services Info ---

    fun getNearbyHelpFacilities(): List<EmergencyFacility> {
        val (lat, lng) = _currentLocation.value
        // Compute facilities offset slightly based on current coordinates to simulate real GPS search
        return listOf(
            EmergencyFacility("Metropolitan Central Police Headquarters", "0.4 km away", "+15559111", "Police Station", lat + 0.002, lng - 0.001),
            EmergencyFacility("City Hope Emergency Trauma Care", "1.2 km away", "+15559112", "Hospital / ER", lat - 0.003, lng + 0.004),
            EmergencyFacility("Harbor District Auxiliary Post", "1.9 km away", "+15559113", "Police Station", lat + 0.008, lng - 0.005),
            EmergencyFacility("St. Jude Community Medical Ward", "2.5 km away", "+15559114", "Hospital / ER", lat - 0.006, lng - 0.003)
        )
    }

    // --- Configuration management ---

    fun updateCustomMessage(msg: String) {
        _customMessage.value = msg
        repository.saveCustomMessage(msg)
    }

    fun toggleShakeSetting(enabled: Boolean) {
        _isShakeEnabled.value = enabled
        repository.setShakeEnabled(enabled)
    }

    fun toggleVolumeShortcut(enabled: Boolean) {
        _isVolumeEnabled.value = enabled
        repository.setVolumeShortcutEnabled(enabled)
    }

    // --- Safety Co-Pilot (Gemini AI Companion) ---

    fun askSafetyCopilot(question: String) {
        if (question.isBlank()) return
        _isAiLoading.value = true
        _aiResponse.value = ""

        viewModelScope.launch {
            // Build rich safety-related context
            val currentCoords = _currentLocation.value
            val contactsCount = repository.allContacts.firstOrNull()?.size ?: 0
            val zoneStatus = _safeZoneStatusMessage.value ?: "Unknown Zone status"

            val contextualPrompt = """
                User Location: Lat ${String.format("%.4f", currentCoords.first)}, Lng ${String.format("%.4f", currentCoords.second)}
                Active Safe Zones: $zoneStatus
                Number of Saved Emergency Contacts: $contactsCount
                
                User Message/Situation: "$question"
            """.trimIndent()

            val response = GeminiSafetyProvider.getSafetyAssessment(contextualPrompt)
            _aiResponse.value = response
            _isAiLoading.value = false
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearLogs()
            _uiEvent.emit("Safety log history cleared")
        }
    }

    // Distance calculation util
    fun calculateDistanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0 // Earth radius in meters
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }
}

data class EmergencyFacility(
    val name: String,
    val distance: String,
    val phone: String,
    val type: String,
    val latitude: Double,
    val longitude: Double
)

sealed class SafetyActionSignal {
    data class MakeCall(val phone: String) : SafetyActionSignal()
    data class SendSms(val phone: String, val message: String) : SafetyActionSignal()
}
