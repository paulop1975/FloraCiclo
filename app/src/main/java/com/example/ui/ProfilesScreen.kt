package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.example.R
import com.example.auth.BiometricHelper
import com.example.data.AppLanguage
import com.example.data.AppPreferences
import com.example.data.AppThemeMode
import com.example.data.PrivacyLockConfig
import com.example.data.PrivacyLockManager
import com.example.model.ManagedProfile
import com.example.model.ProfileShare
import com.example.model.WomanProfile
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfilesScreen(
    uid: String,
    userDisplayName: String,
    userEmail: String?,
    profilesState: UiState<List<ManagedProfile>>,
    selectedProfileKey: String?,
    pendingInvites: List<ProfileShare>,
    outgoingShares: List<ProfileShare>,
    incomingActiveShares: List<ProfileShare>,
    isManagingShare: Boolean,
    lockConfig: PrivacyLockConfig,
    lockManager: PrivacyLockManager,
    appPreferences: AppPreferences,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectProfile: (ManagedProfile) -> Unit,
    onAddProfileClick: () -> Unit,
    onEditProfileClick: (WomanProfile) -> Unit,
    onShareProfileClick: (WomanProfile) -> Unit,
    onDeleteProfile: (WomanProfile) -> Unit,
    onAcceptInvite: (ProfileShare) -> Unit,
    onDeclineInvite: (ProfileShare) -> Unit,
    onLeaveSharedProfile: (ProfileShare) -> Unit,
    onLockNow: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalAppResources.current
    val scope = rememberCoroutineScope()
    val biometricHardwareReady = remember(context) { BiometricHelper.isBiometricAvailable(context) }

    var profilePendingDelete by remember { mutableStateOf<WomanProfile?>(null) }
    var sharePendingLeave by remember { mutableStateOf<Pair<ManagedProfile, ProfileShare>?>(null) }
    var showPinEditor by remember { mutableStateOf(false) }
    var localPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinVisible by remember { mutableStateOf(false) }
    var enableBioWithSave by remember(lockConfig.isBiometricEnabled) {
        mutableStateOf(lockConfig.isBiometricEnabled || biometricHardwareReady)
    }
    var securityFeedback by remember { mutableStateOf<String?>(null) }
    var securityFeedbackIsError by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = appString(R.string.profiles_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = appString(R.string.profiles_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = onAddProfileClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("add_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(appString(R.string.action_new_short))
                    }
                }
            }

            if (pendingInvites.isNotEmpty()) {
                item {
                    PendingInvitesCard(
                        invites = pendingInvites,
                        isBusy = isManagingShare,
                        onAccept = onAcceptInvite,
                        onDecline = onDeclineInvite
                    )
                }
            }

            when (profilesState) {
                UiState.Loading -> {}
                is UiState.Error -> {
                    item { ErrorBanner(profilesState.message) }
                }
                is UiState.Success -> {
                    val ownedProfiles = profilesState.data.filter { it.ownedByCurrentUser }
                    val sharedProfiles = profilesState.data.filter { !it.ownedByCurrentUser }

                    if (ownedProfiles.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = appString(R.string.profiles_empty_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(ownedProfiles, key = { it.stableKey }) { managed ->
                            val shareCount = outgoingShares.count { it.profileId == managed.profile.id }
                            ProfileListCard(
                                profile = managed.profile,
                                isSelected = managed.stableKey == selectedProfileKey,
                                shareCount = shareCount,
                                onSelect = { onSelectProfile(managed) },
                                onShare = { onShareProfileClick(managed.profile) },
                                onEdit = { onEditProfileClick(managed.profile) },
                                onDelete = { profilePendingDelete = managed.profile }
                            )
                        }
                    }

                    if (sharedProfiles.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Group,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = appString(R.string.share_with_me_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                        items(sharedProfiles, key = { it.stableKey }) { managed ->
                            val activeShare = incomingActiveShares.firstOrNull {
                                it.id == managed.shareId || (it.ownerUid == managed.ownerUid && it.profileId == managed.profile.id)
                            }
                            SharedProfileListCard(
                                managedProfile = managed,
                                isSelected = managed.stableKey == selectedProfileKey,
                                onSelect = { onSelectProfile(managed) },
                                onLeave = {
                                    if (activeShare != null) {
                                        sharePendingLeave = managed to activeShare
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // App Settings Card: Theme Mode (Light / Dark / System) & Language (PT / ES / FR / EN / DE)
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = appString(R.string.settings_section_title),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = appString(R.string.settings_theme_label),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeModeChip(
                                label = appString(R.string.settings_theme_light),
                                icon = Icons.Outlined.LightMode,
                                selected = appPreferences.themeMode == AppThemeMode.LIGHT,
                                onClick = { onSelectThemeMode(AppThemeMode.LIGHT) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_mode_light")
                            )
                            ThemeModeChip(
                                label = appString(R.string.settings_theme_dark),
                                icon = Icons.Outlined.DarkMode,
                                selected = appPreferences.themeMode == AppThemeMode.DARK,
                                onClick = { onSelectThemeMode(AppThemeMode.DARK) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_mode_dark")
                            )
                            ThemeModeChip(
                                label = appString(R.string.settings_theme_system),
                                icon = Icons.Outlined.BrightnessAuto,
                                selected = appPreferences.themeMode == AppThemeMode.SYSTEM,
                                onClick = { onSelectThemeMode(AppThemeMode.SYSTEM) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_mode_system")
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        Spacer(modifier = Modifier.height(16.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = appString(R.string.settings_language_label),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                val selected = appPreferences.language == lang
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectLanguage(lang) },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    label = { Text(lang.nativeName) },
                                    modifier = Modifier.testTag("settings_lang_${lang.tag}")
                                )
                            }
                        }
                    }
                }
            }

            // Privacy & Lock Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = appString(R.string.privacy_section_title),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = appString(R.string.privacy_lock_toggle),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (lockConfig.hasPinConfigured) {
                                        appString(R.string.privacy_lock_configured)
                                    } else {
                                        appString(R.string.privacy_lock_unconfigured)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = lockConfig.isLockEnabled,
                                onCheckedChange = { wantEnabled ->
                                    securityFeedback = null
                                    if (wantEnabled && !lockConfig.hasPinConfigured) {
                                        showPinEditor = true
                                    } else {
                                        scope.launch {
                                            lockManager.setLockEnabled(uid, wantEnabled)
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("privacy_lock_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.Fingerprint,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = appString(R.string.privacy_biometric_toggle),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                Text(
                                    text = if (biometricHardwareReady) {
                                        appString(R.string.privacy_biometric_available)
                                    } else {
                                        appString(R.string.privacy_biometric_unavailable)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = lockConfig.isBiometricEnabled,
                                enabled = biometricHardwareReady && lockConfig.hasPinConfigured,
                                onCheckedChange = { enabled ->
                                    scope.launch { lockManager.setBiometricEnabled(uid, enabled) }
                                },
                                modifier = Modifier.testTag("privacy_biometric_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    showPinEditor = !showPinEditor
                                    securityFeedback = null
                                },
                                modifier = Modifier.testTag("toggle_pin_editor_button")
                            ) {
                                Text(
                                    text = if (lockConfig.hasPinConfigured) {
                                        appString(R.string.privacy_pin_edit)
                                    } else {
                                        appString(R.string.privacy_pin_setup)
                                    }
                                )
                            }

                            if (lockConfig.isLockEnabled) {
                                OutlinedButton(
                                    onClick = onLockNow,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("lock_now_button")
                                ) {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(appString(R.string.privacy_lock_now))
                                }
                            }
                        }

                        AnimatedVisibility(visible = showPinEditor) {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                OutlinedTextField(
                                    value = localPin,
                                    onValueChange = { raw ->
                                        localPin = raw.filter { it.isDigit() }.take(4)
                                        securityFeedback = null
                                    },
                                    label = { Text(appString(R.string.privacy_new_pin)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    trailingIcon = {
                                        IconButton(onClick = { pinVisible = !pinVisible }) {
                                            Icon(
                                                imageVector = if (pinVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                contentDescription = if (pinVisible) appString(R.string.privacy_pin_hide) else appString(R.string.privacy_pin_show)
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("setup_pin_input")
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = confirmPin,
                                    onValueChange = { raw ->
                                        confirmPin = raw.filter { it.isDigit() }.take(4)
                                        securityFeedback = null
                                    },
                                    label = { Text(appString(R.string.privacy_confirm_pin)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("confirm_pin_input")
                                )
                                if (biometricHardwareReady) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = appString(R.string.privacy_enable_biometric_switch),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Switch(
                                            checked = enableBioWithSave,
                                            onCheckedChange = { enableBioWithSave = it }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        when {
                                            localPin.length != 4 -> {
                                                securityFeedbackIsError = true
                                                securityFeedback = resources.getString(R.string.privacy_pin_error_length)
                                            }
                                            localPin != confirmPin -> {
                                                securityFeedbackIsError = true
                                                securityFeedback = resources.getString(R.string.privacy_pin_error_mismatch)
                                            }
                                            else -> {
                                                scope.launch {
                                                    try {
                                                        lockManager.savePinAndEnable(
                                                            uid = uid,
                                                            pin = localPin,
                                                            enableBiometric = enableBioWithSave && biometricHardwareReady
                                                        )
                                                        localPin = ""
                                                        confirmPin = ""
                                                        showPinEditor = false
                                                        securityFeedbackIsError = false
                                                        securityFeedback = resources.getString(R.string.privacy_feedback_saved)
                                                    } catch (_: Exception) {
                                                        securityFeedbackIsError = true
                                                        securityFeedback = resources.getString(R.string.privacy_feedback_invalid)
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("save_lock_pin_button")
                                ) {
                                    Text(appString(R.string.privacy_save_pin))
                                }
                            }
                        }

                        AnimatedVisibility(visible = securityFeedback != null) {
                            Text(
                                text = securityFeedback.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (securityFeedbackIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }
                    }
                }
            }

            // Connected Google Account Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = appString(R.string.account_connected_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = userDisplayName.ifBlank { appString(R.string.default_google_user_name) },
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(appString(R.string.account_sign_out_google))
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    profilePendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { profilePendingDelete = null },
            title = { Text(appString(R.string.profiles_delete_title)) },
            text = {
                Text(appString(R.string.profiles_delete_message, target.name))
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProfile(target)
                        profilePendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(appString(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { profilePendingDelete = null }) {
                    Text(appString(R.string.action_cancel))
                }
            }
        )
    }

    sharePendingLeave?.let { (managed, share) ->
        AlertDialog(
            onDismissRequest = { sharePendingLeave = null },
            title = { Text(appString(R.string.share_leave_title)) },
            text = {
                Text(appString(R.string.share_leave_message, managed.profile.name))
            },
            confirmButton = {
                Button(
                    onClick = {
                        onLeaveSharedProfile(share)
                        sharePendingLeave = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(appString(R.string.share_leave_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { sharePendingLeave = null }) {
                    Text(appString(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun PendingInvitesCard(
    invites: List<ProfileShare>,
    isBusy: Boolean,
    onAccept: (ProfileShare) -> Unit,
    onDecline: (ProfileShare) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.MailOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = appString(R.string.share_pending_invites_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                invites.forEach { invite ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = invite.profileName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = appString(
                                    R.string.share_pending_invite_from,
                                    invite.ownerDisplayName.ifBlank { invite.ownerEmail.orEmpty() },
                                    appString(invite.roleEnum.labelRes)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onDecline(invite) },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("decline_invite_${invite.id}")
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(appString(R.string.share_decline))
                                }
                                Button(
                                    onClick = { onAccept(invite) },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("accept_invite_${invite.id}")
                                ) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(appString(R.string.share_accept))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeModeChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProfileListCard(
    profile: WomanProfile,
    isSelected: Boolean,
    shareCount: Int,
    onSelect: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeColor = remember(profile.avatarColorHex) {
        try {
            Color(profile.avatarColorHex.toColorInt())
        } catch (_: Exception) {
            Color(0xFFD97B93)
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        tonalElevation = if (isSelected) 2.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(badgeColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = profile.name.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = badgeColor
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!profile.relationshipLabel.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = profile.relationshipLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = appString(R.string.profiles_active_cd),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = appString(
                            R.string.profiles_summary_fmt,
                            profile.averageCycleLength.toInt(),
                            profile.averagePeriodLength.toInt(),
                            profile.lutealPhaseLength.toInt()
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (shareCount > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = appString(R.string.share_badge_count, shareCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FilledTonalButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("share_profile_button_${profile.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = appString(R.string.action_share_short),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = appString(R.string.action_edit),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = appString(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SharedProfileListCard(
    managedProfile: ManagedProfile,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onLeave: () -> Unit
) {
    val profile = managedProfile.profile
    val badgeColor = remember(profile.avatarColorHex) {
        try {
            Color(profile.avatarColorHex.toColorInt())
        } catch (_: Exception) {
            Color(0xFFD97B93)
        }
    }
    val ownerLabel = managedProfile.ownerDisplayName
        ?.takeIf { it.isNotBlank() }
        ?: managedProfile.ownerEmail
        ?: appString(R.string.default_user_name)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        tonalElevation = if (isSelected) 2.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = profile.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = badgeColor
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isSelected) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = appString(R.string.profiles_active_cd),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = appString(
                        R.string.share_with_me_owner_fmt,
                        ownerLabel,
                        appString(managedProfile.role.labelRes)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = appString(
                        R.string.profiles_summary_fmt,
                        profile.averageCycleLength.toInt(),
                        profile.averagePeriodLength.toInt(),
                        profile.lutealPhaseLength.toInt()
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onLeave,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("leave_shared_profile_${profile.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ExitToApp,
                    contentDescription = appString(R.string.share_leave_cd),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
