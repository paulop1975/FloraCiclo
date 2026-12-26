package com.example.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.AppLanguage
import com.example.ui.LanguageFlagIcon
import com.example.ui.LocalAppResources
import com.example.ui.appString
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var isEmailLoading by remember { mutableStateOf(false) }
    var isCheckingSilent by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showLanguageMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingSilent = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingSilent = false
            },
            scope = scope
        )
    }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.background
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box {
                    Surface(
                        onClick = { showLanguageMenu = true },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("auth_language_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LanguageFlagIcon(
                                language = currentLanguage,
                                width = 22.dp,
                                height = 15.dp,
                                cornerRadius = 3.dp,
                                contentDescription = appString(R.string.auth_language_label)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = currentLanguage.nativeName,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Outlined.ArrowDropDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showLanguageMenu,
                        onDismissRequest = { showLanguageMenu = false }
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = lang == currentLanguage
                            DropdownMenuItem(
                                text = { Text(lang.nativeName) },
                                leadingIcon = {
                                    LanguageFlagIcon(
                                        language = lang,
                                        width = 24.dp,
                                        height = 16.dp,
                                        cornerRadius = 3.dp,
                                        contentDescription = null
                                    )
                                },
                                trailingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else null,
                                onClick = {
                                    onSelectLanguage(lang)
                                    showLanguageMenu = false
                                },
                                modifier = Modifier.testTag("auth_lang_${lang.tag}")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_welcome_bloom),
                        contentDescription = appString(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = appString(R.string.auth_welcome_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = appString(R.string.auth_welcome_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SecurityHighlightPill(
                            icon = Icons.Outlined.Lock,
                            label = appString(R.string.auth_pill_private),
                            modifier = Modifier.weight(1f)
                        )
                        SecurityHighlightPill(
                            icon = Icons.Outlined.Fingerprint,
                            label = appString(R.string.auth_pill_biometric),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    EmailPasswordFormSection(
                        currentLanguageTag = currentLanguage.tag,
                        enabled = !isLoading && !isCheckingSilent,
                        isSubmitting = isEmailLoading,
                        onSubmittingChange = { isEmailLoading = it },
                        onAuthSuccess = onAuthSuccess,
                        onError = { errorMessage = it }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        )
                        Text(
                            text = appString(R.string.auth_or_divider),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedButton(
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading && !isEmailLoading && !isCheckingSilent,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading || isCheckingSilent) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = appString(R.string.auth_google_button),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    AnimatedVisibility(visible = errorMessage != null) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp)
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = appString(R.string.auth_security_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
    }
}

private enum class EmailAuthMode { SIGN_IN, REGISTER }

@Composable
private fun EmailPasswordFormSection(
    currentLanguageTag: String,
    enabled: Boolean,
    isSubmitting: Boolean,
    onSubmittingChange: (Boolean) -> Unit,
    onAuthSuccess: () -> Unit,
    onError: (String?) -> Unit
) {
    val resources = LocalAppResources.current
    val scope = rememberCoroutineScope()

    var mode by rememberSaveable { mutableStateOf(EmailAuthMode.SIGN_IN) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = mode == EmailAuthMode.SIGN_IN,
                onClick = {
                    mode = EmailAuthMode.SIGN_IN
                    onError(null)
                },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                enabled = enabled && !isSubmitting,
                modifier = Modifier.testTag("auth_mode_sign_in")
            ) {
                Text(appString(R.string.auth_tab_sign_in))
            }
            SegmentedButton(
                selected = mode == EmailAuthMode.REGISTER,
                onClick = {
                    mode = EmailAuthMode.REGISTER
                    onError(null)
                },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                enabled = enabled && !isSubmitting,
                modifier = Modifier.testTag("auth_mode_register")
            ) {
                Text(appString(R.string.auth_tab_register))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        AnimatedVisibility(visible = mode == EmailAuthMode.REGISTER) {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        if (it.length <= 80) {
                            name = it
                            onError(null)
                        }
                    },
                    label = { Text(appString(R.string.auth_name_label)) },
                    leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                    singleLine = true,
                    enabled = enabled && !isSubmitting,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_name_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        OutlinedTextField(
            value = email,
            onValueChange = {
                if (it.length <= 160) {
                    email = it
                    onError(null)
                }
            },
            label = { Text(appString(R.string.auth_email_label)) },
            leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
            singleLine = true,
            enabled = enabled && !isSubmitting,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_email_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                onError(null)
            },
            label = { Text(appString(R.string.auth_password_label)) },
            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
            singleLine = true,
            enabled = enabled && !isSubmitting,
            shape = RoundedCornerShape(14.dp),
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (passwordVisible) {
                            appString(R.string.privacy_pin_hide)
                        } else {
                            appString(R.string.privacy_pin_show)
                        }
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_password_input")
        )

        AnimatedVisibility(visible = mode == EmailAuthMode.REGISTER) {
            Column {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        onError(null)
                    },
                    label = { Text(appString(R.string.auth_confirm_password_label)) },
                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                    singleLine = true,
                    enabled = enabled && !isSubmitting,
                    shape = RoundedCornerShape(14.dp),
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_confirm_password_input")
                )
            }
        }

        if (mode == EmailAuthMode.SIGN_IN) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TextButton(
                    onClick = { showResetDialog = true },
                    enabled = enabled && !isSubmitting,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("auth_forgot_password_button")
                ) {
                    Text(appString(R.string.auth_forgot_password))
                }
            }
        } else {
            Spacer(modifier = Modifier.height(14.dp))
        }

        Button(
            onClick = {
                val validationError = if (mode == EmailAuthMode.SIGN_IN) {
                    EmailAuthValidator.validateSignIn(email, password)
                } else {
                    EmailAuthValidator.validateRegister(name, email, password, confirmPassword)
                }
                if (validationError != null) {
                    val messageRes = when (validationError) {
                        EmailFormValidationError.EMPTY_NAME -> R.string.auth_error_empty_name
                        EmailFormValidationError.INVALID_EMAIL -> R.string.auth_error_invalid_email
                        EmailFormValidationError.WEAK_PASSWORD -> R.string.auth_error_weak_password
                        EmailFormValidationError.PASSWORD_MISMATCH -> R.string.auth_error_password_mismatch
                        EmailFormValidationError.CURRENT_PASSWORD_REQUIRED -> R.string.account_error_current_password_required
                        EmailFormValidationError.SAME_PASSWORD -> R.string.account_error_same_password
                    }
                    onError(resources.getString(messageRes))
                    return@Button
                }

                onError(null)
                onSubmittingChange(true)
                scope.launch {
                    val result = if (mode == EmailAuthMode.SIGN_IN) {
                        signInWithEmailPassword(email, password)
                    } else {
                        registerWithEmailPassword(name, email, password, currentLanguageTag)
                    }
                    onSubmittingChange(false)
                    result.onSuccess {
                        onAuthSuccess()
                    }.onFailure { throwable ->
                        val code = (throwable as? AuthFailureException)?.error ?: EmailAuthError.GENERIC
                        onError(resolveAuthErrorText(resources, code))
                    }
                }
            },
            enabled = enabled && !isSubmitting,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("auth_email_submit_button")
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    text = appString(
                        if (mode == EmailAuthMode.SIGN_IN) R.string.auth_sign_in_email_button
                        else R.string.auth_register_email_button
                    )
                )
            }
        }
    }

    if (showResetDialog) {
        PasswordResetDialog(
            initialEmail = email,
            languageTag = currentLanguageTag,
            onDismiss = { showResetDialog = false }
        )
    }
}

