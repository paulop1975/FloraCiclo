package com.example.notifications

import android.app.job.JobParameters
import android.app.job.JobService
import com.example.R
import com.example.model.ProfileShare
import com.example.model.ShareStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class InviteCheckJobService : JobService() {

    private var workerScope: CoroutineScope? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val currentUser = Firebase.auth.currentUser
        val email = currentUser?.email?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        if (currentUser == null || email == null) {
            return false
        }
        if (!InviteNotificationHelper.areSystemNotificationsEnabled(applicationContext)) {
            return false
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        workerScope = scope

        scope.launch {
            try {
                val databaseId = applicationContext.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val snapshot = db.collection("shares")
                    .whereEqualTo("targetEmail", email)
                    .get()
                    .await()

                val pending = snapshot.toObjects(
                    ProfileShare::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).filter { it.statusEnum == ShareStatus.PENDING }

                if (pending.isNotEmpty()) {
                    InviteNotificationHelper.notifyPendingInvites(
                        context = applicationContext,
                        invites = pending
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Best-effort background check
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        workerScope?.cancel()
        workerScope = null
        return false
    }
}
