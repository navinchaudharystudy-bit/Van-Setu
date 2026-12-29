package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.core.ExportUtils
import com.example.data.model.FieldRegisterEntry
import com.example.data.model.OperationalRecord
import com.example.data.model.RegisterType
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.ForestDarkDropdownField
import com.example.ui.components.ForestPrimaryButton
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SosRed
import com.example.ui.theme.tabularNumericStyle
import org.json.JSONArray
import org.json.JSONObject

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FieldRegistersScreen(
    registers: List<FieldRegisterEntry>,
    customDefs: List<OperationalRecord>,
    onSaveRegister: (FieldRegisterEntry) -> Unit,
    onDeleteRegister: (String) -> Unit,
    onSaveCustomDef: (title: String, fieldsCsv: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var filterType by remember { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }
    var showCustomBuilder by remember { mutableStateOf(false) }
    var detailEntry by remember { mutableStateOf<FieldRegisterEntry?>(null) }

    val filtered = remember(registers, filterType) {
        if (filterType == "ALL") registers else registers.filter { it.registerType == filterType }
    }

    if (detailEntry != null) {
        val d = detailEntry!!
        AlertDialog(
            onDismissRequest = { detailEntry = null },
            title = { Text(d.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${RegisterType.safeParse(d.registerType).labelGu} • ${d.status}")
                    Text("Beat: ${d.beat} • Round: ${d.round}", style = MaterialTheme.typography.bodySmall)
                    Text("GPS: ${String.format(java.util.Locale.US, "%.5f", d.latitude)}, ${String.format(java.util.Locale.US, "%.5f", d.longitude)}", style = tabularNumericStyle(MaterialTheme.typography.bodySmall))
                    if (d.matrixSummary.isNotBlank()) Text("6×3 Matrix: ${d.matrixSummary}", style = MaterialTheme.typography.bodySmall)
                    if (d.notes.isNotBlank()) Text(d.notes, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val uri = Uri.parse("geo:${d.latitude},${d.longitude}?q=${d.latitude},${d.longitude}(${Uri.encode(d.title)})")
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                }) { Text("Google Maps રસ્તો") }
            },
            dismissButton = { TextButton(onClick = { detailEntry = null }) { Text("બંધ કરો") } }
        )
    }

    if (showCustomBuilder) {
        var name by remember { mutableStateOf("") }
        var fieldsCsv by remember { mutableStateOf("Species, Count, Remarks") }
        AlertDialog(
            onDismissRequest = { showCustomBuilder = false },
            title = { Text("કસ્ટમ રજીસ્ટર બિલ્ડર") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("રજીસ્ટરનું નામ (Register Name)") })
                    OutlinedTextField(value = fieldsCsv, onValueChange = { fieldsCsv = it }, label = { Text("Fields (comma-separated)") })
                }
            },
            confirmButton = {
                ForestPrimaryButton("બનાવો", {
                    if (name.isNotBlank()) {
                        onSaveCustomDef(name.trim(), fieldsCsv.trim())
                        showCustomBuilder = false
                    }
                })
            },
            dismissButton = { TextButton(onClick = { showCustomBuilder = false }) { Text("રદ કરો") } }
        )
    }

    if (showAddDialog) {
        var type by remember { mutableStateOf(RegisterType.WILDLIFE_OBSERVATION.name) }
        var title by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var latText by remember { mutableStateOf("21.12430") }
        var lngText by remember { mutableStateOf("70.82420") }
        // 6×3 Wildlife Age/Sex Matrix counts (Adult/Sub-Adult/Cub × Male/Female/Unknown -> summarized cleanly)
        val matrixLabels = listOf("Adult M", "Adult F", "Adult U", "Sub M", "Sub F", "Cub/Juv")
        val matrixCounts = remember { mutableStateListOf(0, 0, 0, 0, 0, 0) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("નવી રજીસ્ટર નોંધ") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ForestDarkDropdownField(
                        label = "રજીસ્ટર પ્રકાર",
                        value = type,
                        options = RegisterType.entries.map { it.name },
                        onValueSelected = { type = it }
                    )
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("શીર્ષક (Title)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("વિગત (Notes)") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = latText, onValueChange = { latText = it }, label = { Text("Lat") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = lngText, onValueChange = { lngText = it }, label = { Text("Lng") }, modifier = Modifier.weight(1f))
                    }
                    if (type == RegisterType.WILDLIFE_OBSERVATION.name) {
                        Text("વન્યપ્રાણી 6×3 વય/લિંગ મેટ્રિક્સ (Age/Sex Matrix)", style = MaterialTheme.typography.labelLarge, color = ForestDeep)
                        matrixLabels.chunked(3).forEachIndexed { rIdx, rowLabels ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                rowLabels.forEachIndexed { cIdx, lbl ->
                                    val flatIdx = rIdx * 3 + cIdx
                                    OutlinedButton(
                                        onClick = { matrixCounts[flatIdx] = matrixCounts[flatIdx] + 1 },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(4.dp)
                                    ) {
                                        Text("$lbl: ${matrixCounts[flatIdx]}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                ForestPrimaryButton(
                    text = "સેવ કરો",
                    onClick = {
                        if (title.isNotBlank()) {
                            val summary = if (type == RegisterType.WILDLIFE_OBSERVATION.name) {
                                matrixLabels.mapIndexed { i, l -> "$l=${matrixCounts[i]}" }.filter { !it.endsWith("=0") }.joinToString(", ")
                            } else ""
                            onSaveRegister(
                                FieldRegisterEntry(
                                    registerType = type,
                                    title = title.trim(),
                                    notes = notes.trim(),
                                    latitude = latText.toDoubleOrNull() ?: 21.1243,
                                    longitude = lngText.toDoubleOrNull() ?: 70.8242,
                                    matrixSummary = summary,
                                    status = "LOGGED"
                                )
                            )
                            showAddDialog = false
                        }
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("રદ કરો") } }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = ForestDeep,
                contentColor = PureWhite,
                modifier = Modifier.testTag("register_add_fab")
            ) { Icon(Icons.Default.Add, contentDescription = "Add Register Entry") }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            ScrollableTabRow(selectedTabIndex = selectedTab, containerColor = ForestDeep, contentColor = PureWhite) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.MenuBook, null) }, text = { Text("રજિસ્ટર") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.Map, null) }, text = { Text("સેટેલાઈટ મેપ") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.Build, null) }, text = { Text("કસ્ટમ બિલ્ડર") })
            }

            when (selectedTab) {
                0 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = {
                            ExportUtils.exportPdfReport(
                                context,
                                "Field Registers Report",
                                "Total: ${filtered.size}",
                                filtered.map { "${it.registerType} | ${it.title} | ${it.beat} | (${it.latitude},${it.longitude})" },
                                "van_setu_registers"
                            )
                        }) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("A4 PDF")
                        }
                        OutlinedButton(onClick = { ExportUtils.exportRegistersCsv(context, filtered) }) {
                            Icon(Icons.Default.TableChart, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("CSV")
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val chips = listOf("ALL" to "બધા") + RegisterType.entries.map { it.name to it.labelGu }
                        items(chips) { (code, label) ->
                            FilterChip(selected = filterType == code, onClick = { filterType = code }, label = { Text(label) })
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filtered.isEmpty()) {
                            item {
                                EmptyStateBanner(
                                    Icons.Default.MenuBook,
                                    "કોઈ રજીસ્ટર નોંધ નથી",
                                    "Tap + to log હદબાણ, રેસ્ક્યુ, મારણ, or વન્યપ્રાણી અવલોકન."
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { entry ->
                                Card(
                                    onClick = { detailEntry = entry },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.55f)),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(entry.title, style = MaterialTheme.typography.titleMedium)
                                            Text("${RegisterType.safeParse(entry.registerType).labelGu} • ${entry.beat}", style = MaterialTheme.typography.bodySmall)
                                            if (entry.matrixSummary.isNotBlank()) {
                                                Text(entry.matrixSummary, style = MaterialTheme.typography.labelSmall, color = ForestDeep)
                                            }
                                            Text(
                                                "${String.format(java.util.Locale.US, "%.5f", entry.latitude)}, ${String.format(java.util.Locale.US, "%.5f", entry.longitude)}",
                                                style = tabularNumericStyle(MaterialTheme.typography.labelSmall)
                                            )
                                        }
                                        IconButton(onClick = { onDeleteRegister(entry.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = SosRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    val pinsJson = remember(registers) {
                        val arr = JSONArray()
                        registers.forEach { e ->
                            arr.put(JSONObject().apply {
                                put("id", e.id)
                                put("type", e.registerType)
                                put("typeLabel", RegisterType.safeParse(e.registerType).labelGu)
                                put("title", e.title)
                                put("beat", e.beat)
                                put("lat", e.latitude)
                                put("lng", e.longitude)
                            })
                        }
                        arr.toString()
                    }
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                addJavascriptInterface(object {
                                    @JavascriptInterface
                                    fun onOpenDetail(id: String) {
                                        post { detailEntry = registers.firstOrNull { it.id == id } }
                                    }
                                    @JavascriptInterface
                                    fun onOpenDirections(lat: Double, lng: Double) {
                                        val uri = Uri.parse("google.navigation:q=$lat,$lng")
                                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                    }
                                }, "VanSetuBridge")
                                webViewClient = object : WebViewClient() {
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        val escaped = JSONObject.quote(pinsJson)
                                        view?.evaluateJavascript("window.setRegisterPins($escaped);", null)
                                    }
                                }
                                loadUrl("file:///android_asset/register_map.html")
                            }
                        },
                        update = { webView ->
                            val escaped = JSONObject.quote(pinsJson)
                            webView.evaluateJavascript("window.setRegisterPins($escaped);", null)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                2 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            ForestPrimaryButton(
                                text = "+ નવું કસ્ટમ રજીસ્ટર બનાવો",
                                icon = Icons.Default.Add,
                                onClick = { showCustomBuilder = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        items(customDefs, key = { it.id }) { def ->
                            Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, RoyalGold)) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(def.title, style = MaterialTheme.typography.titleMedium)
                                    Text("Fields: ${def.subtitle}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        if (customDefs.isEmpty()) {
                            item {
                                EmptyStateBanner(
                                    Icons.Default.Build,
                                    "કસ્ટમ રજીસ્ટર નથી",
                                    "Create dynamic field registers tailored to your range or division."
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
