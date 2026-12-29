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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLog
import com.example.data.model.CrossAreaRequest
import com.example.data.model.OrgNode
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.BilingualKpiCard
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.ForestDarkDropdownField
import com.example.ui.components.ForestPrimaryButton
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SosRed
import com.example.ui.theme.StatusGreen

@Composable
fun SuperAdminControlScreen(
    allUsers: List<UserProfile>,
    crossAreaRequests: List<CrossAreaRequest>,
    orgNodes: List<OrgNode>,
    auditLogs: List<AuditLog>,
    onApproveAdmin: (UserProfile, Boolean) -> Unit,
    onUpdateRole: (String, UserRole) -> Unit,
    onDecideCrossArea: (CrossAreaRequest, Boolean) -> Unit,
    onRevokeScope: (UserProfile, String) -> Unit,
    onAddOrgNode: (level: String, code: String, name: String, gujaratiName: String, parentCode: String) -> Unit,
    onUpdateRolePin: (roleKey: String, pin: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var activeFilter by remember { mutableStateOf("ALL") }
    var showAuditDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showAddOrgDialog by remember { mutableStateOf(false) }

    val pendingAdmins = remember(allUsers) { allUsers.filter { it.adminStatus.equals("pending", true) } }
    val activeAdmins = remember(allUsers) {
        allUsers.filter { it.role != UserRole.BEAT_USER.name && it.adminStatus.equals("approved", true) }
    }
    val pendingCrossArea = remember(crossAreaRequests) { crossAreaRequests.filter { it.status == "pending" } }

    if (showAuditDialog) {
        AlertDialog(
            onDismissRequest = { showAuditDialog = false },
            title = { Text("ઓડિટ લોગ (Immutable Audit Logs)") },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (auditLogs.isEmpty()) {
                        item { Text("No audit entries yet.") }
                    } else {
                        items(auditLogs) { log ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(Modifier.padding(10.dp)) {
                                    Text(log.action, style = MaterialTheme.typography.titleSmall, color = ForestDeep)
                                    Text(log.details, style = MaterialTheme.typography.bodySmall)
                                    Text(log.actorEmail, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAuditDialog = false }) { Text("બંધ કરો") } }
        )
    }

    if (showPinDialog) {
        var roleKey by remember { mutableStateOf("rfo") }
        var pinText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("SHA-256 રોલ PIN મેનેજમેન્ટ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ForestDarkDropdownField(
                        "Role",
                        roleKey,
                        listOf("super_admin", "state_admin", "circle_admin", "division_admin", "rfo", "forester"),
                        { roleKey = it }
                    )
                    OutlinedTextField(
                        value = pinText,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinText = it },
                        label = { Text("4-Digit PIN") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                ForestPrimaryButton(
                    text = "સેવ કરો",
                    onClick = {
                        if (pinText.length == 4) {
                            onUpdateRolePin(roleKey, pinText)
                            showPinDialog = false
                        }
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("રદ કરો") } }
        )
    }

    if (showAddOrgDialog) {
        var level by remember { mutableStateOf("BEAT") }
        var code by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var guName by remember { mutableStateOf("") }
        var parent by remember { mutableStateOf("KHODIYAR_ROUND") }
        AlertDialog(
            onDismissRequest = { showAddOrgDialog = false },
            title = { Text("નવો વિસ્તાર ઉમેરો") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ForestDarkDropdownField(
                        "Level",
                        level,
                        listOf("STATE", "CIRCLE", "DIVISION", "RANGE", "ROUND", "BEAT"),
                        { level = it }
                    )
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code (e.g. NEW_BEAT)") })
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("English Name") })
                    OutlinedTextField(value = guName, onValueChange = { guName = it }, label = { Text("ગુજરાતી નામ") })
                    OutlinedTextField(value = parent, onValueChange = { parent = it }, label = { Text("Parent Code") })
                }
            },
            confirmButton = {
                ForestPrimaryButton(
                    text = "ઉમેરો",
                    onClick = {
                        if (code.isNotBlank() && name.isNotBlank()) {
                            onAddOrgNode(level, code, name, guName, parent)
                            showAddOrgDialog = false
                        }
                    }
                )
            },
            dismissButton = { TextButton(onClick = { showAddOrgDialog = false }) { Text("રદ કરો") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header action row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "સુપર એડમિન કંટ્રોલ સેન્ટર",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { showPinDialog = true }, modifier = Modifier.testTag("admin_pin_btn")) {
                Icon(Icons.Default.Key, contentDescription = null)
            }
            OutlinedButton(onClick = { showAuditDialog = true }, modifier = Modifier.testTag("admin_audit_btn")) {
                Icon(Icons.Default.History, contentDescription = "Audit Logs")
            }
        }

        // 4-KPI Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BilingualKpiCard("પેન્ડિંગ એડમિન", pendingAdmins.size.toString(), modifier = Modifier.weight(1f))
            BilingualKpiCard("ક્રોસ-એક્સેસ", pendingCrossArea.size.toString(), modifier = Modifier.weight(1f))
            BilingualKpiCard("સક્રિય એડમિન", activeAdmins.size.toString(), modifier = Modifier.weight(1f))
            BilingualKpiCard("રાજ્ય/રેન્જ", orgNodes.size.toString(), modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.height(8.dp))

        ScrollableTabRow(selectedTabIndex = selectedTab, containerColor = ForestDeep, contentColor = PureWhite) {
            listOf("પેન્ડિંગ એડમિન", "અન્ય એક્સેસ રિક્વેસ્ટ્સ", "સક્રિય એડમિન", "ઓર્ગેનાઈઝેશન ટ્રી").forEachIndexed { idx, label ->
                Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(label) })
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    if (pendingAdmins.isEmpty()) {
                        item { EmptyStateBanner(Icons.Default.Check, "કોઈ પેન્ડિંગ એડમિન નથી", "All admin applications are reviewed.") }
                    } else {
                        items(pendingAdmins, key = { it.id }) { u ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, RoyalGold),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(u.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text("${u.designation} • ${u.email}", style = MaterialTheme.typography.bodySmall)
                                    Text(u.orgPath(), style = MaterialTheme.typography.labelSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onApproveAdmin(u, true) },
                                            colors = ButtonDefaults.buttonColors(containerColor = StatusGreen)
                                        ) { Text("✓ મંજૂર કરો") }
                                        Button(
                                            onClick = { onApproveAdmin(u, false) },
                                            colors = ButtonDefaults.buttonColors(containerColor = SosRed)
                                        ) { Text("× નકારો") }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (pendingCrossArea.isEmpty() && allUsers.all { it.activeGrantedScopes().isEmpty() }) {
                        item { EmptyStateBanner(Icons.Default.Check, "કોઈ એક્સેસ રિક્વેસ્ટ નથી", "No pending cross-area requests.") }
                    } else {
                        items(pendingCrossArea, key = { it.id }) { req ->
                            Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, RoyalGold)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(req.requesterName, style = MaterialTheme.typography.titleMedium)
                                    Text(req.targetOrgPath, style = MaterialTheme.typography.bodySmall)
                                    Text("${req.accessType} • ${req.durationType} • ${req.reason}", style = MaterialTheme.typography.labelSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { onDecideCrossArea(req, true) }, colors = ButtonDefaults.buttonColors(containerColor = StatusGreen)) { Text("✓ મંજૂર") }
                                        Button(onClick = { onDecideCrossArea(req, false) }, colors = ButtonDefaults.buttonColors(containerColor = SosRed)) { Text("× નકારો") }
                                    }
                                }
                            }
                        }
                        allUsers.forEach { u ->
                            u.activeGrantedScopes().forEach { scope ->
                                item(key = "${u.id}_${scope.orgPath}") {
                                    Card(shape = RoundedCornerShape(12.dp)) {
                                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(u.displayName, style = MaterialTheme.typography.titleSmall)
                                                Text(scope.orgPath, style = MaterialTheme.typography.bodySmall)
                                            }
                                            TextButton(onClick = { onRevokeScope(u, scope.orgPath) }) {
                                                Icon(Icons.Default.Close, contentDescription = "Revoke", tint = SosRed)
                                                Text("× એક્સેસ દૂર કરો", color = SosRed)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val filters = listOf("ALL", "STATE_ADMIN", "CIRCLE_ADMIN", "DIVISION_ADMIN", "RANGE_ADMIN", "ROUND_ADMIN")
                            items(filters) { f ->
                                val label = when (f) {
                                    "STATE_ADMIN" -> "PCCF/State"
                                    "CIRCLE_ADMIN" -> "CF/CCF"
                                    "DIVISION_ADMIN" -> "DCF/ACF"
                                    "RANGE_ADMIN" -> "RFO"
                                    "ROUND_ADMIN" -> "Forester"
                                    else -> "All"
                                }
                                FilterChip(selected = activeFilter == f, onClick = { activeFilter = f }, label = { Text(label) })
                            }
                        }
                    }
                    val filtered = activeAdmins.filter { activeFilter == "ALL" || it.role == activeFilter }
                    items(filtered, key = { it.id }) { u ->
                        Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.5f))) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(u.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text("${u.roleEnum().labelEn} • ${u.rangeId}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (!u.isSuperAdmin()) {
                                    TextButton(onClick = { onUpdateRole(u.id, UserRole.BEAT_USER) }) {
                                        Text("Remove Admin", color = SosRed)
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    item {
                        ForestPrimaryButton(
                            text = "+ નવો વિસ્તાર ઉમેરો",
                            icon = Icons.Default.Add,
                            onClick = { showAddOrgDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "org_add_node_btn"
                        )
                    }
                    items(orgNodes, key = { it.id }) { node ->
                        Card(shape = RoundedCornerShape(12.dp)) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${node.name} (${node.gujaratiName})", style = MaterialTheme.typography.titleSmall)
                                    Text("${node.level} • Code: ${node.code} • Parent: ${node.parentCode}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
