package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

object VanSetuConstants {
    val SUPER_ADMIN_EMAILS = setOf(
        "navinbhaichaudhary4185@gmail.com",
        "navinbhaichaudhary108@gmail.com"
    )
    const val OWNER_NAME = "N.K. Chaudhari"
    const val DEFAULT_COUNTRY_ID = "IN"
    const val DEFAULT_STATE_ID = "GJ"
    const val DEFAULT_CIRCLE_ID = "JND_CIRCLE"
    const val DEFAULT_DIVISION_ID = "JND_DIV"
    const val DEFAULT_RANGE_ID = "DUNGAR_SOUTH"
    const val DEFAULT_ROUND_ID = "KHODIYAR_ROUND"
    const val DEFAULT_BEAT_ID = "KHODIYAR_BEAT"
    const val LEGACY_ROOT_COLLECTION = "khodiyarroundfieldapp"

    fun isSuperAdminEmail(email: String?): Boolean {
        return !email.isNullOrBlank() && SUPER_ADMIN_EMAILS.contains(email.trim().lowercase())
    }

    val DESIGNATIONS = listOf(
        "બીટ ગાર્ડ (Forest Guard)",
        "વનપાલ (Forester)",
        "RFO",
        "ACF",
        "DCF",
        "CF",
        "CCF",
        "PCCF"
    )

    val DEFAULT_STATES = listOf("Gujarat", "Rajasthan", "Madhya Pradesh", "Maharashtra")
    val DEFAULT_CIRCLES = listOf("JND_CIRCLE", "GIR_WILDLIFE_CIRCLE", "GANDHINAGAR_CIRCLE", "SURAT_CIRCLE")
    val DEFAULT_DIVISIONS = listOf("JND_DIV", "GIR_EAST_DIV", "GIR_WEST_DIV", "SOMNATH_DIV")
    val DEFAULT_RANGES = listOf("DUNGAR_SOUTH", "DUNGAR_NORTH", "SASAN_RANGE", "TULSHISHYAM_RANGE")
    val DEFAULT_ROUNDS = listOf("KHODIYAR_ROUND", "BABARIYA_ROUND", "DEVALIA_ROUND", "BHERAI_ROUND")
    val DEFAULT_BEATS = listOf("KHODIYAR_BEAT", "JAMVALA_BEAT", "CHHACHHAR_BEAT", "NAGESHRI_BEAT")

    fun roleForDesignation(designation: String): UserRole = when {
        designation.contains("PCCF", true) -> UserRole.STATE_ADMIN
        designation.contains("CCF", true) || designation.contains("CF", true) -> UserRole.CIRCLE_ADMIN
        designation.contains("DCF", true) || designation.contains("ACF", true) -> UserRole.DIVISION_ADMIN
        designation.contains("RFO", true) -> UserRole.RANGE_ADMIN
        designation.contains("Forester", true) || designation.contains("વનપાલ") -> UserRole.ROUND_ADMIN
        else -> UserRole.BEAT_USER
    }
}

enum class UserRole(val labelGu: String, val labelEn: String) {
    SUPER_ADMIN("સુપર એડમિન", "Super Admin"),
    STATE_ADMIN("રાજ્ય એડમિન", "PCCF / State"),
    CIRCLE_ADMIN("સર્કલ એડમિન", "CF / CCF"),
    DIVISION_ADMIN("ડિવિઝન એડમિન", "DCF / ACF"),
    RANGE_ADMIN("રેંજ એડમિન", "RFO"),
    ROUND_ADMIN("રાઉન્ડ એડમિન", "Forester / વનપાલ"),
    BEAT_USER("બીટ ગાર્ડ", "Forest Guard");

    companion object {
        fun safeParse(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: BEAT_USER
    }
}

enum class RegisterType(val labelGu: String, val labelEn: String) {
    ENCROACHMENT("હદબાણ", "Encroachment"),
    RESCUE("રેસ્ક્યુ", "Rescue"),
    MARAAN("મારણ", "Maraan / Kill"),
    WILDLIFE_OBSERVATION("વન્યપ્રાણી અવલોકન", "Wildlife Observation"),
    CUSTOM("કસ્ટમ રજીસ્ટર", "Custom Register");

