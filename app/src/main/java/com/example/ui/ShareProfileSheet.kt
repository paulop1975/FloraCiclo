package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.example.R
import com.example.model.ProfileShare
import com.example.model.ShareRole
import com.example.model.ShareStatus
import com.example.model.WomanProfile

private val EmailPattern = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareProfileSheet(
    profile: WomanProfile,
    shares: List<ProfileShare>,
    ownerDisplayName: String,
    currentUserEmail: String?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onInvite: (email: String, role: ShareRole, onSuccess: () -> Unit) -> Unit,
    onUpdateRole: (ProfileShare, ShareRole) -> Unit,
    onRevoke: (ProfileShare) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var emailInput by remember(profile.id) { mutableStateOf("") }
    var selectedRole by remember(profile.id) { mutableStateOf(ShareRole.VIEWER) }
    var localError by remember(profile.id) { mutableStateOf<String?>(null) }
    var lastInvitedTarget by remember(profile.id) { mutableStateOf<Pair<String, ShareRole>?>(null) }

    val context = LocalContext.current
    val resources = LocalAppResources.current
    val profileShares = remember(shares, profile.id) {
        shares.filter { it.profileId == profile.id }
    }
    val dotColor = remember(profile.avatarColorHex) {
        try {
            Color(profile.avatarColorHex.toColorInt())
        } catch (_: Exception) {
            Color(0xFFD97B93)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = appString(R.string.share_sheet_title, profile.name),
                    style = MaterialTheme.typography.headlineSmall
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = appString(R.string.share_sheet_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = emailInput,
                onValueChange = {
                    if (it.length <= 160) {
                        emailInput = it
                        localError = null
                    }
                },
                label = { Text(appString(R.string.share_email_label)) },
                placeholder = { Text(appString(R.string.share_email_hint)) },
                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(14.dp),
                isError = localError != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("share_email_input")
            )

            if (localError != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = localError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = appString(R.string.share_permission_label),
                style = MaterialTheme.typography.labelMedium
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShareRole.entries.forEach { role ->
                    val selected = selectedRole == role
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedRole = role }
                            .testTag("share_role_${role.name.lowercase()}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (role == ShareRole.VIEWER) Icons.Outlined.Visibility else Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = appString(role.labelRes),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = appString(role.descRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    val normalized = emailInput.trim().lowercase()
                    val selfNormalized = currentUserEmail?.trim()?.lowercase()
                    when {
                        !EmailPattern.matches(normalized) -> {
                            localError = resources.getString(R.string.share_error_invalid_email)
                        }
                        selfNormalized != null && selfNormalized == normalized -> {
                            localError = resources.getString(R.string.share_error_self_email)
                        }
                        else -> {
                            val roleSnapshot = selectedRole
                            onInvite(normalized, roleSnapshot) {
                                emailInput = ""
                                localError = null
                                lastInvitedTarget = normalized to roleSnapshot
                            }
                        }
                    }
                },
                enabled = !isBusy && emailInput.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("send_share_invite_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(appString(R.string.share_send_invite))
            }

            AnimatedVisibility(visible = lastInvitedTarget != null) {
                lastInvitedTarget?.let { (invitedEmail, invitedRole) ->
                    val roleLabel = appString(invitedRole.labelRes)
                    val subject = InviteShareIntentHelper.buildInviteSubject(resources, profile.name)
                    val body = InviteShareIntentHelper.buildInviteBody(
                        resources = resources,
                        ownerName = ownerDisplayName,
                        profileName = profile.name,
                        roleLabel = roleLabel,
                        targetEmail = invitedEmail
                    )

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                            .testTag("share_post_invite_card")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = appString(R.string.share_invite_ready_title, invitedEmail),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = appString(R.string.share_invite_ready_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        InviteShareIntentHelper.openWhatsAppInvite(
                                            context = context,
                                            resources = resources,
                                            subject = subject,
                                            body = body
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("share_whatsapp_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Chat,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = appString(R.string.share_send_whatsapp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        InviteShareIntentHelper.openEmailInvite(
                                            context = context,
                                            resources = resources,
                                            targetEmail = invitedEmail,
                                            subject = subject,
                                            body = body
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("share_email_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Email,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = appString(R.string.share_send_email),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            TextButton(
                                onClick = {
                                    InviteShareIntentHelper.openChooserInvite(
                                        context = context,
                                        resources = resources,
                                        subject = subject,
                                        body = body
                                    )
                                },
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .minimumInteractiveComponentSize()
                                    .testTag("share_other_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(appString(R.string.share_send_other))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = appString(R.string.share_people_with_access, profileShares.size),
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (profileShares.isEmpty()) {
                Text(
                    text = appString(R.string.share_no_people_yet),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    profileShares.forEach { share ->
                        val roleLabel = appString(share.roleEnum.labelRes)
                        val subject = InviteShareIntentHelper.buildInviteSubject(resources, profile.name)
                        val body = InviteShareIntentHelper.buildInviteBody(
                            resources = resources,
                            ownerName = ownerDisplayName,
                            profileName = profile.name,
                            roleLabel = roleLabel,
                            targetEmail = share.targetEmail
                        )
                        ShareRecipientRow(
                            share = share,
                            isBusy = isBusy,
                            onSendWhatsApp = {
                                InviteShareIntentHelper.openWhatsAppInvite(
                                    context = context,
                                    resources = resources,
                                    subject = subject,
                                    body = body
                                )
                            },
                            onSendEmail = {
                                InviteShareIntentHelper.openEmailInvite(
                                    context = context,
                                    resources = resources,
                                    targetEmail = share.targetEmail,
                                    subject = subject,
                                    body = body
                                )
                            },
                            onSendOther = {
                                InviteShareIntentHelper.openChooserInvite(
                                    context = context,
                                    resources = resources,
                                    subject = subject,
                                    body = body
                                )
                            },
                            onToggleRole = { newRole -> onUpdateRole(share, newRole) },
                            onRevoke = { onRevoke(share) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ShareRecipientRow(
    share: ProfileShare,
    isBusy: Boolean,
    onSendWhatsApp: () -> Unit,
    onSendEmail: () -> Unit,
    onSendOther: () -> Unit,
    onToggleRole: (ShareRole) -> Unit,
    onRevoke: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = share.memberDisplayName?.takeIf { it.isNotBlank() } ?: share.targetEmail,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!share.memberDisplayName.isNullOrBlank()) {
                        Text(
                            text = share.targetEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val statusText = if (share.statusEnum == ShareStatus.ACTIVE) {
                        appString(R.string.share_status_badge_active)
                    } else {
                        appString(R.string.share_status_badge_pending)
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (share.statusEnum == ShareStatus.ACTIVE) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (share.statusEnum == ShareStatus.ACTIVE) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                if (share.statusEnum == ShareStatus.PENDING) {
                    IconButton(
                        onClick = onSendOther,
                        enabled = !isBusy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("resend_share_invite_${share.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = appString(R.string.share_resend_invite_cd),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                IconButton(
                    onClick = onRevoke,
                    enabled = !isBusy,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonRemove,
                        contentDescription = appString(R.string.share_revoke_cd),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShareRole.entries.forEach { roleOption ->
                    FilterChip(
                        selected = share.roleEnum == roleOption,
                        enabled = !isBusy,
                        onClick = {
                            if (share.roleEnum != roleOption) {
                                onToggleRole(roleOption)
                            }
                        },
                        label = { Text(appString(roleOption.labelRes)) }
                    )
                }
            }

            if (share.statusEnum == ShareStatus.PENDING) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSendWhatsApp,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("row_whatsapp_${share.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = appString(R.string.share_send_whatsapp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onSendEmail,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("row_email_${share.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Email,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = appString(R.string.share_send_email),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
