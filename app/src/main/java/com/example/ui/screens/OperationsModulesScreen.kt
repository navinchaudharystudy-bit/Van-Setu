package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.core.ExportUtils
import com.example.data.model.OperationalModule
import com.example.data.model.OperationalRecord
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.ForestDarkDropdownField
import com.example.ui.components.ForestPrimaryButton
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SosRed
import com.example.ui.theme.StatusGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GenericOperationModuleScreen(
    module: OperationalModule,
    profile: UserProfile?,
    records: List<OperationalRecord>,
    onSaveRecord: (OperationalRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val items = remember(records, module) { records.filter { it.module == module.name } }
    var showAdd by remember { mutableStateOf(false) }

    val icon: ImageVector = when (module) {
        OperationalModule.DAILY_DIARY -> Icons.Default.Book
        OperationalModule.ATTENDANCE -> Icons.Default.Groups
        OperationalModule.NAKA -> Icons.Default.LocalPolice
        OperationalModule.POR -> Icons.Default.Gavel
        OperationalModule.SOS -> Icons.Default.Sos
        else -> Icons.Default.Book
    }

    val statusOptions = when (module) {
        OperationalModule.DAILY_DIARY -> listOf("SUBMITTED", "APPROVED", "WATER_FULL", "WATER_LOW")
        OperationalModule.ATTENDANCE -> listOf("PRESENT", "ABSENT", "LEAVE", "WEEK_OFF")
        OperationalModule.NAKA -> listOf("CLEARED", "FLAGGED", "INSPECTING")
        OperationalModule.POR -> listOf("OPEN", "INVESTIGATION", "SEIZED", "CLOSED")
        OperationalModule.SOS -> listOf("EMERGENCY_ACTIVE", "RESPONDING", "RESOLVED")
        else -> listOf("ACTIVE")
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var subtitle by remember { mutableStateOf("") }
        var status by remember { mutableStateOf(statusOptions.first()) }
        val today = remember { SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("${module.labelGu} • નવી નોંધ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = {
                            Text(
                                when (module) {
                                    OperationalModule.ATTENDANCE -> "કર્મચારીનું નામ (Staff Name)"
                                    OperationalModule.NAKA -> "વાહન નંબર (Vehicle No.)"
                                    OperationalModule.POR -> "POR નંબર / ગુનો"
                                    OperationalModule.SOS -> "કટોકટી સંદેશ (Emergency Message)"
                                    else -> "શીર્ષક (Beat Summary)"
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subtitle,
                        onValueChange = { subtitle = it },
                        label = { Text("વિગત (Details / $today)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ForestDarkDropdownField("સ્થિતિ (Status)", status, statusOptions, { status = it })
                }
            },
            confirmButton = {
                ForestPrimaryButton(
                    text = if (module == OperationalModule.SOS) "SOS મોકલો" else "સેવ કરો",
                    onClick = {
                        if (title.isNotBlank()) {
                            onSaveRecord(
                                OperationalRecord(
                                    module = module.name,
                                    title = title.trim(),
                                    subtitle = subtitle.ifBlank { today },
                                    status = status,
                                    beat = profile?.beatId ?: "KHODIYAR_BEAT"
                                )
                            )
                            showAdd = false
                        }
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("રદ કરો") } }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = if (module == OperationalModule.SOS) SosRed else ForestDeep,
                contentColor = PureWhite
            ) { Icon(Icons.Default.Add, contentDescription = "Add Entry") }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (module == OperationalModule.ATTENDANCE) {
                        Button(
                            onClick = {
                                val today = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
                                onSaveRecord(
                                    OperationalRecord(
                                        module = module.name,
                                        title = "${profile?.displayName ?: "Officer"} (Present)",
                                        subtitle = "Marked All Present • $today",
                                        status = "PRESENT"
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusGreen),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("બધા હાજર (Mark All)")
                        }
                    }
                    if (module == OperationalModule.SOS) {
                        Button(
                            onClick = {
                                onSaveRecord(
                                    OperationalRecord(
                                        module = OperationalModule.SOS.name,
                                        title = "EMERGENCY SOS • ${profile?.displayName ?: "Guard"}",
                                        subtitle = "Beat: ${profile?.beatId ?: "KHODIYAR_BEAT"} • Mobile: ${profile?.mobile ?: "N/A"}",
                                        status = "EMERGENCY_ACTIVE",
                                        latitude = 21.1243,
                                        longitude = 70.8242
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SosRed),
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) {
                            Icon(Icons.Default.Sos, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("તાત્કાલિક SOS એલર્ટ")
                        }
                    }
                    OutlinedButton(onClick = {
                        ExportUtils.exportPdfReport(
                            context,
                            module.labelEn,
                            module.labelGu,
                            items.map { "${it.title} | ${it.status} | ${it.subtitle}" },
                            "van_setu_${module.name.lowercase()}"
                        )
                    }) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("PDF")
                    }
                }
            }

            if (items.isEmpty()) {
                item {
                    EmptyStateBanner(
                        icon,
                        "${module.labelGu} ખાલી છે",
                        "Tap + to record a new ${module.labelEn} entry offline & sync to cloud."
                    )
                }
            } else {
                items(items, key = { it.id }) { item ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (module == OperationalModule.SOS) SosRed.copy(alpha = 0.7f) else RoyalGold.copy(alpha = 0.5f)
                        ),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                Text(item.subtitle, style = MaterialTheme.typography.bodySmall)
                                Text("${item.status} • ${item.beat}", style = MaterialTheme.typography.labelSmall, color = ForestDeep)
                            }
                            IconButton(onClick = { onDeleteRecord(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = SosRed)
                            }
                        }
                    }
                }
            }
        }
    }
}
