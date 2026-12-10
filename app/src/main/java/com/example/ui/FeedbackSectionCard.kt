package com.example.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R

private const val DEVELOPER_FEEDBACK_EMAIL = "floraciclo@protonmail.com"
private const val DEVELOPER_FEEDBACK_SUBJECT = "Nova sugestão FloraCiclo"
private val FeedbackEmailPattern = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

@Composable
fun FeedbackSectionCard(
    defaultEmail: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resources = LocalAppResources.current

    var emailInput by rememberSaveable(defaultEmail) { mutableStateOf(defaultEmail) }
    var suggestionInput by rememberSaveable { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var suggestionError by remember { mutableStateOf<String?>(null) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Feedback,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = appString(R.string.feedback_section_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = appString(R.string.feedback_section_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = emailInput,
                onValueChange = {
                    if (it.length <= 160) {
                        emailInput = it
                        emailError = null
                        statusFeedback = null
                    }
                },
                label = { Text(appString(R.string.feedback_email_label)) },
                placeholder = { Text(appString(R.string.feedback_email_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(14.dp),
                isError = emailError != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("feedback_email_input")
            )

            if (emailError != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = emailError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = suggestionInput,
                onValueChange = {
                    if (it.length <= 2000) {
                        suggestionInput = it
                        suggestionError = null
                        statusFeedback = null
                    }
                },
                label = { Text(appString(R.string.feedback_message_label)) },
                placeholder = { Text(appString(R.string.feedback_message_hint)) },
                singleLine = false,
                minLines = 4,
                maxLines = 8,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(14.dp),
                isError = suggestionError != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 124.dp)
                    .testTag("feedback_message_input")
            )

            if (suggestionError != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = suggestionError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    val trimmedEmail = emailInput.trim()
                    val trimmedSuggestion = suggestionInput.trim()
                    var hasError = false

                    if (!FeedbackEmailPattern.matches(trimmedEmail)) {
                        emailError = resources.getString(R.string.feedback_error_email)
                        hasError = true
                    }
                    if (trimmedSuggestion.isEmpty()) {
                        suggestionError = resources.getString(R.string.feedback_error_empty_message)
                        hasError = true
                    }

                    if (!hasError) {
                        val opened = openDeveloperFeedbackEmail(
                            context = context,
                            senderEmail = trimmedEmail,
                            suggestion = trimmedSuggestion,
                            chooserTitle = resources.getString(R.string.feedback_section_title)
                        )
                        if (opened) {
                            suggestionInput = ""
                            statusIsError = false
                            statusFeedback = resources.getString(R.string.feedback_status_opened)
                        } else {
                            statusIsError = true
                            statusFeedback = resources.getString(R.string.feedback_error_no_email_app)
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 50.dp)
                    .testTag("feedback_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(appString(R.string.feedback_send_button))
            }

            AnimatedVisibility(visible = statusFeedback != null) {
                Text(
                    text = statusFeedback.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (statusIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }
    }
}

private fun openDeveloperFeedbackEmail(
    context: Context,
    senderEmail: String,
    suggestion: String,
    chooserTitle: String
): Boolean {
    val body = buildString {
        append("E-mail do utilizador: ")
        append(senderEmail)
        append("\n")
        append("Versão da app: ")
        append(BuildConfig.VERSION_NAME)
        append("\n\n")
        append(suggestion)
    }

    val mailtoUri = Uri.parse(
        "mailto:${Uri.encode(DEVELOPER_FEEDBACK_EMAIL)}" +
            "?subject=${Uri.encode(DEVELOPER_FEEDBACK_SUBJECT)}" +
            "&body=${Uri.encode(body)}"
    )
    val mailIntent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(DEVELOPER_FEEDBACK_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, DEVELOPER_FEEDBACK_SUBJECT)
        putExtra(Intent.EXTRA_TEXT, body)
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    try {
        context.startActivity(mailIntent)
        return true
    } catch (_: ActivityNotFoundException) {
        // Fallback to chooser below
    }

    val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
        type = "message/rfc822"
        putExtra(Intent.EXTRA_EMAIL, arrayOf(DEVELOPER_FEEDBACK_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, DEVELOPER_FEEDBACK_SUBJECT)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    return try {
        val chooser = Intent.createChooser(fallbackIntent, chooserTitle).apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
