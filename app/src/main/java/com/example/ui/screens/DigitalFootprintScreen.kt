package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.core.ExportUtils
import com.example.data.model.FieldRegisterEntry
import com.example.data.model.OperationalRecord
import com.example.data.model.PatrolTrack
import com.example.ui.components.BilingualKpiCard
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.ForestPrimaryButton
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.RoyalGold

@Composable
fun DigitalFootprintScreen(
    registers: List<FieldRegisterEntry>,
    tracks: List<PatrolTrack>,
    operationalRecords: List<OperationalRecord>,
    onOpenDiary: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val diaries = operationalRecords.filter { it.module == "DAILY_DIARY" }

    val timelineItems = buildList {
        registers.forEach { add("રજિસ્ટર • ${it.title}" to "${it.registerType} • ${it.beat}") }
        tracks.forEach { add("GPS ટ્રેક • ${it.title}" to "${String.format(java.util.Locale.US, "%.2f", it.distanceMeters / 1000.0)} km • ${it.mode}") }
        diaries.forEach { add("ડાયરી • ${it.title}" to "${it.subtitle} • ${it.status}") }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BilingualKpiCard("ડાયરી", diaries.size.toString(), modifier = Modifier.weight(1f))
                BilingualKpiCard("ટ્રેક", tracks.size.toString(), modifier = Modifier.weight(1f))
                BilingualKpiCard("રજિસ્ટર", registers.size.toString(), modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ForestPrimaryButton(
                    text = "ડિજિટલ ડાયરી",
                    icon = Icons.Default.Book,
                    onClick = onOpenDiary,
                    modifier = Modifier.weight(1f)
                )
                ForestPrimaryButton(
                    text = "A4 PDF",
                    icon = Icons.Default.PictureAsPdf,
                    onClick = {
                        ExportUtils.exportPdfReport(
                            context,
                            "Digital Footprint Timeline",
                            "Unified Beat Activity",
                            timelineItems.map { "${it.first} — ${it.second}" },
                            "van_setu_footprint"
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (timelineItems.isEmpty()) {
            item {
                EmptyStateBanner(
                    Icons.Default.Fingerprint,
                    "ડિજિટલ ફૂટપ્રિન્ટ ખાલી છે",
                    "Save a register entry, daily diary, or GPS patrol track to build your unified timeline."
                )
            }
        } else {
            items(timelineItems) { (title, sub) ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DirectionsWalk, contentDescription = null, tint = ForestDeep)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(title, style = MaterialTheme.typography.titleSmall)
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
