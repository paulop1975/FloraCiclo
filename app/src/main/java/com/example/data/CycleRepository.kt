package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CycleEntry
import com.example.model.WomanProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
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
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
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
            val docRef = db.collection("users").document(uid)
                .collection("profiles").document(profile.id)
            docPath = docRef.path
            docRef.update(profile.toUpdateMap()).await()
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

            // Delete child cycle logs cleanly before removing profile
            val cyclesSnapshot = profileRef.collection("cycles").get().await()
            if (!cyclesSnapshot.isEmpty) {
                val batch = db.batch()
                cyclesSnapshot.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            profileRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeCycles(userId: String, profileId: String): Flow<List<CycleEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId || profileId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/profiles/$profileId/cycles"
        emitAll(
            db.collection("users").document(userId)
                .collection("profiles").document(profileId)
                .collection("cycles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CycleEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.startDateEpochDay }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addCycleEntry(profileId: String, entry: CycleEntry): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profiles/$profileId/cycles"
        return try {
            val uid = requireUserId()
            require(profileId.isNotBlank()) { "Perfil inválido." }
            require(entry.startDateEpochDay in 10000L..40000L) { "Data inválida." }
            val docRef = db.collection("users").document(uid)
                .collection("profiles").document(profileId)
                .collection("cycles").document()
            docPath = docRef.path
            docRef.set(entry.toCreateMap(uid, profileId)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCycleEntry(profileId: String, entry: CycleEntry): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profiles/$profileId/cycles/${entry.id}"
        return try {
            val uid = requireUserId()
            require(profileId.isNotBlank() && entry.id.isNotBlank()) { "Registo inválido." }
            val docRef = db.collection("users").document(uid)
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

    suspend fun deleteCycleEntry(profileId: String, cycleId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profiles/$profileId/cycles/$cycleId"
        return try {
            val uid = requireUserId()
            require(profileId.isNotBlank() && cycleId.isNotBlank()) { "Registo inválido." }
            val docRef = db.collection("users").document(uid)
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
}
