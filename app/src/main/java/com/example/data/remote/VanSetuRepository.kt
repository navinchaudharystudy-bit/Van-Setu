package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.CryptoUtils
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.local.FieldRegisterEntity
import com.example.data.local.OperationalRecordEntity
import com.example.data.local.PatrolTrackEntity
import com.example.data.local.VanSetuDao
import com.example.data.model.AuditLog
import com.example.data.model.CrossAreaRequest
import com.example.data.model.FieldRegisterEntry
import com.example.data.model.GrantedScope
import com.example.data.model.OperationalRecord
import com.example.data.model.OrgNode
import com.example.data.model.PatrolTrack
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.VanSetuConstants
import com.example.data.model.encodeGrantedScopes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

private const val REPO_TAG = "VanSetuRepository"

private fun safeGetFirestore(context: Context): FirebaseFirestore? = try {
    if (!safeEnsureFirebaseInitialized(context)) {
        Log.w(REPO_TAG, "FirebaseApp unavailable; Firestore disabled (offline mode).")
        null
    } else {
        val dbId = try {
            context.applicationContext.getString(R.string.firestore_database_id).trim()
        } catch (t: Throwable) {
            Log.w(REPO_TAG, "firestore_database_id resource missing; trying default Firestore instance", t)
            ""
        }
        if (dbId.isNotBlank()) {
            FirebaseFirestore.getInstance(dbId)
        } else {
            FirebaseFirestore.getInstance()
        }
    }
} catch (t: Throwable) {
    Log.e(REPO_TAG, "Firestore initialization failed safely; continuing in offline mode", t)
    null
}

