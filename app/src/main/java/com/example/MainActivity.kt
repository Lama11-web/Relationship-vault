package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthManager
import com.example.data.VaultRepository
import com.example.model.ImportantDate
import com.example.model.JournalEntry
import com.example.model.MemoryPhoto
import com.example.model.Relationship
import com.example.model.ThemePreference
import com.example.model.TimelineEvent
import com.example.notifications.ReminderScheduler
import com.example.security.SecurityPreferences
import com.example.ui.UiState
import com.example.ui.VaultViewModel
import com.example.ui.components.PhotoLightboxDialog
import com.example.ui.screens.AddPhotosDialog
import com.example.ui.screens.AuthWelcomeScreen
import com.example.ui.screens.EditMemoryDialog
import com.example.ui.screens.GlobalSearchScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ImportantDateEditorDialog
import com.example.ui.screens.ImportantDatesScreen
import com.example.ui.screens.JournalEditorDialog
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.MemoriesScreen
import com.example.ui.screens.RelationshipDetailScreen
import com.example.ui.screens.RelationshipEditorDialog
import com.example.ui.screens.RelationshipsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupPinDialog
import com.example.ui.screens.TimelineEventEditorDialog
import com.example.ui.screens.VaultLockScreen
import com.example.ui.theme.RelationshipVaultTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

enum class VaultTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    RELATIONSHIPS("Relationships", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder, "nav_relationships"),
    MEMORIES("Memories", Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary, "nav_memories"),
    JOURNAL("Journal", Icons.Filled.AutoStories, Icons.Outlined.AutoStories, "nav_journal"),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
}

private enum class SecondaryRoute {
    NONE,
    RELATIONSHIP_DETAIL,
    GLOBAL_SEARCH,
    IMPORTANT_DATES
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppRoot()
        }
    }
}

