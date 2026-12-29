package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.model.CycleCalculator
import com.example.model.CycleEntry
import com.example.model.CyclePhase
import com.example.model.ManagedProfile
import com.example.model.SimpleDate
import com.example.model.TpmEntry
import com.example.model.localizeSymptom
import com.example.ui.theme.LocalFloraPhaseColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    profilesState: UiState<List<ManagedProfile>>,
    selectedManagedProfile: ManagedProfile?,
    cyclesState: UiState<List<CycleEntry>>,
    tpmEntriesState: UiState<List<TpmEntry>>,
    currentMonth: Pair<Int, Int>,
    selectedDayEpochDay: Long,
    currentLanguage: AppLanguage,
    onSelectDay: (Long) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onCreateProfileClick: () -> Unit,
    onSwipeNextProfile: () -> Unit,
    onSwipePreviousProfile: () -> Unit,
    onLogPeriodForDay: (Long) -> Unit,
    onEndPeriodForDay: (CycleEntry, Long) -> Unit,
    onEditCycleEntry: (CycleEntry) -> Unit,
    onLogTpmForDay: (Long) -> Unit,
    onEndTpmForDay: (TpmEntry, Long) -> Unit,
    onEditTpmEntry: (TpmEntry) -> Unit
) {
    val profiles = (profilesState as? UiState.Success)?.data ?: emptyList()
    val canSwipeProfiles = profiles.size > 1 && selectedManagedProfile != null
    val swipeThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    val maxVisualDragPx = with(LocalDensity.current) { 96.dp.toPx() }

    var rawDragOffsetPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var swipeDirectionHint by remember { mutableIntStateOf(0) }

    val latestNext by rememberUpdatedState(onSwipeNextProfile)
    val latestPrev by rememberUpdatedState(onSwipePreviousProfile)

    LaunchedEffect(selectedManagedProfile?.stableKey) {
        swipeDirectionHint = 0
    }

    val animatedDragOffsetPx by animateFloatAsState(
        targetValue = if (isDragging) rawDragOffsetPx else 0f,
        animationSpec = spring(stiffness = 600f),
        label = "calendar_swipe_offset"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("calendar_profile_pager")
            .then(
                if (canSwipeProfiles) {
                    Modifier.pointerInput(canSwipeProfiles, swipeThresholdPx) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isDragging = true
                                rawDragOffsetPx = 0f
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                rawDragOffsetPx = (rawDragOffsetPx + dragAmount)
                                    .coerceIn(-maxVisualDragPx, maxVisualDragPx)
                            },
                            onDragCancel = {
                                isDragging = false
                                rawDragOffsetPx = 0f
                            },
                            onDragEnd = {
                                val delta = rawDragOffsetPx
                                isDragging = false
                                rawDragOffsetPx = 0f
                                when {
                                    delta <= -swipeThresholdPx -> {
                                        swipeDirectionHint = 1
                                        latestNext()
                                    }
                                    delta >= swipeThresholdPx -> {
                                        swipeDirectionHint = -1
                                        latestPrev()
                                    }
                                }
                            }
                        )
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        when (profilesState) {
            UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                ErrorBanner(message = profilesState.message)
            }
            is UiState.Success -> {
                if (selectedManagedProfile == null) {
                    EmptyProfilesState(onCreateProfileClick = onCreateProfileClick)
                } else {
                    AnimatedContent(
                        targetState = selectedManagedProfile.stableKey,
                        transitionSpec = {
                            val initialIdx = profiles.indexOfFirst { it.stableKey == initialState }
                            val targetIdx = profiles.indexOfFirst { it.stableKey == targetState }
                            val direction = when {
                                swipeDirectionHint != 0 -> swipeDirectionHint
                                initialIdx >= 0 && targetIdx >= 0 && targetIdx != initialIdx -> {
                                    if (targetIdx > initialIdx) 1 else -1
                                }
                                else -> 1
                            }
                            (slideInHorizontally(animationSpec = tween(220)) { width -> direction * (width / 3) } +
                                fadeIn(animationSpec = tween(200)))
                                .togetherWith(
                                    slideOutHorizontally(animationSpec = tween(220)) { width -> -direction * (width / 3) } +
                                        fadeOut(animationSpec = tween(160))
                                )
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = animatedDragOffsetPx * 0.45f
                            },
                        label = "calendar_profile_transition"
                    ) { pageKey ->
                        val pageIndex = profiles.indexOfFirst { it.stableKey == pageKey }.coerceAtLeast(0)
                        val pageProfile = profiles.getOrNull(pageIndex) ?: selectedManagedProfile
                        CalendarContent(
                            selectedManagedProfile = pageProfile,
                            profileCount = profiles.size,
                            activeProfileIndex = pageIndex,
                            cyclesState = cyclesState,
                            tpmEntriesState = tpmEntriesState,
                            currentMonth = currentMonth,
                            selectedDayEpochDay = selectedDayEpochDay,
                            currentLanguage = currentLanguage,
                            onSelectDay = onSelectDay,
                            onPreviousMonth = onPreviousMonth,
                            onNextMonth = onNextMonth,
                            onJumpToToday = onJumpToToday,
                            onLogPeriodForDay = onLogPeriodForDay,
                            onEndPeriodForDay = onEndPeriodForDay,
                            onEditCycleEntry = onEditCycleEntry,
                            onLogTpmForDay = onLogTpmForDay,
                            onEndTpmForDay = onEndTpmForDay,
                            onEditTpmEntry = onEditTpmEntry
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarContent(
    selectedManagedProfile: ManagedProfile,
    profileCount: Int,
    activeProfileIndex: Int,
    cyclesState: UiState<List<CycleEntry>>,
    tpmEntriesState: UiState<List<TpmEntry>>,
    currentMonth: Pair<Int, Int>,
    selectedDayEpochDay: Long,
    currentLanguage: AppLanguage,
    onSelectDay: (Long) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onLogPeriodForDay: (Long) -> Unit,
    onEndPeriodForDay: (CycleEntry, Long) -> Unit,
    onEditCycleEntry: (CycleEntry) -> Unit,
    onLogTpmForDay: (Long) -> Unit,
    onEndTpmForDay: (TpmEntry, Long) -> Unit,
    onEditTpmEntry: (TpmEntry) -> Unit
) {
    val selectedProfile = selectedManagedProfile.profile
    val canEdit = selectedManagedProfile.canEditCycles

    val resources = LocalAppResources.current
    val monthNames = appStringArray(R.array.month_names)
    val weekdaysShort = appStringArray(R.array.weekdays_short)
    val cycles = (cyclesState as? UiState.Success)?.data ?: emptyList()
    val tpmEntries = (tpmEntriesState as? UiState.Success)?.data ?: emptyList()
    val (year, month) = currentMonth
    val todayEpoch = remember { SimpleDate.todayEpochDay() }
    val daysInMonth = SimpleDate.daysInMonth(year, month)
    val firstDayEpoch = SimpleDate(year, month, 1).toEpochDay()
    val leadingBlanks = SimpleDate.dayOfWeekIso(firstDayEpoch) - 1 // Monday=0 .. Sunday=6

    val dayEvaluations = remember(selectedProfile, cycles, tpmEntries, year, month) {
        (1..daysInMonth).map { day ->
            val epoch = SimpleDate(year, month, day).toEpochDay()
            day to CycleCalculator.evaluateDay(selectedProfile, cycles, epoch, tpmEntries)
        }
    }

    val selectedEval = remember(selectedProfile, cycles, tpmEntries, selectedDayEpochDay) {
        CycleCalculator.evaluateDay(selectedProfile, cycles, selectedDayEpochDay, tpmEntries)
    }
    val openEntries = remember(cycles, tpmEntries, selectedDayEpochDay) {
        CycleCalculator.findOpenEntriesForDay(cycles, tpmEntries, selectedDayEpochDay)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (profileCount > 1) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(bottom = 10.dp)
                                .testTag("calendar_profile_dots")
                        ) {
                            repeat(profileCount) { index ->
                                val isActive = index == activeProfileIndex
                                val dotWidth by animateDpAsState(
                                    targetValue = if (isActive) 18.dp else 6.dp,
                                    animationSpec = spring(stiffness = 500f),
                                    label = "calendar_profile_dot_width"
                                )
                                Box(
                                    modifier = Modifier
                                        .width(dotWidth)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isActive) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        )
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = onPreviousMonth,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("calendar_prev_month")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = appString(R.string.calendar_prev_month)
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${monthNames.getOrElse(month - 1) { "" }} $year",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(onClick = onJumpToToday) {
                                    Icon(
                                        imageVector = Icons.Outlined.Today,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(appString(R.string.calendar_jump_today), style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            IconButton(
                                onClick = onNextMonth,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("calendar_next_month")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = appString(R.string.calendar_next_month)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth()) {
                            weekdaysShort.forEach { dayName ->
                                Text(
                                    text = dayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val totalCells = leadingBlanks + daysInMonth
                        val rows = (totalCells + 6) / 7
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (row in 0 until rows) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    for (col in 0 until 7) {
                                        val index = row * 7 + col
                                        val dayNum = index - leadingBlanks + 1
                                        if (dayNum in 1..daysInMonth) {
                                            val eval = dayEvaluations[dayNum - 1].second
                                            CalendarDayCell(
                                                dayNumber = dayNum,
                                                phase = eval.phase,
                                                isTpmActive = eval.isTpmActive,
                                                isTpmStart = eval.loggedTpmEntry != null,
                                                isToday = eval.epochDay == todayEpoch,
                                                isSelected = eval.epochDay == selectedDayEpochDay,
                                                onClick = { onSelectDay(eval.epochDay) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        val phasePalette = LocalFloraPhaseColors.current
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LegendDot(color = phasePalette.menstruationStrong, fill = phasePalette.menstruationFill, label = appString(R.string.calendar_legend_period))
                            LegendDot(color = phasePalette.menstruationStrong, fill = Color.Transparent, label = appString(R.string.calendar_legend_predicted), isOutlined = true)
                            LegendDot(color = phasePalette.fertileStrong, fill = phasePalette.fertileFill, label = appString(R.string.calendar_legend_fertile))
                            LegendDot(color = phasePalette.ovulationStrong, fill = phasePalette.ovulationFill, label = appString(R.string.calendar_legend_ovulation))
                            LegendDot(color = MaterialTheme.colorScheme.tertiary, fill = MaterialTheme.colorScheme.tertiaryContainer, label = appString(R.string.calendar_legend_tpm))
                        }
                    }
                }
            }
            }

            item {
                val dateLabel = SimpleDate.fromEpochDay(selectedDayEpochDay).formatFullLocalized(monthNames, currentLanguage.tag)
                val (badgeBg, badgeFg) = phaseColors(selectedEval.phase)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dateLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (selectedEval.cycleDay != null) {
                                    Text(
                                        text = appString(R.string.calendar_cycle_day_n, selectedEval.cycleDay),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = badgeBg
                            ) {
                                Text(
                                    text = appString(selectedEval.phase.titleRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = badgeFg,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = appString(selectedEval.phase.subtitleRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val logged = selectedEval.loggedEntry
                        if (logged != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val localizedSymptoms = logged.symptoms.map { localizeSymptom(it, resources) }
                            Text(
                                text = appString(R.string.calendar_flow_prefix, appString(logged.flowEnum.labelRes)) +
                                    if (localizedSymptoms.isNotEmpty()) " · ${localizedSymptoms.joinToString(", ")}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        val loggedTpm = selectedEval.loggedTpmEntry
                        if (loggedTpm != null || selectedEval.isTpmActive) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Spa,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                val tpmLabel = if (loggedTpm != null) {
                                    val tpmSymptoms = loggedTpm.symptoms.map { localizeSymptom(it, resources) }
                                    val baseLabel = loggedTpm.endDateEpochDay?.let { endDay ->
                                        val duration = (endDay - loggedTpm.startDateEpochDay + 1).toInt().coerceAtLeast(1)
                                        appString(R.string.today_tpm_duration_logged, duration)
                                    } ?: appString(R.string.calendar_tpm_logged)
                                    baseLabel +
                                        if (tpmSymptoms.isNotEmpty()) " · ${tpmSymptoms.joinToString(", ")}" else ""
                                } else {
                                    appString(R.string.calendar_tpm_active)
                                }
                                Text(
                                    text = tpmLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            if (!loggedTpm?.notes.isNullOrBlank()) {
                                Text(
                                    text = loggedTpm?.notes.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 22.dp, top = 2.dp)
                                )
                            }
                        }

                        if (canEdit) {
                            Spacer(modifier = Modifier.height(14.dp))
                            val openPeriod = openEntries.openPeriodEntry
                            val openTpm = openEntries.openTpmEntry
                            val editableTpm = loggedTpm ?: selectedEval.activeTpmEntry

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                when {
                                    openPeriod != null -> {
                                        FilledTonalButton(
                                            onClick = { onEndPeriodForDay(openPeriod, selectedDayEpochDay) },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("calendar_end_period_button")
                                        ) {
                                            Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = appString(R.string.action_end_period),
                                                textAlign = TextAlign.Center,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                    logged != null -> {
                                        OutlinedButton(
                                            onClick = { onEditCycleEntry(logged) },
                                            shape = RoundedCornerShape(14.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("calendar_edit_period_button")
                                        ) {
                                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = appString(R.string.calendar_edit_period),
                                                textAlign = TextAlign.Center,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                    else -> {
                                        Button(
                                            onClick = { onLogPeriodForDay(selectedDayEpochDay) },
                                            shape = RoundedCornerShape(14.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("calendar_log_day_button")
                                        ) {
                                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = appString(R.string.action_log_period),
                                                textAlign = TextAlign.Center,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                }

                                when {
                                    openTpm != null -> {
                                        Button(
                                            onClick = { onEndTpmForDay(openTpm, selectedDayEpochDay) },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.tertiary,
                                                contentColor = MaterialTheme.colorScheme.onTertiary
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("calendar_end_tpm_button")
                                        ) {
                                            Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = appString(R.string.action_end_tpm),
                                                textAlign = TextAlign.Center,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                    editableTpm != null -> {
                                        OutlinedButton(
                                            onClick = { onEditTpmEntry(editableTpm) },
                                            shape = RoundedCornerShape(14.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("calendar_log_tpm_button")
                                        ) {
                                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = appString(R.string.calendar_edit_tpm),
                                                textAlign = TextAlign.Center,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                    else -> {
                                        FilledTonalButton(
                                            onClick = { onLogTpmForDay(selectedDayEpochDay) },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("calendar_log_tpm_button")
                                        ) {
                                            Icon(Icons.Outlined.Spa, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = appString(R.string.action_log_tpm),
                                                textAlign = TextAlign.Center,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = appString(R.string.share_readonly_calendar_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    phase: CyclePhase,
    isTpmActive: Boolean,
    isTpmStart: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val phasePalette = LocalFloraPhaseColors.current
    val bgColor = when (phase) {
        CyclePhase.MENSTRUATION -> phasePalette.menstruationFill
        CyclePhase.PREDICTED_PERIOD -> phasePalette.predictedPeriodFill
        CyclePhase.FERTILE -> phasePalette.fertileFill
        CyclePhase.OVULATION -> phasePalette.ovulationFill
        else -> Color.Transparent
    }
    val textColor = when (phase) {
        CyclePhase.MENSTRUATION, CyclePhase.PREDICTED_PERIOD -> phasePalette.menstruationStrong
        CyclePhase.FERTILE -> phasePalette.fertileStrong
        CyclePhase.OVULATION -> phasePalette.ovulationStrong
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderStroke = when {
        isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        phase == CyclePhase.PREDICTED_PERIOD -> BorderStroke(1.2.dp, phasePalette.menstruationStrong.copy(alpha = 0.6f))
        isToday -> BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline)
        else -> null
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(bgColor)
            .then(if (borderStroke != null) Modifier.border(borderStroke, CircleShape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = dayNumber.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected || isToday || phase == CyclePhase.OVULATION) FontWeight.Bold else FontWeight.Medium,
                color = textColor
            )
            if (phase == CyclePhase.OVULATION || isTpmActive || isTpmStart) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (phase == CyclePhase.OVULATION) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(phasePalette.ovulationStrong)
                        )
                    }
                    if (isTpmActive || isTpmStart) {
                        Box(
                            modifier = Modifier
                                .size(if (isTpmStart) 5.dp else 4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    fill: Color,
    label: String,
    isOutlined: Boolean = false
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(fill)
                .then(
                    if (isOutlined) Modifier.border(1.2.dp, color, CircleShape)
                    else Modifier.border(0.8.dp, color.copy(alpha = 0.3f), CircleShape)
                )
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
