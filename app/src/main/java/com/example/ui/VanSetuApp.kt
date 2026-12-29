package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.CrashStateHolder
import com.example.data.ai.SpeciesAiRepository
import com.example.data.local.VanSetuDatabase
import com.example.data.model.OperationalModule
import com.example.data.model.OperationalRecord
import com.example.data.preferences.UserPrefsStore
import com.example.data.remote.VanSetuRepository
import com.example.data.remote.attemptAutoSignIn
import com.example.data.remote.isGoogleSignInConfigured
import com.example.data.remote.safeCredentialManager
import com.example.data.remote.safeCurrentUser
import com.example.data.remote.safeFirebaseAuth
import com.example.data.remote.signOutUser
import com.example.ui.components.OfficialForestTopHeader
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CompassScreen
import com.example.ui.screens.CrossAreaRequestDialog
import com.example.ui.screens.DigitalFootprintScreen
import com.example.ui.screens.DigitalMapScreen
import com.example.ui.screens.FieldRegistersScreen
import com.example.ui.screens.GenericOperationModuleScreen
import com.example.ui.screens.GpsPatrolScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LionIdScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.PbrBiodiversityScreen
import com.example.ui.screens.PendingVerificationScreen
import com.example.ui.screens.ProfileSetupDialog
import com.example.ui.screens.SuperAdminControlScreen
import com.example.ui.screens.WaterPointsScreen
import com.example.ui.theme.BrassLight
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.VanSetuTheme
import com.example.viewmodel.VanSetuViewModel
import com.google.firebase.auth.FirebaseAuth

private data class NavDestination(val route: String, val label: String, val icon: ImageVector)

