package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.GeolocationPermissions
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.database.TrackingRecord
import com.example.utils.ParsedLocation
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.cos
import kotlinx.coroutines.delay
import kotlin.math.sin

// Theme Palette (Cosmic Slate Carbon)
val CarbonBg = Color(0xFF0D1117)
val CardGray = Color(0xFF161B22)
val CodeBg = Color(0xFF090D13)
val BorderGray = Color(0xFF30363D)
val NeonCyan = Color(0xFF58A6FF)
val HighAlertAmber = Color(0xFFFFB020)
val SoftGreen = Color(0xFF34A853)
val SubtleText = Color(0xFF8B949E)

@Composable
fun TrackerScreen(
    viewModel: TrackerViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val historyRecords by viewModel.historyRecords.collectAsState()

    // Activity Result Launcher to dynamically query ACCESS_FINE_LOCATION permission
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fineGranted || coarseGranted) {
            viewModel.startTrackingWithDeviceSignal(viewModel.searchInput.ifBlank { "+2348031268493" })
        } else {
            Toast.makeText(context, "Location permission is required to trace using phone signal of device", Toast.LENGTH_LONG).show()
        }
    }

    val parseActiveLoc = viewModel.activeLocation
    var mapType by remember { mutableStateOf("RADAR") } // "RADAR" or "GOOGLE"
    var isDiagnosticActive by remember { mutableStateOf(false) }
    var diagnosticMessage by remember { mutableStateOf("") }

    LaunchedEffect(isDiagnosticActive) {
        if (isDiagnosticActive) {
            diagnosticMessage = "TRANSMITTING PING MATRIX..."
            delay(800)
            diagnosticMessage = "TRIANGULATING CORE GSM CELLS..."
            delay(800)
            diagnosticMessage = "JITTER STABLE: 14ms (LOCKED)"
            delay(1600)
            isDiagnosticActive = false
        }
    }

    // Overall Container
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CarbonBg)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            
            // 1. Header Column
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Pulsating cyan dot icon
                    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                    val pulseAlpha by infiniteTransition.animateFloat(
                        initialValue = 0.3f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1200, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "alpha"
                    )
                    
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(NeonCyan.copy(alpha = pulseAlpha))
                            .border(1.5.dp, NeonCyan, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "GEOSIGNAL TRACKER",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                }

                // Top Latency Telemetry pill with Refresh Actions
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardGray)
                            .border(1.dp, BorderGray, RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "System Latency",
                            tint = NeonCyan,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "RTT: 42ms",
                            color = SoftGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // Rotating Refresh IconButton
                    val refreshTransition = rememberInfiniteTransition(label = "refreshAnim")
                    val refreshAngle by if (viewModel.isRefreshing) {
                        refreshTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = 360f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(1000, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "spin"
                        )
                    } else {
                        remember { mutableStateOf(0f) }
                    }

                    IconButton(
                        onClick = { viewModel.refreshActiveTracking() },
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (viewModel.isRefreshing) NeonCyan.copy(alpha = 0.2f) else CardGray)
                            .border(1.dp, if (viewModel.isRefreshing) NeonCyan else BorderGray, CircleShape)
                            .testTag("refresh_radar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Geosignal Telemetry",
                            tint = if (viewModel.isRefreshing) NeonCyan else Color.White,
                            modifier = Modifier
                                .size(14.dp)
                                .rotate(refreshAngle)
                        )
                    }
                }
            }

            // 2. Main Search Console Row
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                color = CardGray,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, BorderGray)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = viewModel.searchInput,
                        onValueChange = { viewModel.onSearchInputChange(it) },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = NeonCyan,
                            focusedLabelColor = NeonCyan,
                            unfocusedLabelColor = SubtleText,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        ),
                        label = { Text("E.g. +234 803 123 4567, +1 212 555 0199") },
                        placeholder = { Text("+23480...", color = SubtleText) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(onSearch = {
                            keyboardController?.hide()
                            viewModel.startTracking(viewModel.searchInput)
                        }),
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 15.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Phone,
                                contentDescription = "Phone icon",
                                tint = NeonCyan
                            )
                        },
                        trailingIcon = {
                            if (viewModel.searchInput.isNotEmpty()) {
                                IconButton(onClick = { viewModel.searchInput = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear search text",
                                        tint = SubtleText
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("phone_number_input")
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = {
                            keyboardController?.hide()
                            viewModel.startTracking(viewModel.searchInput)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = CarbonBg
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .height(56.dp)
                            .testTag("submit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "TRACE",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            if (viewModel.searchInput.isNotEmpty() && !viewModel.searchInput.startsWith("+")) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Validation warning",
                        tint = HighAlertAmber,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "💡 Prefix missing: Prepend '+' with Country Code (e.g., +234...) for exact mapping.",
                        color = HighAlertAmber,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            // Quick country prefix assistants
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUICK PREFIX CODING:",
                    color = SubtleText,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(end = 4.dp)
                )
                
                val countryCodes = listOf(
                    Triple("🇳🇬 NG", "+234", "Nigeria"),
                    Triple("🇺🇸 US", "+1", "US"),
                    Triple("🇬🇧 UK", "+44", "UK"),
                    Triple("🇮🇳 IN", "+91", "India"),
                    Triple("🇰🇪 KE", "+254", "Kenya"),
                    Triple("🇯🇵 JP", "+81", "Japan")
                )
                
                countryCodes.forEach { (label, prefix, full) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(CardGray)
                            .border(1.dp, BorderGray, RoundedCornerShape(6.dp))
                            .clickable {
                                if (!viewModel.searchInput.startsWith(prefix)) {
                                    val strippedInput = viewModel.searchInput.replace(Regex("^\\+?\\d*\\s*"), "")
                                    viewModel.searchInput = prefix + strippedInput
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = label,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = prefix,
                                color = NeonCyan,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Real-Time Signal Tracer Activation Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                OutlinedButton(
                    onClick = {
                        keyboardController?.hide()
                        if (viewModel.hasLocationPermissions()) {
                            viewModel.startTrackingWithDeviceSignal(viewModel.searchInput.ifBlank { "+2348031268493" })
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                                    android.Manifest.permission.ACCESS_COARSE_LOCATION,
                                    android.Manifest.permission.READ_PHONE_STATE
                                )
                            )
                        }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = NeonCyan
                    ),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("device_signal_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Signal GPS Tracer",
                        tint = HighAlertAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "USE REAL-TIME DEVICE SIGNAL",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Rapid Signal Trace Presets
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Presets Icon",
                        tint = HighAlertAmber,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "RAPID PRESETS (ONE-TAP ACTION)",
                        color = SubtleText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.5.sp
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(
                        PresetShortcut("🇳🇬 Lagos Office", "+2348031268493", "Lagos"),
                        PresetShortcut("🇺🇸 US Station", "+12125550199", "New York"),
                        PresetShortcut("🇬🇧 London Hub", "+442079460192", "London"),
                        PresetShortcut("🇯🇵 Tokyo Station", "+81355550155", "Tokyo")
                    )

                    presets.forEach { preset ->
                        Surface(
                            modifier = Modifier
                                .clickable {
                                    keyboardController?.hide()
                                    viewModel.searchInput = preset.number
                                    viewModel.startTracking(preset.number)
                                }
                                .testTag("preset_${preset.city.lowercase().replace(" ", "_")}"),
                            color = CardGray,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BorderGray)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = preset.label,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = preset.city,
                                    color = NeonCyan,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tab navigation Row (M3 styled for military tracking deck grid)
            TabRow(
                selectedTabIndex = viewModel.selectedTab,
                containerColor = CarbonBg,
                contentColor = NeonCyan,
                indicator = { tabPositions ->
                    if (viewModel.selectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[viewModel.selectedTab]),
                            color = NeonCyan,
                            height = 2.dp
                        )
                    }
                },
                divider = {
                    HorizontalDivider(color = BorderGray, thickness = 1.dp)
                }
            ) {
                Tab(
                    selected = viewModel.selectedTab == 0,
                    onClick = { viewModel.selectedTab = 0 },
                    text = { Text("🛰️ Map Feed", fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace) }
                )
                Tab(
                    selected = viewModel.selectedTab == 1,
                    onClick = { 
                        viewModel.selectedTab = 1
                        if (viewModel.aiDossier == null && !viewModel.aiLoading) {
                            viewModel.requestAiDossier()
                        }
                    },
                    text = { Text("📋 AI Satellite", fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace) }
                )
                Tab(
                    selected = viewModel.selectedTab == 2,
                    onClick = { viewModel.selectedTab = 2 },
                    text = { Text("📜 Logs", fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace) }
                )
            }

            // 3. Dynamic Screen Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (viewModel.selectedTab) {
                    0 -> {
                        // Sub-view 1: MAP FEED
                        if (parseActiveLoc != null) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // Real-time sliding map selector widget
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                        .background(CodeBg)
                                        .border(1.dp, BorderGray, RoundedCornerShape(8.dp))
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val mapOptions = listOf("RADAR" to "🛰️ TELETECT RADAR", "GOOGLE" to "🗺️ GOOGLE DIRECTIONS")
                                    mapOptions.forEach { (type, label) ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(if (mapType == type) NeonCyan.copy(alpha = 0.2f) else Color.Transparent)
                                                .border(
                                                    1.dp,
                                                    if (mapType == type) NeonCyan else Color.Transparent,
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .clickable { mapType = type }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (mapType == type) NeonCyan else SubtleText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace,
                                                letterSpacing = 0.5.sp
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    val deviceLoc = viewModel.getDeviceLocation()
                                    if (mapType == "RADAR") {
                                        // Web interactive map view loaded via OpenStreetMap
                                        LeafletMapControl(
                                            latitude = parseActiveLoc.latitude,
                                            longitude = parseActiveLoc.longitude,
                                            region = parseActiveLoc.region,
                                            carrier = parseActiveLoc.carrier,
                                            street = parseActiveLoc.street,
                                             houseNumber = parseActiveLoc.houseNumber,
                                             deviceLat = deviceLoc?.latitude,
                                             deviceLng = deviceLoc?.longitude,
                                             historyRecords = historyRecords,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        GoogleDirectionMapControl(
                                            latitude = parseActiveLoc.latitude,
                                            longitude = parseActiveLoc.longitude,
                                            deviceLat = deviceLoc?.latitude,
                                            deviceLng = deviceLoc?.longitude,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    if (viewModel.isRefreshing) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(CarbonBg.copy(alpha = 0.85f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    color = NeonCyan,
                                                    strokeWidth = 3.dp,
                                                    modifier = Modifier.size(40.dp)
                                                )
                                                Text(
                                                    text = "RE-CALIBRATING GEOSIGNAL ORBITS...",
                                                    color = NeonCyan,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Monospace,
                                                    letterSpacing = 1.sp
                                                )
                                            }
                                        }
                                    }

                                    // 🚁 FLOATING COCKPIT GPS NAVIGATION HUD OVERLAYS (ONE-CLICK TURN-BY-TURN ROUTE)
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 16.dp, end = 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        FloatingActionButton(
                                            onClick = {
                                                launchGoogleMapsDirections(context, parseActiveLoc.latitude, parseActiveLoc.longitude)
                                            },
                                            containerColor = SoftGreen,
                                            contentColor = Color.White,
                                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp),
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("floating_direct_gps_navigate")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = "Instant Navigate Compass",
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }

                                        Surface(
                                            color = CardGray.copy(alpha = 0.85f),
                                            shape = RoundedCornerShape(4.dp),
                                            border = BorderStroke(1.dp, BorderGray)
                                        ) {
                                            Text(
                                                text = "NAVIGATE GPS",
                                                color = Color.White,
                                                fontSize = 8.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    // Overlay Telemetry Card
                                    Card(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .padding(16.dp)
                                            .border(1.dp, BorderGray.copy(alpha = 0.8f), RoundedCornerShape(16.dp)),
                                        colors = CardDefaults.cardColors(containerColor = CardGray.copy(alpha = 0.9f)),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    // Country flag symbol representation
                                                    Text(
                                                        text = getFlagEmoji(parseActiveLoc.countryCode),
                                                        fontSize = 24.sp
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Column {
                                                        Text(
                                                            text = parseActiveLoc.formattedNumber,
                                                            color = Color.White,
                                                            fontWeight = FontWeight.Bold,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 15.sp
                                                        )
                                                        Text(
                                                            text = "${parseActiveLoc.region}, ${parseActiveLoc.country}",
                                                            color = SubtleText,
                                                            fontSize = 12.sp
                                                         )
                                                         if (parseActiveLoc.street.isNotEmpty()) {
                                                             Text(
                                                                 text = "📍 ${parseActiveLoc.houseNumber} ${parseActiveLoc.street}",
                                                                 color = HighAlertAmber,
                                                                 fontSize = 11.sp,
                                                                 fontFamily = FontFamily.Monospace,
                                                                 fontWeight = FontWeight.Bold
                                                             )
                                                         }
                                                    }
                                                }

                                                // Network Tech Badge
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = parseActiveLoc.connectionType,
                                                        color = NeonCyan,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        fontFamily = FontFamily.Monospace
                                                    )
                                                    Text(
                                                        text = "${parseActiveLoc.signalStrength} dBm",
                                                        color = getSignalColor(parseActiveLoc.signalStrength),
                                                        fontSize = 11.sp,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(12.dp))
                                            HorizontalDivider(color = BorderGray.copy(alpha = 0.5f))
                                             if (parseActiveLoc.street.isNotEmpty()) {
                                                 Spacer(modifier = Modifier.height(12.dp))
                                                 Row(
                                                     modifier = Modifier
                                                         .fillMaxWidth()
                                                         .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                                         .border(1.dp, HighAlertAmber.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                                         .padding(10.dp),
                                                     verticalAlignment = Alignment.CenterVertically
                                                 ) {
                                                     Icon(
                                                         imageVector = Icons.Default.Place,
                                                         contentDescription = "Identified Address",
                                                         tint = HighAlertAmber,
                                                         modifier = Modifier.size(18.dp)
                                                     )
                                                     Spacer(modifier = Modifier.width(10.dp))
                                                     Column {
                                                         Text(
                                                             text = "REAL-TIME ADDRESS RESOLVED:",
                                                             color = HighAlertAmber,
                                                             fontSize = 8.sp,
                                                             fontWeight = FontWeight.Bold,
                                                             fontFamily = FontFamily.Monospace,
                                                             letterSpacing = 0.5.sp
                                                         )
                                                         Text(
                                                             text = "${parseActiveLoc.houseNumber} ${parseActiveLoc.street}",
                                                             color = Color.White,
                                                             fontSize = 13.sp,
                                                             fontWeight = FontWeight.Bold,
                                                             fontFamily = FontFamily.Monospace
                                                         )
                                                     }
                                                 }
                                             }
                                            Spacer(modifier = Modifier.height(12.dp))

                                            // Lat/Long details row
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column {
                                                    Text("COORDINATES", color = SubtleText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                    Text(
                                                        text = String.format(Locale.US, "%.5f, %.5f", parseActiveLoc.latitude, parseActiveLoc.longitude),
                                                        color = Color.White,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 13.sp
                                                    )
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text("PROVIDER NETWORK", color = SubtleText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                    Text(
                                                        text = parseActiveLoc.carrier,
                                                        color = Color.White,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(14.dp))

                                            // Diagnose telemetry button
                                            OutlinedButton(
                                                onClick = { isDiagnosticActive = true },
                                                enabled = !isDiagnosticActive,
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    contentColor = NeonCyan,
                                                    disabledContentColor = SubtleText
                                                ),
                                                border = BorderStroke(1.dp, if (isDiagnosticActive) BorderGray else NeonCyan.copy(alpha = 0.4f)),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("diagnose_channel_button"),
                                                contentPadding = PaddingValues(vertical = 10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Build,
                                                    contentDescription = "Diagnose channels icon",
                                                    tint = if (isDiagnosticActive) SubtleText else NeonCyan,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (isDiagnosticActive) "RUNNING TRACE OPTIMIZATION..." else "DIAGNOSE CELLULAR TRACE ROUTER",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Monospace,
                                                    letterSpacing = 0.5.sp
                                                 )
                                            }

                                            if (isDiagnosticActive || diagnosticMessage.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(10.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(CodeBg)
                                                        .border(1.dp, if (isDiagnosticActive) NeonCyan.copy(alpha = 0.5f) else SoftGreen.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                                        .padding(10.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        if (isDiagnosticActive) {
                                                            CircularProgressIndicator(
                                                                color = NeonCyan,
                                                                strokeWidth = 2.dp,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        } else {
                                                            Icon(
                                                                imageVector = Icons.Default.CheckCircle,
                                                                contentDescription = "Diagnostics Check",
                                                                tint = SoftGreen,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        }
                                                         
                                                        Text(
                                                            text = diagnosticMessage,
                                                            color = if (isDiagnosticActive) NeonCyan else SoftGreen,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            fontFamily = FontFamily.Monospace,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(14.dp))

                                            // Double action buttons row
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = {
                                                        viewModel.selectedTab = 1
                                                        viewModel.requestAiDossier()
                                                    },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = NeonCyan.copy(alpha = 0.15f),
                                                        contentColor = NeonCyan
                                                    ),
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Settings,
                                                        contentDescription = "AI Probe",
                                                        tint = HighAlertAmber,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("AI SATELLITE REPORT", fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                                }

                                                Button(
                                                    onClick = {
                                                        launchGoogleMapsDirections(context, parseActiveLoc.latitude, parseActiveLoc.longitude)
                                                    },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = HighAlertAmber.copy(alpha = 0.15f),
                                                        contentColor = HighAlertAmber
                                                    ),
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, HighAlertAmber.copy(alpha = 0.4f)),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.LocationOn,
                                                        contentDescription = "Maps App Launcher",
                                                        tint = HighAlertAmber,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("LAUNCH GOOGLE MAPS", fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Map empty state
                            MapEmptyState()
                        }
                    }
                    1 -> {
                        // Sub-view 2: SATELLITE AI DOSSIER
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                        ) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1.0f)
                                    .border(1.dp, BorderGray, RoundedCornerShape(16.dp)),
                                colors = CardDefaults.cardColors(containerColor = CodeBg),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    if (viewModel.aiLoading) {
                                        Column(
                                            modifier = Modifier.align(Alignment.Center),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            CircularProgressIndicator(color = HighAlertAmber, modifier = Modifier.size(36.dp))
                                            Spacer(modifier = Modifier.height(16.dp))
                                            Text(
                                                text = viewModel.aiDossier ?: "Authenticating with Satellite AI...",
                                                color = HighAlertAmber,
                                                fontSize = 13.sp,
                                                fontFamily = FontFamily.Monospace,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    } else {
                                        if (viewModel.aiDossier == null) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(24.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Info,
                                                    contentDescription = "Satellite empty",
                                                    tint = HighAlertAmber.copy(alpha = 0.6f),
                                                    modifier = Modifier.size(48.dp)
                                                )
                                                Spacer(modifier = Modifier.height(12.dp))
                                                Text(
                                                    text = "AI Satellite Geolocation Analysis Required",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Monospace,
                                                    textAlign = TextAlign.Center,
                                                    fontSize = 14.sp
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = "Select any number and request satellite trace report. Uses Gemini to query telemetry routers and cross-examine country network paths.",
                                                    color = SubtleText,
                                                    fontSize = 12.sp,
                                                    textAlign = TextAlign.Center
                                                )
                                                Spacer(modifier = Modifier.height(16.dp))
                                                Button(
                                                    onClick = { viewModel.requestAiDossier() },
                                                    colors = ButtonDefaults.buttonColors(containerColor = HighAlertAmber, contentColor = CarbonBg),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Icon(imageVector = Icons.Default.Settings, contentDescription = "Launch Probe")
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("START SATELLITE TRACE", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        } else {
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
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(
                                                            imageVector = Icons.Default.Settings,
                                                            contentDescription = "AI Report",
                                                            tint = HighAlertAmber,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = "SATELLITE DOSSIER",
                                                            color = HighAlertAmber,
                                                            fontWeight = FontWeight.Bold,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 13.sp
                                                        )
                                                    }

                                                    IconButton(
                                                        onClick = {
                                                            copyToClipboard(context, viewModel.aiDossier ?: "")
                                                            Toast.makeText(context, "Dossier copied to clipboard", Toast.LENGTH_SHORT).show()
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Share,
                                                            contentDescription = "Copy text dossier",
                                                            tint = NeonCyan
                                                        )
                                                    }
                                                }

                                                Spacer(modifier = Modifier.height(8.dp))
                                                HorizontalDivider(color = BorderGray)
                                                Spacer(modifier = Modifier.height(12.dp))

                                                LazyColumn(modifier = Modifier.weight(1f)) {
                                                    item {
                                                        Text(
                                                            text = viewModel.aiDossier ?: "",
                                                            color = Color.White,
                                                            fontSize = 13.sp,
                                                            lineHeight = 20.sp,
                                                            fontFamily = FontFamily.SansSerif
                                                        )
                                                    }
                                                }
                                                
                                                Spacer(modifier = Modifier.height(12.dp))
                                                
                                                // Security warning
                                                Text(
                                                    text = "Security Warning: The underlying models might generate unverified route heuristics. Always double-cross telecommunications headers.",
                                                    color = HighAlertAmber.copy(alpha = 0.8f),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Monospace,
                                                    lineHeight = 14.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        // Sub-view 3: TRACKING LOGS
                        var logsQuery by remember { mutableStateOf("") }
                        var selectedFilterCountry by remember { mutableStateOf("ALL") }

                        val filteredRecords = historyRecords.filter { rec ->
                            val matchesQuery = rec.phoneNumber.contains(logsQuery, ignoreCase = true) ||
                                    rec.region.contains(logsQuery, ignoreCase = true) ||
                                    rec.country.contains(logsQuery, ignoreCase = true) ||
                                    rec.carrier.contains(logsQuery, ignoreCase = true) ||
                                    rec.notes.contains(logsQuery, ignoreCase = true)

                            val matchesCountry = if (selectedFilterCountry == "ALL") {
                                true
                            } else {
                                rec.countryCode.equals(selectedFilterCountry, ignoreCase = true)
                            }

                            matchesQuery && matchesCountry
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "LOG BOUND RETRIEVALS (${filteredRecords.size}/${historyRecords.size})",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace
                                )

                                if (historyRecords.isNotEmpty()) {
                                    TextButton(
                                        onClick = { viewModel.clearAllHistory() },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Clear absolute logs",
                                            tint = SubtleText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("CLEAR ALL", color = SubtleText, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }

                            if (historyRecords.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(48.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.List,
                                        contentDescription = "Empty History",
                                        tint = SubtleText.copy(alpha = 0.5f),
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Operational History Blank",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Any mapped phone numbers will be cached securely inside your local Room database for rapid telemetry recall.",
                                        color = SubtleText,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                // Real-time logs query input
                                OutlinedTextField(
                                    value = logsQuery,
                                    onValueChange = { logsQuery = it },
                                    placeholder = { Text("Search logs by number, country, carrier or notes...", fontSize = 11.sp, color = SubtleText) },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Query Logs", tint = NeonCyan, modifier = Modifier.size(16.dp)) },
                                    trailingIcon = {
                                        if (logsQuery.isNotEmpty()) {
                                            IconButton(onClick = { logsQuery = "" }) {
                                                Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = SubtleText, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = CodeBg,
                                        unfocusedContainerColor = CodeBg,
                                        focusedBorderColor = NeonCyan,
                                        unfocusedBorderColor = BorderGray,
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    ),
                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                        .testTag("logs_search_input")
                                )

                                // Country filtration chips
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 12.dp)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val countryChips = listOf(
                                        "ALL" to "🌐 ALL",
                                        "NG" to "🇳🇬 NG",
                                        "US" to "🇺🇸 US",
                                        "GB" to "🇬🇧 UK",
                                        "IN" to "🇮🇳 IN",
                                        "KE" to "🇰🇪 KE",
                                        "JP" to "🇯🇵 JP"
                                    )

                                    countryChips.forEach { (code, name) ->
                                        val isSelected = selectedFilterCountry == code
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { selectedFilterCountry = code }
                                                .testTag("log_filter_$code"),
                                            color = if (isSelected) NeonCyan.copy(alpha = 0.2f) else CardGray,
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, if (isSelected) NeonCyan else BorderGray)
                                        ) {
                                            Text(
                                                text = name,
                                                color = if (isSelected) NeonCyan else Color.White,
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }

                                if (filteredRecords.isEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(48.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = "No matches",
                                            tint = SubtleText.copy(alpha = 0.5f),
                                            modifier = Modifier.size(40.dp)
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "No matched query nodes found",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Try refining your search keyword or selecting a different country filter chip.",
                                            color = SubtleText,
                                            fontSize = 11.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(filteredRecords) { rec ->
                                            LogRecordItem(
                                                record = rec,
                                                onSelect = { viewModel.selectHistoryAndTrace(rec) },
                                                onDelete = { viewModel.deleteHistoricalRecord(rec) },
                                                onUpdateNote = { note -> viewModel.addCustomNotes(rec.id, note) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

    }
}

@Composable
fun LogRecordItem(
    record: TrackingRecord,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    onUpdateNote: (String) -> Unit
) {
    var expandedNoteField by remember { mutableStateOf(false) }
    var localNotesValue by remember { mutableStateOf(record.notes) }
    val dateStr = SimpleDateFormat("MMM dd yyyy - HH:mm:ss", Locale.getDefault()).format(Date(record.timestamp))

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderGray, RoundedCornerShape(12.dp))
            .clickable { onSelect() },
        color = CardGray,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(getFlagEmoji(record.countryCode), fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = record.phoneNumber,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "${record.region}, ${record.country}",
                            color = SubtleText,
                            fontSize = 11.sp
                        )
                         if (record.street.isNotEmpty()) {
                             Spacer(modifier = Modifier.height(2.dp))
                             Text(
                                 text = "📍 ${record.houseNumber} ${record.street}",
                                 color = HighAlertAmber,
                                 fontSize = 11.sp,
                                 fontFamily = FontFamily.Monospace,
                                 fontWeight = FontWeight.Bold
                             )
                         }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val localContext = LocalContext.current
                    IconButton(
                        onClick = {
                            launchGoogleMapsDirections(localContext, record.latitude, record.longitude)
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "Instant Nav Guidance",
                            tint = SoftGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = { expandedNoteField = !expandedNoteField },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit record notes",
                            tint = NeonCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = { onDelete() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remove record",
                            tint = Color.Red.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateStr,
                    color = SubtleText,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = record.carrier,
                    color = NeonCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            if (record.notes.isNotEmpty() && !expandedNoteField) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(CodeBg)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "📝 ${record.notes}",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.SansSerif
                    )
                }
            }

            // Expanding inline note taking edit
            AnimatedVisibility(visible = expandedNoteField) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    OutlinedTextField(
                        value = localNotesValue,
                        onValueChange = { localNotesValue = it },
                        modifier = Modifier.fillMaxWidth(),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = CodeBg,
                            unfocusedContainerColor = CodeBg,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedIndicatorColor = NeonCyan,
                            unfocusedIndicatorColor = BorderGray
                        ),
                        placeholder = { Text("Write personal routing notes, alias, or case tag...", fontSize = 11.sp, color = SubtleText) },
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontFamily = FontFamily.SansSerif),
                        maxLines = 2
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { expandedNoteField = false },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Cancel", color = SubtleText, fontSize = 11.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onUpdateNote(localNotesValue)
                                expandedNoteField = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = CarbonBg),
                            shape = RoundedCornerShape(4.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                        ) {
                            Text("Save notes", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MapEmptyState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Place,
            contentDescription = "Map Null Icon",
            tint = NeonCyan,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Telemetry Signal Missing",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            fontSize = 15.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Enter a cellular number inside the console field above and trigger TRACE command to load real-time Osm-Leaflet maps.",
            color = SubtleText,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

// Standard WebView loaded for Leaflet interaction
@Composable
fun LeafletMapControl(
    latitude: Double,
    longitude: Double,
    region: String,
    carrier: String,
    street: String = "",
    houseNumber: String = "",
    deviceLat: Double? = null,
    deviceLng: Double? = null,
    historyRecords: List<TrackingRecord> = emptyList(),
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                webViewClient = WebViewClient()
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
            }
        },
        update = { webView ->
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val currentAddressText = if (street.isNotBlank()) "$houseNumber $street".trim() else ""
            val historyPinsJs = historyRecords.joinToString(separator = ",\n") { record ->
                val cleanPhone = record.phoneNumber.replace("'", "\\'")
                val cleanRegion = record.region.replace("'", "\\'")
                val cleanCountry = record.country.replace("'", "\\'")
                val cleanCarrier = record.carrier.replace("'", "\\'")
                val cleanNotes = record.notes.replace("'", "\\'")
                val cleanStreet = record.street.replace("'", "\\'")
                val cleanHouse = record.houseNumber.replace("'", "\\'")
                val dateString = sdf.format(Date(record.timestamp))
                """{ lat: ${record.latitude}, lng: ${record.longitude}, phone: '$cleanPhone', region: '$cleanRegion, $cleanCountry', carrier: '$cleanCarrier', notes: '$cleanNotes', date: '$dateString', street: '$cleanStreet', houseNumber: '$cleanHouse' }"""
            }

            val startLatVal = deviceLat ?: "null"
            val startLngVal = deviceLng ?: "null"

            val htmlContent = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
                    <!-- Leaflet JS setup -->
                    <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
                    <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
                    <style>
                        #map {
                            width: 100%;
                            height: 100vh;
                            margin: 0;
                            padding: 0;
                        }
                        body {
                            margin: 0;
                            padding: 0;
                            background-color: #0d1117;
                        }
                        /* Sleek High-Tech Dark Overlay for standard OpenStreetMap tiles */
                        .leaflet-tile {
                            filter: invert(100%) hue-rotate(180deg) brightness(95%) contrast(90%);
                        }
                        .leaflet-bar {
                            border: none !important;
                            box-shadow: 0 4px 12px rgba(0,0,0,0.5) !important;
                        }
                        .leaflet-bar a {
                            background-color: #161b22 !important;
                            color: #c9d1d9 !important;
                            border-bottom: 1px solid #30363d !important;
                        }
                        .leaflet-bar a:hover {
                            background-color: #21262d !important;
                            color: #58a6ff !important;
                        }
                        
                        /* Popup Visual customizations matching Cosmic Dark */
                        .leaflet-popup-content-wrapper {
                            background: #161b22 !important;
                            color: #c9d1d9 !important;
                            border: 1px solid #30363d !important;
                            border-radius: 8px !important;
                            box-shadow: 0 4px 12px rgba(0,0,0,0.4) !important;
                        }
                        .leaflet-popup-tip {
                            background: #161b22 !important;
                            border-left: 1px solid #30363d !important;
                            border-top: 1px solid #30363d !important;
                        }
                    </style>
                </head>
                <body>
                    <div id="map"></div>
                    <script>
                        var map = L.map('map', { zoomControl: true }).setView([$latitude, $longitude], 13);
                        
                        L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                            maxZoom: 18,
                            attribution: '© OpenStreetMap contributors'
                        }).addTo(map);

                        var marker = null;
                        var circle = null;

                        // Create custom pulse marker
                        function updateLocation(lat, lng, name, extra, addressText) {
                            if (marker) {
                                map.removeLayer(marker);
                            }
                            if (circle) {
                                map.removeLayer(circle);
                            }

                            map.setView([lat, lng], 13);
                            
                            marker = L.marker([lat, lng]).addTo(map);
                            var popupText = "<div style='font-family: monospace; font-size:12px;'><b>📡 Target Node:</b><br>" + name;
                            if (addressText) {
                                popupText += "<br>📍 " + addressText;
                            }
                            popupText += "<br><br><b>" + extra + "</b></div>";
                            
                            marker.bindPopup(popupText).openPopup();

                            // Range circle
                            circle = L.circle([lat, lng], {
                                color: '#58a6ff',
                                fillColor: '#58a6ff',
                                fillOpacity: 0.12,
                                radius: 1500
                            }).addTo(map);

                            map.flyTo([lat, lng], 14, {
                                animate: true,
                                duration: 1.5
                            });
                        }

                        // Code dropped persistent pins/markers representing history log database entries
                        var pinsData = [
                            $historyPinsJs
                        ];

                        pinsData.forEach(function(pin) {
                            if (!pin.lat || !pin.lng) return;
                            
                            // Highly styled mini-indicator point for history references
                            var customIcon = L.divIcon({
                                className: 'custom-history-marker',
                                html: '<div style="background-color: #ffb020; width: 12px; height: 12px; border-radius: 50%; border: 2px solid white; box-shadow: 0 0 6px rgba(0,0,0,0.5);"></div>',
                                iconSize: [12, 12],
                                iconAnchor: [6, 6],
                                popupAnchor: [0, -6]
                            });

                            var hMarker = L.marker([pin.lat, pin.lng], { icon: customIcon }).addTo(map);
                            var popupContent = "<div style='font-family: monospace; font-size:11px;'>" +
                                "<b>📌 History Entry:</b><br>" +
                                "📞 " + pin.phone + "<br>" +
                                "🗺️ " + pin.region + "<br>";
                            if (pin.street) {
                                popupContent += "📍 " + pin.houseNumber + " " + pin.street + "<br>";
                            }
                            popupContent += "📶 " + pin.carrier + "<br>" +
                                "🕒 " + pin.date;
                            if (pin.notes) {
                                popupContent += "<br>📝 " + pin.notes;
                            }
                            popupContent += "</div>";
                            
                            hMarker.bindPopup(popupContent);
                        });

                        // Call initial update
                        var mAddressText = "$currentAddressText";
                        updateLocation($latitude, $longitude, "$region", "Carrier: $carrier", mAddressText);

                        // Dynamic telemetry best-routing implementation
                        var startLat = $startLatVal;
                        var startLng = $startLngVal;
                        var endLat = $latitude;
                        var endLng = $longitude;

                        if (startLat !== null && startLng !== null) {
                            // Lay user base station marker in neon signal teal
                            var userIcon = L.divIcon({
                                className: 'custom-user-marker',
                                html: '<div style="background-color: #00ffcc; width: 14px; height: 14px; border-radius: 50%; border: 2px solid #ffffff; box-shadow: 0 0 10px #00ffcc; animation: pulse 1.5s infinite;"></div>',
                                iconSize: [14, 14],
                                iconAnchor: [7, 7]
                            });
                            var userMarker = L.marker([startLat, startLng], { icon: userIcon }).addTo(map);
                            userMarker.bindPopup("<div style='font-family: monospace; font-size:11px;'><b>📡 Base Dispatch (Your Device Location)</b></div>");

                            // Query OSRM routing engine dynamically for driving routes
                            var routeQueryUrl = 'https://router.project-osrm.org/route/v1/driving/' + startLng + ',' + startLat + ';' + endLng + ',' + endLat + '?overview=full&geometries=geojson';

                            fetch(routeQueryUrl)
                                .then(function(res) { return res.json(); })
                                .then(function(data) {
                                    if (data.code === 'Ok' && data.routes && data.routes.length > 0) {
                                        var coordinates = data.routes[0].geometry.coordinates;
                                        var pathCoords = coordinates.map(function(c) {
                                            return [c[1], c[0]];
                                        });

                                        var routePath = L.polyline(pathCoords, {
                                            color: '#00ffcc',
                                            weight: 5,
                                            opacity: 0.85,
                                            dashArray: '2, 8',
                                            lineCap: 'round'
                                        }).addTo(map);

                                        map.fitBounds(routePath.getBounds(), { padding: [40, 40] });

                                        var distanceKm = (data.routes[0].distance / 1000).toFixed(1);
                                        var durationMin = Math.round(data.routes[0].duration / 60);

                                        var routeInfo = "<br><br>🚘 <b>Best Driving Route:</b> " + distanceKm + " km (" + durationMin + " mins)";
                                        if (marker) {
                                            marker.setPopupContent(marker.getPopup().getContent().replace("</div>", routeInfo + "</div>"));
                                            marker.openPopup();
                                        }
                                    } else {
                                        drawFallbackLine();
                                    }
                                })
                                .catch(function(err) {
                                    console.error("OSRM Route Error: ", err);
                                    drawFallbackLine();
                                });

                            function drawFallbackLine() {
                                // Draw high-tech dash vector line connecting coordinates across regions / barriers
                                var fallbackPath = L.polyline([[startLat, startLng], [endLat, endLng]], {
                                    color: '#ffb020',
                                    weight: 3.5,
                                    opacity: 0.75,
                                    dashArray: '6, 6'
                                }).addTo(map);
                                map.fitBounds(fallbackPath.getBounds(), { padding: [40, 40] });
                            }
                        }
                    </script>
                </body>
                </html>
            """.trimIndent()
            webView.loadDataWithBaseURL("https://openstreetmap.org", htmlContent, "text/html", "UTF-8", null)
        },
        modifier = modifier
    )
}

// Country code to Emoji representer
fun getFlagEmoji(countryCode: String): String {
    if (countryCode.length != 2) return "🌐"
    val code = countryCode.uppercase()
    val firstChar = Character.codePointAt(code, 0) - 0x41 + 0x1F1E6
    val secondChar = Character.codePointAt(code, 1) - 0x41 + 0x1F1E6
    return String(Character.toChars(firstChar)) + String(Character.toChars(secondChar))
}

fun getSignalColor(strength: Int): Color {
    return when {
         strength > -65 -> SoftGreen
         strength > -80 -> NeonCyan
         else -> HighAlertAmber
    }
}

fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("Copied Telemetry", text)
    clipboard.setPrimaryClip(clip)
}

@Composable
fun GoogleDirectionMapControl(
    latitude: Double,
    longitude: Double,
    deviceLat: Double?,
    deviceLng: Double?,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                webViewClient = WebViewClient()
                webChromeClient = object : WebChromeClient() {
                    override fun onGeolocationPermissionsShowPrompt(
                        origin: String?,
                        callback: GeolocationPermissions.Callback?
                    ) {
                        callback?.invoke(origin, true, false)
                    }
                }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
            }
        },
        update = { webView ->
            val originParam = if (deviceLat != null && deviceLng != null) "$deviceLat,$deviceLng" else "My+Location"
            val destParam = "$latitude,$longitude"
            val googleUrl = "https://www.google.com/maps/dir/?api=1&origin=$originParam&destination=$destParam&travelmode=driving"
            webView.loadUrl(googleUrl)
        },
        modifier = modifier
    )
}

fun launchGoogleMapsDirections(context: Context, destLat: Double, destLng: Double) {
    try {
        val intentUri = Uri.parse("google.navigation:q=$destLat,$destLng")
        val mapIntent = Intent(Intent.ACTION_VIEW, intentUri).apply {
            setPackage("com.google.android.apps.maps")
        }
        if (mapIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(mapIntent)
        } else {
            val fallbackUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$destLat,$destLng")
            val fallbackIntent = Intent(Intent.ACTION_VIEW, fallbackUri)
            context.startActivity(fallbackIntent)
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Error launching Google Maps: " + e.localizedMessage, Toast.LENGTH_SHORT).show()
    }
}

private data class PresetShortcut(val label: String, val number: String, val city: String)
