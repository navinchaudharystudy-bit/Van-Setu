package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.NaturePeople
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.ExportUtils
import com.example.data.model.OperationalModule
import com.example.data.model.OperationalRecord
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.ForestDarkDropdownField
import com.example.ui.components.ForestPrimaryButton
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SosRed
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.SpeciesAiState

@Composable
fun PbrBiodiversityScreen(
    records: List<OperationalRecord>,
    aiState: SpeciesAiState,
    onIdentifySpecies: (queryText: String, bitmap: Bitmap?) -> Unit,
    onResetAi: () -> Unit,
    onSaveRecord: (OperationalRecord) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val items = remember(records) { records.filter { it.module == OperationalModule.PBR.name } }
    var query by remember { mutableStateOf("") }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedBitmap = runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                Bitmap.createScaledBitmap(bmp, 640, (640f * bmp.height / bmp.width.coerceAtLeast(1)).toInt().coerceAtLeast(320), true)
            }.getOrNull()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, RoyalGold),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("જૈવવિવિધતા (PBR) • AI Species ID", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("પ્રજાતિનું વર્ણન લખો (Describe flora/fauna)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (selectedBitmap != null) "ફોટો પસંદ થયો" else "ફોટો પસંદ કરો")
                        }
                        ForestPrimaryButton(
                            text = "AI ઓળખો",
                            icon = Icons.Default.AutoAwesome,
                            onClick = { onIdentifySpecies(query, selectedBitmap) },
                            modifier = Modifier.weight(1f),
                            testTag = "pbr_ai_identify_btn"
                        )
                    }
                    when (aiState) {
                        SpeciesAiState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(color = ForestDeep)
                                Text("Firebase AI Logic analyzing species...")
                            }
                        }
                        is SpeciesAiState.Success -> {
                            val r = aiState.result
                            Card(colors = CardDefaults.cardColors(containerColor = StatusGreen.copy(alpha = 0.1f))) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${r.commonNameGu} (${r.commonNameEn})", style = MaterialTheme.typography.titleMedium, color = ForestDeep)
                                    Text("${r.scientificName} • ${r.category} • ${r.conservationStatus}", style = MaterialTheme.typography.labelSmall)
                                    Text(r.fieldNotesGu, style = MaterialTheme.typography.bodySmall)
                                    ForestPrimaryButton(
                                        text = "PBR માં સેવ કરો",
                                        onClick = {
                                            onSaveRecord(
                                                OperationalRecord(
                                                    module = OperationalModule.PBR.name,
                                                    title = "${r.commonNameGu} (${r.commonNameEn})",
                                                    subtitle = "${r.scientificName} • ${r.conservationStatus}",
                                                    status = "AI_IDENTIFIED"
                                                )
                                            )
                                            onResetAi()
                                        }
                                    )
                                }
                            }
                        }
                        is SpeciesAiState.Error -> {
                            Text(aiState.message, color = SosRed, style = MaterialTheme.typography.bodySmall)
                        }
                        SpeciesAiState.Idle -> Unit
                    }
                }
            }
        }
        item {
            OutlinedButton(onClick = {
                ExportUtils.exportPdfReport(
                    context,
                    "PBR Biodiversity Register",
                    "Flora & Fauna Encyclopedia",
                    items.map { "${it.title} — ${it.subtitle}" },
                    "van_setu_pbr"
                )
            }) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("PBR PDF Export")
            }
        }
        if (items.isEmpty()) {
            item {
                EmptyStateBanner(Icons.Default.NaturePeople, "PBR રજીસ્ટર ખાલી છે", "Use Firebase AI Species ID above to log flora and fauna.")
            }
        } else {
            items(items, key = { it.id }) { p ->
                Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f))) {
                    Column(Modifier.padding(14.dp)) {
                        Text(p.title, style = MaterialTheme.typography.titleMedium)
                        Text(p.subtitle, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun LionIdScreen(
    records: List<OperationalRecord>,
    onSaveRecord: (OperationalRecord) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val items = remember(records) { records.filter { it.module == OperationalModule.LION_ID.name } }
    var showAdd by remember { mutableStateOf(false) }
    var whiskerMatch by remember { mutableFloatStateOf(0.75f) }

    if (showAdd) {
        var code by remember { mutableStateOf("GIR-M-104") }
        var sex by remember { mutableStateOf("Male (નર)") }
        var marks by remember { mutableStateOf("Left ear notch, whisker spot pattern 3-2") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("સિંહ અવલોકન અને ID") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Lion ID Code") })
                    ForestDarkDropdownField("Sex", sex, listOf("Male (નર)", "Female (માદા)", "Sub-Adult", "Cub (બચ્ચું)"), { sex = it })
                    OutlinedTextField(value = marks, onValueChange = { marks = it }, label = { Text("Whisker / Biometric Marks") }, maxLines = 2)
                }
            },
            confirmButton = {
                ForestPrimaryButton("સેવ કરો", {
                    onSaveRecord(
                        OperationalRecord(
                            module = OperationalModule.LION_ID.name,
                            title = code,
                            subtitle = "$sex • $marks",
                            status = "MATCH_${(whiskerMatch * 100).toInt()}%"
                        )
                    )
                    showAdd = false
                })
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("રદ કરો") } }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }, containerColor = ForestDeep, contentColor = PureWhite) {
                Icon(Icons.Default.Add, contentDescription = "Log Lion Sighting")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, RoyalGold)
                ) {
                    Column {
                        val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_asiatic_lion) else null
                        AsyncImage(
                            model = R.drawable.img_asiatic_lion,
                            contentDescription = "Asiatic Lion Biometric Profile",
                            placeholder = preview,
                            error = preview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f)
                        )
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("સિંહ બાયોમેટ્રિક વ્હિસ્કર કમ્પેરિઝન", style = MaterialTheme.typography.titleMedium)
                            Text("Similarity Confidence: ${(whiskerMatch * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = ForestDeep)
                            Slider(value = whiskerMatch, onValueChange = { whiskerMatch = it })
                            OutlinedButton(onClick = {
                                ExportUtils.exportPdfReport(
                                    context,
                                    "Lion Biometric ID Dossier",
                                    "Asiatic Lion Sightings",
                                    items.map { "${it.title} | ${it.status} | ${it.subtitle}" },
                                    "van_setu_lion_dossier"
                                )
                            }) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Dossier PDF")
                            }
                        }
                    }
                }
            }
            if (items.isEmpty()) {
                item { EmptyStateBanner(Icons.Default.Pets, "સિંહ ID નોંધ નથી", "Tap + to add an individual Asiatic lion sighting & biometric marks.") }
            } else {
                items(items, key = { it.id }) { lion ->
                    Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.6f))) {
                        Column(Modifier.padding(14.dp)) {
                            Text(lion.title, style = MaterialTheme.typography.titleMedium)
                            Text(lion.subtitle, style = MaterialTheme.typography.bodySmall)
                            Text(lion.status, style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WaterPointsScreen(
    records: List<OperationalRecord>,
    onSaveRecord: (OperationalRecord) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val items = remember(records) { records.filter { it.module == OperationalModule.WATER_POINT.name } }
    var showAdd by remember { mutableStateOf(false) }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("Artificial Trough (કૃત્રિમ અવેડો)") }
        var level by remember { mutableFloatStateOf(0.8f) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("વોટર પોઈન્ટ ઉમેરો") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("વોટર પોઈન્ટનું નામ") })
                    ForestDarkDropdownField("પ્રકાર", type, listOf("Artificial Trough (કૃત્રિમ અવેડો)", "Natural Pond (કુદરતી તળાવ)", "Check Dam", "Solar Bore"), { type = it })
                    Text("પાણીનું સ્તર: ${(level * 100).toInt()}%")
                    Slider(value = level, onValueChange = { level = it })
                }
            },
            confirmButton = {
                ForestPrimaryButton("સેવ કરો", {
                    if (name.isNotBlank()) {
                        val pct = (level * 100).toInt()
                        val st = when {
                            pct >= 70 -> "FULL"
                            pct >= 35 -> "MEDIUM"
                            else -> "LOW"
                        }
                        onSaveRecord(
                            OperationalRecord(
                                module = OperationalModule.WATER_POINT.name,
                                title = name.trim(),
                                subtitle = "$type • $pct%",
                                status = st,
                                payloadJson = """{"level":$pct}"""
                            )
                        )
                        showAdd = false
                    }
                })
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("રદ કરો") } }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }, containerColor = ForestDeep, contentColor = PureWhite) {
                Icon(Icons.Default.Add, contentDescription = "Add Water Point")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(shape = RoundedCornerShape(18.dp), border = BorderStroke(1.5.dp, RoyalGold)) {
                    Column {
                        val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_forest_water_point) else null
                        AsyncImage(
                            model = R.drawable.img_forest_water_point,
                            contentDescription = "Forest Water Point",
                            placeholder = preview,
                            error = preview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                        )
                        Column(Modifier.padding(14.dp)) {
                            Text("વોટર લેવલ ચાર્ટ (Water Level Chart)", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                                val barData = if (items.isEmpty()) listOf(85, 60, 28, 92) else items.take(6).map { it.payloadObject().optInt("level", 75) }
                                val barWidth = size.width / (barData.size * 2f + 1f)
                                barData.forEachIndexed { idx, pct ->
                                    val barHeight = size.height * (pct.coerceIn(5, 100) / 100f)
                                    val x = barWidth * (idx * 2 + 1)
                                    val color = when {
                                        pct >= 70 -> Color(0xFF0277BD)
                                        pct >= 35 -> WarningAmber
                                        else -> SosRed
                                    }
                                    drawRoundRect(
                                        color = color,
                                        topLeft = Offset(x, size.height - barHeight),
                                        size = Size(barWidth, barHeight),
                                        cornerRadius = CornerRadius(10f, 10f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (items.isEmpty()) {
                item { EmptyStateBanner(Icons.Default.WaterDrop, "વોટર પોઈન્ટ ખાલી છે", "Tap + to log artificial or natural water troughs and levels.") }
            } else {
                items(items, key = { it.id }) { wp ->
                    Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.5f))) {
                        Column(Modifier.padding(14.dp)) {
                            Text(wp.title, style = MaterialTheme.typography.titleMedium)
                            Text(wp.subtitle, style = MaterialTheme.typography.bodySmall)
                            Text("Status: ${wp.status}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF0277BD))
                        }
                    }
                }
            }
        }
    }
}
