package com.example.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.SpeciesAiRepository
import com.example.data.model.AuditLog
import com.example.data.model.CrossAreaRequest
import com.example.data.model.FieldRegisterEntry
import com.example.data.model.OperationalRecord
import com.example.data.model.OrgNode
import com.example.data.model.PatrolTrack
import com.example.data.model.SpeciesIdentificationResult
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.preferences.AppSettingsState
import com.example.data.preferences.UserPrefsStore
import com.example.data.remote.VanSetuRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SpeciesAiState {
    data object Idle : SpeciesAiState
    data object Loading : SpeciesAiState
    data class Success(val result: SpeciesIdentificationResult) : SpeciesAiState
    data class Error(val message: String) : SpeciesAiState
}

class VanSetuViewModel(
    private val repository: VanSetuRepository,
    private val prefsStore: UserPrefsStore,
    private val speciesAiRepository: SpeciesAiRepository
) : ViewModel() {

    val settings: StateFlow<AppSettingsState> = prefsStore.settingsFlow
        .catch { emit(AppSettingsState()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettingsState())

    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()

    private val _showProfileSetup = MutableStateFlow(false)
    val showProfileSetup: StateFlow<Boolean> = _showProfileSetup.asStateFlow()

    private val _syncMessage = MutableStateFlow(
        if (repository.isCloudAvailable) "Cloud Sync Ready" else "Offline Mode Ready"
    )
    val syncMessage: StateFlow<String> = _syncMessage.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Offline-first Room Streams
    val registers: StateFlow<List<FieldRegisterEntry>> = repository.localRegistersFlow
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tracks: StateFlow<List<PatrolTrack>> = repository.localTracksFlow
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val operationalRecords: StateFlow<List<OperationalRecord>> = repository.localAllOperationalFlow
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Super Admin & RBAC live streams
    private val _allUsers = MutableStateFlow<List<UserProfile>>(emptyList())
    val allUsers: StateFlow<List<UserProfile>> = _allUsers.asStateFlow()

    private val _crossAreaRequests = MutableStateFlow<List<CrossAreaRequest>>(emptyList())
    val crossAreaRequests: StateFlow<List<CrossAreaRequest>> = _crossAreaRequests.asStateFlow()

    private val _orgNodes = MutableStateFlow<List<OrgNode>>(emptyList())
    val orgNodes: StateFlow<List<OrgNode>> = _orgNodes.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditLog>>(emptyList())
    val auditLogs: StateFlow<List<AuditLog>> = _auditLogs.asStateFlow()

    private val _speciesAiState = MutableStateFlow<SpeciesAiState>(SpeciesAiState.Idle)
    val speciesAiState: StateFlow<SpeciesAiState> = _speciesAiState.asStateFlow()

    init {
        bootstrapSession()
    }

    private fun bootstrapSession() {
        viewModelScope.launch {
            try {
                prefsStore.clearStalePendingCache()
                if (!repository.isCloudAvailable) {
                    val offlineProfile = repository.offlineFallbackProfile()
                    _userProfile.value = offlineProfile
                    prefsStore.cacheProfile(offlineProfile, completed = true)
                    _syncMessage.value = "Offline Mode"
                    return@launch
                }
                val res = repository.fetchOrBootstrapUserProfile()
                res.onSuccess { (profile, needsSetup) ->
                    _userProfile.value = profile
                    prefsStore.cacheProfile(profile, completed = !needsSetup)
                    if (needsSetup) _showProfileSetup.value = true
                    _syncMessage.value = when {
                        profile.id == "offline_local" -> "Offline Mode"
                        profile.isSuperAdmin() -> "Super Admin Synced"
                        else -> "Synced • ${profile.beatId}"
                    }
                    if (repository.isCloudAvailable) {
                        startRealtimeSync(profile)
                    }
                }.onFailure { err ->
                    _userProfile.value = repository.offlineFallbackProfile()
                    _syncMessage.value = "Offline Mode"
                    _errorBanner.value = err.localizedMessage ?: "Failed to load profile."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _userProfile.value = repository.offlineFallbackProfile()
                _syncMessage.value = "Offline Mode"
                _errorBanner.value = t.localizedMessage ?: "Running in offline mode."
            }
        }
    }

    private fun startRealtimeSync(profile: UserProfile) {
        viewModelScope.launch {
            repository.observeRemoteRegisters()
                .catch { e -> handleStreamError("Registers", e) }
                .collect { _syncMessage.value = "Synced (${it.size} registers)" }
        }
        viewModelScope.launch {
            repository.observeRemoteTracks()
                .catch { e -> handleStreamError("Tracks", e) }
                .collect { }
        }
        viewModelScope.launch {
            repository.observeRemoteOperational()
                .catch { e -> handleStreamError("Operations", e) }
                .collect { }
        }
        viewModelScope.launch {
            repository.observeCrossAreaRequestsForSuperAdmin()
                .catch { e -> handleStreamError("Cross-Area", e) }
                .collect { _crossAreaRequests.value = it }
        }
        viewModelScope.launch {
            repository.observeOrgHierarchy()
                .catch { e -> handleStreamError("Org Tree", e) }
                .collect { _orgNodes.value = it }
        }
        if (profile.isSuperAdmin()) {
            viewModelScope.launch {
                repository.observeAllUsersForSuperAdmin()
                    .catch { e -> handleStreamError("Users", e) }
                    .collect { _allUsers.value = it }
            }
            viewModelScope.launch {
                repository.observeAuditLogs()
                    .catch { e -> handleStreamError("Audit Logs", e) }
                    .collect { _auditLogs.value = it }
            }
        }
    }

    private fun handleStreamError(label: String, error: Throwable) {
        val fse = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fse == null && error is CancellationException) throw error
        _syncMessage.value = "Offline ($label)"
    }

    fun clearError() {
        _errorBanner.value = null
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun openProfileSetup() {
        _showProfileSetup.value = true
    }

    fun dismissProfileSetup() {
        _showProfileSetup.value = false
    }

    fun toggleNightPatrolDarkMode(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setNightPatrolDarkMode(enabled) }
    }

    fun updateGpsSettings(intervalSec: Int, accuracyMode: String, autoSwitch: Boolean) {
        viewModelScope.launch {
            prefsStore.updateGpsSettings(intervalSec, accuracyMode, autoSwitch)
            _toastMessage.value = "GPS Settings Saved (${intervalSec}s • $accuracyMode)"
        }
    }

    fun saveProfile(
        displayName: String,
        mobile: String,
        designation: String,
        stateId: String,
        circleId: String,
        divisionId: String,
        rangeId: String,
        roundId: String,
        beatId: String
    ) {
        viewModelScope.launch {
            repository.saveUserProfile(
                displayName = displayName,
                mobile = mobile,
                designation = designation,
                stateId = stateId,
                circleId = circleId,
                divisionId = divisionId,
                rangeId = rangeId,
                roundId = roundId,
                beatId = beatId
            ).onSuccess { saved ->
                _userProfile.value = saved
                prefsStore.cacheProfile(saved, completed = true)
                _showProfileSetup.value = false
                _toastMessage.value = if (saved.adminStatus == "pending") {
                    "એડમિન અરજી સુપર એડમિનને મોકલી દેવાઈ છે."
                } else {
                    "પ્રોફાઈલ સફળતાપૂર્વક સેવ થઈ ગઈ!"
                }
            }.onFailure { err ->
                _errorBanner.value = err.localizedMessage ?: "Failed to save profile."
            }
        }
    }

    fun saveRegister(entry: FieldRegisterEntry) {
        viewModelScope.launch {
            val profile = _userProfile.value
            val enriched = entry.copy(
                officerName = entry.officerName.ifBlank { profile?.displayName ?: "Officer" },
                beat = entry.beat.ifBlank { profile?.beatId ?: "KHODIYAR_BEAT" },
                round = entry.round.ifBlank { profile?.roundId ?: "KHODIYAR_ROUND" },
                range = entry.range.ifBlank { profile?.rangeId ?: "DUNGAR_SOUTH" },
                division = entry.division.ifBlank { profile?.divisionId ?: "JND_DIV" },
                circle = entry.circle.ifBlank { profile?.circleId ?: "JND_CIRCLE" },
                state = entry.state.ifBlank { profile?.stateId ?: "Gujarat" }
            )
            repository.saveRegisterEntry(enriched)
                .onSuccess { _toastMessage.value = "નોંધ સફળતાપૂર્વક સેવ થઈ!" }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Saved offline; cloud sync pending." }
        }
    }

    fun deleteRegister(id: String) {
        viewModelScope.launch {
            repository.deleteRegisterEntry(id)
                .onSuccess { _toastMessage.value = "નોંધ દૂર કરી દેવામાં આવી." }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    fun saveTrack(track: PatrolTrack) {
        viewModelScope.launch {
            val profile = _userProfile.value
            repository.savePatrolTrack(
                track.copy(
                    officerName = track.officerName.ifBlank { profile?.displayName ?: "Officer" },
                    beat = track.beat.ifBlank { profile?.beatId ?: "KHODIYAR_BEAT" }
                )
            ).onSuccess { _toastMessage.value = "GPS પેટ્રોલ ટ્રેક સેવ થયો!" }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Track saved offline." }
        }
    }

    fun saveOperationalRecord(record: OperationalRecord) {
        viewModelScope.launch {
            val profile = _userProfile.value
            repository.saveOperationalRecord(
                record.copy(beat = record.beat.ifBlank { profile?.beatId ?: "KHODIYAR_BEAT" })
            ).onSuccess { _toastMessage.value = "રેકોર્ડ સેવ થયો!" }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Record saved offline." }
        }
    }

    fun deleteOperationalRecord(id: String) {
        viewModelScope.launch {
            repository.deleteOperationalRecord(id)
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    fun submitCrossAreaRequest(
        targetOrgPath: String,
        accessType: String,
        durationType: String,
        expiresAtMillis: Long,
        reason: String
    ) {
        viewModelScope.launch {
            val name = _userProfile.value?.displayName ?: "Forest Officer"
            repository.submitCrossAreaRequest(name, targetOrgPath, accessType, durationType, expiresAtMillis, reason)
                .onSuccess { _toastMessage.value = "એક્સેસ રિક્વેસ્ટ સુપર એડમિનને મોકલી." }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Request failed." }
        }
    }

    fun approveOrRejectAdmin(targetUser: UserProfile, approve: Boolean) {
        viewModelScope.launch {
            repository.approveOrRejectAdmin(targetUser, approve)
                .onSuccess { _toastMessage.value = if (approve) "મંજૂર કર્યું!" else "નકાર્યું!" }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Action failed." }
        }
    }

    fun updateUserRole(targetUid: String, newRole: UserRole) {
        viewModelScope.launch {
            repository.updateUserRole(targetUid, newRole)
                .onSuccess { _toastMessage.value = "Role updated to ${newRole.name}" }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Role update failed." }
        }
    }

    fun decideCrossAreaRequest(req: CrossAreaRequest, approve: Boolean) {
        viewModelScope.launch {
            repository.decideCrossAreaRequest(req, approve)
                .onSuccess { _toastMessage.value = if (approve) "ક્રોસ-એક્સેસ મંજૂર!" else "રિક્વેસ્ટ નકારી." }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Action failed." }
        }
    }

    fun revokeScope(user: UserProfile, orgPath: String) {
        viewModelScope.launch {
            repository.revokeCrossAreaScope(user, orgPath)
                .onSuccess { _toastMessage.value = "એક્સેસ દૂર કરવામાં આવી." }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Revoke failed." }
        }
    }

    fun addOrgNode(level: String, code: String, name: String, gujaratiName: String, parentCode: String) {
        viewModelScope.launch {
            repository.addOrgNode(level, code, name, gujaratiName, parentCode)
                .onSuccess { _toastMessage.value = "નવો વિસ્તાર ઉમેરાયો!" }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Failed to add area." }
        }
    }

    fun updateRolePin(roleKey: String, pin: String) {
        viewModelScope.launch {
            repository.updateRolePin(roleKey, pin)
                .onSuccess { _toastMessage.value = "PIN hash updated ($roleKey)" }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "PIN update failed." }
        }
    }

    fun identifySpecies(queryText: String, bitmap: Bitmap?) {
        viewModelScope.launch {
            _speciesAiState.value = SpeciesAiState.Loading
            speciesAiRepository.identifySpecies(queryText, bitmap)
                .onSuccess { _speciesAiState.value = SpeciesAiState.Success(it) }
                .onFailure { _speciesAiState.value = SpeciesAiState.Error(it.localizedMessage ?: "AI identification failed.") }
        }
    }

    fun resetSpeciesAiState() {
        _speciesAiState.value = SpeciesAiState.Idle
    }
}
