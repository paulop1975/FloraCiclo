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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.model.CycleCalculator
import com.example.model.CycleEntry
import com.example.model.CycleOverview
import com.example.model.CyclePhase
import com.example.model.ManagedProfile
import com.example.model.SimpleDate
import com.example.model.TpmEntry
import com.example.model.WomanProfile
import com.example.model.localizeSymptom
import com.example.ui.theme.LocalFloraPhaseColors

private sealed interface TodayHistoryItem {
    val sortEpochDay: Long
    val key: String

    data class PeriodItem(val entry: CycleEntry) : TodayHistoryItem {
        override val sortEpochDay: Long get() = entry.startDateEpochDay
        override val key: String get() = "cycle_${entry.id}"
    }

    data class TpmItem(val entry: TpmEntry) : TodayHistoryItem {
        override val sortEpochDay: Long get() = entry.startDateEpochDay
        override val key: String get() = "tpm_${entry.id}"
    }
}

@Composable
fun TodayScreen(
    profilesState: UiState<List<ManagedProfile>>,
    selectedManagedProfile: ManagedProfile?,
    cyclesState: UiState<List<CycleEntry>>,
    tpmEntriesState: UiState<List<TpmEntry>>,
    currentLanguage: AppLanguage,
    onCreateProfileClick: () -> Unit,
    onSwipeNextProfile: () -> Unit,
    onSwipePreviousProfile: () -> Unit,
    onLogPeriodClick: () -> Unit,
    onEndPeriodClick: (CycleEntry) -> Unit,
    onEditCycleClick: (CycleEntry) -> Unit,
    onDeleteCycleClick: (CycleEntry) -> Unit,
    onLogTpmClick: () -> Unit,
    onEndTpmClick: (TpmEntry) -> Unit,
    onEditTpmClick: (TpmEntry) -> Unit,
    onDeleteTpmClick: (TpmEntry) -> Unit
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
        label = "today_swipe_offset"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("today_profile_pager")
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
                        label = "today_profile_transition"
                    ) { pageKey ->
                        val pageIndex = profiles.indexOfFirst { it.stableKey == pageKey }.coerceAtLeast(0)
                        val pageProfile = profiles.getOrNull(pageIndex) ?: selectedManagedProfile
                        val cycles = (cyclesState as? UiState.Success)?.data ?: emptyList()
                        val tpmEntries = (tpmEntriesState as? UiState.Success)?.data ?: emptyList()
                        val overview = remember(pageProfile.profile, cycles, tpmEntries) {
                            CycleCalculator.computeOverview(
                                profile = pageProfile.profile,
                                cycles = cycles,
                                tpmEntries = tpmEntries
                            )
                        }
                        TodayContent(
                            managedProfile = pageProfile,
                            profileCount = profiles.size,
                            activeProfileIndex = pageIndex,
                            cyclesState = cyclesState,
                            tpmEntriesState = tpmEntriesState,
                            overview = overview,
                            currentLanguage = currentLanguage,
                            onLogPeriodClick = onLogPeriodClick,
                            onEndPeriodClick = onEndPeriodClick,
                            onEditCycleClick = onEditCycleClick,
                            onDeleteCycleClick = onDeleteCycleClick,
                            onLogTpmClick = onLogTpmClick,
                            onEndTpmClick = onEndTpmClick,
                            onEditTpmClick = onEditTpmClick,
                            onDeleteTpmClick = onDeleteTpmClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayContent(
    managedProfile: ManagedProfile,
    profileCount: Int,
    activeProfileIndex: Int,
    cyclesState: UiState<List<CycleEntry>>,
    tpmEntriesState: UiState<List<TpmEntry>>,
    overview: CycleOverview,
    currentLanguage: AppLanguage,
    onLogPeriodClick: () -> Unit,
    onEndPeriodClick: (CycleEntry) -> Unit,
    onEditCycleClick: (CycleEntry) -> Unit,
    onDeleteCycleClick: (CycleEntry) -> Unit,
    onLogTpmClick: () -> Unit,
    onEndTpmClick: (TpmEntry) -> Unit,
    onEditTpmClick: (TpmEntry) -> Unit,
    onDeleteTpmClick: (TpmEntry) -> Unit
) {
    val profile = managedProfile.profile
    val canEdit = managedProfile.canEditCycles
    val cycles = (cyclesState as? UiState.Success)?.data ?: emptyList()
    val tpmEntries = (tpmEntriesState as? UiState.Success)?.data ?: emptyList()
    val historyItems = remember(cycles, tpmEntries) {
        (cycles.map { TodayHistoryItem.PeriodItem(it) } + tpmEntries.map { TodayHistoryItem.TpmItem(it) })
            .sortedWith(
                compareByDescending<TodayHistoryItem> { it.sortEpochDay }
                    .thenBy { if (it is TodayHistoryItem.PeriodItem) 0 else 1 }
            )
    }
    val phasePalette = LocalFloraPhaseColors.current
    val monthNames = appStringArray(R.array.month_names)

    LazyColumn(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!managedProfile.ownedByCurrentUser) {
            item {
                val ownerLabel = managedProfile.ownerDisplayName
                    ?.takeIf { it.isNotBlank() }
                    ?: managedProfile.ownerEmail
                    ?: appString(R.string.default_user_name)
                val roleLabel = appString(managedProfile.role.labelRes)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = appString(R.string.share_banner_shared_fmt, ownerLabel, roleLabel),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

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
                            .testTag("today_profile_dots")
                    ) {
                        repeat(profileCount) { index ->
                            val isActive = index == activeProfileIndex
                            val dotWidth by animateDpAsState(
                                targetValue = if (isActive) 18.dp else 6.dp,
                                animationSpec = spring(stiffness = 500f),
                                label = "profile_dot_width"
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
                CycleHeroCard(
                    profile = profile,
                    overview = overview,
                    canEdit = canEdit,
                    onLogPeriodClick = onLogPeriodClick,
                    onEndPeriodClick = onEndPeriodClick,
                    onLogTpmClick = onLogTpmClick,
                    onEndTpmClick = onEndTpmClick
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PredictionCard(
                    title = appString(R.string.today_next_period),
                    icon = Icons.Outlined.WaterDrop,
                    containerColor = phasePalette.menstruationFill,
                    iconBadgeBg = phasePalette.iconBadgeBg,
                    accentColor = phasePalette.menstruationStrong,
                    primaryValue = overview.nextPeriodStartEpochDay?.let {
                        SimpleDate.fromEpochDay(it).formatShortLocalized(monthNames)
                    } ?: appString(R.string.today_undefined),
                    secondaryValue = overview.daysUntilNextPeriod?.let {
                        when (it) {
                            0 -> appString(R.string.today_expected_today)
                            1 -> appString(R.string.today_days_left_one)
                            else -> appString(R.string.today_days_left_many, it)
                        }
                    } ?: appString(R.string.today_log_last_start),
                    modifier = Modifier.weight(1f)
                )

                PredictionCard(
                    title = appString(R.string.today_ovulation_est),
                    icon = Icons.Outlined.AutoAwesome,
                    containerColor = phasePalette.ovulationFill,
                    iconBadgeBg = phasePalette.iconBadgeBg,
                    accentColor = phasePalette.ovulationStrong,
                    primaryValue = overview.ovulationEpochDay?.let {
                        SimpleDate.fromEpochDay(it).formatShortLocalized(monthNames)
                    } ?: appString(R.string.today_undefined),
                    secondaryValue = overview.daysUntilOvulation?.let {
                        when {
                            it == 0 -> appString(R.string.today_ovulation_peak_today)
                            it > 0 -> appString(R.string.today_ovulation_in_days, it)
                            else -> appString(R.string.today_ovulation_days_ago, -it)
                        }
                    } ?: appString(R.string.today_waiting_first_log),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (overview.fertileWindowStartEpochDay != null && overview.fertileWindowEndEpochDay != null) {
            item {
                FertileWindowBanner(
                    startEpochDay = overview.fertileWindowStartEpochDay,
                    endEpochDay = overview.fertileWindowEndEpochDay,
                    isFertileToday = overview.isInFertileWindowToday,
                    cycleLength = overview.effectiveCycleLength,
                    periodLength = overview.effectivePeriodLength,
                    monthNames = monthNames
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = appString(R.string.today_cycle_history),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = appString(R.string.today_logs_count, historyItems.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val isHistoryLoading = cyclesState is UiState.Loading && tpmEntriesState is UiState.Loading
        val historyError = (cyclesState as? UiState.Error)?.message ?: (tpmEntriesState as? UiState.Error)?.message

        if (isHistoryLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
        } else {
            if (historyError != null) {
                item { ErrorBanner(historyError) }
            }
            if (historyItems.isEmpty() && historyError == null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = appString(R.string.today_no_periods_for, profile.name),
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = appString(R.string.today_no_periods_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(historyItems, key = { it.key }) { item ->
                    when (item) {
                        is TodayHistoryItem.PeriodItem -> {
                            CycleHistoryItemCard(
                                entry = item.entry,
                                defaultPeriodLength = overview.effectivePeriodLength,
                                monthNames = monthNames,
                                languageTag = currentLanguage.tag,
                                canEdit = canEdit,
                                onEdit = { onEditCycleClick(item.entry) },
                                onDelete = { onDeleteCycleClick(item.entry) }
                            )
                        }
                        is TodayHistoryItem.TpmItem -> {
                            TpmHistoryItemCard(
                                entry = item.entry,
                                monthNames = monthNames,
                                languageTag = currentLanguage.tag,
                                canEdit = canEdit,
                                onEdit = { onEditTpmClick(item.entry) },
                                onDelete = { onDeleteTpmClick(item.entry) }
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun CycleHeroCard(
    profile: WomanProfile,
    overview: CycleOverview,
    canEdit: Boolean,
    onLogPeriodClick: () -> Unit,
    onEndPeriodClick: (CycleEntry) -> Unit,
    onLogTpmClick: () -> Unit,
    onEndTpmClick: (TpmEntry) -> Unit
) {
    val (badgeBg, badgeFg) = phaseColors(overview.currentPhase)
    val gradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        )
    )

    Card(
        shape = RoundedCornerShape(28.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = badgeBg
            ) {
                Text(
                    text = appString(overview.currentPhase.titleRes),
                    style = MaterialTheme.typography.labelLarge,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            if (overview.activeTpmDayNumber != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Spa,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = appString(R.string.today_tpm_active_day, overview.activeTpmDayNumber),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Box(
                modifier = Modifier.size(168.dp),
                contentAlignment = Alignment.Center
            ) {
                val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                val progressFraction = if (overview.currentCycleDay != null && overview.effectiveCycleLength > 0) {
                    (overview.currentCycleDay.toFloat() / overview.effectiveCycleLength.toFloat()).coerceIn(0.05f, 1f)
                } else 0f

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 13.dp.toPx()
                    val pad = stroke / 2f
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    if (progressFraction > 0f) {
                        drawArc(
                            color = badgeFg,
                            startAngle = -90f,
                            sweepAngle = 360f * progressFraction,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (overview.currentCycleDay != null) {
                            appString(R.string.today_day_label, overview.currentCycleDay)
                        } else {
                            profile.name
                        },
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (overview.currentCycleDay != null) {
                            appString(R.string.today_of_days, overview.effectiveCycleLength)
                        } else {
                            appString(R.string.today_avg_cycle_short, overview.effectiveCycleLength)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = appString(overview.currentPhase.subtitleRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (canEdit) {
                Spacer(modifier = Modifier.height(18.dp))

                val openPeriod = overview.openPeriodEntry
                val openTpm = overview.openTpmEntry

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (openPeriod != null) {
                        FilledTonalButton(
                            onClick = { onEndPeriodClick(openPeriod) },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("today_end_period_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = appString(R.string.action_end_period),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    } else {
                        Button(
                            onClick = onLogPeriodClick,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("today_log_period_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = appString(R.string.action_log_period),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }

                    if (openTpm != null) {
                        Button(
                            onClick = { onEndTpmClick(openTpm) },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("today_end_tpm_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = appString(R.string.action_end_tpm),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onLogTpmClick,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("today_log_tpm_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Spa,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = appString(R.string.action_log_tpm),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PredictionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    iconBadgeBg: Color,
    accentColor: Color,
    primaryValue: String,
    secondaryValue: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(iconBadgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = secondaryValue,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FertileWindowBanner(
    startEpochDay: Long,
    endEpochDay: Long,
    isFertileToday: Boolean,
    cycleLength: Int,
    periodLength: Int,
    monthNames: Array<String>
) {
    val phasePalette = LocalFloraPhaseColors.current
    val startStr = SimpleDate.fromEpochDay(startEpochDay).formatShortLocalized(monthNames)
    val endStr = SimpleDate.fromEpochDay(endEpochDay).formatShortLocalized(monthNames)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = phasePalette.fertileFill,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(phasePalette.iconBadgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = phasePalette.fertileStrong,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isFertileToday) {
                        appString(R.string.today_fertile_today_title)
                    } else {
                        appString(R.string.today_fertile_range_title, startStr, endStr)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = phasePalette.fertileStrong
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isFertileToday) {
                        appString(R.string.today_fertile_today_desc, startStr, endStr, cycleLength, periodLength)
                    } else {
                        appString(R.string.today_fertile_range_desc, cycleLength, periodLength)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CycleHistoryItemCard(
    entry: CycleEntry,
    defaultPeriodLength: Int,
    monthNames: Array<String>,
    languageTag: String,
    canEdit: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val phasePalette = LocalFloraPhaseColors.current
    val resources = LocalAppResources.current
    val startStr = SimpleDate.fromEpochDay(entry.startDateEpochDay).formatFullLocalized(monthNames, languageTag)
    val effectiveEnd = entry.endDateEpochDay ?: (entry.startDateEpochDay + defaultPeriodLength - 1)
    val durationDays = (effectiveEnd - entry.startDateEpochDay + 1).toInt().coerceAtLeast(1)
    val flowLabel = appString(entry.flowEnum.labelRes).lowercase()

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(phasePalette.menstruationStrong)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = startStr,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (entry.endDateEpochDay != null) {
                            appString(R.string.today_cycle_duration_logged, durationDays, flowLabel)
                        } else {
                            appString(R.string.today_cycle_duration_est, durationDays, flowLabel)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (canEdit) {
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

            if (entry.symptoms.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entry.symptoms.forEach { symptom ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = localizeSymptom(symptom, resources),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (!entry.notes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = entry.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TpmHistoryItemCard(
    entry: TpmEntry,
    monthNames: Array<String>,
    languageTag: String,
    canEdit: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val resources = LocalAppResources.current
    val startStr = SimpleDate.fromEpochDay(entry.startDateEpochDay).formatFullLocalized(monthNames, languageTag)
    val durationDays = entry.endDateEpochDay?.let { (it - entry.startDateEpochDay + 1).toInt().coerceAtLeast(1) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Spa,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = startStr,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (durationDays != null) {
                            appString(R.string.today_tpm_duration_logged, durationDays)
                        } else {
                            appString(R.string.today_tpm_start_label)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                if (canEdit) {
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

            if (entry.symptoms.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entry.symptoms.forEach { symptom ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = localizeSymptom(symptom, resources),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (!entry.notes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = entry.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun EmptyProfilesState(onCreateProfileClick: () -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(max = 480.dp)
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_profiles),
            contentDescription = appString(R.string.empty_profiles_title),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(210.dp)
                .clip(RoundedCornerShape(28.dp))
        )
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = appString(R.string.empty_profiles_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = appString(R.string.empty_profiles_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onCreateProfileClick,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .height(50.dp)
                .testTag("empty_create_profile_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.PersonAdd,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(appString(R.string.action_add_profile))
        }
    }
}

@Composable
fun ErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
fun phaseColors(phase: CyclePhase): Pair<Color, Color> {
    val palette = LocalFloraPhaseColors.current
    return when (phase) {
        CyclePhase.MENSTRUATION, CyclePhase.PREDICTED_PERIOD -> palette.menstruationFill to palette.menstruationStrong
        CyclePhase.FERTILE -> palette.fertileFill to palette.fertileStrong
        CyclePhase.OVULATION -> palette.ovulationFill to palette.ovulationStrong
        CyclePhase.LUTEAL -> palette.lutealFill to palette.lutealStrong
        CyclePhase.FOLLICULAR, CyclePhase.UNKNOWN -> palette.neutralFill to palette.neutralStrong
    }
}
