package com.example.updater

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.LocalAppResources
import com.example.ui.appString
import kotlinx.coroutines.launch

@Composable
fun AppUpdateDialog(
    release: AppReleaseInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalAppResources.current

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(appString(R.string.update_available_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = appString(
                        R.string.update_available_message,
                        release.versionName,
                        BuildConfig.VERSION_NAME
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = appString(R.string.update_browser_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val opened = AppUpdateManager.openUpdateInBrowser(context, release)
                    if (!opened) {
                        Toast.makeText(
                            context,
                            resources.getString(R.string.update_no_browser_error),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    onDismiss()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_open_update_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(appString(R.string.update_action_open_download))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dismiss_update_dialog_button")
            ) {
                Text(appString(R.string.update_action_later))
            }
        }
    )
}

@Composable
fun SettingsUpdateBlock() {
    val resources = LocalAppResources.current
    val scope = rememberCoroutineScope()

    var isChecking by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }
    var availableRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }

    Spacer(modifier = Modifier.height(16.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    Spacer(modifier = Modifier.height(16.dp))

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Outlined.SystemUpdate,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = appString(R.string.update_section_title),
            style = MaterialTheme.typography.titleSmall
        )
    }

    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = appString(R.string.update_current_version, BuildConfig.VERSION_NAME),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(modifier = Modifier.height(10.dp))

    OutlinedButton(
        enabled = !isChecking,
        onClick = {
            feedback = null
            feedbackIsError = false
            isChecking = true
            scope.launch {
                when (val result = AppUpdateManager.checkForUpdate(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)) {
                    is UpdateCheckResult.Available -> {
                        availableRelease = result.release
                    }
                    UpdateCheckResult.UpToDate -> {
                        feedbackIsError = false
                        feedback = resources.getString(
                            R.string.update_up_to_date,
                            BuildConfig.VERSION_NAME
                        )
                    }
                    is UpdateCheckResult.Error -> {
                        feedbackIsError = true
                        feedback = when {
                            result.httpCode == 404 -> resources.getString(R.string.update_check_error_404)
                            !result.detail.isNullOrBlank() -> resources.getString(
                                R.string.update_check_error_detail,
                                result.detail
                            )
                            else -> resources.getString(R.string.update_check_error)
                        }
                    }
                }
                isChecking = false
            }
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("check_updates_button")
    ) {
        if (isChecking) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(appString(R.string.update_checking))
        } else {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(appString(R.string.update_check_button))
        }
    }

    AnimatedVisibility(visible = feedback != null) {
        Text(
            text = feedback.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = if (feedbackIsError) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            },
            modifier = Modifier.padding(top = 8.dp)
        )
    }

    availableRelease?.let { release ->
        AppUpdateDialog(
            release = release,
            onDismiss = { availableRelease = null }
        )
    }
}
