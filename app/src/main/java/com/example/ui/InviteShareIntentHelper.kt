package com.example.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.net.Uri
import android.widget.Toast
import com.example.R

object InviteShareIntentHelper {

    fun buildInviteSubject(resources: Resources, profileName: String): String {
        return resources.getString(R.string.share_invite_message_subject, profileName)
    }

    fun buildInviteBody(
        resources: Resources,
        ownerName: String,
        profileName: String,
        roleLabel: String,
        targetEmail: String
    ): String {
        val safeOwner = ownerName.ifBlank { resources.getString(R.string.default_user_name) }
        return resources.getString(
            R.string.share_invite_message_body,
            safeOwner,
            profileName,
            roleLabel,
            targetEmail
        )
    }

    fun openWhatsAppInvite(
        context: Context,
        resources: Resources,
        subject: String,
        body: String
    ) {
        val fullMessage = "$subject\n\n$body"
        val packagesToTry = listOf("com.whatsapp", "com.whatsapp.w4b")
        for (pkg in packagesToTry) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, fullMessage)
                setPackage(pkg)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                // Try next WhatsApp variant or fall back to chooser
            }
        }
        openChooserInvite(context, resources, subject, body)
    }

    fun openEmailInvite(
        context: Context,
        resources: Resources,
        targetEmail: String,
        subject: String,
        body: String
    ) {
        val mailtoUri = Uri.parse(
            "mailto:${Uri.encode(targetEmail)}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
        )
        val mailIntent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(targetEmail))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(mailIntent)
            return
        } catch (_: ActivityNotFoundException) {
            // Fall back to chooser if no default mail handler is set
        }

        val fallbackSend = Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(targetEmail))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            val chooser = Intent.createChooser(
                fallbackSend,
                resources.getString(R.string.share_send_email)
            ).apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                resources.getString(R.string.share_no_app_error),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun openChooserInvite(
        context: Context,
        resources: Resources,
        subject: String,
        body: String
    ) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, "$subject\n\n$body")
        }
        try {
            val chooser = Intent.createChooser(
                sendIntent,
                resources.getString(R.string.action_share_short)
            ).apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                resources.getString(R.string.share_no_app_error),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