@Composable
fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        RelationshipVaultTheme(themePreference = ThemePreference.SYSTEM) {
            AuthWelcomeScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedVaultShell(
                uid = uid,
                displayName = user.displayName ?: "Vault Owner",
                email = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedVaultShell(
    uid: String,
    displayName: String,
    email: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: VaultViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                VaultViewModel(
                    currentUserId = uid,
                    repository = VaultRepository(app),
                    securityPrefs = SecurityPreferences(app),
                    reminderScheduler = ReminderScheduler(app),
                    initialDisplayName = displayName,
                    initialEmail = email
                )
            }
        }
    )

    val securitySettings by viewModel.securitySettings.collectAsStateWithLifecycle()
    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()
    val dashboardState by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    // Inactivity Auto-Lock Lifecycle Observer
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, uid) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    RelationshipVaultTheme(themePreference = securitySettings.themePreference) {
        if (isLocked) {
            VaultLockScreen(
                biometricEnabled = securitySettings.biometricEnabled,
                pinEnabled = securitySettings.pinEnabled,
                onVerifyPin = { pin -> viewModel.verifyPinAndUnlock(pin) },
                onBiometricUnlock = { viewModel.unlockWithBiometric() },
                onSignOutRequested = {
                    AuthManager.signOut(credentialManager = credentialManager, scope = scope)
                }
            )
            return@RelationshipVaultTheme
        }

        val snackbarHostState = remember { SnackbarHostState() }
        LaunchedEffect(toastMessage) {
            toastMessage?.let { msg ->
                snackbarHostState.showSnackbar(msg)
                viewModel.clearToast()
            }
        }

        var currentTab by rememberSaveable { mutableStateOf(VaultTab.HOME) }
        var secondaryRoute by rememberSaveable { mutableStateOf(SecondaryRoute.NONE) }
        var activeRelationshipId by rememberSaveable { mutableStateOf<String?>(null) }

        // Modal Editor States
        var editingRelationship by remember { mutableStateOf<Pair<Boolean, Relationship?>?>(null) }
        var addingPhotosForRelId by remember { mutableStateOf<Pair<Boolean, String?>?>(null) }
        var lightboxMemory by remember { mutableStateOf<MemoryPhoto?>(null) }
        var editingMemory by remember { mutableStateOf<MemoryPhoto?>(null) }
        var editingTimeline by remember { mutableStateOf<Pair<String, TimelineEvent?>?>(null) }
        var editingJournal by remember { mutableStateOf<Pair<String?, JournalEntry?>?>(null) }
        var editingImportantDate by remember { mutableStateOf<Pair<String?, ImportantDate?>?>(null) }
        var showPinSetupDialog by remember { mutableStateOf(false) }

        if (secondaryRoute != SecondaryRoute.NONE) {
            BackHandler {
                secondaryRoute = SecondaryRoute.NONE
            }
        }

        val snapshot = (vaultState as? UiState.Success)?.data
        val relationships = snapshot?.relationships ?: emptyList()

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!useRail && secondaryRoute == SecondaryRoute.NONE) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            VaultTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && secondaryRoute == SecondaryRoute.NONE) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            VaultTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    when (secondaryRoute) {
                        SecondaryRoute.RELATIONSHIP_DETAIL -> {
                            val rel = relationships.firstOrNull { it.id == activeRelationshipId }
                            if (rel == null) {
                                LaunchedEffect(Unit) { secondaryRoute = SecondaryRoute.NONE }
                            } else {
                                RelationshipDetailScreen(
                                    relationship = rel,
                                    memories = snapshot?.memories?.filter { it.relationshipId == rel.id } ?: emptyList(),
                                    timelineEvents = snapshot?.timelineEvents?.filter { it.relationshipId == rel.id } ?: emptyList(),
                                    journalEntries = snapshot?.journalEntries?.filter { it.relationshipId == rel.id } ?: emptyList(),
                                    importantDates = snapshot?.importantDates?.filter { it.relationshipId == rel.id } ?: emptyList(),
                                    photoStorage = viewModel.repository.photoStorage,
                                    uid = uid,
                                    decryptText = viewModel::decryptText,
                                    onBack = { secondaryRoute = SecondaryRoute.NONE },
                                    onEditRelationship = { editingRelationship = true to rel },
                                    onDeleteRelationship = {
                                        viewModel.deleteRelationship(rel) {
                                            secondaryRoute = SecondaryRoute.NONE
                                        }
                                    },
                                    onChangeStatus = { newStatus, endDay ->
                                        viewModel.updateRelationshipStatus(rel.id, newStatus, endDay)
                                    },
                                    onAddPhotos = { addingPhotosForRelId = true to rel.id },
                                    onOpenMemoryLightbox = { mem -> lightboxMemory = mem },
                                    onAddTimelineEvent = { editingTimeline = rel.id to null },
                                    onEditTimelineEvent = { evt -> editingTimeline = rel.id to evt },
                                    onDeleteTimelineEvent = { evt -> viewModel.deleteTimelineEvent(evt) },
                                    onAddJournalEntry = { editingJournal = rel.id to null },
                                    onOpenJournalEntry = { entry -> editingJournal = rel.id to entry },
                                    onAddImportantDate = { editingImportantDate = rel.id to null },
                                    onToggleDateReminder = { date -> viewModel.toggleDateReminder(date) },
                                    onDeleteImportantDate = { date -> viewModel.deleteImportantDate(date) }
                                )
                            }
                        }

                        SecondaryRoute.GLOBAL_SEARCH -> {
                            GlobalSearchScreen(
                                vaultState = vaultState,
                                photoStorage = viewModel.repository.photoStorage,
                                uid = uid,
                                decryptText = viewModel::decryptText,
                                onBack = { secondaryRoute = SecondaryRoute.NONE },
                                onOpenRelationshipDetail = { relId ->
                                    activeRelationshipId = relId
                                    secondaryRoute = SecondaryRoute.RELATIONSHIP_DETAIL
                                },
                                onOpenMemoryLightbox = { mem -> lightboxMemory = mem }
                            )
                        }

                        SecondaryRoute.IMPORTANT_DATES -> {
                            ImportantDatesScreen(
                                vaultState = vaultState,
                                onBack = { secondaryRoute = SecondaryRoute.NONE },
                                onAddImportantDate = { editingImportantDate = null to null },
                                onEditImportantDate = { date -> editingImportantDate = date.relationshipId to date },
                                onToggleReminder = { date -> viewModel.toggleDateReminder(date) },
                                onDeleteImportantDate = { date -> viewModel.deleteImportantDate(date) }
                            )
                        }

                        SecondaryRoute.NONE -> {
                            when (currentTab) {
                                VaultTab.HOME -> HomeDashboardScreen(
                                    displayName = snapshot?.userProfile?.displayName ?: displayName,
                                    dashboardState = dashboardState,
                                    photoStorage = viewModel.repository.photoStorage,
                                    uid = uid,
                                    onOpenSearch = { secondaryRoute = SecondaryRoute.GLOBAL_SEARCH },
                                    onOpenCalendar = { secondaryRoute = SecondaryRoute.IMPORTANT_DATES },
                                    onLockVault = { viewModel.lockNow() },
                                    onAddRelationship = { editingRelationship = true to null },
                                    onOpenRelationshipsTab = { currentTab = VaultTab.RELATIONSHIPS },
                                    onOpenMemoriesTab = { currentTab = VaultTab.MEMORIES },
                                    onOpenRelationshipDetail = { relId ->
                                        activeRelationshipId = relId
                                        secondaryRoute = SecondaryRoute.RELATIONSHIP_DETAIL
                                    },
                                    onOpenMemoryLightbox = { mem -> lightboxMemory = mem }
                                )

                                VaultTab.RELATIONSHIPS -> RelationshipsScreen(
                                    vaultState = vaultState,
                                    photoStorage = viewModel.repository.photoStorage,
                                    uid = uid,
                                    onAddRelationship = { editingRelationship = true to null },
                                    onOpenRelationshipDetail = { relId ->
                                        activeRelationshipId = relId
                                        secondaryRoute = SecondaryRoute.RELATIONSHIP_DETAIL
                                    }
                                )

                                VaultTab.MEMORIES -> MemoriesScreen(
                                    vaultState = vaultState,
                                    photoStorage = viewModel.repository.photoStorage,
                                    uid = uid,
                                    decryptText = viewModel::decryptText,
                                    onAddPhotos = { addingPhotosForRelId = true to null },
                                    onOpenMemoryLightbox = { mem -> lightboxMemory = mem },
                                    onOpenRelationshipDetail = { relId ->
                                        activeRelationshipId = relId
                                        secondaryRoute = SecondaryRoute.RELATIONSHIP_DETAIL
                                    }
                                )

                                VaultTab.JOURNAL -> JournalScreen(
                                    vaultState = vaultState,
                                    photoStorage = viewModel.repository.photoStorage,
                                    uid = uid,
                                    decryptText = viewModel::decryptText,
                                    onNewEntry = { editingJournal = null to null },
                                    onEditEntry = { entry -> editingJournal = entry.relationshipId to entry },
                                    onDeleteEntry = { entry -> viewModel.deleteJournalEntry(entry) }
                                )

                                VaultTab.SETTINGS -> SettingsScreen(
                                    displayName = snapshot?.userProfile?.displayName ?: displayName,
                                    email = email,
                                    settings = securitySettings,
                                    storageStats = storageStats,
                                    onSetupPin = { showPinSetupDialog = true },
                                    onDisablePin = { viewModel.disablePin() },
                                    onToggleBiometric = { viewModel.setBiometricEnabled(it) },
                                    onChangeAutoLock = { viewModel.setAutoLockTimeout(it) },
                                    onToggleNotifications = { viewModel.setNotificationsEnabled(it) },
                                    onOpenImportantDates = { secondaryRoute = SecondaryRoute.IMPORTANT_DATES },
                                    onChangeTheme = { viewModel.setThemePreference(it) },
                                    onBuildExportJson = { viewModel.buildExportPayload() },
                                    onRestoreBackupJson = { json -> viewModel.restoreFromBackupJson(json) },
                                    onPurgeOrphanStorage = { viewModel.purgeOrphanedStorage() },
                                    onLockNow = { viewModel.lockNow() },
                                    onSignOut = {
                                        AuthManager.signOut(credentialManager = credentialManager, scope = scope)
                                    },
                                    onDeleteAccount = { viewModel.deleteAllUserData() },
                                    onShowMessage = { viewModel.showMessage(it) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Modals & Dialogs
        editingRelationship?.let { (_, existing) ->
            RelationshipEditorDialog(
                existing = existing,
                photoStorage = viewModel.repository.photoStorage,
                decryptText = viewModel::decryptText,
                onDismiss = { editingRelationship = null },
                onSave = { name, nick, cat, status, startDay, endDay, loc, desc, notes, profUri, covUri, fav ->
                    viewModel.saveRelationship(
                        existingId = existing?.id,
                        name = name,
                        nickname = nick,
                        category = cat,
                        status = status,
                        startDateEpochDay = startDay,
                        endDateEpochDay = endDay,
                        locationStarted = loc,
                        description = desc,
                        privateNotesPlain = notes,
                        profilePhotoUri = profUri,
                        existingProfilePhotoFile = existing?.profilePhotoFile,
                        coverPhotoUri = covUri,
                        existingCoverPhotoFile = existing?.coverPhotoFile,
                        favoriteFlag = fav
                    ) { success ->
                        if (success) editingRelationship = null
                    }
                }
            )
        }

        addingPhotosForRelId?.let { (_, preselectedRelId) ->
            AddPhotosDialog(
                relationships = relationships,
                preselectedRelationshipId = preselectedRelId,
                photoStorage = viewModel.repository.photoStorage,
                onDismiss = { addingPhotosForRelId = null },
                onUpload = { relId, uris, album, caption, dateDay ->
                    viewModel.addMemoriesFromUris(relId, uris, album, caption, dateDay) { ok ->
                        if (ok) addingPhotosForRelId = null
                    }
                }
            )
        }

        lightboxMemory?.let { mem ->
            val relName = relationships.firstOrNull { it.id == mem.relationshipId }?.name
            PhotoLightboxDialog(
                memory = mem,
                relationshipName = relName,
                photoStorage = viewModel.repository.photoStorage,
                uid = uid,
                onDismiss = { lightboxMemory = null },
                onToggleFavorite = {
                    val updated = mem.copy(favoriteFlag = !mem.favoriteFlag)
                    lightboxMemory = updated
                    viewModel.updateMemoryMetadata(
                        memory = mem,
                        albumName = mem.albumName,
                        caption = mem.caption,
                        photoDateEpochDay = mem.photoDateEpochDay,
                        favoriteFlag = !mem.favoriteFlag
                    )
                },
                onEdit = {
                    editingMemory = mem
                    lightboxMemory = null
                },
                onDelete = {
                    viewModel.deleteMemory(mem) {
                        lightboxMemory = null
                    }
                }
            )
        }

        editingMemory?.let { mem ->
            EditMemoryDialog(
                memory = mem,
                onDismiss = { editingMemory = null },
                onSave = { album, caption, dateDay ->
                    viewModel.updateMemoryMetadata(mem, album, caption, dateDay, mem.favoriteFlag)
                    editingMemory = null
                }
            )
        }

        editingTimeline?.let { (relId, existingEvt) ->
            TimelineEventEditorDialog(
                existing = existingEvt,
                photoStorage = viewModel.repository.photoStorage,
                decryptText = viewModel::decryptText,
                onDismiss = { editingTimeline = null },
                onSave = { title, type, dateDay, desc, notes, photoUri ->
                    viewModel.saveTimelineEvent(
                        existingId = existingEvt?.id,
                        relationshipId = relId,
                        title = title,
                        eventType = type,
                        eventDateEpochDay = dateDay,
                        description = desc,
                        privateNotesPlain = notes,
                        newPhotoUri = photoUri,
                        existingPhotoFile = existingEvt?.photoFileName
                    ) { ok ->
                        if (ok) editingTimeline = null
                    }
                }
            )
        }

        editingJournal?.let { (preRelId, existingEntry) ->
            JournalEditorDialog(
                existing = existingEntry,
                relationships = relationships,
                preselectedRelationshipId = preRelId,
                decryptText = viewModel::decryptText,
                onDismiss = { editingJournal = null },
                onSave = { relId, title, body, mood, dateDay, photoUri ->
                    viewModel.saveJournalEntry(
                        existingId = existingEntry?.id,
                        relationshipId = relId,
                        title = title,
                        contentPlain = body,
                        mood = mood,
                        entryDateEpochDay = dateDay,
                        newPhotoUri = photoUri,
                        existingPhotoFile = existingEntry?.photoFileName
                    ) { ok ->
                        if (ok) editingJournal = null
                    }
                }
            )
        }

        editingImportantDate?.let { (preRelId, existingDate) ->
            ImportantDateEditorDialog(
                existing = existingDate,
                relationships = relationships,
                preselectedRelationshipId = preRelId,
                onDismiss = { editingImportantDate = null },
                onSave = { relId, title, type, month, day, year, recurring, reminder, notes ->
                    viewModel.saveImportantDate(
                        existingId = existingDate?.id,
                        relationshipId = relId,
                        title = title,
                        dateType = type,
                        month = month,
                        dayOfMonth = day,
                        year = year,
                        recurringYearly = recurring,
                        reminderEnabled = reminder,
                        notes = notes
                    ) { ok ->
                        if (ok) editingImportantDate = null
                    }
                }
            )
        }

        if (showPinSetupDialog) {
            SetupPinDialog(
                onDismiss = { showPinSetupDialog = false },
                onPinConfirmed = { newPin ->
                    viewModel.setupPin(newPin) {
                        showPinSetupDialog = false
                    }
                }
            )
        }
    }
}