    companion object {
        fun safeParse(raw: String?): RegisterType =
            entries.firstOrNull { it.name == raw } ?: WILDLIFE_OBSERVATION
    }
}

enum class OperationalModule(val labelGu: String, val labelEn: String) {
    DAILY_DIARY("દૈનિક ડાયરી", "Daily Diary"),
    ATTENDANCE("હાજરી અને સ્ટાફ", "HRMS Attendance"),
    PBR("જૈવવિવિધતા (PBR)", "PBR Biodiversity"),
    LION_ID("સિંહ અવલોકન અને ID", "Lion Biometric ID"),
    WATER_POINT("વોટર પોઈન્ટ", "Water Points"),
    NAKA("નાકા ચેકપોસ્ટ", "Naka Checkpost"),
    POR("POR ગુના રજીસ્ટર", "POR Offence Report"),
    SOS("કટોકટી SOS", "Emergency SOS"),
    CUSTOM_REGISTER("કસ્ટમ રજીસ્ટર", "Custom Register Schema")
}

@Keep
@IgnoreExtraProperties
data class GrantedScope(
    val orgPath: String = "",
    val accessType: String = "VIEW_ONLY",
    val expiresAtMillis: Long = 0L,
    val grantedBy: String = ""
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
        expiresAtMillis > 0L && expiresAtMillis < nowMillis
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val mobile: String = "",
    val designation: String = "બીટ ગાર્ડ (Forest Guard)",
    val role: String = UserRole.BEAT_USER.name,
    val adminStatus: String = "approved",
    val verified: Boolean = true,
    val countryId: String = VanSetuConstants.DEFAULT_COUNTRY_ID,
    val stateId: String = "Gujarat",
    val circleId: String = VanSetuConstants.DEFAULT_CIRCLE_ID,
    val divisionId: String = VanSetuConstants.DEFAULT_DIVISION_ID,
    val rangeId: String = VanSetuConstants.DEFAULT_RANGE_ID,
    val roundId: String = VanSetuConstants.DEFAULT_ROUND_ID,
    val beatId: String = VanSetuConstants.DEFAULT_BEAT_ID,
    val grantedScopesJson: String = "[]",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.safeParse(role)

    fun orgPath(): String = "$countryId → $stateId → $circleId → $divisionId → $rangeId → $roundId → $beatId"

    fun activeGrantedScopes(nowMillis: Long = System.currentTimeMillis()): List<GrantedScope> {
        return try {
            val arr = JSONArray(grantedScopesJson)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val scope = GrantedScope(
                    orgPath = obj.optString("orgPath"),
                    accessType = obj.optString("accessType", "VIEW_ONLY"),
                    expiresAtMillis = obj.optLong("expiresAtMillis", 0L),
                    grantedBy = obj.optString("grantedBy")
                )
                if (scope.isExpired(nowMillis)) null else scope
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun isSuperAdmin(): Boolean =
        VanSetuConstants.isSuperAdminEmail(email) || role == UserRole.SUPER_ADMIN.name

    fun shouldShowPendingScreen(): Boolean {
        if (isSuperAdmin()) return false
        val normalized = adminStatus.trim().lowercase()
        // Never block missing/legacy status — default to approved BEAT_USER.
        return normalized == "pending" || normalized == "rejected"
    }
}

@Keep
@IgnoreExtraProperties
data class CrossAreaRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val requesterName: String = "",
    val requesterEmail: String = "",
    val targetOrgPath: String = "",
    val accessType: String = "VIEW_ONLY",
    val durationType: String = "TEMPORARY",
    val expiresAtMillis: Long = 0L,
    val reason: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrgNode(
    @DocumentId val id: String = "",
    val level: String = "BEAT",
    val code: String = "",
    val name: String = "",
    val gujaratiName: String = "",
    val parentCode: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetUid: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FieldRegisterEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val officerName: String = "",
    val registerType: String = RegisterType.WILDLIFE_OBSERVATION.name,
    val title: String = "",
    val notes: String = "",
    val latitude: Double = 21.1243,
    val longitude: Double = 70.8242,
    val accuracyMeters: Double = 5.0,
    val beat: String = VanSetuConstants.DEFAULT_BEAT_ID,
    val round: String = VanSetuConstants.DEFAULT_ROUND_ID,
    val range: String = VanSetuConstants.DEFAULT_RANGE_ID,
    val division: String = VanSetuConstants.DEFAULT_DIVISION_ID,
    val circle: String = VanSetuConstants.DEFAULT_CIRCLE_ID,
    val state: String = "Gujarat",
    val status: String = "LOGGED",
    val matrixSummary: String = "",
    val customFieldsJson: String = "{}",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class TrackPoint(
    val lat: Double,
    val lng: Double,
    val ele: Double = 140.0,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Keep
@IgnoreExtraProperties
data class PatrolTrack(
    @DocumentId val id: String = "",
    val userId: String = "",
    val officerName: String = "",
    val title: String = "",
    val mode: String = "FOOT_PATROL",
    val distanceMeters: Double = 0.0,
    val durationSeconds: Long = 0L,
    val pointsJson: String = "[]",
    val beat: String = VanSetuConstants.DEFAULT_BEAT_ID,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedPoints(): List<TrackPoint> {
        return try {
            val arr = JSONArray(pointsJson)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                TrackPoint(
                    lat = obj.optDouble("lat", 21.1243),
                    lng = obj.optDouble("lng", 70.8242),
                    ele = obj.optDouble("ele", 140.0),
                    timestampMillis = obj.optLong("ts", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Keep
@IgnoreExtraProperties
data class OperationalRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val module: String = OperationalModule.DAILY_DIARY.name,
    val title: String = "",
    val subtitle: String = "",
    val status: String = "ACTIVE",
    val payloadJson: String = "{}",
    val beat: String = VanSetuConstants.DEFAULT_BEAT_ID,
    val latitude: Double = 21.1243,
    val longitude: Double = 70.8242,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun payloadObject(): JSONObject = try {
        JSONObject(payloadJson)
    } catch (_: Exception) {
        JSONObject()
    }
}

data class SpeciesIdentificationResult(
    val commonNameEn: String,
    val commonNameGu: String,
    val scientificName: String,
    val category: String,
    val conservationStatus: String,
    val habitat: String,
    val fieldNotesGu: String
)

fun encodeTrackPoints(points: List<TrackPoint>): String {
    val arr = JSONArray()
    points.forEach { p ->
        arr.put(JSONObject().apply {
            put("lat", p.lat)
            put("lng", p.lng)
            put("ele", p.ele)
            put("ts", p.timestampMillis)
        })
    }
    return arr.toString()
}

fun encodeGrantedScopes(scopes: List<GrantedScope>): String {
    val arr = JSONArray()
    scopes.forEach { s ->
        arr.put(JSONObject().apply {
            put("orgPath", s.orgPath)
            put("accessType", s.accessType)
            put("expiresAtMillis", s.expiresAtMillis)
            put("grantedBy", s.grantedBy)
        })
    }
    return arr.toString()
}