class VanSetuRepository(
    private val db: FirebaseFirestore?,
    private val dao: VanSetuDao,
    private val auth: FirebaseAuth? = safeFirebaseAuth()
) {
    constructor(context: Context, dao: VanSetuDao) : this(
        db = safeGetFirestore(context.applicationContext),
        dao = dao,
        auth = safeFirebaseAuth(context.applicationContext)
    )

    val isCloudAvailable: Boolean
        get() = db != null && try { auth?.currentUser != null } catch (_: Throwable) { false }

    private fun requireDb(): FirebaseFirestore =
        db ?: throw IllegalStateException("Cloud Firestore is unavailable (offline mode).")

    private fun requireUserId(): String =
        try {
            auth?.currentUser?.uid
        } catch (_: Throwable) {
            null
        } ?: throw IllegalStateException("User must be signed in with Google.")

    private fun isCurrentSuperAdmin(): Boolean =
        try {
            VanSetuConstants.isSuperAdminEmail(auth?.currentUser?.email)
        } catch (_: Throwable) {
            false
        }

    fun offlineFallbackProfile(): UserProfile = UserProfile(
        id = "offline_local",
        userId = "offline_local",
        email = "",
        displayName = "Van Setu Officer (Offline)",
        designation = "Forest Officer",
        role = UserRole.BEAT_USER.name,
        adminStatus = "approved",
        verified = true
    )

    // --- Offline-first Room Streams ---
    val localRegistersFlow: Flow<List<FieldRegisterEntry>> = dao.observeRegisters().map { rows ->
        rows.map { r ->
            FieldRegisterEntry(
                id = r.id,
                userId = r.userId,
                officerName = r.officerName,
                registerType = r.registerType,
                title = r.title,
                notes = r.notes,
                latitude = r.latitude,
                longitude = r.longitude,
                accuracyMeters = r.accuracyMeters,
                beat = r.beat,
                round = r.round,
                range = r.range,
                division = r.division,
                circle = r.circle,
                state = r.state,
                status = r.status,
                matrixSummary = r.matrixSummary,
                customFieldsJson = r.customFieldsJson
            )
        }
    }

    val localTracksFlow: Flow<List<PatrolTrack>> = dao.observeTracks().map { rows ->
        rows.map { r ->
            PatrolTrack(
                id = r.id,
                userId = r.userId,
                officerName = r.officerName,
                title = r.title,
                mode = r.mode,
                distanceMeters = r.distanceMeters,
                durationSeconds = r.durationSeconds,
                pointsJson = r.pointsJson,
                beat = r.beat
            )
        }
    }

    fun localOperationalByModule(module: String): Flow<List<OperationalRecord>> =
        dao.observeByModule(module).map { rows -> rows.map { it.toModel() } }

    val localAllOperationalFlow: Flow<List<OperationalRecord>> =
        dao.observeAllOperational().map { rows -> rows.map { it.toModel() } }

    // --- Auth Profile & RBAC Sync ---
    suspend fun fetchOrBootstrapUserProfile(): Result<Pair<UserProfile, Boolean>> {
        val currentUser = try { auth?.currentUser } catch (_: Throwable) { null }
        val firestore = db
        if (currentUser == null || firestore == null) {
            return Result.success(offlineFallbackProfile() to false)
        }
        val uid = currentUser.uid
        val email = currentUser.email.orEmpty()
        val displayFallback = currentUser.displayName?.takeIf { it.isNotBlank() }
            ?: if (VanSetuConstants.isSuperAdminEmail(email)) VanSetuConstants.OWNER_NAME else "Forest Officer"
        val isSuper = VanSetuConstants.isSuperAdminEmail(email)
        val path = "users/$uid"
        return try {
            val snap = firestore.collection("users").document(uid).get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(userId = uid, email = email, displayName = displayFallback)
                val normalizedStatus = existing.adminStatus.trim().lowercase()
                val fixed = if (isSuper) {
                    existing.copy(
                        userId = uid,
                        email = email,
                        displayName = VanSetuConstants.OWNER_NAME,
                        role = UserRole.SUPER_ADMIN.name,
                        adminStatus = "approved",
                        verified = true
                    )
                } else if (normalizedStatus.isBlank()) {
                    // Legacy safety: never block missing status
                    existing.copy(
                        userId = uid,
                        role = existing.role.ifBlank { UserRole.BEAT_USER.name },
                        adminStatus = "approved",
                        verified = true
                    )
                } else {
                    existing.copy(userId = uid)
                }
                if (isSuper && (existing.role != UserRole.SUPER_ADMIN.name || existing.adminStatus != "approved")) {
                    writeSuperAdminBootstrap(uid, email, fixed)
                }
                Result.success(fixed to false)
            } else if (isSuper) {
                val superProfile = UserProfile(
                    id = uid,
                    userId = uid,
                    email = email,
                    displayName = VanSetuConstants.OWNER_NAME,
                    designation = "PCCF",
                    role = UserRole.SUPER_ADMIN.name,
                    adminStatus = "approved",
                    verified = true
                )
                writeSuperAdminBootstrap(uid, email, superProfile)
                Result.success(superProfile to false)
            } else {
                // First login non-super-admin: show profile setup dialog
                val draft = UserProfile(
                    id = uid,
                    userId = uid,
                    email = email,
                    displayName = displayFallback,
                    role = UserRole.BEAT_USER.name,
                    adminStatus = "approved",
                    verified = true
                )
                Result.success(draft to true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            val fallback = if (isSuper) {
                UserProfile(
                    id = uid,
                    userId = uid,
                    email = email,
                    displayName = VanSetuConstants.OWNER_NAME,
                    designation = "PCCF",
                    role = UserRole.SUPER_ADMIN.name,
                    adminStatus = "approved",
                    verified = true
                )
            } else {
                UserProfile(
                    id = uid,
                    userId = uid,
                    email = email,
                    displayName = displayFallback,
                    role = UserRole.BEAT_USER.name,
                    adminStatus = "approved",
                    verified = true
                )
            }
            Result.success(fallback to false)
        }
    }

    private suspend fun writeSuperAdminBootstrap(uid: String, email: String, profile: UserProfile) {
        val firestore = db ?: return
        val now = FieldValue.serverTimestamp()
        val payload = mapOf(
            "userId" to uid,
            "email" to email,
            "displayName" to profile.displayName,
            "mobile" to profile.mobile,
            "designation" to profile.designation,
            "role" to UserRole.SUPER_ADMIN.name,
            "adminStatus" to "approved",
            "verified" to true,
            "countryId" to profile.countryId,
            "stateId" to profile.stateId,
            "circleId" to profile.circleId,
            "divisionId" to profile.divisionId,
            "rangeId" to profile.rangeId,
            "roundId" to profile.roundId,
            "beatId" to profile.beatId,
            "grantedScopesJson" to profile.grantedScopesJson,
            "createdAt" to now,
            "updatedAt" to now
        )
        firestore.collection("users").document(uid).set(payload).await()
        firestore.collection("enterprise_users").document(uid).set(payload).await()
        firestore.collection("app_user_access").document(uid).set(payload).await()
    }

    suspend fun saveUserProfile(
        displayName: String,
        mobile: String,
        designation: String,
        stateId: String,
        circleId: String,
        divisionId: String,
        rangeId: String,
        roundId: String,
        beatId: String
    ): Result<UserProfile> {
        var docPath = "users/unknown"
        return try {
            val firestore = db
            val currentUser = auth?.currentUser
            if (firestore == null || currentUser == null) {
                return Result.success(
                    UserProfile(
                        id = "offline_local",
                        userId = "offline_local",
                        email = "",
                        displayName = displayName.trim().ifBlank { "Van Setu Officer (Offline)" },
                        mobile = mobile.trim(),
                        designation = designation.trim().ifBlank { "Forest Officer" },
                        role = UserRole.BEAT_USER.name,
                        adminStatus = "approved",
                        verified = true,
                        stateId = stateId.trim(),
                        circleId = circleId.trim(),
                        divisionId = divisionId.trim(),
                        rangeId = rangeId.trim(),
                        roundId = roundId.trim(),
                        beatId = beatId.trim()
                    )
                )
            }
            val uid = currentUser.uid
            val email = currentUser.email.orEmpty()
            val isSuper = VanSetuConstants.isSuperAdminEmail(email)
            val targetRole = if (isSuper) UserRole.SUPER_ADMIN else VanSetuConstants.roleForDesignation(designation)
            val isBeatGuard = targetRole == UserRole.BEAT_USER
            val adminStatus = if (isSuper || isBeatGuard) "approved" else "pending"
            val verified = isSuper || isBeatGuard

            docPath = "users/$uid"
            val docRef = firestore.collection("users").document(uid)
            val exists = docRef.get().await().exists()
            val now = FieldValue.serverTimestamp()

            val updatePayload = mutableMapOf<String, Any>(
                "displayName" to displayName.trim().take(120),
                "mobile" to mobile.trim().take(20),
                "designation" to designation.trim().take(80),
                "role" to targetRole.name,
                "adminStatus" to adminStatus,
                "verified" to verified,
                "countryId" to VanSetuConstants.DEFAULT_COUNTRY_ID,
                "stateId" to stateId.trim().take(60),
                "circleId" to circleId.trim().take(80),
                "divisionId" to divisionId.trim().take(80),
                "rangeId" to rangeId.trim().take(80),
                "roundId" to roundId.trim().take(80),
                "beatId" to beatId.trim().take(80),
                "updatedAt" to now
            )

            if (exists) {
                docRef.update(updatePayload).await()
                val entRef = firestore.collection("enterprise_users").document(uid)
                if (entRef.get().await().exists()) {
                    entRef.update(updatePayload).await()
                } else {
                    val createPayload = updatePayload + mapOf(
                        "userId" to uid,
                        "email" to email,
                        "grantedScopesJson" to "[]",
                        "createdAt" to now
                    )
                    entRef.set(createPayload).await()
                }
            } else {
                val createPayload = updatePayload + mapOf(
                    "userId" to uid,
                    "email" to email,
                    "grantedScopesJson" to "[]",
                    "createdAt" to now
                )
                docRef.set(createPayload).await()
                firestore.collection("enterprise_users").document(uid).set(createPayload).await()
            }

            // CRITICAL: Only write app_user_access when user requests an admin role (never write pending for BEAT_USER).
            if (!isBeatGuard) {
                val accessRef = firestore.collection("app_user_access").document(uid)
                if (!accessRef.get().await().exists()) {
                    val accessPayload = updatePayload + mapOf(
                        "userId" to uid,
                        "email" to email,
                        "grantedScopesJson" to "[]",
                        "createdAt" to now
                    )
                    accessRef.set(accessPayload).await()
                } else if (isSuper) {
                    accessRef.update(updatePayload).await()
                }
                logAudit(
                    action = if (isSuper) "SUPER_ADMIN_PROFILE_UPDATED" else "ADMIN_APPROVAL_REQUESTED",
                    targetUid = uid,
                    details = "$displayName requested $designation (${targetRole.name}) at $rangeId / $roundId"
                )
            }

            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    email = email,
                    displayName = displayName.trim(),
                    mobile = mobile.trim(),
                    designation = designation.trim(),
                    role = targetRole.name,
                    adminStatus = adminStatus,
                    verified = verified,
                    stateId = stateId.trim(),
                    circleId = circleId.trim(),
                    divisionId = divisionId.trim(),
                    rangeId = rangeId.trim(),
                    roundId = roundId.trim(),
                    beatId = beatId.trim()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Real-time Field Registers ---
    fun observeRemoteRegisters(): Flow<List<FieldRegisterEntry>> = flow {
        val firestore = db ?: return@flow
        val uid = auth?.currentUser?.uid ?: return@flow
        val path = "field_registers"
        val query = if (isCurrentSuperAdmin()) {
            firestore.collection(path)
        } else {
            firestore.collection(path).whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    val list = snap.toObjects(FieldRegisterEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    dao.upsertRegisters(list.map { it.toEntity() })
                    list
                }
                .catch { error ->
                    val fse = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fse == null && error is CancellationException) throw error
                    if (auth?.currentUser?.uid == uid) {
                        handleFirestoreError(fse ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveRegisterEntry(entry: FieldRegisterEntry): Result<Unit> {
        var docPath = "field_registers"
        return try {
            val id = entry.id.ifBlank { "reg_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
            val currentUid = try { auth?.currentUser?.uid } catch (_: Throwable) { null }
            val entity = entry.copy(id = id, userId = currentUid ?: "offline_local").toEntity(pendingSync = currentUid == null || db == null)
            dao.upsertRegister(entity)

            val firestore = db ?: return Result.failure(IllegalStateException("Saved offline; cloud sync unavailable."))
            val uid = currentUid ?: return Result.failure(IllegalStateException("Saved offline; sign in to sync."))

            val docRef = firestore.collection("field_registers").document(id)
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "officerName" to entry.officerName.take(120),
                "registerType" to entry.registerType.take(60),
                "title" to entry.title.take(200),
                "notes" to entry.notes.take(2000),
                "latitude" to entry.latitude,
                "longitude" to entry.longitude,
                "accuracyMeters" to entry.accuracyMeters,
                "beat" to entry.beat.take(80),
                "round" to entry.round.take(80),
                "range" to entry.range.take(80),
                "division" to entry.division.take(80),
                "circle" to entry.circle.take(80),
                "state" to entry.state.take(80),
                "status" to entry.status.ifBlank { "LOGGED" }.take(60),
                "matrixSummary" to entry.matrixSummary.take(1000),
                "customFieldsJson" to entry.customFieldsJson.take(4000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRegisterEntry(entryId: String): Result<Unit> {
        val docPath = "field_registers/$entryId"
        return try {
            dao.deleteRegister(entryId)
            val firestore = db ?: return Result.success(Unit)
            if (auth?.currentUser == null) return Result.success(Unit)
            firestore.collection("field_registers").document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- GPS Patrol Tracks ---
    fun observeRemoteTracks(): Flow<List<PatrolTrack>> = flow {
        val firestore = db ?: return@flow
        val uid = auth?.currentUser?.uid ?: return@flow
        val path = "patrol_tracks"
        val query = if (isCurrentSuperAdmin()) firestore.collection(path) else firestore.collection(path).whereEqualTo("userId", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    val list = snap.toObjects(PatrolTrack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    dao.upsertTracks(list.map { it.toEntity() })
                    list
                }
                .catch { error ->
                    val fse = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fse == null && error is CancellationException) throw error
                    if (auth?.currentUser?.uid == uid) handleFirestoreError(fse ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun savePatrolTrack(track: PatrolTrack): Result<Unit> {
        var docPath = "patrol_tracks"
        return try {
            val id = track.id.ifBlank { "trk_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
            val currentUid = try { auth?.currentUser?.uid } catch (_: Throwable) { null }
            dao.upsertTrack(track.copy(id = id, userId = currentUid ?: "offline_local").toEntity())
            val firestore = db ?: return Result.failure(IllegalStateException("Track saved offline; cloud sync unavailable."))
            val uid = currentUid ?: return Result.failure(IllegalStateException("Track saved offline; sign in to sync."))
            val docRef = firestore.collection("patrol_tracks").document(id)
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "officerName" to track.officerName.take(120),
                "title" to track.title.take(200),
                "mode" to track.mode.take(40),
                "distanceMeters" to track.distanceMeters,
                "durationSeconds" to track.durationSeconds,
                "pointsJson" to track.pointsJson.take(50000),
                "beat" to track.beat.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Operational Records (khodiyarroundfieldapp) ---
    fun observeRemoteOperational(): Flow<List<OperationalRecord>> = flow {
        val firestore = db ?: return@flow
        val uid = auth?.currentUser?.uid ?: return@flow
        val path = VanSetuConstants.LEGACY_ROOT_COLLECTION
        val query = if (isCurrentSuperAdmin()) firestore.collection(path) else firestore.collection(path).whereEqualTo("userId", uid)
        emitAll(
            query.snapshots()
                .map { snap ->
                    val list = snap.toObjects(OperationalRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    dao.upsertOperational(list.map { it.toEntity() })
                    list
                }
                .catch { error ->
                    val fse = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fse == null && error is CancellationException) throw error
                    if (auth?.currentUser?.uid == uid) handleFirestoreError(fse ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveOperationalRecord(record: OperationalRecord): Result<Unit> {
        var docPath = VanSetuConstants.LEGACY_ROOT_COLLECTION
        return try {
            val id = record.id.ifBlank { "op_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
            val currentUid = try { auth?.currentUser?.uid } catch (_: Throwable) { null }
            dao.upsertSingleOperational(record.copy(id = id, userId = currentUid ?: "offline_local").toEntity())
            val firestore = db ?: return Result.failure(IllegalStateException("Record saved offline; cloud sync unavailable."))
            val uid = currentUid ?: return Result.failure(IllegalStateException("Record saved offline; sign in to sync."))
            val docRef = firestore.collection(VanSetuConstants.LEGACY_ROOT_COLLECTION).document(id)
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "module" to record.module.take(60),
                "title" to record.title.take(200),
                "subtitle" to record.subtitle.take(300),
                "status" to record.status.ifBlank { "ACTIVE" }.take(60),
                "payloadJson" to record.payloadJson.take(10000),
                "beat" to record.beat.take(80),
                "latitude" to record.latitude,
                "longitude" to record.longitude,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteOperationalRecord(id: String): Result<Unit> {
        val docPath = "${VanSetuConstants.LEGACY_ROOT_COLLECTION}/$id"
        return try {
            dao.deleteOperational(id)
            val firestore = db ?: return Result.success(Unit)
            if (auth?.currentUser == null) return Result.success(Unit)
            firestore.collection(VanSetuConstants.LEGACY_ROOT_COLLECTION).document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Cross-Area Access Requests ---
    suspend fun submitCrossAreaRequest(
        requesterName: String,
        targetOrgPath: String,
        accessType: String,
        durationType: String,
        expiresAtMillis: Long,
        reason: String
    ): Result<Unit> {
        var docPath = "cross_area_requests"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val email = auth?.currentUser?.email.orEmpty()
            val id = "car_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val docRef = firestore.collection("cross_area_requests").document(id)
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "requesterName" to requesterName.take(120),
                "requesterEmail" to email.take(200),
                "targetOrgPath" to targetOrgPath.take(300),
                "accessType" to accessType,
                "durationType" to durationType,
                "expiresAtMillis" to expiresAtMillis,
                "reason" to reason.take(500),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            logAudit("CROSS_AREA_REQUESTED", uid, "$requesterName requested $accessType for $targetOrgPath")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Super Admin Control Center APIs ---
    fun observeAllUsersForSuperAdmin(): Flow<List<UserProfile>> = flow {
        val firestore = db ?: return@flow
        val uid = auth?.currentUser?.uid ?: return@flow
        if (!isCurrentSuperAdmin()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            firestore.collection("users").snapshots()
                .map { it.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fse = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fse == null && error is CancellationException) throw error
                    if (auth?.currentUser?.uid == uid) handleFirestoreError(fse ?: error, OperationType.LIST, "users")
                    throw error
                }
        )
    }

    fun observeCrossAreaRequestsForSuperAdmin(): Flow<List<CrossAreaRequest>> = flow {
        val firestore = db ?: return@flow
        val uid = auth?.currentUser?.uid ?: return@flow
        val query = if (isCurrentSuperAdmin()) {
            firestore.collection("cross_area_requests")
        } else {
            firestore.collection("cross_area_requests").whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { it.toObjects(CrossAreaRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fse = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fse == null && error is CancellationException) throw error
                    if (auth?.currentUser?.uid == uid) handleFirestoreError(fse ?: error, OperationType.LIST, "cross_area_requests")
                    throw error
                }
        )
    }

    fun observeOrgHierarchy(): Flow<List<OrgNode>> = flow {
        val firestore = db ?: return@flow
        val uid = auth?.currentUser?.uid ?: return@flow
        emitAll(
            firestore.collection("org_hierarchy").snapshots()
                .map { it.toObjects(OrgNode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fse = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fse == null && error is CancellationException) throw error
                    if (auth?.currentUser?.uid == uid) handleFirestoreError(fse ?: error, OperationType.LIST, "org_hierarchy")
                    throw error
                }
        )
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        val firestore = db ?: return@flow
        val uid = auth?.currentUser?.uid ?: return@flow
        if (!isCurrentSuperAdmin()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            firestore.collection("audit_logs").snapshots()
                .map { it.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fse = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fse == null && error is CancellationException) throw error
                    if (auth?.currentUser?.uid == uid) handleFirestoreError(fse ?: error, OperationType.LIST, "audit_logs")
                    throw error
                }
        )
    }

    suspend fun approveOrRejectAdmin(targetUser: UserProfile, approve: Boolean): Result<Unit> {
        val path = "users/${targetUser.id}"
        return try {
            val firestore = requireDb()
            requireUserId()
            val status = if (approve) "approved" else "rejected"
            val updates = mapOf(
                "adminStatus" to status,
                "verified" to approve,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection("users").document(targetUser.id).update(updates).await()
            val entRef = firestore.collection("enterprise_users").document(targetUser.id)
            if (entRef.get().await().exists()) entRef.update(updates).await()
            val accRef = firestore.collection("app_user_access").document(targetUser.id)
            if (accRef.get().await().exists()) accRef.update(updates).await()
            logAudit(
                action = if (approve) "ADMIN_APPROVED" else "ADMIN_REJECTED",
                targetUid = targetUser.id,
                details = "${targetUser.displayName} (${targetUser.role}) marked $status"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserRole(targetUid: String, newRole: UserRole): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            val firestore = requireDb()
            requireUserId()
            val updates = mapOf(
                "role" to newRole.name,
                "adminStatus" to "approved",
                "verified" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection("users").document(targetUid).update(updates).await()
            logAudit("ADMIN_ROLE_CHANGED", targetUid, "Updated role to ${newRole.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun decideCrossAreaRequest(req: CrossAreaRequest, approve: Boolean): Result<Unit> {
        val path = "cross_area_requests/${req.id}"
        return try {
            val firestore = requireDb()
            val actorUid = requireUserId()
            val status = if (approve) "approved" else "rejected"
            firestore.collection("cross_area_requests").document(req.id).update(
                mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            if (approve) {
                val userRef = firestore.collection("users").document(req.userId)
                val userSnap = userRef.get().await()
                val existingProfile = userSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val scopes = existingProfile?.activeGrantedScopes()?.toMutableList() ?: mutableListOf()
                scopes.add(
                    GrantedScope(
                        orgPath = req.targetOrgPath,
                        accessType = req.accessType,
                        expiresAtMillis = if (req.durationType == "TEMPORARY") req.expiresAtMillis else 0L,
                        grantedBy = actorUid
                    )
                )
                userRef.update(
                    mapOf(
                        "grantedScopesJson" to encodeGrantedScopes(scopes),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(
                action = if (approve) "CROSS_AREA_APPROVED" else "CROSS_AREA_REJECTED",
                targetUid = req.userId,
                details = "${req.targetOrgPath} (${req.accessType})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeCrossAreaScope(targetUser: UserProfile, orgPathToRemove: String): Result<Unit> {
        val path = "users/${targetUser.id}"
        return try {
            val firestore = requireDb()
            requireUserId()
            val remaining = targetUser.activeGrantedScopes().filterNot { it.orgPath == orgPathToRemove }
            firestore.collection("users").document(targetUser.id).update(
                mapOf(
                    "grantedScopesJson" to encodeGrantedScopes(remaining),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit("CROSS_AREA_REVOKED", targetUser.id, "Removed scope: $orgPathToRemove")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addOrgNode(level: String, code: String, name: String, gujaratiName: String, parentCode: String): Result<Unit> {
        var docPath = "org_hierarchy"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val id = "org_${code.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(50)}"
            val docRef = firestore.collection("org_hierarchy").document(id)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "level" to level,
                    "code" to code.trim().take(60),
                    "name" to name.trim().take(120),
                    "gujaratiName" to gujaratiName.trim().take(120),
                    "parentCode" to parentCode.trim().take(60),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit("ORG_NODE_ADDED", id, "$level: $name ($code)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRolePin(roleKey: String, newPin4Digit: String): Result<Unit> {
        val docPath = "settings/rolePasswords"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            require(newPin4Digit.length == 4 && newPin4Digit.all { it.isDigit() }) { "PIN must be 4 digits" }
            if (roleKey == "super_admin" && !isCurrentSuperAdmin()) {
                return Result.failure(SecurityException("Only SUPER_ADMIN can change super_admin PIN."))
            }
            val ref = firestore.collection("settings").document("rolePasswords")
            val snap = ref.get().await()
            val currentMap = (snap.data?.get("hashes") as? Map<*, *>)
                ?.entries?.associate { it.key.toString() to it.value.toString() }
                ?.toMutableMap() ?: mutableMapOf()
            currentMap[roleKey] = CryptoUtils.sha256(newPin4Digit)
            val payload = mapOf(
                "hashes" to currentMap,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) ref.update(payload).await() else ref.set(payload).await()
            logAudit("ROLE_PIN_UPDATED", roleKey, "Updated SHA-256 PIN hash for $roleKey")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun logAudit(action: String, targetUid: String, details: String) {
        try {
            val firestore = db ?: return
            val user = auth?.currentUser ?: return
            val id = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            firestore.collection("audit_logs").document(id).set(
                mapOf(
                    "actorUid" to user.uid,
                    "actorName" to (user.displayName ?: VanSetuConstants.OWNER_NAME).take(120),
                    "actorEmail" to user.email.orEmpty().take(200),
                    "action" to action.take(120),
                    "targetUid" to targetUid.take(128),
                    "details" to details.take(1000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Throwable) {
            // Audit trail write errors must not crash primary user action
        }
    }

    private fun FieldRegisterEntry.toEntity(pendingSync: Boolean = false) = FieldRegisterEntity(
        id = id,
        userId = userId,
        officerName = officerName,
        registerType = registerType,
        title = title,
        notes = notes,
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracyMeters,
        beat = beat,
        round = round,
        range = range,
        division = division,
        circle = circle,
        state = state,
        status = status,
        matrixSummary = matrixSummary,
        customFieldsJson = customFieldsJson,
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
        pendingSync = pendingSync
    )

    private fun PatrolTrack.toEntity() = PatrolTrackEntity(
        id = id,
        userId = userId,
        officerName = officerName,
        title = title,
        mode = mode,
        distanceMeters = distanceMeters,
        durationSeconds = durationSeconds,
        pointsJson = pointsJson,
        beat = beat,
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    private fun OperationalRecord.toEntity() = OperationalRecordEntity(
        id = id,
        userId = userId,
        module = module,
        title = title,
        subtitle = subtitle,
        status = status,
        payloadJson = payloadJson,
        beat = beat,
        latitude = latitude,
        longitude = longitude,
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    private fun OperationalRecordEntity.toModel() = OperationalRecord(
        id = id,
        userId = userId,
        module = module,
        title = title,
        subtitle = subtitle,
        status = status,
        payloadJson = payloadJson,
        beat = beat,
        latitude = latitude,
        longitude = longitude
    )
}
