package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SosRed

@Composable
fun MoreHubScreen(
    profile: UserProfile?,
    nightPatrolDark: Boolean,
    onToggleNightPatrol: (Boolean) -> Unit,
    onEditProfile: () -> Unit,
    onRequestCrossArea: () -> Unit,
    onOpenSuperAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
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
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(profile?.displayName?.ifBlank { "Forest Officer" } ?: "Forest Officer", style = MaterialTheme.typography.titleLarge)
                    Text("${profile?.designation.orEmpty()} • ${profile?.roleEnum()?.labelEn.orEmpty()}", style = MaterialTheme.typography.bodyMedium)
                    Text(profile?.orgPath().orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!profile?.mobile.isNullOrBlank()) {
                        Text("Mobile: ${profile?.mobile}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        item {
            HubRowCard(
                title = "કર્મચારી પ્રોફાઈલ સેટ / સુધારો",
                subtitle = "Edit name, mobile, designation & beat hierarchy",
                icon = Icons.Default.Person,
                onClick = onEditProfile,
                testTag = "hub_edit_profile"
            )
        }
        item {
            HubRowCard(
                title = "અન્ય વિસ્તારની એક્સેસ માંગો",
                subtitle = "Request temporary or permanent cross-area access",
                icon = Icons.Default.SwapHoriz,
                onClick = onRequestCrossArea,
                testTag = "hub_cross_area"
            )
        }
        if (profile?.isSuperAdmin() == true) {
            item {
                HubRowCard(
                    title = "સુપર એડમિન કંટ્રોલ સેન્ટર",
                    subtitle = "N.K. Chaudhari • Approvals, Org Tree, PINs & Audit Logs",
                    icon = Icons.Default.AdminPanelSettings,
                    onClick = onOpenSuperAdmin,
                    testTag = "hub_super_admin"
                )
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.5f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.DarkMode, contentDescription = null, tint = ForestDeep)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("નાઈટ પેટ્રોલ થીમ (Dark Mode)", style = MaterialTheme.typography.titleMedium)
                        Text("Low-glare field night theme (#0E1712)", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = nightPatrolDark,
                        onCheckedChange = onToggleNightPatrol,
                        modifier = Modifier.testTag("night_patrol_switch")
                    )
                }
            }
        }
        item {
            Card(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SosRed.copy(alpha = 0.5f)),
                colors = CardDefaults.cardColors(containerColor = SosRed.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth().testTag("hub_sign_out")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null, tint = SosRed)
                    Spacer(Modifier.width(12.dp))
                    Text("લોગઆઉટ કરો (Sign Out)", color = SosRed, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun HubRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.5f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = ForestDeep)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
