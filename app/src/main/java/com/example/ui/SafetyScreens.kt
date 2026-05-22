package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import kotlin.math.sqrt
import com.example.data.Contact
import com.example.data.SafeZone
import com.example.data.SafetyLog
import com.example.viewmodel.SafetyViewModel
import com.example.viewmodel.EmergencyFacility
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyAppMainScreen(viewModel: SafetyViewModel) {
    val isEmergencyActive by viewModel.isEmergencyActive.collectAsState()
    val currentLocation by viewModel.currentLocation.collectAsState()
    val zoneStatusMessage by viewModel.safeZoneStatusMessage.collectAsState()

    var selectedTab by remember { mutableStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "SafeHer Icon",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SafeHer",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    if (isEmergencyActive) {
                        Badge(
                            containerColor = Color.Red,
                            modifier = Modifier.padding(end = 16.dp)
                        ) {
                            Text(
                                "SOS ACTIVE",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(4.dp)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
                )
            )
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Warning, contentDescription = "SOS Hub") },
                    label = { Text("SOS Center") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Person, contentDescription = "Contacts") },
                    label = { Text("Contacts") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.LocationOn, contentDescription = "Zones") },
                    label = { Text("Safe Zones") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Place, contentDescription = "Locator") },
                    label = { Text("Nearby Help") }
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Default.Info, contentDescription = "AI Co-Pilot") },
                    label = { Text("AI Guide") }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // High-Contrast Active Alert Ribbon
            AnimatedVisibility(
                visible = isEmergencyActive,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFD32F2F)),
                    shape = RoundedCornerShape(0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "🔴 DISTRESS BEACON ACTIVE",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Simulating SMS Broadcast to Emergency Contacts with location: ${
                                String.format("%.4f", currentLocation.first)
                            }, ${String.format("%.4f", currentLocation.second)}",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { viewModel.deactivateEmergency() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Red),
                            modifier = Modifier
                                .testTag("cancel_sos_ribbon")
                                .fillMaxWidth()
                        ) {
                            Text("I AM SAFE - CANCEL ALERT", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Tabs Workspace
            Box(modifier = Modifier.fillMaxSize()) {
                when (selectedTab) {
                    0 -> SosActivationHubScreen(viewModel)
                    1 -> ContactsManagementScreen(viewModel)
                    2 -> SafeZonesScreen(viewModel)
                    3 -> NearbyRescueScreen(viewModel)
                    4 -> AiSafetyPilotScreen(viewModel)
                }
            }
        }
    }
}

// --- TAB 1: SOS CONFIGURATION & Pulsator HUB ---