@Composable
private fun PasswordResetDialog(
    initialEmail: String,
    languageTag: String,
    onDismiss: () -> Unit
) {
    val resources = LocalAppResources.current
    val scope = rememberCoroutineScope()
    var resetEmail by rememberSaveable { mutableStateOf(initialEmail) }
    var isSending by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        title = { Text(appString(R.string.auth_reset_title)) },
        text = {
            Column {
                Text(
                    text = appString(R.string.auth_reset_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = resetEmail,
                    onValueChange = {
                        resetEmail = it
                        feedback = null
                    },
                    label = { Text(appString(R.string.auth_email_label)) },
                    leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_reset_email_input")
                )
                AnimatedVisibility(visible = feedback != null) {
                    Text(
                        text = feedback.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSending && EmailAuthValidator.isValidEmail(resetEmail),
                onClick = {
                    isSending = true
                    scope.launch {
                        val result = sendPasswordReset(resetEmail, languageTag)
                        isSending = false
                        result.onSuccess {
                            isError = false
                            feedback = resources.getString(R.string.auth_reset_sent)
                        }.onFailure { throwable ->
                            isError = true
                            val code = (throwable as? AuthFailureException)?.error ?: EmailAuthError.GENERIC
                            feedback = resolveAuthErrorText(resources, code)
                        }
                    }
                },
                modifier = Modifier.testTag("auth_reset_send_button")
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(appString(R.string.auth_reset_send_button))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSending) {
                Text(appString(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun SecurityHighlightPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
