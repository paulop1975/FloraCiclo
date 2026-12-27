package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CycleEntry
import com.example.model.ManagedProfile
import com.example.model.ProfileShare
import com.example.model.ShareRole
import com.example.model.ShareStatus
import com.example.model.TpmEntry
import com.example.model.WomanProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class CycleRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Sessão Google necessária para aceder aos dados.")
    }

    private fun deterministicShareId(
        ownerUid: String,
        profileId: String,
        targetEmailLower: String
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$ownerUid|$profileId|$targetEmailLower".toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(40)
        return "sh_$hex"
    }

    private suspend fun commitBatchOperations(operations: List<(com.google.firebase.firestore.WriteBatch) -> Unit>) {
        if (operations.isEmpty()) return
        operations.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { applyOp -> applyOp(batch) }
            batch.commit().await()
        }
    }

    suspend fun ensureUserAccount(displayName: String, email: String?): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            val safeName = displayName.trim().ifEmpty { "Utilizadora" }.take(80)
            val safeEmail = email?.trim()?.takeIf { it.isNotEmpty() }?.take(160)

            if (!snapshot.exists()) {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updatePayload = mapOf<String, Any?>(
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeProfiles(userId: String): Flow<List<WomanProfile>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/profiles"
        emitAll(
            db.collection("users").document(userId).collection("profiles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WomanProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .retryWhen { error, attempt ->
                    shouldRetryPermissionDenied(error, attempt, userId)
                }
                .catch { error ->
                    val firestoreError = error.findFirestoreException()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid != userId) {
                        emit(emptyList())
                        return@catch
                    }
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    private fun Throwable.findFirestoreException(): FirebaseFirestoreException? =
        generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private suspend fun shouldRetryPermissionDenied(
        error: Throwable,
        attempt: Long,
        expectedUid: String
    ): Boolean {
        val firestoreError = error.findFirestoreException() ?: return false
        if (firestoreError.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) return false
        if (attempt >= 1L) return false
        val currentUser = auth.currentUser ?: return false
        if (currentUser.uid != expectedUid) return false
        // Right after switching accounts, Firestore may briefly evaluate rules with
        // the previous session token before the new token finishes propagating.
        try {
            currentUser.getIdToken(true).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Proceed with delayed retry anyway
        }
        delay(350L)
        return auth.currentUser?.uid == expectedUid
    }

    fun observeOutgoingShares(ownerUid: String): Flow<List<ProfileShare>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != ownerUid) {
            emit(emptyList())
            return@flow
        }
        val path = "shares"
        emitAll(
            db.collection("shares")
                .whereEqualTo("ownerUid", ownerUid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProfileShare::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.targetEmail.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == ownerUid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeIncomingShares(currentEmail: String?): Flow<List<ProfileShare>> = flow {
        val uid = auth.currentUser?.uid
        val normalizedEmail = currentEmail?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val query = if (normalizedEmail != null) {
            db.collection("shares").whereEqualTo("targetEmail", normalizedEmail)
        } else {
            db.collection("shares").whereEqualTo("memberUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProfileShare::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.profileName.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, "shares")
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeSharedProfiles(activeShares: List<ProfileShare>): Flow<List<ManagedProfile>> {
        val uid = auth.currentUser?.uid
        val validShares = activeShares.filter {
            it.statusEnum == ShareStatus.ACTIVE &&
                it.ownerUid.isNotBlank() &&
                it.profileId.isNotBlank() &&
                it.ownerUid != uid
        }
        if (uid.isNullOrBlank() || validShares.isEmpty()) {
            return flowOf(emptyList())
        }
        val perShareFlows = validShares.map { share ->
            db.collection("users").document(share.ownerUid)
                .collection("profiles").document(share.profileId)
                .snapshots()
                .map<DocumentSnapshot, ManagedProfile?> { snapshot ->
                    val profile = snapshot.toObject(
                        WomanProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (profile != null && snapshot.exists()) {
                        ManagedProfile(
                            profile = profile,
                            ownerUid = share.ownerUid,
                            ownerDisplayName = share.ownerDisplayName,
                            ownerEmail = share.ownerEmail,
                            ownedByCurrentUser = false,
                            role = share.roleEnum,
                            shareId = share.id
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(null)
                }
        }
        return combine(perShareFlows) { items ->
            items.filterNotNull().sortedBy { it.profile.name.lowercase() }
        }
    }

    suspend fun createProfile(profile: WomanProfile): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profiles"
        return try {
            val uid = requireUserId()
            require(profile.name.trim().isNotEmpty()) { "O nome do perfil é obrigatório." }
            require(profile.name.trim().length <= 50) { "O nome deve ter no máximo 50 caracteres." }
            val docRef = db.collection("users").document(uid).collection("profiles").document()
            docPath = docRef.path
            docRef.set(profile.toCreateMap(uid)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(profile: WomanProfile): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profiles/${profile.id}"
        return try {
            val uid = requireUserId()
            require(profile.id.isNotBlank()) { "Perfil inválido." }
            require(profile.name.trim().isNotEmpty()) { "O nome do perfil é obrigatório." }
            val safeName = profile.name.trim().take(50)
            val docRef = db.collection("users").document(uid)
                .collection("profiles").document(profile.id)
            docPath = docRef.path

            val sharesSnapshot = db.collection("shares")
                .whereEqualTo("ownerUid", uid)
                .get()
                .await()

            val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            ops.add { batch -> batch.update(docRef, profile.toUpdateMap()) }
            sharesSnapshot.documents
                .filter { it.getString("profileId") == profile.id }
                .forEach { shareDoc ->
                    ops.add { batch ->
                        batch.update(
                            shareDoc.reference,
                            mapOf(
                                "profileName" to safeName,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            commitBatchOperations(ops)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProfile(profileId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profiles/$profileId"
        return try {
            val uid = requireUserId()
            require(profileId.isNotBlank()) { "Perfil inválido." }
            val profileRef = db.collection("users").document(uid)
                .collection("profiles").document(profileId)
            docPath = profileRef.path

            val cyclesSnapshot = profileRef.collection("cycles").get().await()
            val tpmSnapshot = profileRef.collection("tpm").get().await()
            val membersSnapshot = profileRef.collection("members").get().await()
            val sharesSnapshot = db.collection("shares")
                .whereEqualTo("ownerUid", uid)
                .get()
                .await()

            val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            cyclesSnapshot.documents.forEach { doc -> ops.add { it.delete(doc.reference) } }
            tpmSnapshot.documents.forEach { doc -> ops.add { it.delete(doc.reference) } }
            membersSnapshot.documents.forEach { doc -> ops.add { it.delete(doc.reference) } }
            sharesSnapshot.documents
                .filter { it.getString("profileId") == profileId }
                .forEach { doc -> ops.add { it.delete(doc.reference) } }
            ops.add { it.delete(profileRef) }
            commitBatchOperations(ops)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(userEmail: String?): Result<Unit> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val emailLower = userEmail?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()

            val userRef = db.collection("users").document(uid)
            val profilesSnapshot = userRef.collection("profiles").get().await()
            for (profileDoc in profilesSnapshot.documents) {
                val profileRef = profileDoc.reference
                currentPath = profileRef.path
                profileRef.collection("cycles").get().await().documents.forEach { doc ->
                    ops.add { it.delete(doc.reference) }
                }
                profileRef.collection("tpm").get().await().documents.forEach { doc ->
                    ops.add { it.delete(doc.reference) }
                }
                profileRef.collection("members").get().await().documents.forEach { doc ->
                    ops.add { it.delete(doc.reference) }
                }
                ops.add { it.delete(profileRef) }
            }

            currentPath = "shares"
            db.collection("shares").whereEqualTo("ownerUid", uid).get().await().documents.forEach { doc ->
                ops.add { it.delete(doc.reference) }
            }

            db.collection("shares").whereEqualTo("memberUid", uid).get().await().documents.forEach { doc ->
                val ownerUid = doc.getString("ownerUid")
                val profileId = doc.getString("profileId")
                if (!ownerUid.isNullOrBlank() && !profileId.isNullOrBlank()) {
                    val memberRef = db.collection("users").document(ownerUid)
                        .collection("profiles").document(profileId)
                        .collection("members").document(uid)
                    ops.add { it.delete(memberRef) }
                }
                ops.add { it.delete(doc.reference) }
            }

            if (emailLower != null && auth.currentUser?.isEmailVerified == true) {
                db.collection("shares").whereEqualTo("targetEmail", emailLower).get().await().documents.forEach { doc ->
                    ops.add { it.delete(doc.reference) }
                }
            }

            currentPath = userRef.path
            ops.add { it.delete(userRef) }

            commitBatchOperations(ops)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, currentPath)
            Result.failure(e)
        }
    }

    fun observeCycles(
        ownerUid: String,
        profileId: String,
        ownedByCurrentUser: Boolean,
        currentUserEmail: String?
    ): Flow<List<CycleEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || ownerUid.isBlank() || profileId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$ownerUid/profiles/$profileId/cycles"
        val cyclesCollection = db.collection("users").document(ownerUid)
            .collection("profiles").document(profileId)
            .collection("cycles")

        val query = if (ownedByCurrentUser && uid == ownerUid) {
            cyclesCollection
        } else {
            val safeEmail = currentUserEmail?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            if (safeEmail == null) {
                emit(emptyList())
                return@flow
            }
            cyclesCollection.whereArrayContains("sharedEmails", safeEmail)
        }

        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CycleEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.startDateEpochDay }
                }
                .retryWhen { error, attempt ->
                    shouldRetryPermissionDenied(error, attempt, uid)
                }
                .catch { error ->
                    val firestoreError = error.findFirestoreException()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid != uid) {
                        emit(emptyList())
                        return@catch
                    }
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addCycleEntry(
        ownerUid: String,
        profileId: String,
        entry: CycleEntry,
        profileSharedEmails: List<String> = emptyList()
    ): Result<Unit> {
        var docPath = "users/$ownerUid/profiles/$profileId/cycles"
        return try {
            requireUserId()
            require(ownerUid.isNotBlank() && profileId.isNotBlank()) { "Perfil inválido." }
            require(entry.startDateEpochDay in 10000L..40000L) { "Data inválida." }
            val docRef = db.collection("users").document(ownerUid)
                .collection("profiles").document(profileId)
                .collection("cycles").document()
            docPath = docRef.path
            docRef.set(entry.toCreateMap(ownerUid, profileId, profileSharedEmails)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCycleEntry(ownerUid: String, profileId: String, entry: CycleEntry): Result<Unit> {
        var docPath = "users/$ownerUid/profiles/$profileId/cycles/${entry.id}"
        return try {
            requireUserId()
            require(ownerUid.isNotBlank() && profileId.isNotBlank() && entry.id.isNotBlank()) { "Registo inválido." }
            val docRef = db.collection("users").document(ownerUid)
                .collection("profiles").document(profileId)
                .collection("cycles").document(entry.id)
            docPath = docRef.path
            docRef.update(entry.toUpdateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCycleEntry(ownerUid: String, profileId: String, cycleId: String): Result<Unit> {
        var docPath = "users/$ownerUid/profiles/$profileId/cycles/$cycleId"
        return try {
            requireUserId()
            require(ownerUid.isNotBlank() && profileId.isNotBlank() && cycleId.isNotBlank()) { "Registo inválido." }
            val docRef = db.collection("users").document(ownerUid)
                .collection("profiles").document(profileId)
                .collection("cycles").document(cycleId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeTpmEntries(
        ownerUid: String,
        profileId: String,
        ownedByCurrentUser: Boolean,
        currentUserEmail: String?
    ): Flow<List<TpmEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || ownerUid.isBlank() || profileId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$ownerUid/profiles/$profileId/tpm"
        val tpmCollection = db.collection("users").document(ownerUid)
            .collection("profiles").document(profileId)
            .collection("tpm")

        val query = if (ownedByCurrentUser && uid == ownerUid) {
            tpmCollection
        } else {
            val safeEmail = currentUserEmail?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            if (safeEmail == null) {
                emit(emptyList())
                return@flow
            }
            tpmCollection.whereArrayContains("sharedEmails", safeEmail)
        }

        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TpmEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.startDateEpochDay }
                }
                .retryWhen { error, attempt ->
                    shouldRetryPermissionDenied(error, attempt, uid)
                }
                .catch { error ->
                    val firestoreError = error.findFirestoreException()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid != uid) {
                        emit(emptyList())
                        return@catch
                    }
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTpmEntry(
        ownerUid: String,
        profileId: String,
        entry: TpmEntry,
        profileSharedEmails: List<String> = emptyList()
    ): Result<Unit> {
        var docPath = "users/$ownerUid/profiles/$profileId/tpm"
        return try {
            requireUserId()
            require(ownerUid.isNotBlank() && profileId.isNotBlank()) { "Perfil inválido." }
            require(entry.startDateEpochDay in 10000L..40000L) { "Data inválida." }
            val docRef = db.collection("users").document(ownerUid)
                .collection("profiles").document(profileId)
                .collection("tpm").document()
            docPath = docRef.path
            docRef.set(entry.toCreateMap(ownerUid, profileId, profileSharedEmails)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTpmEntry(ownerUid: String, profileId: String, entry: TpmEntry): Result<Unit> {
        var docPath = "users/$ownerUid/profiles/$profileId/tpm/${entry.id}"
        return try {
            requireUserId()
            require(ownerUid.isNotBlank() && profileId.isNotBlank() && entry.id.isNotBlank()) { "Registo inválido." }
            val docRef = db.collection("users").document(ownerUid)
                .collection("profiles").document(profileId)
                .collection("tpm").document(entry.id)
            docPath = docRef.path
            docRef.update(entry.toUpdateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTpmEntry(ownerUid: String, profileId: String, tpmId: String): Result<Unit> {
        var docPath = "users/$ownerUid/profiles/$profileId/tpm/$tpmId"
        return try {
            requireUserId()
            require(ownerUid.isNotBlank() && profileId.isNotBlank() && tpmId.isNotBlank()) { "Registo inválido." }
            val docRef = db.collection("users").document(ownerUid)
                .collection("profiles").document(profileId)
                .collection("tpm").document(tpmId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun shareProfileByEmail(
        profile: WomanProfile,
        ownerDisplayName: String,
        ownerEmail: String?,
        targetEmail: String,
        role: ShareRole
    ): Result<Unit> {
        var docPath = "shares"
        return try {
            val uid = requireUserId()
            require(profile.id.isNotBlank() && profile.userId == uid) { "Apenas o titular pode partilhar este perfil." }
            val normalizedTarget = targetEmail.trim().lowercase()
            require(EMAIL_REGEX.matches(normalizedTarget) && normalizedTarget.length <= 160) {
                "Endereço de e-mail inválido."
            }
            val safeOwnerEmail = ownerEmail?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.take(160)
            require(safeOwnerEmail == null || safeOwnerEmail != normalizedTarget) {
                "Não pode partilhar um perfil consigo própria."
            }

            val shareId = deterministicShareId(uid, profile.id, normalizedTarget)
            val shareRef = db.collection("shares").document(shareId)
            docPath = shareRef.path

            val profileRef = db.collection("users").document(uid)
                .collection("profiles").document(profile.id)

            val existingSharesSnap = db.collection("shares")
                .whereEqualTo("ownerUid", uid)
                .get()
                .await()

            val profileShareDocs = existingSharesSnap.documents
                .filter { it.getString("profileId") == profile.id }
            val existingShareDoc = profileShareDocs.firstOrNull { it.id == shareId }
            val existingEmails = profileShareDocs
                .mapNotNull { it.getString("targetEmail")?.trim()?.lowercase() }
            val updatedEmails = (existingEmails + normalizedTarget).distinct()
            require(updatedEmails.size <= MAX_SHARED_EMAILS) {
                "Limite máximo de $MAX_SHARED_EMAILS pessoas por perfil."
            }

            val cyclesSnap = profileRef.collection("cycles").get().await()
            val tpmSnap = profileRef.collection("tpm").get().await()
            val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()

            if (existingShareDoc != null && existingShareDoc.exists()) {
                val existingMemberUid = existingShareDoc.getString("memberUid")?.takeIf { it.isNotBlank() }
                ops.add { batch ->
                    batch.update(
                        shareRef,
                        mapOf(
                            "role" to role.name,
                            "profileName" to profile.name.trim().take(50),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (existingMemberUid != null) {
                    val memberRef = profileRef.collection("members").document(existingMemberUid)
                    ops.add { batch ->
                        batch.update(
                            memberRef,
                            mapOf(
                                "role" to role.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            } else {
                val sharePayload = mapOf<String, Any?>(
                    "ownerUid" to uid,
                    "ownerDisplayName" to ownerDisplayName.trim().ifEmpty { "Utilizadora" }.take(80),
                    "ownerEmail" to safeOwnerEmail,
                    "profileId" to profile.id,
                    "profileName" to profile.name.trim().take(50),
                    "targetEmail" to normalizedTarget,
                    "role" to role.name,
                    "status" to ShareStatus.PENDING.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ops.add { batch -> batch.set(shareRef, sharePayload) }
            }

            syncSharedEmailsOps(
                ops,
                profileRef,
                cyclesSnap.documents.map { it.reference } + tpmSnap.documents.map { it.reference },
                updatedEmails
            )
            commitBatchOperations(ops)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateShareRole(share: ProfileShare, newRole: ShareRole): Result<Unit> {
        val docPath = "shares/${share.id}"
        return try {
            val uid = requireUserId()
            require(share.id.isNotBlank() && share.ownerUid == uid) { "Sem permissão para alterar este convite." }
            val shareRef = db.collection("shares").document(share.id)
            val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            ops.add { batch ->
                batch.update(
                    shareRef,
                    mapOf(
                        "role" to newRole.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val memberUid = share.memberUid?.takeIf { it.isNotBlank() }
            if (memberUid != null) {
                val memberRef = db.collection("users").document(uid)
                    .collection("profiles").document(share.profileId)
                    .collection("members").document(memberUid)
                ops.add { batch ->
                    batch.update(
                        memberRef,
                        mapOf(
                            "role" to newRole.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            commitBatchOperations(ops)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun revokeShare(share: ProfileShare): Result<Unit> {
        val docPath = "shares/${share.id}"
        return try {
            val uid = requireUserId()
            require(share.id.isNotBlank() && share.ownerUid == uid) { "Sem permissão para revogar esta partilha." }
            val profileRef = db.collection("users").document(uid)
                .collection("profiles").document(share.profileId)
            val shareRef = db.collection("shares").document(share.id)

            val remainingSnap = db.collection("shares")
                .whereEqualTo("ownerUid", uid)
                .get()
                .await()
            val remainingEmails = remainingSnap.documents
                .filter { it.getString("profileId") == share.profileId && it.id != share.id }
                .mapNotNull { it.getString("targetEmail")?.trim()?.lowercase() }
                .distinct()
                .take(MAX_SHARED_EMAILS)

            val cyclesSnap = profileRef.collection("cycles").get().await()
            val tpmSnap = profileRef.collection("tpm").get().await()
            val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            ops.add { batch -> batch.delete(shareRef) }

            val memberUid = share.memberUid?.takeIf { it.isNotBlank() }
            if (memberUid != null) {
                ops.add { batch -> batch.delete(profileRef.collection("members").document(memberUid)) }
            }
            syncSharedEmailsOps(
                ops,
                profileRef,
                cyclesSnap.documents.map { it.reference } + tpmSnap.documents.map { it.reference },
                remainingEmails
            )
            commitBatchOperations(ops)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun acceptShare(
        share: ProfileShare,
        memberDisplayName: String,
        memberEmail: String?
    ): Result<Unit> {
        val docPath = "shares/${share.id}"
        return try {
            val uid = requireUserId()
            val safeEmail = memberEmail?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
                ?: throw IllegalStateException("Conta Google sem endereço de e-mail verificado.")
            require(share.id.isNotBlank() && share.ownerUid.isNotBlank() && share.profileId.isNotBlank()) {
                "Convite inválido."
            }
            require(safeEmail == share.targetEmail.trim().lowercase()) {
                "Este convite destina-se a ${share.targetEmail}."
            }
            val safeMemberName = memberDisplayName.trim().ifEmpty { safeEmail }.take(80)

            val shareRef = db.collection("shares").document(share.id)
            val memberRef = db.collection("users").document(share.ownerUid)
                .collection("profiles").document(share.profileId)
                .collection("members").document(uid)

            val batch = db.batch()
            val memberPayload = mapOf<String, Any?>(
                "ownerUid" to share.ownerUid,
                "profileId" to share.profileId,
                "memberUid" to uid,
                "memberEmail" to safeEmail,
                "memberDisplayName" to safeMemberName,
                "shareId" to share.id,
                "role" to share.roleEnum.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(memberRef, memberPayload)
            batch.update(
                shareRef,
                mapOf(
                    "status" to ShareStatus.ACTIVE.name,
                    "memberUid" to uid,
                    "memberDisplayName" to safeMemberName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun declineOrLeaveShare(share: ProfileShare): Result<Unit> {
        val docPath = "shares/${share.id}"
        return try {
            val uid = requireUserId()
            require(share.id.isNotBlank()) { "Convite inválido." }
            val shareRef = db.collection("shares").document(share.id)
            val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            ops.add { batch -> batch.delete(shareRef) }
            if (share.statusEnum == ShareStatus.ACTIVE || share.memberUid == uid) {
                val memberRef = db.collection("users").document(share.ownerUid)
                    .collection("profiles").document(share.profileId)
                    .collection("members").document(uid)
                ops.add { batch -> batch.delete(memberRef) }
            }
            commitBatchOperations(ops)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reconcileStaleSharedEmails(
        ownerUid: String,
        profiles: List<WomanProfile>,
        outgoingShares: List<ProfileShare>
    ) {
        val uid = auth.currentUser?.uid ?: return
        if (uid != ownerUid) return
        try {
            profiles.forEach { profile ->
                val expectedEmails = outgoingShares
                    .filter { it.profileId == profile.id }
                    .map { it.targetEmail.trim().lowercase() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .take(MAX_SHARED_EMAILS)
                val currentEmails = profile.sharedEmails.map { it.trim().lowercase() }.distinct()
                if (expectedEmails.sorted() != currentEmails.sorted()) {
                    val profileRef = db.collection("users").document(uid)
                        .collection("profiles").document(profile.id)
                    val cyclesSnap = profileRef.collection("cycles").get().await()
                    val tpmSnap = profileRef.collection("tpm").get().await()
                    val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
                    syncSharedEmailsOps(
                        ops,
                        profileRef,
                        cyclesSnap.documents.map { it.reference } + tpmSnap.documents.map { it.reference },
                        expectedEmails
                    )
                    commitBatchOperations(ops)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort cleanup
        }
    }

    private fun syncSharedEmailsOps(
        ops: MutableList<(com.google.firebase.firestore.WriteBatch) -> Unit>,
        profileRef: DocumentReference,
        cycleRefs: List<DocumentReference>,
        emails: List<String>
    ) {
        val clean = emails.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().take(MAX_SHARED_EMAILS)
        ops.add { batch ->
            batch.update(
                profileRef,
                mapOf(
                    "sharedEmails" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        cycleRefs.forEach { cycleRef ->
            ops.add { batch ->
                batch.update(
                    cycleRef,
                    mapOf(
                        "sharedEmails" to clean,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
    }

    private companion object {
        const val MAX_SHARED_EMAILS = 10
        val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
