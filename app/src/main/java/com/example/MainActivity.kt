package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.telephony.SmsManager
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.ui.SafetyAppMainScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.SafetyActionSignal
import com.example.viewmodel.SafetyViewModel
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.launch
import kotlin.math.sqrt

class MainActivity : ComponentActivity(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var accelerometer: Sensor? = null
    private lateinit var viewModel: SafetyViewModel

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null

    private var locationManager: android.location.LocationManager? = null
    private var frameworkLocationListener: android.location.LocationListener? = null

    private var lastShakeTime: Long = 0
    private val SHAKE_THRESHOLD = 12.0f // Acceleration threshold (m/s^2)
    private val SHAKE_SLOP_TIME_MS = 3000

    private var lastVolumePressTime: Long = 0
    private var volumePressCount = 0

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        val smsGranted = permissions[Manifest.permission.SEND_SMS] ?: false
        val callGranted = permissions[Manifest.permission.CALL_PHONE] ?: false

        if (fineGranted || coarseGranted) {
            startLocationUpdates()
        } else {
            Toast.makeText(this, "Location permission is required for Safe Zone guardian and accurate GPS updates.", Toast.LENGTH_LONG).show()
        }

        if (!smsGranted) {
            Toast.makeText(this, "SMS dispatch permission is required to send real panic alert texts to emergency contacts.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        viewModel = ViewModelProvider(this)[SafetyViewModel::class.java]

        // Register system services for Accelerometer
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        // Initialize Location Managers
        locationManager = getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        // Prompt user for necessary permissions on first launch
        requestPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.SEND_SMS,
                Manifest.permission.CALL_PHONE
            )
        )

        // Standard flow observer to show alert notifications/toasts
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiEvent.collect { alertText ->
                    try {
                        Toast.makeText(this@MainActivity, alertText, Toast.LENGTH_LONG).show()
                    } catch (e: Exception) {
                        // Safe defensive fallback
                    }
                }
            }
        }

        // Active Emergency Signal actions listener
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.actionSignal.collect { signal ->
                    try {
                        when (signal) {
                            is SafetyActionSignal.MakeCall -> makeRealPhoneCall(signal.phone)
                            is SafetyActionSignal.SendSms -> sendRealSmsMessage(signal.phone, signal.message)
                        }
                    } catch (e: Exception) {
                        try {
                            Toast.makeText(this@MainActivity, "Action failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                        } catch (tx: Exception) {
                            // ignore
                        }
                    }
                }
            }
        }

        setContent {
            MyApplicationTheme {
                SafetyAppMainScreen(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        startLocationUpdates()
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
        stopPlayServicesLocationUpdates()
        try {
            frameworkLocationListener?.let {
                locationManager?.removeUpdates(it)
            }
        } catch (e: Exception) {
            // ignore
        }
    }

    private fun stopPlayServicesLocationUpdates() {
        try {
            locationCallback?.let {
                fusedLocationClient.removeLocationUpdates(it)
                locationCallback = null
            }
        } catch (e: Exception) {
            // ignore
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        // 1. Framework LocationManager (Highly reliable, bypasses Fused GMS AppOps packaging issues)
        try {
            frameworkLocationListener?.let {
                locationManager?.removeUpdates(it)
            }

            val providers = locationManager?.getProviders(true) ?: emptyList()
            val hasGps = providers.contains(android.location.LocationManager.GPS_PROVIDER)
            val hasNetwork = providers.contains(android.location.LocationManager.NETWORK_PROVIDER)

            frameworkLocationListener = object : android.location.LocationListener {
                override fun onLocationChanged(location: android.location.Location) {
                    viewModel.updateCurrentLocation(location.latitude, location.longitude)
                }
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            }

            if (hasGps) {
                locationManager?.requestLocationUpdates(
                    android.location.LocationManager.GPS_PROVIDER,
                    2000L,
                    1f,
                    frameworkLocationListener!!,
                    Looper.getMainLooper()
                )
            }
            if (hasNetwork) {
                locationManager?.requestLocationUpdates(
                    android.location.LocationManager.NETWORK_PROVIDER,
                    2000L,
                    1f,
                    frameworkLocationListener!!,
                    Looper.getMainLooper()
                )
            }

            // Also grab last known from framework
            val lastGps = locationManager?.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
            val lastNet = locationManager?.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
            val bestLocation = if (lastGps != null && lastNet != null) {
                if (lastGps.accuracy < lastNet.accuracy) lastGps else lastNet
            } else lastGps ?: lastNet

            if (bestLocation != null) {
                viewModel.updateCurrentLocation(bestLocation.latitude, bestLocation.longitude)
            }
        } catch (e: Exception) {
            // Silently fall back
        }

        // 2. Play Services FusedLocationProviderClient
        try {
            stopPlayServicesLocationUpdates()

            // Initially grab the last known location to establish coordinates fast
            fusedLocationClient.lastLocation.addOnSuccessListener(this) { location ->
                if (location != null) {
                    viewModel.updateCurrentLocation(location.latitude, location.longitude)
                }
            }

            // Prepare continuous location callbacks
            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L).apply {
                setMinUpdateIntervalMillis(2000L)
            }.build()

            locationCallback = object : LocationCallback() {
                override fun onLocationResult(locationResult: LocationResult) {
                    for (location in locationResult.locations) {
                        viewModel.updateCurrentLocation(location.latitude, location.longitude)
                    }
                }
            }

            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                Looper.getMainLooper()
            )
        } catch (e: Exception) {
            // Silently fall back
        }
    }

    private fun makeRealPhoneCall(phoneNumber: String) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            try {
                val intent = Intent(Intent.ACTION_CALL).apply {
                    data = Uri.parse("tel:$phoneNumber")
                }
                startActivity(intent)
                Toast.makeText(this, "Dialing Emergency Contact Now...", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                try {
                    // Fail-safe fallback to standard dialer UI dial screen
                    val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                        data = Uri.parse("tel:$phoneNumber")
                    }
                    startActivity(dialIntent)
                } catch (ex: Exception) {
                    try {
                        Toast.makeText(this, "Failed to dial: ${ex.localizedMessage}", Toast.LENGTH_SHORT).show()
                    } catch (tx: Exception) {
                        // ignore
                    }
                }
            }
        } else {
            try {
                // Fallback: prompt the dialer screen
                val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                    data = Uri.parse("tel:$phoneNumber")
                }
                startActivity(dialIntent)
                Toast.makeText(this, "Opened Dialer (CALL_PHONE permission omitted).", Toast.LENGTH_LONG).show()
            } catch (ex: Exception) {
                try {
                    Toast.makeText(this, "Omitted dialer (no dialer app found).", Toast.LENGTH_SHORT).show()
                } catch (tx: Exception) {
                    // ignore
                }
            }
        }
    }

    private fun sendRealSmsMessage(phoneNumber: String, messageText: String) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
            try {
                val smsManager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                if (smsManager == null) {
                    throw NullPointerException("SMS Manager is not available on this device.")
                }
                val dividedParts = smsManager.divideMessage(messageText)
                smsManager.sendMultipartTextMessage(phoneNumber, null, dividedParts, null, null)
                Toast.makeText(this, "Distress SMS delivered to: $phoneNumber", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                try {
                    Toast.makeText(this, "Real SMS transmission failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                } catch (tx: Exception) {
                    // ignore
                }
            }
        } else {
            // Fallback: open draft layout
            try {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    data = Uri.parse("smsto:$phoneNumber")
                    putExtra("sms_body", messageText)
                }
                startActivity(intent)
                Toast.makeText(this, "Opened text draft (SMS permission omitted).", Toast.LENGTH_LONG).show()
            } catch (ex: Exception) {
                try {
                    Toast.makeText(this, "Requires SMS Permission for direct background dispatch.", Toast.LENGTH_SHORT).show()
                } catch (tx: Exception) {
                    // ignore
                }
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        try {
            if (event == null || event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
            
            // Only trigger if setting is enabled
            if (!viewModel.isShakeEnabled.value) return

            val values = event.values ?: return
            if (values.size < 3) return
            val x = values[0]
            val y = values[1]
            val z = values[2]

            // Calculate total 3D gForce acceleration offset from local earth gravity
            val currentAcceleration = sqrt(x * x + y * y + z * z) - SensorManager.GRAVITY_EARTH

            if (currentAcceleration > SHAKE_THRESHOLD) {
                val now = System.currentTimeMillis()
                if (now - lastShakeTime > SHAKE_SLOP_TIME_MS) {
                    lastShakeTime = now
                    viewModel.triggerEmergency("Discreet Shake Detection Sensor")
                }
            }
        } catch (e: Exception) {
            // Guard against any system accelerometer data reading error safely
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // Discreet Volume buttons sequences triggers
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        try {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                // Ignore repeat key-down events when physically holding the key down
                if (event != null && event.repeatCount > 0) {
                    return super.onKeyDown(keyCode, event)
                }
                if (viewModel.isVolumeEnabled.value) {
                    val now = System.currentTimeMillis()
                    if (now - lastVolumePressTime < 1200) {
                        volumePressCount++
                        if (volumePressCount >= 3) {
                            viewModel.triggerEmergency("Volume Sequence Gesture")
                            volumePressCount = 0
                        }
                    } else {
                        volumePressCount = 1
                    }
                    lastVolumePressTime = now
                }
            }
        } catch (e: Exception) {
            // Guard keyboard input interceptor safely
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            locationCallback?.let {
                fusedLocationClient.removeLocationUpdates(it)
            }
        } catch (e: Exception) {
            // ignore
        }
        try {
            frameworkLocationListener?.let {
                locationManager?.removeUpdates(it)
            }
        } catch (e: Exception) {
            // ignore
        }
        try {
            sensorManager.unregisterListener(this)
        } catch (e: Exception) {
            // ignore
        }
    }
}
