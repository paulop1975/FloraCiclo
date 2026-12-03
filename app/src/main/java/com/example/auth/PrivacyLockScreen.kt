package com.example.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PrivacyLockConfig
import com.example.data.PrivacyLockManager
import com.example.ui.LocalAppResources
import com.example.ui.appString
import kotlinx.coroutines.launch

private const val PIN_LENGTH = 4

@Composable
fun PrivacyLockScreen(
    uid: String,
    lockConfig: PrivacyLockConfig,
    lockManager: PrivacyLockManager,
    onUnlocked: () -> Unit,
    onSignOutGoogle: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalAppResources.current
    val scope = rememberCoroutineScope()
    val biometricReady = remember(context, lockConfig.isBiometricEnabled) {
        lockConfig.isBiometricEnabled && BiometricHelper.isBiometricAvailable(context)
    }

    var pin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }

    fun launchBiometrics() {
        val activity = BiometricHelper.findFragmentActivity(context) ?: return
        errorMessage = null
        BiometricHelper.showBiometricPrompt(
            activity = activity,
            title = resources.getString(R.string.lock_biometric_prompt_title),
            subtitle = resources.getString(R.string.lock_biometric_prompt_subtitle),
            negativeButtonText = resources.getString(R.string.lock_biometric_negative),
            failedMessage = resources.getString(R.string.lock_biometric_failed),
            onSuccess = onUnlocked,
            onError = { msg -> errorMessage = msg },
            onFallbackToPassword = { /* User prefers entering 4-digit PIN */ }
        )
    }

    fun submitPin(candidate: String) {
        if (isVerifying || candidate.length != PIN_LENGTH) return
        errorMessage = null
        isVerifying = true
        scope.launch {
            val valid = lockManager.verifyPin(uid, candidate)
            isVerifying = false
            if (valid) {
                pin = ""
                onUnlocked()
            } else {
                pin = ""
                errorMessage = resources.getString(R.string.lock_error_invalid_pin)
            }
        }
    }

    fun appendDigit(digit: String) {
        if (isVerifying || pin.length >= PIN_LENGTH) return
        errorMessage = null
        val updated = pin + digit
        pin = updated
        if (updated.length == PIN_LENGTH) {
            submitPin(updated)
        }
    }

    fun removeLastDigit() {
        if (isVerifying || pin.isEmpty()) return
        errorMessage = null
        pin = pin.dropLast(1)
    }

    LaunchedEffect(biometricReady) {
        if (biometricReady) {
            launchBiometrics()
        }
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
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = appString(R.string.lock_screen_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = appString(R.string.lock_screen_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // 4-digit PIN dots indicator
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.testTag("lock_pin_dots")
                    ) {
                        repeat(PIN_LENGTH) { index ->
                            val filled = index < pin.length
                            val isErrorState = errorMessage != null && pin.isEmpty()
                            val dotColor by animateColorAsState(
                                targetValue = when {
                                    isErrorState -> MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                                    filled -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                },
                                label = "pin_dot_color"
                            )
                            val dotScale by animateFloatAsState(
                                targetValue = if (filled) 1.2f else 1f,
                                animationSpec = spring(dampingRatio = 0.55f),
                                label = "pin_dot_scale"
                            )
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .scale(dotScale)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                    }

                    AnimatedVisibility(visible = errorMessage != null) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 18.dp)
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Numeric PIN Keypad
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val digitRows = listOf(
                            listOf("1", "2", "3"),
                            listOf("4", "5", "6"),
                            listOf("7", "8", "9")
                        )

                        digitRows.forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                row.forEach { digit ->
                                    PinDigitButton(
                                        digit = digit,
                                        enabled = !isVerifying,
                                        onClick = { appendDigit(digit) }
                                    )
                                }
                            }
                        }

                        // Bottom row: Biometric (if available) | 0 | Backspace
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (biometricReady) {
                                Surface(
                                    onClick = { launchBiometrics() },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .size(66.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("lock_biometric_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Fingerprint,
                                            contentDescription = appString(R.string.lock_biometric_button),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.size(66.dp))
                            }

                            PinDigitButton(
                                digit = "0",
                                enabled = !isVerifying,
                                onClick = { appendDigit("0") }
                            )

                            Surface(
                                onClick = { removeLastDigit() },
                                enabled = !isVerifying && pin.isNotEmpty(),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(
                                    alpha = if (pin.isNotEmpty()) 0.85f else 0.35f
                                ),
                                modifier = Modifier
                                    .size(66.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("pin_backspace_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                        contentDescription = appString(R.string.lock_pin_backspace_cd),
                                        tint = if (pin.isNotEmpty()) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        },
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    TextButton(
                        onClick = onSignOutGoogle,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("lock_sign_out_button")
                    ) {
                        Text(
                            text = appString(R.string.lock_sign_out_link),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinDigitButton(
    digit: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .size(66.dp)
            .minimumInteractiveComponentSize()
            .testTag("pin_key_$digit")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = digit,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
