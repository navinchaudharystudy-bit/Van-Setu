package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.VanSetuConstants
import com.example.ui.components.ForestDarkDropdownField
import com.example.ui.components.ForestPrimaryButton
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalGold
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrossAreaRequestDialog(
    onSubmit: (
        targetOrgPath: String,
        accessType: String,
        durationType: String,
        expiresAtMillis: Long,
        reason: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var state by remember { mutableStateOf("Gujarat") }
    var circle by remember { mutableStateOf(VanSetuConstants.DEFAULT_CIRCLE_ID) }
    var division by remember { mutableStateOf(VanSetuConstants.DEFAULT_DIVISION_ID) }
    var range by remember { mutableStateOf("SASAN_RANGE") }
    var round by remember { mutableStateOf("DEVALIA_ROUND") }
    var beat by remember { mutableStateOf("JAMVALA_BEAT") }
    var accessTypeLabel by remember { mutableStateOf("ફક્ત જુઓ (View Only)") }
    var durationLabel by remember { mutableStateOf("અમુક તારીખ સુધી (Temporary)") }
    var expiresAtMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 7L * 86_400_000L) }
    var reason by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = expiresAtMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { expiresAtMillis = it }
                    showDatePicker = false
                }) { Text("પસંદ કરો") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("રદ કરો") }
            }
        ) { DatePicker(state = pickerState) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
                .widthIn(max = 400.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(2.dp, RoyalGold)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "અન્ય વિસ્તારની એક્સેસ માંગો",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ForestDeep
                )
                ForestDarkDropdownField("રાજ્ય", state, VanSetuConstants.DEFAULT_STATES, { state = it }, allowCustomAdd = true)
                ForestDarkDropdownField("સર્કલ", circle, VanSetuConstants.DEFAULT_CIRCLES, { circle = it }, allowCustomAdd = true)
                ForestDarkDropdownField("ડિવિઝન", division, VanSetuConstants.DEFAULT_DIVISIONS, { division = it }, allowCustomAdd = true)
                ForestDarkDropdownField("રેંજ", range, VanSetuConstants.DEFAULT_RANGES, { range = it }, allowCustomAdd = true)
                ForestDarkDropdownField("રાઉન્ડ", round, VanSetuConstants.DEFAULT_ROUNDS, { round = it }, allowCustomAdd = true)
                ForestDarkDropdownField("બીટ", beat, VanSetuConstants.DEFAULT_BEATS, { beat = it }, allowCustomAdd = true)

                ForestDarkDropdownField(
                    label = "એક્સેસ પ્રકાર",
                    value = accessTypeLabel,
                    options = listOf("ફક્ત જુઓ (View Only)", "મેનેજ/એડિટ (Full Access)"),
                    onValueSelected = { accessTypeLabel = it }
                )
                ForestDarkDropdownField(
                    label = "સમયગાળો",
                    value = durationLabel,
                    options = listOf("કાયમી (Permanent)", "અમુક તારીખ સુધી (Temporary)"),
                    onValueSelected = { durationLabel = it }
                )

                if (durationLabel.contains("Temporary")) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth().testTag("cross_area_date_btn")
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null)
                        Text("  અંતિમ તારીખ: ${dateFmt.format(Date(expiresAtMillis))}")
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("કારણ (Reason)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("રદ કરો", color = ForestDeep)
                    }
                    ForestPrimaryButton(
                        text = "મોકલો",
                        onClick = {
                            val accessCode = if (accessTypeLabel.contains("Full")) "FULL_ACCESS" else "VIEW_ONLY"
                            val durCode = if (durationLabel.contains("Permanent")) "PERMANENT" else "TEMPORARY"
                            val targetPath = "$state → $circle → $division → $range → $round → $beat"
                            onSubmit(targetPath, accessCode, durCode, if (durCode == "TEMPORARY") expiresAtMillis else 0L, reason)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1.3f),
                        testTag = "cross_area_submit_btn"
                    )
                }
            }
        }
    }
}
