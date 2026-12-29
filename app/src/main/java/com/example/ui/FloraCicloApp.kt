package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.BuildConfig
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.EmailVerificationScreen
import com.example.auth.PrivacyLockScreen
import com.example.auth.hasGoogleProvider
import com.example.auth.hasPasswordProvider
import com.example.auth.signOut
import com.example.data.AppLanguage
import com.example.data.AppPreferences
import com.example.data.AppPreferencesManager
import com.example.data.AppThemeMode
import com.example.data.CycleRepository
import com.example.data.PrivacyLockConfig
import com.example.data.PrivacyLockManager
import com.example.model.CycleEntry
import com.example.model.ManagedProfile
import com.example.model.SimpleDate
import com.example.model.TpmEntry
import com.example.model.WomanProfile
import com.example.notifications.InviteNotificationHelper
import com.example.ui.theme.FloraCicloTheme
import com.example.updater.AppReleaseInfo
import com.example.updater.AppUpdateDialog
import com.example.updater.AppUpdateManager
import com.example.updater.UpdateCheckResult
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_TODAY = "today"
const val ROUTE_CALENDAR = "calendar"
const val ROUTE_PROFILES = "profiles"
const val ROUTE_SETTINGS = "settings"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopDestinations = listOf(
    NavDestination(ROUTE_TODAY, R.string.nav_today, Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
    NavDestination(ROUTE_CALENDAR, R.string.nav_calendar, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    NavDestination(ROUTE_PROFILES, R.string.nav_profiles, Icons.Filled.Group, Icons.Outlined.Group),
    NavDestination(ROUTE_SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun FloraCicloApp(
    openInvitesTrigger: Int = 0,
    auth: FirebaseAuth = Firebase.auth
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsManager = remember(context) { AppPreferencesManager(context.applicationContext) }
    val appPreferences by prefsManager.observePreferences()
        .collectAsStateWithLifecycle(initialValue = AppPreferences())

    val localizedResources = rememberLocalizedResources(context, appPreferences.language)
    val isDarkTheme = when (appPreferences.themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    CompositionLocalProvider(LocalAppResources provides localizedResources) {
        FloraCicloTheme(darkTheme = isDarkTheme) {
            var hasCheckedAutoUpdate by rememberSaveable { mutableStateOf(false) }
            var autoAvailableRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }

            LaunchedEffect(Unit) {
                if (!hasCheckedAutoUpdate) {
                    hasCheckedAutoUpdate = true
                    val result = AppUpdateManager.checkForUpdate(
                        currentVersionCode = BuildConfig.VERSION_CODE,
                        currentVersionName = BuildConfig.VERSION_NAME
                    )
                    if (result is UpdateCheckResult.Available) {
                        autoAvailableRelease = result.release
                    }
                }
            }

            var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }

            DisposableEffect(auth) {
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    currentUser = firebaseAuth.currentUser
                }
                auth.addAuthStateListener(listener)
                onDispose { auth.removeAuthStateListener(listener) }
            }

            var emailVerificationTick by remember { mutableIntStateOf(0) }
            val user = currentUser
            val needsEmailVerification = remember(user, emailVerificationTick) {
                user != null && user.hasPasswordProvider() && !user.isEmailVerified
            }

            when {
                user == null -> {
                    LaunchedEffect(Unit) {
                        InviteNotificationHelper.cancelPeriodicInviteCheck(context.applicationContext)
                    }
                    AuthScreen(
                        currentLanguage = appPreferences.language,
                        onSelectLanguage = { lang ->
                            scope.launch { prefsManager.setLanguage(lang) }
                        },
                        onAuthSuccess = {
                            currentUser = auth.currentUser
                            emailVerificationTick += 1
                        }
                    )
                }

                needsEmailVerification -> {
                    val credentialManager = remember(context) { CredentialManager.create(context) }
                    EmailVerificationScreen(
                        email = user.email.orEmpty(),
                        languageTag = appPreferences.language.tag,
                        onVerified = {
                            currentUser = auth.currentUser
                            emailVerificationTick += 1
                        },
                        onSignOut = { signOut(credentialManager, scope) }
                    )
                }

                else -> {
                    val uid = user.uid
                    key(uid) {
                        AuthenticatedSessionGate(
                            uid = uid,
                            userDisplayName = user.displayName ?: appString(R.string.default_user_name),
                            userEmail = user.email,
                            hasPasswordProvider = user.hasPasswordProvider(),
                            hasGoogleProvider = user.hasGoogleProvider(),
                            appPreferences = appPreferences,
                            openInvitesTrigger = openInvitesTrigger,
                            onSelectLanguage = { lang ->
                                scope.launch { prefsManager.setLanguage(lang) }
                            },
                            onSelectThemeMode = { mode ->
                                scope.launch { prefsManager.setThemeMode(mode) }
                            },
                            onMarkNotificationPromptShown = {
                                scope.launch { prefsManager.markNotificationPromptShown() }
                            },
                            onAccountDeleted = {
                                currentUser = null
                                emailVerificationTick += 1
                            }
                        )
                    }
                }
            }

            autoAvailableRelease?.let { release ->
                AppUpdateDialog(
                    release = release,
                    onDismiss = { autoAvailableRelease = null }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedSessionGate(
    uid: String,
    userDisplayName: String,
    userEmail: String?,
    hasPasswordProvider: Boolean,
    hasGoogleProvider: Boolean,
    appPreferences: AppPreferences,
    openInvitesTrigger: Int,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onMarkNotificationPromptShown: () -> Unit,
    onAccountDeleted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val lockManager = remember(context) { PrivacyLockManager(context.applicationContext) }
    val lockConfigOrNull by lockManager.observeConfig(uid).collectAsStateWithLifecycle(initialValue = null)

    var isSessionUnlocked by rememberSaveable(uid) { mutableStateOf(false) }
    var wasInBackground by rememberSaveable(uid) { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, lockConfigOrNull?.isLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (lockConfigOrNull?.isLockEnabled == true) {
                        wasInBackground = true
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (wasInBackground && lockConfigOrNull?.isLockEnabled == true) {
                        isSessionUnlocked = false
                        wasInBackground = false
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val lockConfig = lockConfigOrNull
    if (lockConfig == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    LaunchedEffect(lockConfig.isLockEnabled) {
        if (!lockConfig.isLockEnabled) {
            isSessionUnlocked = true
        }
    }

    if (lockConfig.isLockEnabled && !isSessionUnlocked) {
        PrivacyLockScreen(
            uid = uid,
            lockConfig = lockConfig,
            lockManager = lockManager,
            onUnlocked = { isSessionUnlocked = true },
            onSignOutGoogle = { signOut(credentialManager, scope) }
        )
    } else {
        AuthenticatedMainContent(
            uid = uid,
            userDisplayName = userDisplayName,
            userEmail = userEmail,
            hasPasswordProvider = hasPasswordProvider,
            hasGoogleProvider = hasGoogleProvider,
            lockConfig = lockConfig,
            lockManager = lockManager,
            appPreferences = appPreferences,
            openInvitesTrigger = openInvitesTrigger,
            onSelectLanguage = onSelectLanguage,
            onSelectThemeMode = onSelectThemeMode,
            onMarkNotificationPromptShown = onMarkNotificationPromptShown,
            onLockNow = { isSessionUnlocked = false },
            onSignOut = { signOut(credentialManager, scope) },
            onAccountDeleted = onAccountDeleted
        )
    }
}

@Composable
private fun AuthenticatedMainContent(
    uid: String,
    userDisplayName: String,
    userEmail: String?,
    hasPasswordProvider: Boolean,
    hasGoogleProvider: Boolean,
    lockConfig: PrivacyLockConfig,
    lockManager: PrivacyLockManager,
    appPreferences: AppPreferences,
    openInvitesTrigger: Int,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onMarkNotificationPromptShown: () -> Unit,
    onLockNow: () -> Unit,
    onSignOut: () -> Unit,
    onAccountDeleted: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalAppResources.current
    var isSigningOut by remember(uid) { mutableStateOf(false) }
    val sessionOwner = remember(uid, userEmail) { SessionViewModelStoreOwner() }
    DisposableEffect(sessionOwner) {
        onDispose { sessionOwner.clear() }
    }
    if (isSigningOut) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }
    val databaseId = remember(context) {
        context.applicationContext.getString(R.string.firestore_database_id)
    }
    val viewModel: CycleViewModel = viewModel(
        viewModelStoreOwner = sessionOwner,
        key = "${uid}_${userEmail.orEmpty()}",
        factory = viewModelFactory {
            initializer {
                val db = FirebaseFirestore.getInstance(databaseId)
                CycleViewModel(
                    repository = CycleRepository(db),
                    currentUserId = uid,
                    currentUserDisplayName = userDisplayName,
                    currentUserEmail = userEmail
                )
            }
        }
    )

    val handleSignOut: () -> Unit = {
        // Detach all session listeners immediately and prevent recomposition from
        // recreating CycleViewModel while CredentialManager clears state before auth.signOut().
        isSigningOut = true
        sessionOwner.clear()
        onSignOut()
    }

    LaunchedEffect(uid) {
        viewModel.ensureAccountInitialized()
    }

    val managedProfilesState by viewModel.managedProfilesState.collectAsStateWithLifecycle()
    val selectedManagedProfile by viewModel.selectedManagedProfile.collectAsStateWithLifecycle()
    val pendingInvites by viewModel.pendingInvites.collectAsStateWithLifecycle()
    val outgoingShares by viewModel.outgoingShares.collectAsStateWithLifecycle()
    val incomingActiveShares by viewModel.incomingActiveShares.collectAsStateWithLifecycle()
    val cyclesState by viewModel.cyclesState.collectAsStateWithLifecycle()
    val tpmEntriesState by viewModel.tpmEntriesState.collectAsStateWithLifecycle()
    val currentMonth by viewModel.currentMonth.collectAsStateWithLifecycle()
    val selectedDayEpochDay by viewModel.selectedDayEpochDay.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val isManagingShare by viewModel.isManagingShare.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage, resources) {
        val msg = statusMessage ?: return@LaunchedEffect
        val resolved = when (msg) {
            is UiText.Resource -> resources.getString(msg.resId)
            is UiText.Dynamic -> msg.text
        }
        snackbarHostState.showSnackbar(resolved)
        viewModel.clearStatusMessage()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            InviteNotificationHelper.ensureChannel(context.applicationContext, resources)
            InviteNotificationHelper.schedulePeriodicInviteCheck(context.applicationContext)
        }
    }

    LaunchedEffect(uid, appPreferences.hasShownNotificationPrompt) {
        InviteNotificationHelper.schedulePeriodicInviteCheck(context.applicationContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !InviteNotificationHelper.hasNotificationPermission(context) &&
            !appPreferences.hasShownNotificationPrompt
        ) {
            onMarkNotificationPromptShown()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(pendingInvites, resources) {
        if (pendingInvites.isNotEmpty()) {
            InviteNotificationHelper.notifyPendingInvites(
                context = context.applicationContext,
                invites = pendingInvites,
                resources = resources
            )
        }
    }

    var showProfileEditor by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<WomanProfile?>(null) }
    var sharingProfile by remember { mutableStateOf<WomanProfile?>(null) }

    var showCycleEditor by remember { mutableStateOf(false) }
    var editingCycle by remember { mutableStateOf<CycleEntry?>(null) }
    var isClosingCycle by remember { mutableStateOf(false) }
    var cycleEditorInitialStart by remember { mutableStateOf(SimpleDate.todayEpochDay()) }
    var cycleEditorInitialEnd by remember { mutableStateOf(SimpleDate.todayEpochDay()) }

    var showTpmEditor by remember { mutableStateOf(false) }
    var editingTpm by remember { mutableStateOf<TpmEntry?>(null) }
    var isClosingTpm by remember { mutableStateOf(false) }
    var tpmEditorInitialStart by remember { mutableStateOf(SimpleDate.todayEpochDay()) }
    var tpmEditorInitialEnd by remember { mutableStateOf(SimpleDate.todayEpochDay()) }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_TODAY

    var handledInvitesTrigger by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(openInvitesTrigger) {
        if (openInvitesTrigger > handledInvitesTrigger) {
            handledInvitesTrigger = openInvitesTrigger
            navController.navigate(ROUTE_PROFILES) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            MaterialTheme.colorScheme.background
        )
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        val useNavRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
                        )
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    TopDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                val iconContent: @Composable () -> Unit = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = appString(dest.labelRes)
                                    )
                                }
                                if (dest.route == ROUTE_PROFILES && pendingInvites.isNotEmpty()) {
                                    BadgedBox(badge = { Badge() }) { iconContent() }
                                } else {
                                    iconContent()
                                }
                            },
                            label = { Text(appString(dest.labelRes)) },
                            modifier = Modifier.testTag("nav_${dest.route}")
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }
            }

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = if (useNavRail) {
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)
                } else {
                    WindowInsets.safeDrawing
                },
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    val showProfileControls =
                        currentRoute != ROUTE_PROFILES && currentRoute != ROUTE_SETTINGS
                    FloraTopHeader(
                        profiles = (managedProfilesState as? UiState.Success)?.data ?: emptyList(),
                        selectedProfile = selectedManagedProfile,
                        currentLanguage = appPreferences.language,
                        isLockEnabled = lockConfig.isLockEnabled,
                        includeStartInset = !useNavRail,
                        showProfileControls = showProfileControls,
                        onSelectProfile = { viewModel.selectProfile(it.stableKey) },
                        onShareActiveProfileClick = {
                            selectedManagedProfile?.takeIf { it.ownedByCurrentUser }?.let { managed ->
                                sharingProfile = managed.profile
                            }
                        },
                        onSelectLanguage = onSelectLanguage,
                        onLockNow = onLockNow
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            TopDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(dest.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        val iconContent: @Composable () -> Unit = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = appString(dest.labelRes)
                                            )
                                        }
                                        if (dest.route == ROUTE_PROFILES && pendingInvites.isNotEmpty()) {
                                            BadgedBox(badge = { Badge() }) { iconContent() }
                                        } else {
                                            iconContent()
                                        }
                                    },
                                    label = { Text(appString(dest.labelRes)) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_TODAY
                    ) {
                        composable(ROUTE_TODAY) {
                            TodayScreen(
                                profilesState = managedProfilesState,
                                selectedManagedProfile = selectedManagedProfile,
                                cyclesState = cyclesState,
                                tpmEntriesState = tpmEntriesState,
                                currentLanguage = appPreferences.language,
                                onCreateProfileClick = {
                                    editingProfile = null
                                    showProfileEditor = true
                                },
                                onSwipeNextProfile = { viewModel.selectAdjacentProfile(1) },
                                onSwipePreviousProfile = { viewModel.selectAdjacentProfile(-1) },
                                onLogPeriodClick = {
                                    editingCycle = null
                                    isClosingCycle = false
                                    cycleEditorInitialStart = SimpleDate.todayEpochDay()
                                    cycleEditorInitialEnd = SimpleDate.todayEpochDay()
                                    showCycleEditor = true
                                },
                                onEndPeriodClick = { entry ->
                                    editingCycle = entry
                                    isClosingCycle = true
                                    cycleEditorInitialStart = entry.startDateEpochDay
                                    cycleEditorInitialEnd = SimpleDate.todayEpochDay()
                                    showCycleEditor = true
                                },
                                onEditCycleClick = { entry ->
                                    editingCycle = entry
                                    isClosingCycle = false
                                    cycleEditorInitialStart = entry.startDateEpochDay
                                    cycleEditorInitialEnd = SimpleDate.todayEpochDay()
                                    showCycleEditor = true
                                },
                                onDeleteCycleClick = { entry ->
                                    selectedManagedProfile?.let { managed ->
                                        viewModel.deleteCycleEntry(managed, entry.id)
                                    }
                                },
                                onLogTpmClick = {
                                    editingTpm = null
                                    isClosingTpm = false
                                    tpmEditorInitialStart = SimpleDate.todayEpochDay()
                                    tpmEditorInitialEnd = SimpleDate.todayEpochDay()
                                    showTpmEditor = true
                                },
                                onEndTpmClick = { entry ->
                                    editingTpm = entry
                                    isClosingTpm = true
                                    tpmEditorInitialStart = entry.startDateEpochDay
                                    tpmEditorInitialEnd = SimpleDate.todayEpochDay()
                                    showTpmEditor = true
                                },
                                onEditTpmClick = { entry ->
                                    editingTpm = entry
                                    isClosingTpm = false
                                    tpmEditorInitialStart = entry.startDateEpochDay
                                    tpmEditorInitialEnd = SimpleDate.todayEpochDay()
                                    showTpmEditor = true
                                },
                                onDeleteTpmClick = { entry ->
                                    selectedManagedProfile?.let { managed ->
                                        viewModel.deleteTpmEntry(managed, entry.id)
                                    }
                                }
                            )
                        }

                        composable(ROUTE_CALENDAR) {
                            CalendarScreen(
                                profilesState = managedProfilesState,
                                selectedManagedProfile = selectedManagedProfile,
                                cyclesState = cyclesState,
                                tpmEntriesState = tpmEntriesState,
                                currentMonth = currentMonth,
                                selectedDayEpochDay = selectedDayEpochDay,
                                currentLanguage = appPreferences.language,
                                onSelectDay = { viewModel.selectDay(it) },
                                onPreviousMonth = { viewModel.previousMonth() },
                                onNextMonth = { viewModel.nextMonth() },
                                onJumpToToday = { viewModel.jumpToToday() },
                                onCreateProfileClick = {
                                    editingProfile = null
                                    showProfileEditor = true
                                },
                                onSwipeNextProfile = { viewModel.selectAdjacentProfile(1) },
                                onSwipePreviousProfile = { viewModel.selectAdjacentProfile(-1) },
                                onLogPeriodForDay = { epochDay ->
                                    editingCycle = null
                                    isClosingCycle = false
                                    cycleEditorInitialStart = epochDay
                                    cycleEditorInitialEnd = epochDay
                                    showCycleEditor = true
                                },
                                onEndPeriodForDay = { entry, epochDay ->
                                    editingCycle = entry
                                    isClosingCycle = true
                                    cycleEditorInitialStart = entry.startDateEpochDay
                                    cycleEditorInitialEnd = epochDay
                                    showCycleEditor = true
                                },
                                onEditCycleEntry = { entry ->
                                    editingCycle = entry
                                    isClosingCycle = false
                                    cycleEditorInitialStart = entry.startDateEpochDay
                                    cycleEditorInitialEnd = SimpleDate.todayEpochDay()
                                    showCycleEditor = true
                                },
                                onLogTpmForDay = { epochDay ->
                                    editingTpm = null
                                    isClosingTpm = false
                                    tpmEditorInitialStart = epochDay
                                    tpmEditorInitialEnd = epochDay
                                    showTpmEditor = true
                                },
                                onEndTpmForDay = { entry, epochDay ->
                                    editingTpm = entry
                                    isClosingTpm = true
                                    tpmEditorInitialStart = entry.startDateEpochDay
                                    tpmEditorInitialEnd = epochDay
                                    showTpmEditor = true
                                },
                                onEditTpmEntry = { entry ->
                                    editingTpm = entry
                                    isClosingTpm = false
                                    tpmEditorInitialStart = entry.startDateEpochDay
                                    tpmEditorInitialEnd = SimpleDate.todayEpochDay()
                                    showTpmEditor = true
                                }
                            )
                        }

                        composable(ROUTE_PROFILES) {
                            ProfilesScreen(
                                profilesState = managedProfilesState,
                                selectedProfileKey = selectedManagedProfile?.stableKey,
                                pendingInvites = pendingInvites,
                                outgoingShares = outgoingShares,
                                incomingActiveShares = incomingActiveShares,
                                isManagingShare = isManagingShare,
                                onSelectProfile = { managed ->
                                    viewModel.selectProfile(managed.stableKey)
                                    navController.navigate(ROUTE_TODAY) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onAddProfileClick = {
                                    editingProfile = null
                                    showProfileEditor = true
                                },
                                onEditProfileClick = { profile ->
                                    editingProfile = profile
                                    showProfileEditor = true
                                },
                                onShareProfileClick = { profile ->
                                    sharingProfile = profile
                                },
                                onDeleteProfile = { profile ->
                                    viewModel.deleteProfile(profile.id)
                                },
                                onAcceptInvite = { invite ->
                                    viewModel.acceptInvite(invite)
                                },
                                onDeclineInvite = { invite ->
                                    viewModel.declineOrLeaveShare(invite, isLeaving = false)
                                },
                                onLeaveSharedProfile = { share ->
                                    viewModel.declineOrLeaveShare(share, isLeaving = true)
                                }
                            )
                        }

                        composable(ROUTE_SETTINGS) {
                            SettingsScreen(
                                uid = uid,
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                hasPasswordProvider = hasPasswordProvider,
                                hasGoogleProvider = hasGoogleProvider,
                                lockConfig = lockConfig,
                                lockManager = lockManager,
                                appPreferences = appPreferences,
                                onSelectLanguage = onSelectLanguage,
                                onSelectThemeMode = onSelectThemeMode,
                                onLockNow = onLockNow,
                                onSignOut = handleSignOut,
                                onDeleteCloudAndLocalData = {
                                    val result = viewModel.prepareAccountDeletion(userEmail)
                                    if (result.isSuccess) {
                                        lockManager.clearForUser(uid)
                                        InviteNotificationHelper.cancelPeriodicInviteCheck(context.applicationContext)
                                    }
                                    result
                                },
                                onAccountDeleted = onAccountDeleted
                            )
                        }
                    }
                }
            }
        }
    }

    if (showProfileEditor) {
        ProfileEditorSheet(
            existingProfile = editingProfile,
            isSaving = isSaving,
            onDismiss = { showProfileEditor = false },
            onSave = { name, relation, colorHex, cycleLen, periodLen, lutealLen, notes ->
                viewModel.saveProfile(
                    existingId = editingProfile?.id,
                    name = name,
                    relationshipLabel = relation,
                    avatarColorHex = colorHex,
                    cycleLength = cycleLen,
                    periodLength = periodLen,
                    lutealLength = lutealLen,
                    notes = notes,
                    onSuccess = { showProfileEditor = false }
                )
            }
        )
    }

    val activeManaged = selectedManagedProfile
    if (showCycleEditor && activeManaged != null && activeManaged.canEditCycles) {
        CycleEditorSheet(
            profileName = activeManaged.profile.name,
            defaultPeriodLength = activeManaged.profile.averagePeriodLength.toInt(),
            initialStartEpochDay = cycleEditorInitialStart,
            initialEndEpochDay = cycleEditorInitialEnd,
            existingEntry = editingCycle,
            isClosingPeriod = isClosingCycle,
            currentLanguage = appPreferences.language,
            isSaving = isSaving,
            onDismiss = { showCycleEditor = false },
            onSave = { startDay, endDay, flow, symptoms, notes ->
                viewModel.saveCycleEntry(
                    managedProfile = activeManaged,
                    existingId = editingCycle?.id,
                    startDateEpochDay = startDay,
                    endDateEpochDay = endDay,
                    flowIntensity = flow,
                    symptoms = symptoms,
                    notes = notes,
                    onSuccess = { showCycleEditor = false }
                )
            },
            onDelete = editingCycle?.let { entry ->
                {
                    viewModel.deleteCycleEntry(activeManaged, entry.id)
                    showCycleEditor = false
                }
            }
        )
    }

    if (showTpmEditor && activeManaged != null && activeManaged.canEditCycles) {
        TpmEditorSheet(
            profileName = activeManaged.profile.name,
            initialStartEpochDay = tpmEditorInitialStart,
            initialEndEpochDay = tpmEditorInitialEnd,
            existingEntry = editingTpm,
            isClosingTpm = isClosingTpm,
            currentLanguage = appPreferences.language,
            isSaving = isSaving,
            onDismiss = { showTpmEditor = false },
            onSave = { startDay, endDay, symptoms, notes ->
                viewModel.saveTpmEntry(
                    managedProfile = activeManaged,
                    existingId = editingTpm?.id,
                    startDateEpochDay = startDay,
                    endDateEpochDay = endDay,
                    symptoms = symptoms,
                    notes = notes,
                    onSuccess = { showTpmEditor = false }
                )
            },
            onDelete = editingTpm?.let { entry ->
                {
                    viewModel.deleteTpmEntry(activeManaged, entry.id)
                    showTpmEditor = false
                }
            }
        )
    }

    val shareTarget = sharingProfile
    if (shareTarget != null) {
        ShareProfileSheet(
            profile = shareTarget,
            shares = outgoingShares,
            ownerDisplayName = userDisplayName,
            currentUserEmail = userEmail,
            isBusy = isManagingShare,
            onDismiss = { sharingProfile = null },
            onInvite = { email, role, onSuccess ->
                viewModel.shareProfile(shareTarget, email, role, onSuccess)
            },
            onUpdateRole = { share, role ->
                viewModel.updateShareRole(share, role)
            },
            onRevoke = { share ->
                viewModel.revokeShare(share)
            }
        )
    }
}

