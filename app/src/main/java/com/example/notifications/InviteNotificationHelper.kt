package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppLanguage
import com.example.data.AppPreferencesManager
import com.example.model.ProfileShare
import com.example.model.ShareStatus
import kotlinx.coroutines.flow.first
import java.util.Locale

object InviteNotificationHelper {
    const val CHANNEL_ID = "flora_invites_channel"
    const val EXTRA_OPEN_INVITES = "extra_open_invites"
    private const val INVITE_CHECK_JOB_ID = 4107

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun areSystemNotificationsEnabled(context: Context): Boolean {
        return hasNotificationPermission(context) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun ensureChannel(context: Context, resources: Resources) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            val name = resources.getString(R.string.notification_channel_invites_name)
            val descriptionText = resources.getString(R.string.notification_channel_invites_desc)
            if (existing == null || existing.name != name) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    name,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = descriptionText
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    suspend fun resolveLocalizedResources(context: Context): Resources {
        val prefs = AppPreferencesManager(context.applicationContext).observePreferences().first()
        return resourcesForLanguage(context, prefs.language)
    }

    fun resourcesForLanguage(context: Context, language: AppLanguage): Resources {
        val locale = Locale.forLanguageTag(language.tag)
        val config = Configuration(context.resources.configuration).apply {
            setLocale(locale)
        }
        return context.createConfigurationContext(config).resources
    }

    @SuppressLint("MissingPermission")
    suspend fun notifyPendingInvites(
        context: Context,
        invites: List<ProfileShare>,
        resources: Resources? = null
    ) {
        val pending = invites.filter { it.statusEnum == ShareStatus.PENDING && it.id.isNotBlank() }
        if (pending.isEmpty()) return
        if (!areSystemNotificationsEnabled(context)) return

        val prefsManager = AppPreferencesManager(context.applicationContext)
        val notifiedIds = prefsManager.getNotifiedInviteIds()
        val unnotified = pending.filter { it.id !in notifiedIds }
        if (unnotified.isEmpty()) return

        val res = resources ?: resolveLocalizedResources(context)
        ensureChannel(context, res)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_INVITES, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            INVITE_CHECK_JOB_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val managerCompat = NotificationManagerCompat.from(context)
        val newlyNotified = mutableListOf<String>()

        if (unnotified.size == 1) {
            val invite = unnotified.first()
            val sender = invite.ownerDisplayName.ifBlank {
                invite.ownerEmail ?: res.getString(R.string.default_user_name)
            }
            val roleText = res.getString(invite.roleEnum.labelRes)
            val title = res.getString(R.string.notification_invite_title, invite.profileName)
            val body = res.getString(R.string.notification_invite_body, sender, roleText)

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_floraciclo)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            try {
                managerCompat.notify((invite.id.hashCode() and 0x7FFFFFFF) + 1000, notification)
                newlyNotified.add(invite.id)
            } catch (_: SecurityException) {
                return
            }
        } else {
            val title = res.getString(R.string.notification_invites_multi_title, unnotified.size)
            val namesPreview = unnotified.take(3).joinToString(", ") { it.profileName }
            val body = res.getString(R.string.notification_invites_multi_body, namesPreview)

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_floraciclo)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            try {
                managerCompat.notify(INVITE_CHECK_JOB_ID, notification)
                newlyNotified.addAll(unnotified.map { it.id })
            } catch (_: SecurityException) {
                return
            }
        }

        prefsManager.markInviteIdsNotified(newlyNotified)
    }

    fun schedulePeriodicInviteCheck(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        if (scheduler.getPendingJob(INVITE_CHECK_JOB_ID) != null) return

        val jobInfo = JobInfo.Builder(
            INVITE_CHECK_JOB_ID,
            ComponentName(context, InviteCheckJobService::class.java)
        )
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(15 * 60 * 1000L)
            .setPersisted(false)
            .build()

        scheduler.schedule(jobInfo)
    }

    fun cancelPeriodicInviteCheck(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        scheduler.cancel(INVITE_CHECK_JOB_ID)
    }
}