@Composable
fun SosActivationHubScreen(viewModel: SafetyViewModel) {
    val isEmergencyActive by viewModel.isEmergencyActive.collectAsState()
    val activeType by viewModel.activeEmergencyType.collectAsState()
    val currentLocation by viewModel.currentLocation.collectAsState()
    val isTraveling by viewModel.isTraveling.collectAsState()
    val safeZoneMsg by viewModel.safeZoneStatusMessage.collectAsState()
    val customMessage by viewModel.customMessage.collectAsState()

    val logs by viewModel.safetyLogs.collectAsState()

    var showEditMessageDialog by remember { mutableStateOf(false) }

    // Pulsing core button animation
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isEmergencyActive) 1.25f else 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Safe Zone status banner
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (safeZoneMsg?.startsWith("✅") == true)
                        MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (safeZoneMsg?.startsWith("✅") == true) Icons.Default.Check else Icons.Default.Warning,
                        contentDescription = "Status Icon",
                        tint = if (safeZoneMsg?.startsWith("✅") == true) MaterialTheme.colorScheme.primary else Color.Red
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = safeZoneMsg ?: "Protecting you silently...",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Active coordinates tracking widget
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Live Coordinate Dispatch",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lat: ${String.format("%.5f", currentLocation.first)}\nLng: ${String.format("%.5f", currentLocation.second)}",
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Button(
                            onClick = { viewModel.toggleRouteSimulation() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isTraveling) Color.Red else MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.testTag("simulation_toggle")
                        ) {
                            Text(if (isTraveling) "Stop Drift" else "Simulate Drift")
                        }
                    }
                    if (isTraveling) {
                        Text(
                            "Simulating drift away from safe sectors to review boundary breach triggers...",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Red,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        // The central Heartbeat SOS trigger action button
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(240.dp)
            ) {
                // outer waves
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .scale(pulseScale)
                        .background(
                            brush = Brush.radialGradient(
                                colors = if (isEmergencyActive) listOf(
                                    Color.Red.copy(alpha = 0.4f),
                                    Color.Red.copy(alpha = 0.05f)
                                ) else listOf(
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.3f),
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.05f)
                                )
                            ),
                            shape = CircleShape
                        )
                )

                // Actual trigger button
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isEmergencyActive) Color.Red else MaterialTheme.colorScheme.error
                    ),
                    shape = CircleShape,
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    modifier = Modifier
                        .size(160.dp)
                        .testTag("panic_button")
                        .clickable {
                            if (isEmergencyActive) {
                                viewModel.deactivateEmergency()
                            } else {
                                viewModel.triggerEmergency("Manual Panic Button press")
                            }
                        }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isEmergencyActive) Icons.Default.Warning else Icons.Default.Notifications,
                                contentDescription = "Distress SOS Trigger",
                                tint = Color.White,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (isEmergencyActive) "DEACTIVATE" else "SOS\nEMERGENCY",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Hold / Tap to trigger emergency protocol instantly.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }

        // Quick settings shortcut triggers cards
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Discreet Activation Shortcuts",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Shake Phone to Alert", fontWeight = FontWeight.Medium)
                            Text("Vigorously shake device to trigger distress SMS silently.", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                        }
                        val shakeEnabled by viewModel.isShakeEnabled.collectAsState()
                        Switch(
                            checked = shakeEnabled,
                            onCheckedChange = { viewModel.toggleShakeSetting(it) },
                            modifier = Modifier.testTag("shake_switch")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Power / Volume Key Sequence", fontWeight = FontWeight.Medium)
                            Text("Press volume keys 3 times in 1s to trigger discreet mode.", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                        }
                        val volumeEnabled by viewModel.isVolumeEnabled.collectAsState()
                        Switch(
                            checked = volumeEnabled,
                            onCheckedChange = { viewModel.toggleVolumeShortcut(it) },
                            modifier = Modifier.testTag("volume_switch")
                        )
                    }
                }
            }
        }

        // Custom SOS Text Config
        item {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { showEditMessageDialog = true }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Custom distress message text", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "\"$customMessage\"",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Custom Message",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // SOS History Log lists
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Safety Activity Log",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                if (logs.isNotEmpty()) {
                    TextButton(
                        onClick = { viewModel.clearHistory() },
                        modifier = Modifier.testTag("clear_history_btn")
                    ) {
                        Text("Clear Logs", color = Color.Red)
                    }
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No active threats or emergencies logged. You are safe.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        } else {
            items(logs) { log ->
                SafetyLogItem(log)
            }
        }
    }

    // Custom Message Edit Dialog
    if (showEditMessageDialog) {
        var tempMsg by remember { mutableStateOf(customMessage) }

        AlertDialog(
            onDismissRequest = { showEditMessageDialog = false },
            title = { Text("Customize Crisis Message") },
            text = {
                Column {
                    Text("This message plus your live maps coordinates link will be distributed via SMS broadcast.", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = tempMsg,
                        onValueChange = { tempMsg = it },
                        modifier = Modifier
                            .testTag("custom_message_input")
                            .fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateCustomMessage(tempMsg)
                        showEditMessageDialog = false
                    },
                    modifier = Modifier.testTag("save_msg_btn")
                ) {
                    Text("Save Message")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditMessageDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun SafetyLogItem(log: SafetyLog) {
    val formatter = remember { SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault()) }
    val timeString = formatter.format(Date(log.timestamp))

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.triggerType,
                    fontWeight = FontWeight.Bold,
                    color = Color.Red
                )
                Badge(
                    containerColor = if (log.status == "Resolved") Color(0xFF2E7D32) else Color(0xFFC62828)
                ) {
                    Text(
                        text = log.status.uppercase(),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(timeString, fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(6.dp))
            Text("📍 Location dispatched: ${log.locationDetails}", fontSize = 12.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text("👥 Contacts alerted: ${log.contactsAlerted}", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

// --- TAB 2: EMERGENCY CONTACTS CLIENT ---

@Composable
fun ContactsManagementScreen(viewModel: SafetyViewModel) {
    val contacts by viewModel.contacts.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }

    var newName by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var isPrimarySelected by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Emergency Guard List",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Up to 5 trusted people (1 primary + 4 secondary)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            if (contacts.size < 5) {
                Button(
                    onClick = {
                        newName = ""
                        newPhone = ""
                        isPrimarySelected = contacts.isEmpty() // make first automatic primary
                        showAddDialog = true
                    },
                    modifier = Modifier.testTag("add_contact_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add contact")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (contacts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "No contacts",
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "No guardians saved yet.",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "Add trusted contacts who can receive your real-time location and calls.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(contacts) { contact ->
                    ContactRowItem(
                        contact = contact,
                        onDelete = { viewModel.deleteContact(contact) },
                        onMakePrimary = { viewModel.makeContactPrimary(contact) }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Save Trusted Guardian") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Guardian Name") },
                        modifier = Modifier
                            .testTag("contact_name_input")
                            .fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPhone,
                        onValueChange = { newPhone = it },
                        label = { Text("Mobile Phone Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .testTag("contact_phone_input")
                            .fillMaxWidth()
                    )
                    if (contacts.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { isPrimarySelected = !isPrimarySelected }
                        ) {
                            Checkbox(
                                checked = isPrimarySelected,
                                onCheckedChange = { isPrimarySelected = it },
                                modifier = Modifier.testTag("primary_checkbox")
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mark as Primary Guardian (Direct dial trigger)")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newName.isNotBlank() && newPhone.isNotBlank()) {
                            viewModel.addContact(newName, newPhone, isPrimarySelected)
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_contact_btn")
                ) {
                    Text("Register Guardian")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun ContactRowItem(
    contact: Contact,
    onDelete: () -> Unit,
    onMakePrimary: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        border = if (contact.isPrimary) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (contact.isPrimary)
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            color = if (contact.isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = contact.name.take(1).uppercase(),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 18.sp
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = contact.name,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        if (contact.isPrimary) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                Text(
                                    "PRIMARY",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = contact.phone,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            Row {
                if (!contact.isPrimary) {
                    IconButton(onClick = onMakePrimary) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Set Primary Contact",
                            tint = MaterialTheme.colorScheme.outline
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_contact_${contact.name.replace(" ", "_")}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Guardian",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

// --- TAB 3: SAFE ZONE SECTORS WITH MAP ACCENTS ---

@Composable
fun SafeZonesScreen(viewModel: SafetyViewModel) {
    val safeZones by viewModel.safeZones.collectAsState()
    val currentLocation by viewModel.currentLocation.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }

    var zoneName by remember { mutableStateOf("") }
    var zoneRadiusStr by remember { mutableStateOf("200") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Safe Sectors (Geofences)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Define active boundaries of zero-danger zones",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            Button(
                onClick = {
                    zoneName = ""
                    zoneRadiusStr = "200"
                    showAddDialog = true
                },
                modifier = Modifier.testTag("add_zone_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Safe Zone")
                Spacer(modifier = Modifier.width(4.dp))
                Text("Define")
            }
        }

        // Radar simulation canvas visualizer!
        SafeZoneRadarSimulation(
            currentCoords = currentLocation,
            zones = safeZones,
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .background(Color(0xFF0F172A)) // dark navy canvas grid background
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (safeZones.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No safe zones declared. Add Home, Office, or School.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            } else {
                items(safeZones) { zone ->
                    val distance = viewModel.calculateDistanceMeters(
                        currentLocation.first,
                        currentLocation.second,
                        zone.latitude,
                        zone.longitude
                    )
                    val isUserInside = distance <= zone.radiusMeters

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUserInside)
                                Color(0xFF1B5E20).copy(alpha = 0.1f) else MaterialTheme.colorScheme.surface
                        ),
                        border = if (isUserInside) BorderStroke(1.dp, Color(0xFF2E7D32)) else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = zone.name,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Badge(
                                        containerColor = if (isUserInside) Color(0xFF2E7D32) else Color(0xFFE65100)
                                    ) {
                                        Text(
                                            text = if (isUserInside) "SECURE" else "OUTSIDE",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Radius: ${zone.radiusMeters.toInt()}m • GPS Distance: ${distance.toInt()}m",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                            IconButton(
                                onClick = { viewModel.deleteSafeZone(zone) },
                                modifier = Modifier.testTag("delete_zone_${zone.name.replace(" ", "_")}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete Zone",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Establish Safe Sector Zone") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "We will lock the target sector boundaries onto your CURRENT GPS location: ${
                            String.format("%.4f", currentLocation.first)
                        }, ${String.format("%.4f", currentLocation.second)}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = zoneName,
                        onValueChange = { zoneName = it },
                        label = { Text("Zone Name (e.g., Home Sanctuary, Workplace)") },
                        modifier = Modifier
                            .testTag("zone_name_input")
                            .fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = zoneRadiusStr,
                        onValueChange = { zoneRadiusStr = it },
                        label = { Text("Protection Fence Radius (meters)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .testTag("zone_radius_input")
                            .fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val radiusVal = zoneRadiusStr.toDoubleOrNull() ?: 200.0
                        if (zoneName.isNotBlank()) {
                            viewModel.addSafeZone(
                                zoneName,
                                currentLocation.first,
                                currentLocation.second,
                                radiusVal
                            )
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_zone_btn")
                ) {
                    Text("Activate Zone Fence")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// Draw a very cool glowing radar simulation with the user and their geofences
@Composable
fun SafeZoneRadarSimulation(
    currentCoords: Pair<Double, Double>,
    zones: List<SafeZone>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val center = Offset(width / 2f, height / 2f)

        // Draw radial radar rings
        drawCircle(
            color = Color(0xFF10B981).copy(alpha = 0.05f),
            radius = width * 0.45f,
            center = center
        )
        drawCircle(
            color = Color(0xFF10B981).copy(alpha = 0.1f),
            radius = width * 0.3f,
            center = center,
            style = Stroke(
                width = 1f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
            )
        )
        drawCircle(
            color = Color(0xFF10B981).copy(alpha = 0.2f),
            radius = width * 0.15f,
            center = center,
            style = Stroke(width = 1f)
        )

        // Draw radar crosshairs
        drawLine(
            color = Color(0xFF10B981).copy(alpha = 0.15f),
            start = Offset(0f, height / 2f),
            end = Offset(width, height / 2f),
            strokeWidth = 1f
        )
        drawLine(
            color = Color(0xFF10B981).copy(alpha = 0.15f),
            start = Offset(width / 2f, 0f),
            end = Offset(width / 2f, height),
            strokeWidth = 1f
        )

        // Draw geofence zones relative to user
        // Scaling factor: 1 meter = 0.4 pixels
        zones.forEach { zone ->
            // compute coordinate offset (meters)
            // lat change of 0.0001 is roughly 11 meters
            val latDiffMeters = (zone.latitude - currentCoords.first) * 111000.0
            val lngDiffMeters = (zone.longitude - currentCoords.second) * 111000.0

            // convert offsets into radar canvas coordinates
            val offsetX = center.x + (lngDiffMeters * 0.4f).toFloat()
            val offsetY = center.y - (latDiffMeters * 0.4f).toFloat() // subtract because Y values grow downwards in canvas

            val radiusPx = (zone.radiusMeters * 0.4f).toFloat()

            val distFromUser = sqrt(latDiffMeters * latDiffMeters + lngDiffMeters * lngDiffMeters)
            val isUserInside = distFromUser <= zone.radiusMeters

            // Draw zone circle boundary
            drawCircle(
                color = if (isUserInside) Color(0xFF10B981).copy(alpha = 0.15f) else Color(0xFFEF4444).copy(alpha = 0.05f),
                radius = radiusPx,
                center = Offset(offsetX, offsetY)
            )
            drawCircle(
                color = if (isUserInside) Color(0xFF10B981).copy(alpha = 0.5f) else Color(0xFFEF4444).copy(alpha = 0.3f),
                radius = radiusPx,
                center = Offset(offsetX, offsetY),
                style = Stroke(
                    width = 2f,
                    pathEffect = if (!isUserInside) PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) else null
                )
            )

            // draw zone label text
            // Simply mark the anchor dot for zone
            drawCircle(
                color = if (isUserInside) Color(0xFF10B981) else Color(0xFFEF4444),
                radius = 4f,
                center = Offset(offsetX, offsetY)
            )
        }

        // Draw User Pulsating core GPS Dot in the exact center
        drawCircle(
            color = Color(0xFF3B82F6).copy(alpha = 0.3f),
            radius = 12f,
            center = center
        )
        drawCircle(
            color = Color(0xFF3B82F6),
            radius = 6f,
            center = center
        )
    }
}

// --- TAB 4: NEARBY RESCUE & ESCAPE FACILITY LOCATOR ---

@Composable
fun NearbyRescueScreen(viewModel: SafetyViewModel) {
    val context = LocalContext.current
    val facilities = remember(viewModel.currentLocation.collectAsState().value) {
        viewModel.getNearbyHelpFacilities()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text(
                "Nearby Rescue Facilities",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Precise local police posts and trauma response units nearest you",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }

        // Fast dial primary authorities ribbon
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Primary Emergency Dispatch Dialers",
                    fontWeight = FontWeight.Bold,
                    color = Color.Red,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:100"))
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Cannot open dialer: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = "Call Police")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("100 / Police")
                    }
                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:108"))
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Cannot open dialer: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = "Call Ambulance")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("108 / Ambulance")
                    }
                }
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(facilities) { facility ->
                FacilityRowCard(facility, context)
            }
        }
    }
}

@Composable
fun FacilityRowCard(facility: EmergencyFacility, context: android.content.Context) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = facility.name,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Badge(
                        containerColor = if (facility.type.contains("Police"))
                            Color(0xFF0D47A1).copy(alpha = 0.1f) else Color(0xFFB71C1C).copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = facility.type.uppercase(),
                            color = if (facility.type.contains("Police")) Color(0xFF0D47A1) else Color(0xFFB71C1C),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = facility.distance,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${facility.phone}"))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Cannot open dialer: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Phone, contentDescription = "Dial direct line")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Call Facility", fontSize = 11.sp)
                }
                Button(
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${facility.latitude},${facility.longitude}"))
                            intent.setPackage("com.google.android.apps.maps")
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            try {
                                val fallbackUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${facility.latitude},${facility.longitude}")
                                val fallbackIntent = Intent(Intent.ACTION_VIEW, fallbackUri)
                                context.startActivity(fallbackIntent)
                            } catch (err: Exception) {
                                Toast.makeText(context, "No navigation app found: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = "Navigate to location")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Live Navigation", fontSize = 11.sp)
                }
            }
        }
    }
}

// --- TAB 5: AI SAFETY CO-PILOT CHAT INTERFACE ---

@Composable
fun AiSafetyPilotScreen(viewModel: SafetyViewModel) {
    val aiResponse by viewModel.aiResponse.collectAsState()
    val isAiLoading by viewModel.isAiLoading.collectAsState()

    var chatPrompt by remember { mutableStateOf("") }

    val presetTriggers = listOf(
        "Is it safe to walk through unlit alleys alone at 11 PM?",
        "Provide direct de-escalation tips for dealing with a stalker",
        "What lists of items should I check before taking a cab after dark?"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    "AI Safety Co-Pilot Chat",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Enter a safety issue, transit route, transit threat, or crisis situation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }

        // AI Response panel layout
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Co-Pilot shield",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            "SafeHer AI Assessment",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (isAiLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(24.dp)
                                .align(Alignment.CenterHorizontally),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Analyzing context & compiling security recommendations...",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                            color = MaterialTheme.colorScheme.outline
                        )
                    } else if (aiResponse.isBlank()) {
                        Text(
                            text = "A.I. ready. Type are scenario or ask any question below, or try one of the fast-evaluate prompt templates below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline
                        )
                    } else {
                        Text(
                            text = aiResponse,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }

        item {
            Text(
                "Preset Action Advice Templates",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        }

        // Suggestions template tags list
        items(presetTriggers) { preset ->
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        chatPrompt = preset
                        viewModel.askSafetyCopilot(preset)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Suggested template",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = preset,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = chatPrompt,
                        onValueChange = { chatPrompt = it },
                        placeholder = { Text("Describe scenario or transit route...") },
                        modifier = Modifier
                            .testTag("ai_chat_input")
                            .weight(1f),
                        maxLines = 3
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (chatPrompt.isNotBlank()) {
                                viewModel.askSafetyCopilot(chatPrompt)
                            }
                        },
                        modifier = Modifier
                            .testTag("submit_ai_chat")
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = "Submit query to safety guardian",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}