@Composable
private fun FloraTopHeader(
    profiles: List<ManagedProfile>,
    selectedProfile: ManagedProfile?,
    currentLanguage: AppLanguage,
    isLockEnabled: Boolean,
    includeStartInset: Boolean,
    showProfileControls: Boolean,
    onSelectProfile: (ManagedProfile) -> Unit,
    onShareActiveProfileClick: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onLockNow: () -> Unit
) {
    val headerSides = if (includeStartInset) {
        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
    } else {
        WindowInsetsSides.Top + WindowInsetsSides.End
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(headerSides))
            .padding(top = 8.dp, bottom = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = appString(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showProfileControls && selectedProfile?.ownedByCurrentUser == true) {
                    IconButton(
                        onClick = onShareActiveProfileClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("header_share_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = appString(R.string.share_button_cd),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (isLockEnabled) {
                    IconButton(
                        onClick = onLockNow,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("header_lock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = appString(R.string.header_lock_cd),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                HeaderFlagLanguageSelector(
                    currentLanguage = currentLanguage,
                    onSelectLanguage = onSelectLanguage
                )
            }
        }

        if (showProfileControls && profiles.isNotEmpty()) {
            val profileRowState = rememberLazyListState()
            LaunchedEffect(selectedProfile?.stableKey, profiles) {
                val activeIdx = profiles.indexOfFirst { it.stableKey == selectedProfile?.stableKey }
                if (activeIdx >= 0) {
                    profileRowState.animateScrollToItem(activeIdx)
                }
            }
            LazyRow(
                state = profileRowState,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(profiles, key = { it.stableKey }) { managed ->
                    val profile = managed.profile
                    val isSelected = managed.stableKey == selectedProfile?.stableKey
                    val dotColor = remember(profile.avatarColorHex) {
                        try {
                            Color(profile.avatarColorHex.toColorInt())
                        } catch (_: Exception) {
                            Color(0xFFD97B93)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelectProfile(managed) }
                            .testTag("profile_chip_${managed.stableKey}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (!managed.ownedByCurrentUser) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Icon(
                                    imageVector = Icons.Outlined.Group,
                                    contentDescription = null,
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private class SessionViewModelStoreOwner : ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()

    fun clear() {
        viewModelStore.clear()
    }
}

