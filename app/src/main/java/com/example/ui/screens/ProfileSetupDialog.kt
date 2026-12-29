package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.OrgNode
import com.example.data.model.UserProfile
import com.example.data.model.VanSetuConstants
import com.example.ui.components.ForestDarkDropdownField
import com.example.ui.components.ForestPrimaryButton
import com.example.ui.theme.BrassLight
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.tabularNumericStyle

@Composable
fun ProfileSetupDialog(
    initialProfile: UserProfile?,
    orgNodes: List<OrgNode>,
    onSave: (
        displayName: String,
        mobile: String,
        designation: String,
        stateId: String,
        circleId: String,
        divisionId: String,
        rangeId: String,
        roundId: String,
        beatId: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var displayName by remember { mutableStateOf(initialProfile?.displayName.orEmpty()) }
    var mobile by remember { mutableStateOf(initialProfile?.mobile.orEmpty()) }
    var designation by remember {
        mutableStateOf(initialProfile?.designation?.ifBlank { VanSetuConstants.DESIGNATIONS.first() } ?: VanSetuConstants.DESIGNATIONS.first())
    }
    var stateId by remember { mutableStateOf(initialProfile?.stateId?.ifBlank { "Gujarat" } ?: "Gujarat") }
    var circleId by remember { mutableStateOf(initialProfile?.circleId?.ifBlank { VanSetuConstants.DEFAULT_CIRCLE_ID } ?: VanSetuConstants.DEFAULT_CIRCLE_ID) }
    var divisionId by remember { mutableStateOf(initialProfile?.divisionId?.ifBlank { VanSetuConstants.DEFAULT_DIVISION_ID } ?: VanSetuConstants.DEFAULT_DIVISION_ID) }
    var rangeId by remember { mutableStateOf(initialProfile?.rangeId?.ifBlank { VanSetuConstants.DEFAULT_RANGE_ID } ?: VanSetuConstants.DEFAULT_RANGE_ID) }
    var roundId by remember { mutableStateOf(initialProfile?.roundId?.ifBlank { VanSetuConstants.DEFAULT_ROUND_ID } ?: VanSetuConstants.DEFAULT_ROUND_ID) }
    var beatId by remember { mutableStateOf(initialProfile?.beatId?.ifBlank { VanSetuConstants.DEFAULT_BEAT_ID } ?: VanSetuConstants.DEFAULT_BEAT_ID) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val states = remember(orgNodes) {
        (VanSetuConstants.DEFAULT_STATES + orgNodes.filter { it.level == "STATE" }.map { it.name }).distinct()
    }
    val circles = remember(orgNodes) {
        (VanSetuConstants.DEFAULT_CIRCLES + orgNodes.filter { it.level == "CIRCLE" }.map { it.code }).distinct()
    }
    val divisions = remember(orgNodes) {
        (VanSetuConstants.DEFAULT_DIVISIONS + orgNodes.filter { it.level == "DIVISION" }.map { it.code }).distinct()
    }
    val ranges = remember(orgNodes) {
        (VanSetuConstants.DEFAULT_RANGES + orgNodes.filter { it.level == "RANGE" }.map { it.code }).distinct()
    }
    val rounds = remember(orgNodes) {
        (VanSetuConstants.DEFAULT_ROUNDS + orgNodes.filter { it.level == "ROUND" }.map { it.code }).distinct()
    }
    val beats = remember(orgNodes) {
        (VanSetuConstants.DEFAULT_BEATS + orgNodes.filter { it.level == "BEAT" }.map { it.code }).distinct()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp)
                .widthIn(max = 380.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(2.dp, RoyalGold),
            elevation = CardDefaults.cardElevation(defaultElevation = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(ForestDeep)
                        .border(2.dp, RoyalGold, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Profile Setup Icon",
                        tint = BrassLight,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(
                    text = "કર્મચારી પ્રોફાઈલ સેટ કરો",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ForestDeep,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "એપનો ઉપયોગ કરવા અને અહેવાલ માટે તમારી પ્રોફાઈલ સેટ કરો.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestDeep.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ForestDeep,
                    unfocusedBorderColor = ForestDeep.copy(alpha = 0.25f),
                    focusedTextColor = ForestDeep,
                    unfocusedTextColor = ForestDeep
                )

                // 1. કર્મચારીનું નામ
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("કર્મચારીનું નામ") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                )

                // 2. મોબાઈલ નંબર (10 digits, Inter tnum)
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { input ->
                        if (input.length <= 10 && input.all { it.isDigit() }) mobile = input
                    },
                    label = { Text("મોબાઈલ નંબર (10 અંક)") },
                    singleLine = true,
                    textStyle = tabularNumericStyle(MaterialTheme.typography.bodyLarge),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("profile_mobile_input")
                )

                // 3. હોદ્દો
                ForestDarkDropdownField(
                    label = "હોદ્દો",
                    value = designation,
                    options = VanSetuConstants.DESIGNATIONS,
                    onValueSelected = { designation = it },
                    allowCustomAdd = true,
                    testTag = "profile_designation_dropdown"
                )
                // 4. રાજ્ય
                ForestDarkDropdownField(
                    label = "રાજ્ય",
                    value = stateId,
                    options = states,
                    onValueSelected = { stateId = it },
                    allowCustomAdd = true,
                    testTag = "profile_state_dropdown"
                )
                // 5. સર્કલ
                ForestDarkDropdownField(
                    label = "સર્કલ",
                    value = circleId,
                    options = circles,
                    onValueSelected = { circleId = it },
                    allowCustomAdd = true,
                    testTag = "profile_circle_dropdown"
                )
                // 6. ડિવિઝન
                ForestDarkDropdownField(
                    label = "ડિવિઝન",
                    value = divisionId,
                    options = divisions,
                    onValueSelected = { divisionId = it },
                    allowCustomAdd = true,
                    testTag = "profile_division_dropdown"
                )
                // 7. રેંજ
                ForestDarkDropdownField(
                    label = "રેંજ",
                    value = rangeId,
                    options = ranges,
                    onValueSelected = { rangeId = it },
                    allowCustomAdd = true,
                    testTag = "profile_range_dropdown"
                )
                // 8. રાઉન્ડ
                ForestDarkDropdownField(
                    label = "રાઉન્ડ",
                    value = roundId,
                    options = rounds,
                    onValueSelected = { roundId = it },
                    allowCustomAdd = true,
                    testTag = "profile_round_dropdown"
                )
                // 9. બીટ
                ForestDarkDropdownField(
                    label = "બીટ",
                    value = beatId,
                    options = beats,
                    onValueSelected = { beatId = it },
                    allowCustomAdd = true,
                    testTag = "profile_beat_dropdown"
                )

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).testTag("profile_cancel_button")
                    ) {
                        Text("રદ કરો", color = ForestDeep)
                    }
                    ForestPrimaryButton(
                        text = "સેવ કરો",
                        onClick = {
                            if (displayName.isBlank()) {
                                validationError = "કૃપા કરીને કર્મચારીનું નામ લખો."
                            } else if (mobile.isNotEmpty() && mobile.length != 10) {
                                validationError = "મોબાઈલ નંબર 10 અંકનો હોવો જોઈએ."
                            } else {
                                validationError = null
                                onSave(displayName, mobile, designation, stateId, circleId, divisionId, rangeId, roundId, beatId)
                            }
                        },
                        modifier = Modifier.weight(1.4f),
                        testTag = "profile_save_button"
                    )
                }
            }
        }
    }
}
