package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.remote.googleSignInSetupMessage
import com.example.data.remote.isGoogleSignInConfigured
import com.example.data.remote.onGoogleSignInClicked
import com.example.data.remote.safeCredentialManager
import com.example.ui.theme.BrassLight
import com.example.ui.theme.CreamCanvas
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.HeaderEnglishSansFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SosRed
import com.example.ui.theme.WarningAmber

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onContinueOffline: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { safeCredentialManager(context) }
    val googleConfigured = remember(context) { isGoogleSignInConfigured(context) }
    val setupNotice = remember(context, googleConfigured) {
        if (googleConfigured) null else googleSignInSetupMessage(context)
    }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize().background(ForestDeep)) {
        val heroPreview = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_hero_gir_forest)
        } else null
        AsyncImage(
            model = R.drawable.img_hero_gir_forest,
            contentDescription = "Gir Forest Sunrise",
            placeholder = heroPreview,
            error = heroPreview,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ForestDeep.copy(alpha = 0.65f),
                            ForestDeep.copy(alpha = 0.88f),
                            ForestDeep.copy(alpha = 0.96f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CreamCanvas.copy(alpha = 0.96f)),
                border = BorderStroke(2.dp, RoyalGold),
                elevation = CardDefaults.cardElevation(defaultElevation = 14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val emblemPreview = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.ic_van_setu_emblem)
                    } else null
                    AsyncImage(
                        model = R.drawable.ic_van_setu_emblem,
                        contentDescription = "Van Setu Emblem",
                        placeholder = emblemPreview,
                        error = emblemPreview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, RoyalGold, CircleShape)
                    )

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Van Setu",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = HeaderEnglishSansFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        ),
                        color = ForestDeep
                    )
                    Text(
                        text = "વન સેતુ • ગુજરાત વન વિભાગ",
                        style = MaterialTheme.typography.titleMedium,
                        color = ForestDeep.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Field Operations, GIS, Wildlife Monitoring & Enterprise RBAC Platform",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestDeep.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )

                    if (setupNotice != null) {
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            color = WarningAmber.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = setupNotice,
                                color = ForestDeep,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .testTag("auth_setup_notice"),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = {
                            if (!googleConfigured) {
                                errorMessage = googleSignInSetupMessage(context)
                                return@Button
                            }
                            isLoading = true
                            errorMessage = null
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestDeep,
                            contentColor = PureWhite
                        ),
                        border = BorderStroke(1.5.dp, RoyalGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = BrassLight,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = BrassLight,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.size(10.dp))
                            Text(
                                text = "Google સાથે લોગિન કરો",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    if (!googleConfigured || errorMessage != null) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onContinueOffline,
                            shape = RoundedCornerShape(28.dp),
                            border = BorderStroke(1.5.dp, ForestDeep),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("continue_offline_button")
                        ) {
                            Text(
                                text = "ઓફલાઈન મોડમાં આગળ વધો (Offline Mode)",
                                style = MaterialTheme.typography.labelMedium,
                                color = ForestDeep
                            )
                        }
                    }

                    if (errorMessage != null) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            color = SosRed.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SosRed.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = SosRed,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Official Forest Department Portal • Secured with Google Auth",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF4A5D52),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