@Composable
fun VanSetuApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { safeCredentialManager(context) }
    val prefsStore = remember(context) { UserPrefsStore(context.applicationContext) }
    val settings by prefsStore.settingsFlow.collectAsStateWithLifecycle(
        initialValue = com.example.data.preferences.AppSettingsState()
    )
    val firebaseAuth = remember(context) { safeFirebaseAuth(context) }
    val googleConfigured = remember(context) { isGoogleSignInConfigured(context) }

    var currentUser by remember { mutableStateOf(safeCurrentUser(context)) }
    var continueOffline by remember { mutableStateOf(false) }

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                try {
                    currentUser = auth.currentUser
                } catch (_: Throwable) {
                    currentUser = null
                }
            }
            try {
                firebaseAuth.addAuthStateListener(listener)
            } catch (_: Throwable) {
                // Ignore listener registration errors if Auth is unavailable.
            }
            onDispose {
                try {
                    firebaseAuth.removeAuthStateListener(listener)
                } catch (_: Throwable) {
                    // Ignore cleanup errors.
                }
            }
        }
    }

    LaunchedEffect(googleConfigured) {
        if (currentUser == null && googleConfigured) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = safeCurrentUser(context) },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    VanSetuTheme(darkTheme = settings.nightPatrolDarkMode) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val user = currentUser
            if (user == null && !continueOffline) {
                AuthScreen(
                    onAuthSuccess = {
                        currentUser = safeCurrentUser(context)
                    },
                    onContinueOffline = {
                        continueOffline = true
                    }
                )
            } else {
                val sessionKey = user?.uid ?: "offline_local"
                key(sessionKey) {
                    AuthenticatedVanSetuShell(
                        uid = sessionKey,
                        prefsStore = prefsStore,
                        onSignOut = {
                            if (user != null) {
                                signOutUser(credentialManager, scope) {
                                    currentUser = null
                                    continueOffline = false
                                }
                            } else {
                                continueOffline = false
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedVanSetuShell(
    uid: String,
    prefsStore: UserPrefsStore,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember(uid) {
        try {
            val db = VanSetuDatabase.getInstance(context.applicationContext)
            VanSetuRepository(context.applicationContext, db.vanSetuDao())
        } catch (t: Throwable) {
            CrashStateHolder.report(t, title = "Database / Repository Startup Error")
            null
        }
    }
    if (repo == null) return

    val vm: VanSetuViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                VanSetuViewModel(repo, prefsStore, SpeciesAiRepository())
            }
        }
    )

    val profile by vm.userProfile.collectAsStateWithLifecycle()
    val showProfileSetup by vm.showProfileSetup.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val syncMessage by vm.syncMessage.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val errorBanner by vm.errorBanner.collectAsStateWithLifecycle()
    val registers by vm.registers.collectAsStateWithLifecycle()
    val tracks by vm.tracks.collectAsStateWithLifecycle()
    val operationalRecords by vm.operationalRecords.collectAsStateWithLifecycle()
    val allUsers by vm.allUsers.collectAsStateWithLifecycle()
    val crossAreaRequests by vm.crossAreaRequests.collectAsStateWithLifecycle()
    val orgNodes by vm.orgNodes.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val speciesAiState by vm.speciesAiState.collectAsStateWithLifecycle()

    var currentRoute by remember { mutableStateOf("home") }
    var showCrossAreaDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage, errorBanner) {
        val msg = toastMessage ?: errorBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
            vm.clearError()
        }
    }

    if (showProfileSetup) {
        ProfileSetupDialog(
            initialProfile = profile,
            orgNodes = orgNodes,
            onSave = { name, mobile, desig, state, circle, div, range, round, beat ->
                vm.saveProfile(name, mobile, desig, state, circle, div, range, round, beat)
            },
            onDismiss = { vm.dismissProfileSetup() }
        )
    }

    if (showCrossAreaDialog) {
        CrossAreaRequestDialog(
            onSubmit = { targetPath, accessType, durationType, expires, reason ->
                vm.submitCrossAreaRequest(targetPath, accessType, durationType, expires, reason)
            },
            onDismiss = { showCrossAreaDialog = false }
        )
    }

    // Strict PendingVerificationScreen guard: ONLY when adminStatus is pending or rejected (never for SUPER_ADMIN or missing status!)
    val activeProfile = profile
    if (activeProfile != null && activeProfile.shouldShowPendingScreen()) {
        PendingVerificationScreen(
            profile = activeProfile,
            onEditProfile = { vm.openProfileSetup() },
            onSignOut = onSignOut
        )
        return
    }

    val navItems = listOf(
        NavDestination("home", "હોમ", Icons.Default.Home),
        NavDestination("registers", "રજિસ્ટર", Icons.Default.MenuBook),
        NavDestination("gps_patrol", "GPS", Icons.Default.DirectionsWalk),
        NavDestination("digital_map", "મેપ", Icons.Default.Map),
        NavDestination("more", "વધુ", Icons.Default.MoreHoriz)
    )
    val isTopTab = navItems.any { it.route == currentRoute }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                OfficialForestTopHeader(
                    syncText = syncMessage.take(18),
                    showBack = !isTopTab,
                    onBackClick = { currentRoute = "home" },
                    onSosClick = { currentRoute = "sos" }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ForestDeep,
                        contentColor = PureWhite,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        navItems.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentRoute = dest.route },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ForestDeep,
                                    selectedTextColor = BrassLight,
                                    indicatorColor = RoyalGold,
                                    unselectedIconColor = PureWhite.copy(alpha = 0.78f),
                                    unselectedTextColor = PureWhite.copy(alpha = 0.78f)
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = ForestDeep, contentColor = PureWhite) {
                        navItems.forEach { dest ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = { currentRoute = dest.route },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentRoute) {
                        "home" -> HomeDashboardScreen(
                            profile = profile,
                            registers = registers,
                            tracks = tracks,
                            operationalRecords = operationalRecords,
                            onNavigate = { currentRoute = it },
                            onEditProfile = { vm.openProfileSetup() }
                        )
                        "registers" -> FieldRegistersScreen(
                            registers = registers,
                            customDefs = operationalRecords.filter { it.module == OperationalModule.CUSTOM_REGISTER.name },
                            onSaveRegister = { vm.saveRegister(it) },
                            onDeleteRegister = { vm.deleteRegister(it) },
                            onSaveCustomDef = { name, fields ->
                                vm.saveOperationalRecord(
                                    OperationalRecord(
                                        module = OperationalModule.CUSTOM_REGISTER.name,
                                        title = name,
                                        subtitle = fields,
                                        status = "ACTIVE"
                                    )
                                )
                            },
                            onBack = { currentRoute = "home" }
                        )
                        "gps_patrol" -> GpsPatrolScreen(
                            profile = profile,
                            tracks = tracks,
                            settings = settings,
                            onSaveTrack = { vm.saveTrack(it) },
                            onUpdateGpsSettings = { i, a, s -> vm.updateGpsSettings(i, a, s) },
                            onBack = { currentRoute = "home" }
                        )
                        "digital_map" -> DigitalMapScreen(onBack = { currentRoute = "home" })
                        "compass" -> CompassScreen(onBack = { currentRoute = "home" })
                        "footprint" -> DigitalFootprintScreen(
                            registers = registers,
                            tracks = tracks,
                            operationalRecords = operationalRecords,
                            onOpenDiary = { currentRoute = "diary" },
                            onBack = { currentRoute = "home" }
                        )
                        "diary" -> GenericOperationModuleScreen(
                            module = OperationalModule.DAILY_DIARY,
                            profile = profile,
                            records = operationalRecords,
                            onSaveRecord = { vm.saveOperationalRecord(it) },
                            onDeleteRecord = { vm.deleteOperationalRecord(it) },
                            onBack = { currentRoute = "home" }
                        )
                        "attendance" -> GenericOperationModuleScreen(
                            module = OperationalModule.ATTENDANCE,
                            profile = profile,
                            records = operationalRecords,
                            onSaveRecord = { vm.saveOperationalRecord(it) },
                            onDeleteRecord = { vm.deleteOperationalRecord(it) },
                            onBack = { currentRoute = "home" }
                        )
                        "pbr" -> PbrBiodiversityScreen(
                            records = operationalRecords,
                            aiState = speciesAiState,
                            onIdentifySpecies = { q, bmp -> vm.identifySpecies(q, bmp) },
                            onResetAi = { vm.resetSpeciesAiState() },
                            onSaveRecord = { vm.saveOperationalRecord(it) },
                            onBack = { currentRoute = "home" }
                        )
                        "lion_id" -> LionIdScreen(
                            records = operationalRecords,
                            onSaveRecord = { vm.saveOperationalRecord(it) },
                            onBack = { currentRoute = "home" }
                        )
                        "water_points" -> WaterPointsScreen(
                            records = operationalRecords,
                            onSaveRecord = { vm.saveOperationalRecord(it) },
                            onBack = { currentRoute = "home" }
                        )
                        "naka" -> GenericOperationModuleScreen(
                            module = OperationalModule.NAKA,
                            profile = profile,
                            records = operationalRecords,
                            onSaveRecord = { vm.saveOperationalRecord(it) },
                            onDeleteRecord = { vm.deleteOperationalRecord(it) },
                            onBack = { currentRoute = "home" }
                        )
                        "por" -> GenericOperationModuleScreen(
                            module = OperationalModule.POR,
                            profile = profile,
                            records = operationalRecords,
                            onSaveRecord = { vm.saveOperationalRecord(it) },
                            onDeleteRecord = { vm.deleteOperationalRecord(it) },
                            onBack = { currentRoute = "home" }
                        )
                        "sos" -> GenericOperationModuleScreen(
                            module = OperationalModule.SOS,
                            profile = profile,
                            records = operationalRecords,
                            onSaveRecord = { vm.saveOperationalRecord(it) },
                            onDeleteRecord = { vm.deleteOperationalRecord(it) },
                            onBack = { currentRoute = "home" }
                        )
                        "super_admin" -> SuperAdminControlScreen(
                            allUsers = allUsers,
                            crossAreaRequests = crossAreaRequests,
                            orgNodes = orgNodes,
                            auditLogs = auditLogs,
                            onApproveAdmin = { u, app -> vm.approveOrRejectAdmin(u, app) },
                            onUpdateRole = { uidTarget, role -> vm.updateUserRole(uidTarget, role) },
                            onDecideCrossArea = { req, app -> vm.decideCrossAreaRequest(req, app) },
                            onRevokeScope = { u, path -> vm.revokeScope(u, path) },
                            onAddOrgNode = { lvl, c, n, gu, p -> vm.addOrgNode(lvl, c, n, gu, p) },
                            onUpdateRolePin = { k, pin -> vm.updateRolePin(k, pin) },
                            onBack = { currentRoute = "more" }
                        )
                        "more" -> MoreHubScreen(
                            profile = profile,
                            nightPatrolDark = settings.nightPatrolDarkMode,
                            onToggleNightPatrol = { vm.toggleNightPatrolDarkMode(it) },
                            onEditProfile = { vm.openProfileSetup() },
                            onRequestCrossArea = { showCrossAreaDialog = true },
                            onOpenSuperAdmin = { currentRoute = "super_admin" },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }
}
