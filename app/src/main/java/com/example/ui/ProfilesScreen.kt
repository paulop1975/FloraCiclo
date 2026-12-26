package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.example.R
import com.example.model.ManagedProfile
import com.example.model.ProfileShare
import com.example.model.WomanProfile

@Composable
fun ProfilesScreen(
    profilesState: UiState<List<ManagedProfile>>,
    selectedProfileKey: String?,
    pendingInvites: List<ProfileShare>,
    outgoingShares: List<ProfileShare>,
    incomingActiveShares: List<ProfileShare>,
    isManagingShare: Boolean,
    onSelectProfile: (ManagedProfile) -> Unit,
    onAddProfileClick: () -> Unit,
    onEditProfileClick: (WomanProfile) -> Unit,
    onShareProfileClick: (WomanProfile) -> Unit,
    onDeleteProfile: (WomanProfile) -> Unit,
    onAcceptInvite: (ProfileShare) -> Unit,
    onDeclineInvite: (ProfileShare) -> Unit,
    onLeaveSharedProfile: (ProfileShare) -> Unit
) {
    var profilePendingDelete by remember { mutableStateOf<WomanProfile?>(null) }
    var sharePendingLeave by remember { mutableStateOf<Pair<ManagedProfile, ProfileShare>?>(null) }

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
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (shareCount > 0) {
                    Text(
                        text = appString(R.string.share_badge_count, shareCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("share_profile_button_${profile.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = appString(R.string.share_button_cd),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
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
