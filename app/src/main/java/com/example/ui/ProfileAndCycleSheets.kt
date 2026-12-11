package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.example.R
import com.example.data.AppLanguage
import com.example.model.CycleEntry
import com.example.model.DefaultSymptomOptions
import com.example.model.FlowIntensity
import com.example.model.ProfilePastelColors
import com.example.model.SimpleDate
import com.example.model.TpmEntry
import com.example.model.WomanProfile

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileEditorSheet(
    existingProfile: WomanProfile?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        relationship: String?,
        colorHex: String,
        cycleLen: Int,
        periodLen: Int,
        lutealLen: Int,
        notes: String?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(existingProfile) { mutableStateOf(existingProfile?.name.orEmpty()) }
    var relationship by remember(existingProfile) { mutableStateOf(existingProfile?.relationshipLabel.orEmpty()) }
    var selectedColor by remember(existingProfile) {
        mutableStateOf(existingProfile?.avatarColorHex ?: ProfilePastelColors.first())
    }
    var cycleLength by remember(existingProfile) {
        mutableIntStateOf((existingProfile?.averageCycleLength ?: 28L).toInt())
    }
    var periodLength by remember(existingProfile) {
        mutableIntStateOf((existingProfile?.averagePeriodLength ?: 5L).toInt())
    }
    var lutealLength by remember(existingProfile) {
        mutableIntStateOf((existingProfile?.lutealPhaseLength ?: 14L).toInt())
    }
    var notes by remember(existingProfile) { mutableStateOf(existingProfile?.notes.orEmpty()) }

    val quickTags = listOf(
        appString(R.string.tag_me),
        appString(R.string.tag_daughter),
        appString(R.string.tag_partner),
        appString(R.string.tag_sister),
        appString(R.string.tag_friend)
    )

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
            Text(
                text = if (existingProfile == null) appString(R.string.sheet_profile_new) else appString(R.string.sheet_profile_edit),
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 50) name = it },
                label = { Text(appString(R.string.sheet_profile_name)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(appString(R.string.sheet_profile_relation_opt), style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                quickTags.forEach { tag ->
                    FilterChip(
                        selected = relationship.equals(tag, ignoreCase = true),
                        onClick = { relationship = if (relationship == tag) "" else tag },
                        label = { Text(tag) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = relationship,
                onValueChange = { if (it.length <= 40) relationship = it },
                label = { Text(appString(R.string.sheet_profile_relation_other)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text(appString(R.string.sheet_profile_color), style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfilePastelColors.forEach { hex ->
                    val color = Color(hex.toColorInt())
                    val isSelected = selectedColor.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(color)
                            .then(
                                if (isSelected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            )
                            .clickable { selectedColor = hex }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            NumberStepperRow(
                label = appString(R.string.sheet_profile_cycle_len),
                valueText = appString(R.string.sheet_profile_days_fmt, cycleLength),
                onDecrement = { if (cycleLength > 18) cycleLength-- },
                onIncrement = { if (cycleLength < 60) cycleLength++ }
            )
            Spacer(modifier = Modifier.height(10.dp))
            NumberStepperRow(
                label = appString(R.string.sheet_profile_period_len),
                valueText = appString(R.string.sheet_profile_days_fmt, periodLength),
                onDecrement = { if (periodLength > 1) periodLength-- },
                onIncrement = { if (periodLength < 15) periodLength++ }
            )
            Spacer(modifier = Modifier.height(10.dp))
            NumberStepperRow(
                label = appString(R.string.sheet_profile_luteal_len),
                valueText = appString(R.string.sheet_profile_days_fmt, lutealLength),
                onDecrement = { if (lutealLength > 10) lutealLength-- },
                onIncrement = { if (lutealLength < 18) lutealLength++ }
            )

            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 300) notes = it },
                label = { Text(appString(R.string.sheet_profile_notes)) },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(appString(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        onSave(
                            name,
                            relationship.takeIf { it.isNotBlank() },
                            selectedColor,
                            cycleLength,
                            periodLength,
                            lutealLength,
                            notes.takeIf { it.isNotBlank() }
                        )
                    },
                    enabled = !isSaving && name.trim().isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_profile_button")
                ) {
                    Text(appString(R.string.action_save))
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CycleEditorSheet(
    profileName: String,
    defaultPeriodLength: Int,
    initialStartEpochDay: Long,
    initialEndEpochDay: Long = SimpleDate.todayEpochDay(),
    existingEntry: CycleEntry?,
    isClosingPeriod: Boolean = false,
    currentLanguage: AppLanguage,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        startEpochDay: Long,
        endEpochDay: Long?,
        flow: FlowIntensity,
        symptoms: List<String>,
        notes: String?
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val monthNames = appStringArray(R.array.month_names)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var startEpoch by remember(existingEntry, initialStartEpochDay) {
        mutableLongStateOf(existingEntry?.startDateEpochDay ?: initialStartEpochDay)
    }
    var hasEndDate by remember(existingEntry, isClosingPeriod) {
        mutableStateOf(isClosingPeriod || existingEntry?.endDateEpochDay != null)
    }
    var endEpoch by remember(existingEntry, initialStartEpochDay, initialEndEpochDay, isClosingPeriod) {
        mutableLongStateOf(
            if (isClosingPeriod) {
                initialEndEpochDay.coerceIn(startEpoch, startEpoch + 20L)
            } else {
                existingEntry?.endDateEpochDay ?: (startEpoch + (defaultPeriodLength - 1).coerceAtLeast(0))
            }
        )
    }
    var flow by remember(existingEntry) {
        mutableStateOf(existingEntry?.flowEnum ?: FlowIntensity.MEDIUM)
    }
    var selectedSymptomKeys by remember(existingEntry) {
        val existingMapped = existingEntry?.symptoms?.map { raw ->
            DefaultSymptomOptions.firstOrNull {
                it.key.equals(raw, ignoreCase = true) ||
                    it.legacyLabelPt.equals(raw, ignoreCase = true)
            }?.key ?: raw
        }?.toSet() ?: emptySet()
        mutableStateOf(existingMapped)
    }
    var notes by remember(existingEntry) { mutableStateOf(existingEntry?.notes.orEmpty()) }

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
            Text(
                text = when {
                    isClosingPeriod -> appString(R.string.sheet_cycle_end_mode, profileName)
                    existingEntry == null -> appString(R.string.sheet_cycle_new, profileName)
                    else -> appString(R.string.sheet_cycle_edit, profileName)
                },
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(modifier = Modifier.height(14.dp))

            NumberStepperRow(
                label = appString(R.string.sheet_cycle_start),
                valueText = SimpleDate.fromEpochDay(startEpoch).formatFullLocalized(monthNames, currentLanguage.tag),
                onDecrement = {
                    if (startEpoch > 10000L) {
                        startEpoch--
                        if (endEpoch < startEpoch) endEpoch = startEpoch
                    }
                },
                onIncrement = {
                    if (startEpoch < 40000L) {
                        startEpoch++
                        if (endEpoch < startEpoch) endEpoch = startEpoch
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(appString(R.string.sheet_cycle_has_end), style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = hasEndDate,
                    onCheckedChange = { checked ->
                        hasEndDate = checked
                        if (checked && endEpoch < startEpoch) {
                            endEpoch = startEpoch + (defaultPeriodLength - 1).coerceAtLeast(0)
                        }
                    }
                )
            }

            if (hasEndDate) {
                Spacer(modifier = Modifier.height(8.dp))
                NumberStepperRow(
                    label = appString(R.string.sheet_cycle_end),
                    valueText = SimpleDate.fromEpochDay(endEpoch).formatFullLocalized(monthNames, currentLanguage.tag),
                    onDecrement = { if (endEpoch > startEpoch) endEpoch-- },
                    onIncrement = { if (endEpoch < startEpoch + 20L) endEpoch++ }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(appString(R.string.sheet_cycle_flow), style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowIntensity.entries.forEach { option ->
                    val selected = flow == option
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { flow = option }
                    ) {
                        Text(
                            text = appString(option.labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(appString(R.string.sheet_cycle_symptoms), style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DefaultSymptomOptions.forEach { option ->
                    val isSelected = option.key in selectedSymptomKeys
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedSymptomKeys = if (isSelected) {
                                selectedSymptomKeys - option.key
                            } else {
                                selectedSymptomKeys + option.key
                            }
                        },
                        label = { Text(appString(option.labelRes)) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 300) notes = it },
                label = { Text(appString(R.string.sheet_cycle_notes)) },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(appString(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        onSave(
                            startEpoch,
                            if (hasEndDate) endEpoch.coerceIn(startEpoch, startEpoch + 20L) else null,
                            flow,
                            selectedSymptomKeys.toList(),
                            notes.takeIf { it.isNotBlank() }
                        )
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_cycle_button")
                ) {
                    Text(appString(R.string.action_save))
                }
            }

            if (onDelete != null) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(appString(R.string.sheet_cycle_delete))
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TpmEditorSheet(
    profileName: String,
    initialStartEpochDay: Long,
    initialEndEpochDay: Long = SimpleDate.todayEpochDay(),
    existingEntry: TpmEntry?,
    isClosingTpm: Boolean = false,
    currentLanguage: AppLanguage,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        startEpochDay: Long,
        endEpochDay: Long?,
        symptoms: List<String>,
        notes: String?
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val monthNames = appStringArray(R.array.month_names)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var startEpoch by remember(existingEntry, initialStartEpochDay) {
        mutableLongStateOf(existingEntry?.startDateEpochDay ?: initialStartEpochDay)
    }
    var hasEndDate by remember(existingEntry, isClosingTpm) {
        mutableStateOf(isClosingTpm || existingEntry?.endDateEpochDay != null)
    }
    var endEpoch by remember(existingEntry, initialStartEpochDay, initialEndEpochDay, isClosingTpm) {
        mutableLongStateOf(
            if (isClosingTpm) {
                initialEndEpochDay.coerceIn(startEpoch, startEpoch + 20L)
            } else {
                existingEntry?.endDateEpochDay ?: initialEndEpochDay.coerceIn(startEpoch, startEpoch + 20L)
            }
        )
    }
    var selectedSymptomKeys by remember(existingEntry) {
        val existingMapped = existingEntry?.symptoms?.map { raw ->
            DefaultSymptomOptions.firstOrNull {
                it.key.equals(raw, ignoreCase = true) ||
                    it.legacyLabelPt.equals(raw, ignoreCase = true)
            }?.key ?: raw
        }?.toSet() ?: emptySet()
        mutableStateOf(existingMapped)
    }
    var notes by remember(existingEntry) { mutableStateOf(existingEntry?.notes.orEmpty()) }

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
            Text(
                text = when {
                    isClosingTpm -> appString(R.string.sheet_tpm_end_mode, profileName)
                    existingEntry == null -> appString(R.string.sheet_tpm_new, profileName)
                    else -> appString(R.string.sheet_tpm_edit, profileName)
                },
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = appString(R.string.today_tpm_optional_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            NumberStepperRow(
                label = appString(R.string.sheet_tpm_start),
                valueText = SimpleDate.fromEpochDay(startEpoch).formatFullLocalized(monthNames, currentLanguage.tag),
                onDecrement = {
                    if (startEpoch > 10000L) {
                        startEpoch--
                        endEpoch = endEpoch.coerceIn(startEpoch, startEpoch + 20L)
                    }
                },
                onIncrement = {
                    if (startEpoch < 40000L) {
                        startEpoch++
                        endEpoch = endEpoch.coerceIn(startEpoch, startEpoch + 20L)
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(appString(R.string.sheet_cycle_has_end), style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = hasEndDate,
                    onCheckedChange = { checked ->
                        hasEndDate = checked
                        if (checked) {
                            endEpoch = endEpoch.coerceIn(startEpoch, startEpoch + 20L)
                        }
                    },
                    modifier = Modifier.testTag("tpm_has_end_switch")
                )
            }

            if (hasEndDate) {
                Spacer(modifier = Modifier.height(8.dp))
                NumberStepperRow(
                    label = appString(R.string.sheet_tpm_end),
                    valueText = SimpleDate.fromEpochDay(endEpoch).formatFullLocalized(monthNames, currentLanguage.tag),
                    onDecrement = { if (endEpoch > startEpoch) endEpoch-- },
                    onIncrement = { if (endEpoch < startEpoch + 20L) endEpoch++ }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(appString(R.string.sheet_cycle_symptoms), style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DefaultSymptomOptions.forEach { option ->
                    val isSelected = option.key in selectedSymptomKeys
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedSymptomKeys = if (isSelected) {
                                selectedSymptomKeys - option.key
                            } else {
                                selectedSymptomKeys + option.key
                            }
                        },
                        label = { Text(appString(option.labelRes)) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 300) notes = it },
                label = { Text(appString(R.string.sheet_cycle_notes)) },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(appString(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        onSave(
                            startEpoch,
                            if (hasEndDate) endEpoch.coerceIn(startEpoch, startEpoch + 20L) else null,
                            selectedSymptomKeys.toList(),
                            notes.takeIf { it.isNotBlank() }
                        )
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_tpm_button")
                ) {
                    Text(appString(R.string.action_save))
                }
            }

            if (onDelete != null) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(appString(R.string.sheet_tpm_delete))
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun NumberStepperRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Outlined.Remove, contentDescription = appString(R.string.action_decrease))
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onIncrement,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = appString(R.string.action_increase))
                }
            }
        }
    }
}
