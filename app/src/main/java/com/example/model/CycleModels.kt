package com.example.model

import android.content.res.Resources
import androidx.annotation.Keep
import androidx.annotation.StringRes
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WomanProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val relationshipLabel: String? = null,
    val avatarColorHex: String = "#E899AE",
    val averageCycleLength: Long = 28L,
    val averagePeriodLength: Long = 5L,
    val lutealPhaseLength: Long = 14L,
    val notes: String? = null,
    val sharedEmails: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val raw = mapOf<String, Any?>(
            "userId" to ownerUid,
            "name" to name.trim(),
            "relationshipLabel" to relationshipLabel?.trim()?.takeIf { it.isNotEmpty() },
            "avatarColorHex" to avatarColorHex,
            "averageCycleLength" to averageCycleLength.coerceIn(18L, 60L),
            "averagePeriodLength" to averagePeriodLength.coerceIn(1L, 15L),
            "lutealPhaseLength" to lutealPhaseLength.coerceIn(10L, 18L),
            "notes" to notes?.trim()?.takeIf { it.isNotEmpty() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        return mapOf(
            "name" to name.trim().take(50),
            "relationshipLabel" to (relationshipLabel?.trim()?.take(40) ?: ""),
            "avatarColorHex" to avatarColorHex,
            "averageCycleLength" to averageCycleLength.coerceIn(18L, 60L),
            "averagePeriodLength" to averagePeriodLength.coerceIn(1L, 15L),
            "lutealPhaseLength" to lutealPhaseLength.coerceIn(10L, 18L),
            "notes" to (notes?.trim()?.take(300) ?: ""),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

enum class FlowIntensity(val labelPt: String, @param:StringRes val labelRes: Int) {
    LIGHT("Leve", R.string.flow_light),
    MEDIUM("Moderado", R.string.flow_medium),
    HEAVY("Intenso", R.string.flow_heavy);

    companion object {
        fun fromRaw(raw: String?): FlowIntensity =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class ShareRole(
    @param:StringRes val labelRes: Int,
    @param:StringRes val descRes: Int
) {
    VIEWER(R.string.share_role_viewer, R.string.share_role_viewer_desc),
    EDITOR(R.string.share_role_editor, R.string.share_role_editor_desc);

    companion object {
        fun fromRaw(raw: String?): ShareRole =
            entries.firstOrNull { it.name == raw } ?: VIEWER
    }
}

enum class ShareStatus {
    PENDING,
    ACTIVE;

    companion object {
        fun fromRaw(raw: String?): ShareStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class ProfileShare(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerDisplayName: String = "",
    val ownerEmail: String? = null,
    val profileId: String = "",
    val profileName: String = "",
    val targetEmail: String = "",
    val memberUid: String? = null,
    val memberDisplayName: String? = null,
    val role: String = ShareRole.VIEWER.name,
    val status: String = ShareStatus.PENDING.name,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val roleEnum: ShareRole
        get() = ShareRole.fromRaw(role)

    @get:Exclude
    val statusEnum: ShareStatus
        get() = ShareStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ProfileMember(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val profileId: String = "",
    val memberUid: String = "",
    val memberEmail: String = "",
    val memberDisplayName: String? = null,
    val shareId: String = "",
    val role: String = ShareRole.VIEWER.name,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val roleEnum: ShareRole
        get() = ShareRole.fromRaw(role)
}

data class ManagedProfile(
    val profile: WomanProfile,
    val ownerUid: String,
    val ownerDisplayName: String? = null,
    val ownerEmail: String? = null,
    val ownedByCurrentUser: Boolean,
    val role: ShareRole,
    val shareId: String? = null
) {
    val canEditCycles: Boolean
        get() = ownedByCurrentUser || role == ShareRole.EDITOR

    val stableKey: String
        get() = "${ownerUid}_${profile.id}"
}

@Keep
@IgnoreExtraProperties
data class CycleEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val profileId: String = "",
    val startDateEpochDay: Long = 0L,
    val endDateEpochDay: Long? = null,
    val flowIntensity: String = FlowIntensity.MEDIUM.name,
    val symptoms: List<String> = emptyList(),
    val notes: String? = null,
    val sharedEmails: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val flowEnum: FlowIntensity
        get() = FlowIntensity.fromRaw(flowIntensity)

    fun toCreateMap(
        ownerUid: String,
        targetProfileId: String,
        profileSharedEmails: List<String> = emptyList()
    ): Map<String, Any> {
        val clampedStart = startDateEpochDay.coerceIn(10000L, 40000L)
        val clampedEnd = endDateEpochDay?.coerceIn(clampedStart, clampedStart + 20L)
        val cleanSharedEmails = profileSharedEmails
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(10)
        val raw = mapOf<String, Any?>(
            "userId" to ownerUid,
            "profileId" to targetProfileId,
            "startDateEpochDay" to clampedStart,
            "endDateEpochDay" to clampedEnd,
            "flowIntensity" to flowEnum.name,
            "symptoms" to symptoms.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(12),
            "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
            "sharedEmails" to cleanSharedEmails.takeIf { it.isNotEmpty() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val clampedStart = startDateEpochDay.coerceIn(10000L, 40000L)
        val clampedEnd: Any = endDateEpochDay?.coerceIn(clampedStart, clampedStart + 20L)
            ?: FieldValue.delete()
        return mapOf(
            "startDateEpochDay" to clampedStart,
            "endDateEpochDay" to clampedEnd,
            "flowIntensity" to flowEnum.name,
            "symptoms" to symptoms.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(12),
            "notes" to (notes?.trim()?.take(300) ?: ""),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class TpmEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val profileId: String = "",
    val startDateEpochDay: Long = 0L,
    val endDateEpochDay: Long? = null,
    val symptoms: List<String> = emptyList(),
    val notes: String? = null,
    val sharedEmails: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(
        ownerUid: String,
        targetProfileId: String,
        profileSharedEmails: List<String> = emptyList()
    ): Map<String, Any> {
        val clampedStart = startDateEpochDay.coerceIn(10000L, 40000L)
        val clampedEnd = endDateEpochDay?.coerceIn(clampedStart, clampedStart + 20L)
        val cleanSharedEmails = profileSharedEmails
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(10)
        val raw = mapOf<String, Any?>(
            "userId" to ownerUid,
            "profileId" to targetProfileId,
            "startDateEpochDay" to clampedStart,
            "endDateEpochDay" to clampedEnd,
            "symptoms" to symptoms.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(12),
            "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
            "sharedEmails" to cleanSharedEmails.takeIf { it.isNotEmpty() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val clampedStart = startDateEpochDay.coerceIn(10000L, 40000L)
        val clampedEnd: Any = endDateEpochDay?.coerceIn(clampedStart, clampedStart + 20L)
            ?: FieldValue.delete()
        return mapOf(
            "startDateEpochDay" to clampedStart,
            "endDateEpochDay" to clampedEnd,
            "symptoms" to symptoms.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(12),
            "notes" to (notes?.trim()?.take(300) ?: ""),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

data class SymptomOption(
    val key: String,
    @param:StringRes val labelRes: Int,
    val legacyLabelPt: String
)

val DefaultSymptomOptions = listOf(
    SymptomOption("cramps", R.string.symptom_cramps, "Cólicas"),
    SymptomOption("tenderness", R.string.symptom_tenderness, "Sensibilidade"),
    SymptomOption("breast_tenderness", R.string.symptom_breast_tenderness, "Sensibilidade mamária"),
    SymptomOption("headache", R.string.symptom_headache, "Dor de cabeça"),
    SymptomOption("bloating", R.string.symptom_bloating, "Inchaço"),
    SymptomOption("fatigue", R.string.symptom_fatigue, "Cansaço"),
    SymptomOption("mood", R.string.symptom_mood, "Humor sensível"),
    SymptomOption("energy", R.string.symptom_energy, "Energia alta"),
    SymptomOption("skin_changes", R.string.symptom_skin_changes, "Alterações na pele"),
    SymptomOption("concentration", R.string.symptom_concentration, "Dificuldade de concentração"),
    SymptomOption("appetite", R.string.symptom_appetite, "Alterações no apetite"),
    SymptomOption("sleep", R.string.symptom_sleep, "Alterações no sono")
)

fun localizeSymptom(raw: String, resources: Resources): String {
    val match = DefaultSymptomOptions.firstOrNull {
        it.key.equals(raw, ignoreCase = true) ||
            it.legacyLabelPt.equals(raw, ignoreCase = true)
    }
    return if (match != null) resources.getString(match.labelRes) else raw
}

val DefaultSymptoms = DefaultSymptomOptions.map { it.legacyLabelPt }

val ProfilePastelColors = listOf(
    "#D97B93",
    "#A685BD",
    "#6FA088",
    "#DFA07C",
    "#8A9CC7",
    "#C98A9E"
)
