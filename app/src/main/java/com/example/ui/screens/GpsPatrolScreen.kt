package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.core.ExportUtils
import com.example.data.model.PatrolTrack
import com.example.data.model.TrackPoint
import com.example.data.model.UserProfile
import com.example.data.model.encodeTrackPoints
import com.example.data.preferences.AppSettingsState
import com.example.ui.components.BilingualKpiCard
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.ForestDarkDropdownField
import com.example.ui.components.ForestPrimaryButton
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SosRed
import com.example.ui.theme.StatusGreen
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

@SuppressLint("SetJavaScriptEnabled", "MissingPermission")
@Composable
fun GpsPatrolScreen(
    profile: UserProfile?,
    tracks: List<PatrolTrack>,
    settings: AppSettingsState,
    onSaveTrack: (PatrolTrack) -> Unit,
    onUpdateGpsSettings: (intervalSec: Int, accuracyMode: String, autoSwitch: Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var showSettings by remember { mutableStateOf(false) }
    var patrolMode by remember { mutableStateOf("FOOT_PATROL") }
    val livePoints = remember { mutableStateListOf<TrackPoint>() }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocationPermission = granted
        if (granted) isRecording = true
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(1000L)
            elapsedSec += 1L
        }
    }

    DisposableEffect(isRecording, hasLocationPermission, settings.gpsIntervalSec) {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                if (settings.autoSwitchGpsMode) {
                    patrolMode = if (loc.speed > 3.5f) "VEHICLE_PATROL" else "FOOT_PATROL"
                }
                livePoints.add(TrackPoint(loc.latitude, loc.longitude, loc.altitude, System.currentTimeMillis()))
            }
        }
        if (isRecording && hasLocationPermission) {
            val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, (settings.gpsIntervalSec * 1000L).coerceAtLeast(2000L)).build()
            runCatching { fused.requestLocationUpdates(req, callback, Looper.getMainLooper()) }
        }
        onDispose { runCatching { fused.removeLocationUpdates(callback) } }
    }

    val liveDistanceMeters = remember(livePoints.size) {
        var total = 0.0
        for (i in 1 until livePoints.size) {
            val a = livePoints[i - 1]
            val b = livePoints[i]
            val res = FloatArray(1)
            Location.distanceBetween(a.lat, a.lng, b.lat, b.lng, res)
            total += res[0]
        }
        total
    }

    if (showSettings) {
        var interval by remember { mutableStateOf("${settings.gpsIntervalSec}s") }
        var accMode by remember { mutableStateOf(settings.gpsAccuracyMode) }
        var autoSwitch by remember { mutableStateOf(settings.autoSwitchGpsMode) }
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("GPS પેટ્રોલ સેટિંગ્સ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ForestDarkDropdownField("Recording Interval", interval, listOf("2s", "5s", "10s", "30s"), { interval = it })
                    ForestDarkDropdownField("Accuracy Mode", accMode, listOf("High Accuracy", "Balanced", "Battery Saver"), { accMode = it })
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Auto GPS Mode Switch")
                        Switch(checked = autoSwitch, onCheckedChange = { autoSwitch = it })
                    }
                }
            },
            confirmButton = {
                ForestPrimaryButton("સેવ કરો", {
                    onUpdateGpsSettings(interval.removeSuffix("s").toIntOrNull() ?: 5, accMode, autoSwitch)
                    showSettings = false
                })
            },
            dismissButton = { TextButton(onClick = { showSettings = false }) { Text("રદ કરો") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = selectedTab, containerColor = ForestDeep, contentColor = PureWhite) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.DirectionsWalk, null) }, text = { Text("પેટ્રોલ ટ્રેકર") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.SupervisorAccount, null) }, text = { Text("24×7 સ્ટાફ") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.Public, null) }, text = { Text("Earth View") })
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BilingualKpiCard("અંતર (m)", liveDistanceMeters.toInt().toString(), modifier = Modifier.weight(1f))
                            BilingualKpiCard("સમય (s)", elapsedSec.toString(), modifier = Modifier.weight(1f))
                            BilingualKpiCard("પોઈન્ટ", livePoints.size.toString(), modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!isRecording) {
                                ForestPrimaryButton(
                                    text = "પેટ્રોલ શરૂ કરો",
                                    icon = Icons.Default.PlayArrow,
                                    onClick = {
                                        if (hasLocationPermission) {
                                            isRecording = true
                                        } else {
                                            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "gps_start_btn"
                                )
                            } else {
                                Button(
                                    onClick = {
                                        isRecording = false
                                        val pts = if (livePoints.isNotEmpty()) livePoints.toList() else listOf(TrackPoint(21.1243, 70.8242))
                                        onSaveTrack(
                                            PatrolTrack(
                                                title = "Patrol ${profile?.beatId ?: "Beat"}",
                                                mode = patrolMode,
                                                distanceMeters = liveDistanceMeters,
                                                durationSeconds = elapsedSec,
                                                pointsJson = encodeTrackPoints(pts)
                                            )
                                        )
                                        livePoints.clear()
                                        elapsedSec = 0L
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SosRed),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("gps_stop_btn")
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null)
                                    Text("  બંધ કરી સેવ કરો")
                                }
                            }
                            OutlinedButton(
                                onClick = { showSettings = true },
                                modifier = Modifier.height(48.dp).testTag("gps_settings_btn")
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "GPS Settings")
                            }
                        }
                    }
                    if (!hasLocationPermission) {
                        item {
                            Text(
                                "Location permission is required for live GPS route recording.",
                                color = SosRed,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    item {
                        Text("સેવ કરેલા પેટ્રોલ ટ્રેક (${tracks.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    if (tracks.isEmpty()) {
                        item {
                            EmptyStateBanner(
                                Icons.Default.DirectionsWalk,
                                "કોઈ GPS ટ્રેક નથી",
                                "Start a patrol to record tracks and export GPX/KML/PDF reports."
                            )
                        }
                    } else {
                        items(tracks, key = { it.id }) { t ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.55f)),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(t.title, style = MaterialTheme.typography.titleMedium)
                                    Text("${t.mode} • ${String.format(java.util.Locale.US, "%.2f", t.distanceMeters / 1000.0)} km • ${t.durationSeconds}s", style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { ExportUtils.exportTrackGpx(context, t) }) { Text("GPX") }
                                        OutlinedButton(onClick = { ExportUtils.exportTrackKml(context, t) }) { Text("KML") }
                                        OutlinedButton(onClick = {
                                            ExportUtils.exportPdfReport(
                                                context,
                                                "GPS Patrol Report",
                                                t.title,
                                                listOf("Mode: ${t.mode}", "Beat: ${t.beat}", "Distance: ${t.distanceMeters} m", "Duration: ${t.durationSeconds} s"),
                                                "van_setu_patrol"
                                            )
                                        }) { Text("PDF") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                val latestPoint = livePoints.lastOrNull() ?: tracks.firstOrNull()?.parsedPoints()?.lastOrNull()
                val staffArr = remember(profile, latestPoint, isRecording) {
                    JSONArray().apply {
                        if (latestPoint != null) {
                            put(JSONObject().apply {
                                put("name", profile?.displayName ?: "Officer")
                                put("role", profile?.roleEnum()?.labelEn ?: "Guard")
                                put("beat", profile?.beatId ?: "KHODIYAR_BEAT")
                                put("status", if (isRecording) "PATROLLING" else "LAST KNOWN")
                                put("active", isRecording)
                                put("lat", latestPoint.lat)
                                put("lng", latestPoint.lng)
                            })
                        }
                    }.toString()
                }
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            this.getSettings().javaScriptEnabled = true
                            this.getSettings().domStorageEnabled = true
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    view?.evaluateJavascript("window.updateStaffMarkers(${JSONObject.quote(staffArr)});", null)
                                }
                            }
                            loadUrl("file:///android_asset/staff_gps_map.html")
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            2 -> {
                val ptsJson = remember(livePoints.size, tracks) {
                    val pts = if (livePoints.isNotEmpty()) livePoints.toList() else tracks.firstOrNull()?.parsedPoints().orEmpty()
                    encodeTrackPoints(pts)
                }
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            this.getSettings().javaScriptEnabled = true
                            this.getSettings().domStorageEnabled = true
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    view?.evaluateJavascript("window.drawPath(${JSONObject.quote(ptsJson)});", null)
                                }
                            }
                            loadUrl("file:///android_asset/earth_view_map.html")
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
