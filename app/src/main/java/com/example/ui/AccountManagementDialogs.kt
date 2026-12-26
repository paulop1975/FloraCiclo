package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.AuthFailureException
import com.example.auth.EmailAuthError
import com.example.auth.EmailAuthValidator
import com.example.auth.EmailFormValidationError
import com.example.auth.changeUserPassword
import com.example.auth.deleteFirebaseAuthAccount
import com.example.auth.reauthenticateWithGoogle
import com.example.auth.reauthenticateWithPassword
import com.example.auth.resolveAuthErrorText
import com.example.auth.signOut
import kotlinx.coroutines.launch

@Composable
fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    val resources = LocalAppResources.current
    val scope = rememberCoroutineScope()

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(appString(R.string.account_change_password_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = {
                        currentPassword = it
                        errorText = null
                    },
                    label = { Text(appString(R.string.account_current_password)) },
                    singleLine = true,
                    enabled = !isBusy,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_pw_current_input")
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        errorText = null
                    },
                    label = { Text(appString(R.string.account_new_password)) },
                    singleLine = true,
                    enabled = !isBusy,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_pw_new_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorText = null
                    },
                    label = { Text(appString(R.string.auth_confirm_password_label)) },
                    singleLine = true,
                    enabled = !isBusy,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_pw_confirm_input")
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = visible,
                        onCheckedChange = { visible = it },
                        enabled = !isBusy
                    )
                    Text(
                        text = appString(R.string.account_show_passwords),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    val validationError = EmailAuthValidator.validateChangePassword(
                        currentPassword = currentPassword,
                        newPassword = newPassword,
                        confirmPassword = confirmPassword
                    )
                    if (validationError != null) {
                        val messageRes = when (validationError) {
                            EmailFormValidationError.CURRENT_PASSWORD_REQUIRED -> R.string.account_error_current_password_required
                            EmailFormValidationError.WEAK_PASSWORD -> R.string.auth_error_weak_password
                            EmailFormValidationError.PASSWORD_MISMATCH -> R.string.auth_error_password_mismatch
                            EmailFormValidationError.SAME_PASSWORD -> R.string.account_error_same_password
                            EmailFormValidationError.EMPTY_NAME -> R.string.auth_error_empty_name
                            EmailFormValidationError.INVALID_EMAIL -> R.string.auth_error_invalid_email
                        }
                        errorText = resources.getString(messageRes)
                        return@Button
                    }

                    isBusy = true
                    scope.launch {
                        val result = changeUserPassword(currentPassword, newPassword)
                        isBusy = false
                        result.onSuccess {
                            onSuccess()
                        }.onFailure { throwable ->
                            val code = (throwable as? AuthFailureException)?.error ?: EmailAuthError.GENERIC
                            errorText = when (code) {
                                EmailAuthError.INVALID_CREDENTIALS ->
                                    resources.getString(R.string.account_error_wrong_current_password)
                                else -> resolveAuthErrorText(resources, code)
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("change_pw_confirm_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(appString(R.string.account_change_password_confirm))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(appString(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun DeleteAccountDialog(
    hasPasswordProvider: Boolean,
    hasGoogleProvider: Boolean,
    onDismiss: () -> Unit,
    onDeleteCloudAndLocalData: suspend () -> Result<Unit>,
    onAccountDeleted: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalAppResources.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    var password by remember { mutableStateOf("") }
    var confirmedCheck by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        title = { Text(appString(R.string.account_delete_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = appString(R.string.account_delete_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                if (hasPasswordProvider) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorText = null
                        },
                        label = { Text(appString(R.string.account_current_password)) },
                        singleLine = true,
                        enabled = !isDeleting,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_account_password_input")
                    )
                } else if (hasGoogleProvider) {
                    Text(
                        text = appString(R.string.account_delete_google_reauth_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = confirmedCheck,
                        onCheckedChange = { confirmedCheck = it },
                        enabled = !isDeleting,
                        modifier = Modifier.testTag("delete_account_confirm_checkbox")
                    )
                    Text(
                        text = appString(R.string.account_delete_confirm_checkbox),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isDeleting && confirmedCheck && (!hasPasswordProvider || password.isNotEmpty()),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                onClick = {
                    isDeleting = true
                    errorText = null
                    scope.launch {
                        val reauth = if (hasPasswordProvider) {
                            reauthenticateWithPassword(password)
                        } else {
                            reauthenticateWithGoogle(context, credentialManager)
                        }
                        if (reauth.isFailure) {
                            isDeleting = false
                            errorText = resources.getString(R.string.account_error_reauth_failed)
                            return@launch
                        }

                        val cleanup = onDeleteCloudAndLocalData()
                        if (cleanup.isFailure) {
                            isDeleting = false
                            errorText = resources.getString(R.string.account_error_delete_data_failed)
                            return@launch
                        }

                        val deleteAuth = deleteFirebaseAuthAccount()
                        if (deleteAuth.isFailure) {
                            isDeleting = false
                            errorText = resources.getString(R.string.account_error_delete_auth_failed)
                            return@launch
                        }

                        signOut(credentialManager, scope) {
                            isDeleting = false
                            onAccountDeleted()
                        }
                    }
                },
                modifier = Modifier.testTag("delete_account_confirm_button")
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onError,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(appString(R.string.account_delete_action))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text(appString(R.string.action_cancel))
            }
        }
    )
}
