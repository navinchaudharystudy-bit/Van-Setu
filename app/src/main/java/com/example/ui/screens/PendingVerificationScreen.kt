package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.data.model.VanSetuConstants
import com.example.ui.components.ForestPrimaryButton
import com.example.ui.theme.BrassLight
import com.example.ui.theme.CreamCanvas
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SosRed
import com.example.ui.theme.WarningAmber

@Composable
fun PendingVerificationScreen(
    profile: UserProfile,
    onEditProfile: () -> Unit,
    onSignOut: () -> Unit
) {
    val isRejected = profile.adminStatus.equals("rejected", ignoreCase = true)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamCanvas)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().widthIn(max = 400.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(2.dp, if (isRejected) SosRed else RoyalGold),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(if (isRejected) SosRed.copy(alpha = 0.14f) else ForestDeep),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.HourglassTop,
                        contentDescription = null,
                        tint = if (isRejected) SosRed else BrassLight,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Text(
                    text = if (isRejected) "અરજી નકારવામાં આવી છે" else "વેરિફિકેશન પ્રક્રિયા ચાલુ છે",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (isRejected) SosRed else ForestDeep,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isRejected) {
                        "તમારી એડમિન અરજી નકારાઈ છે. તમે બીટ ગાર્ડ તરીકે પ્રોફાઈલ અપડેટ કરી શકો છો."
                    } else {
                        "તમારી ${profile.designation} અરજી સુપર એડમિન (${VanSetuConstants.OWNER_NAME}) ની મંજૂરી માટે મોકલવામાં આવી છે."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Surface(
                    color = WarningAmber.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = profile.orgPath(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ForestDeep,
                        modifier = Modifier.padding(10.dp),
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(4.dp))
                ForestPrimaryButton(
                    text = "પ્રોફાઈલ સુધારો",
                    icon = Icons.Default.Person,
                    onClick = onEditProfile,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "pending_edit_profile_btn"
                )
                TextButton(onClick = onSignOut) {
                    Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("લોગઆઉટ કરો", color = SosRed)
                }
            }
        }
    }
}
