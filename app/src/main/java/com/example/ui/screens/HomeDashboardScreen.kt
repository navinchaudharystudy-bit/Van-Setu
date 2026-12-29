package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NaturePeople
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.FieldRegisterEntry
import com.example.data.model.OperationalRecord
import com.example.data.model.PatrolTrack
import com.example.data.model.UserProfile
import com.example.ui.components.BilingualKpiCard
import com.example.ui.theme.BrassLight
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SosRed
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.WarningAmber

data class QuickActionItem(
    val id: String,
    val labelGu: String,
    val labelEn: String,
    val icon: ImageVector,
    val accent: Color = ForestDeep
)

@Composable
fun HomeDashboardScreen(
    profile: UserProfile?,
    registers: List<FieldRegisterEntry>,
    tracks: List<PatrolTrack>,
    operationalRecords: List<OperationalRecord>,
    onNavigate: (String) -> Unit,
    onEditProfile: () -> Unit
) {
    val totalKm = tracks.sumOf { it.distanceMeters } / 1000.0
    val lionCount = operationalRecords.count { it.module == "LION_ID" }
    val waterCount = operationalRecords.count { it.module == "WATER_POINT" }

    val actions = listOf(
        QuickActionItem("registers", "રજિસ્ટર", "Registers", Icons.Default.MenuBook, ForestDeep),
        QuickActionItem("gps_patrol", "GPS પેટ્રોલિંગ", "GPS Patrol", Icons.Default.DirectionsWalk, StatusGreen),
        QuickActionItem("digital_map", "ડિજિટલ મેપ", "GIS Map", Icons.Default.Map, ForestDeep),
        QuickActionItem("compass", "હોકાયંત્ર", "Compass", Icons.Default.Explore, WarningAmber),
        QuickActionItem("footprint", "ડિજિટલ ફૂટપ્રિન્ટ", "Footprint", Icons.Default.Fingerprint, ForestDeep),
        QuickActionItem("diary", "દૈનિક ડાયરી", "Daily Diary", Icons.Default.Book, ForestDeep),
        QuickActionItem("attendance", "હાજરી અને સ્ટાફ", "Attendance", Icons.Default.Groups, StatusGreen),
        QuickActionItem("pbr", "જૈવવિવિધતા PBR", "AI PBR", Icons.Default.NaturePeople, StatusGreen),
        QuickActionItem("lion_id", "સિંહ ID", "Lion Sighting", Icons.Default.Pets, WarningAmber),
        QuickActionItem("water_points", "વોટર પોઈન્ટ", "Water Points", Icons.Default.WaterDrop, Color(0xFF0277BD)),
        QuickActionItem("naka", "નાકા ચેકપોસ્ટ", "Naka", Icons.Default.LocalPolice, ForestDeep),
        QuickActionItem("por", "POR ગુના", "POR Cases", Icons.Default.Gavel, SosRed),
        QuickActionItem("sos", "કટોકટી SOS", "SOS Alert", Icons.Default.Sos, SosRed)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Summary Banner Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, RoyalGold),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditProfile() }
                    .testTag("home_hero_card")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7.2f)
                ) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_hero_gir_forest)
                    } else null
                    AsyncImage(
                        model = R.drawable.img_hero_gir_forest,
                        contentDescription = "Gir Forest Sunrise Banner",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        ForestDeep.copy(alpha = 0.90f),
                                        ForestDeep.copy(alpha = 0.55f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Surface(
                            color = RoyalGold,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = profile?.roleEnum()?.labelEn ?: "BEAT_USER",
                                style = MaterialTheme.typography.labelSmall,
                                color = ForestDeep,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = profile?.displayName?.ifBlank { "Forest Officer" } ?: "Forest Officer",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${profile?.roundId ?: "KHODIYAR_ROUND"} • ${profile?.beatId ?: "KHODIYAR_BEAT"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = BrassLight
                        )
                    }
                }
            }
        }

        // KPI Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BilingualKpiCard("નોંધ (Registers)", registers.size.toString(), modifier = Modifier.weight(1f))
                BilingualKpiCard("પેટ્રોલ (km)", String.format(java.util.Locale.US, "%.1f", totalKm), StatusGreen, Modifier.weight(1f))
                BilingualKpiCard("સિંહ ID", lionCount.toString(), WarningAmber, Modifier.weight(1f))
                BilingualKpiCard("વોટર પોઈન્ટ", waterCount.toString(), Color(0xFF0277BD), Modifier.weight(1f))
            }
        }

        // Super Admin Quick Banner
        if (profile?.isSuperAdmin() == true) {
            item {
                Card(
                    onClick = { onNavigate("super_admin") },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ForestDeep),
                    border = BorderStroke(1.5.dp, RoyalGold),
                    modifier = Modifier.fillMaxWidth().testTag("home_super_admin_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(RoyalGold.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = BrassLight)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("સુપર એડમિન કંટ્રોલ સેન્ટર", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                            Text("Approve Admins • Cross-Access • Audit Logs • Org Tree", style = MaterialTheme.typography.labelSmall, color = BrassLight)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "ફિલ્ડ ઓપરેશન્સ મોડ્યુલ (Field Operations)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Quick Action Grid (3 columns)
        val rows = actions.chunked(3)
        items(rows.size) { rowIdx ->
            val rowItems = rows[rowIdx]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    Card(
                        onClick = { onNavigate(item.id) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (item.id == "sos") SosRed.copy(alpha = 0.7f) else RoyalGold.copy(alpha = 0.55f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tile_${item.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(item.accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.labelEn,
                                    tint = item.accent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = item.labelGu,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.labelEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
