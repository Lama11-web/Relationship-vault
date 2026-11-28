package com.example.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.VaultRepository
import com.example.model.ImportantDate
import com.example.model.ImportantDateType
import com.example.model.JournalEntry
import com.example.model.JournalMood
import com.example.model.MemoryPhoto
import com.example.model.Relationship
import com.example.model.RelationshipCategory
import com.example.model.RelationshipStatus
import com.example.model.ThemePreference
import com.example.model.TimelineEvent
import com.example.model.TimelineEventType
import com.example.model.UserProfile
import com.example.model.VaultDateUtils
import com.example.notifications.ReminderScheduler
import com.example.security.SecurityPreferences
import com.example.security.SecuritySettingsState
import com.example.security.VaultStorageStats
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class RelationshipSortOrder(val label: String) {
    NEWEST("Newest First"),
    OLDEST("Oldest First"),
    ALPHABETICAL("A – Z")
}

data class DashboardSummary(
    val totalRelationships: Int,
    val currentRelationships: Int,
    val pastRelationships: Int,
    val totalPhotos: Int,
    val nextImportantDate: ImportantDate?,
    val nextDateDaysAway: Long?,
    val recentMemories: List<MemoryPhoto>,
    val recentRelationships: List<Relationship>
)

data class VaultDataSnapshot(
    val userProfile: UserProfile?,
    val relationships: List<Relationship>,
    val memories: List<MemoryPhoto>,
    val timelineEvents: List<TimelineEvent>,
    val journalEntries: List<JournalEntry>,
    val importantDates: List<ImportantDate>
)

class VaultViewModel(
    val currentUserId: String,
    val repository: VaultRepository,
    private val securityPrefs: SecurityPreferences,
    private val reminderScheduler: ReminderScheduler,
    initialDisplayName: String,
    initialEmail: String?
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _storageStats = MutableStateFlow(VaultStorageStats(0, 0L))
    val storageStats: StateFlow<VaultStorageStats> = _storageStats.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private var initialLockEvaluated = false

    val securitySettings: StateFlow<SecuritySettingsState> = securityPrefs
        .observeSettings(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = SecuritySettingsState()
        )

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val profileFlow = repository.observeUserProfile(currentUserId)
    private val relationshipsFlow = repository.observeRelationships(currentUserId)
    private val memoriesFlow = repository.observeMemories(currentUserId)
    private val timelineFlow = repository.observeTimelineEvents(currentUserId)
    private val journalFlow = repository.observeJournalEntries(currentUserId)
    private val datesFlow = repository.observeImportantDates(currentUserId)

    val vaultState: StateFlow<UiState<VaultDataSnapshot>> = combine(
        combine(profileFlow, relationshipsFlow, memoriesFlow) { p, r, m -> Triple(p, r, m) },
        combine(timelineFlow, journalFlow, datesFlow) { t, j, d -> Triple(t, j, d) }
    ) { (profile, relationships, memories), (events, journal, dates) ->
        VaultDataSnapshot(
            userProfile = profile,
            relationships = relationships.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) },
            memories = memories.sortedByDescending { it.photoDateEpochDay },
            timelineEvents = events.sortedByDescending { it.eventDateEpochDay },
            journalEntries = journal.sortedByDescending { it.entryDateEpochDay },
            importantDates = dates.sortedBy { VaultDateUtils.daysUntil(it) }
        )
    }.toUiState("vault data")

    val dashboardSummary: StateFlow<UiState<DashboardSummary>> = vaultState.map { state ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> UiState.Error(state.message)
            is UiState.Success -> {
                val data = state.data
                val upcoming = data.importantDates
                    .map { it to VaultDateUtils.daysUntil(it) }
                    .filter { it.second >= 0L }
                    .minByOrNull { it.second }
                UiState.Success(
                    DashboardSummary(
                        totalRelationships = data.relationships.size,
                        currentRelationships = data.relationships.count { it.statusEnum == RelationshipStatus.CURRENT },
                        pastRelationships = data.relationships.count { it.statusEnum == RelationshipStatus.PAST },
                        totalPhotos = data.memories.size,
                        nextImportantDate = upcoming?.first,
                        nextDateDaysAway = upcoming?.second,
                        recentMemories = data.memories.take(8),
                        recentRelationships = data.relationships.take(5)
                    )
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = UiState.Loading
    )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                uid = currentUserId,
                displayName = initialDisplayName,
                email = initialEmail,
                themePreference = ThemePreference.SYSTEM
            )
            refreshStorageStats()
        }

        viewModelScope.launch {
            securityPrefs.observeSettings(currentUserId).collect { settings ->
                if (!initialLockEvaluated) {
                    initialLockEvaluated = true
                    if (settings.pinEnabled || settings.biometricEnabled) {
                        _isLocked.value = true
                    }
                }
            }
        }

        viewModelScope.launch {
            combine(datesFlow, securityPrefs.observeSettings(currentUserId)) { dates, settings ->
                dates to settings.notificationsEnabled
            }.catch { /* Handled in main vaultState */ }
                .collect { (dates, enabled) ->
                    reminderScheduler.syncReminders(dates, enabled)
                }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showMessage(message: String) {
        _toastMessage.value = message
    }

    fun decryptText(encoded: String?): String = repository.crypto.decryptString(encoded)

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = repository.photoStorage.getStorageStats(currentUserId)
        }
    }

    fun onAppBackgrounded() {
        viewModelScope.launch {
            securityPrefs.recordBackgroundTimestamp(currentUserId, System.currentTimeMillis())
        }
    }

    fun onAppForegrounded() {
        viewModelScope.launch {
            if (securityPrefs.shouldLockAfterResume(currentUserId, System.currentTimeMillis())) {
                _isLocked.value = true
            }
        }
    }

    fun lockNow() {
        val settings = securitySettings.value
        if (settings.pinEnabled || settings.biometricEnabled) {
            _isLocked.value = true
        } else {
            _toastMessage.value = "Set a Vault PIN in Settings to enable locking."
        }
    }

    suspend fun verifyPinAndUnlock(pin: String): Boolean {
        val valid = securityPrefs.verifyPin(currentUserId, pin, repository.crypto)
        if (valid) {
            _isLocked.value = false
        }
        return valid
    }

    fun unlockWithBiometric() {
        _isLocked.value = false
    }

    fun setupPin(pin: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            securityPrefs.setPin(currentUserId, pin, repository.crypto)
            _toastMessage.value = "Vault PIN enabled."
            onDone()
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            securityPrefs.disablePin(currentUserId)
            _toastMessage.value = "Vault PIN removed."
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            securityPrefs.setBiometricEnabled(currentUserId, enabled)
        }
    }

    fun setAutoLockTimeout(seconds: Int) {
        viewModelScope.launch {
            securityPrefs.setAutoLockTimeout(currentUserId, seconds)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            securityPrefs.setNotificationsEnabled(currentUserId, enabled)
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            securityPrefs.setThemePreference(currentUserId, theme)
            repository.updateThemePreference(currentUserId, theme)
        }
    }

    fun saveRelationship(
        existingId: String? = null,
        name: String,
        nickname: String?,
        category: RelationshipCategory,
        status: RelationshipStatus,
        startDateEpochDay: Long,
        endDateEpochDay: Long?,
        locationStarted: String?,
        description: String?,
        privateNotesPlain: String?,
        profilePhotoUri: Uri?,
        existingProfilePhotoFile: String?,
        coverPhotoUri: Uri?,
        existingCoverPhotoFile: String?,
        favoriteFlag: Boolean,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val profileFile = try {
                if (profilePhotoUri != null) {
                    val newFile = repository.photoStorage.importPhotoFromUri(currentUserId, profilePhotoUri)
                    if (!existingProfilePhotoFile.isNullOrBlank()) {
                        repository.photoStorage.deletePhotoFile(currentUserId, existingProfilePhotoFile)
                    }
                    newFile
                } else existingProfilePhotoFile
            } catch (e: Exception) {
                _toastMessage.value = e.localizedMessage ?: "Failed to encrypt profile photo"
                onComplete(false)
                return@launch
            }

            val coverFile = try {
                if (coverPhotoUri != null) {
                    val newFile = repository.photoStorage.importPhotoFromUri(currentUserId, coverPhotoUri)
                    if (!existingCoverPhotoFile.isNullOrBlank()) {
                        repository.photoStorage.deletePhotoFile(currentUserId, existingCoverPhotoFile)
                    }
                    newFile
                } else existingCoverPhotoFile
            } catch (e: Exception) {
                _toastMessage.value = e.localizedMessage ?: "Failed to encrypt cover photo"
                onComplete(false)
                return@launch
            }

            val result = repository.saveRelationship(
                uid = currentUserId,
                existingId = existingId,
                name = name,
                nickname = nickname,
                category = category,
                status = status,
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay,
                locationStarted = locationStarted,
                description = description,
                privateNotesPlain = privateNotesPlain,
                profilePhotoFile = profileFile,
                coverPhotoFile = coverFile,
                favoriteFlag = favoriteFlag
            )
            result.onSuccess {
                refreshStorageStats()
                _toastMessage.value = if (existingId == null) "Relationship added to vault." else "Relationship updated."
                onComplete(true)
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Could not save relationship."
                onComplete(false)
            }
        }
    }

    fun updateRelationshipStatus(
        relationshipId: String,
        status: RelationshipStatus,
        endDateEpochDay: Long?
    ) {
        viewModelScope.launch {
            repository.updateRelationshipStatus(currentUserId, relationshipId, status, endDateEpochDay)
                .onSuccess { _toastMessage.value = "Status updated to ${status.label}." }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update status." }
        }
    }

    fun deleteRelationship(relationship: Relationship, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteRelationship(currentUserId, relationship)
                .onSuccess {
                    refreshStorageStats()
                    _toastMessage.value = "Relationship archive permanently deleted."
                    onDeleted()
                }
                .onFailure {
                    _toastMessage.value = it.localizedMessage ?: "Could not delete relationship."
                }
        }
    }

    fun addMemoriesFromUris(
        relationshipId: String,
        uris: List<Uri>,
        albumName: String,
        caption: String?,
        photoDateEpochDay: Long,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            var successCount = 0
            for (uri in uris) {
                try {
                    val fileName = repository.photoStorage.importPhotoFromUri(currentUserId, uri)
                    val res = repository.saveMemoryPhoto(
                        uid = currentUserId,
                        relationshipId = relationshipId,
                        albumName = albumName,
                        caption = caption,
                        localFileName = fileName,
                        photoDateEpochDay = photoDateEpochDay
                    )
                    if (res.isSuccess) successCount++
                } catch (e: Exception) {
                    Log.e(TAG, "Photo import failed", e)
                }
            }
            refreshStorageStats()
            if (successCount > 0) {
                _toastMessage.value = "Saved $successCount encrypted photo${if (successCount > 1) "s" else ""}."
                onComplete(true)
            } else {
                _toastMessage.value = "Unable to import selected photos."
                onComplete(false)
            }
        }
    }

    fun updateMemoryMetadata(
        memory: MemoryPhoto,
        albumName: String,
        caption: String?,
        photoDateEpochDay: Long,
        favoriteFlag: Boolean
    ) {
        viewModelScope.launch {
            repository.saveMemoryPhoto(
                uid = currentUserId,
                existingId = memory.id,
                relationshipId = memory.relationshipId,
                albumName = albumName,
                caption = caption,
                localFileName = memory.localFileName,
                photoDateEpochDay = photoDateEpochDay,
                favoriteFlag = favoriteFlag
            ).onSuccess {
                _toastMessage.value = "Memory details updated."
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to update memory."
            }
        }
    }

    fun deleteMemory(memory: MemoryPhoto, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteMemoryPhoto(currentUserId, memory)
                .onSuccess {
                    refreshStorageStats()
                    _toastMessage.value = "Photograph deleted."
                    onDeleted()
                }
                .onFailure {
                    _toastMessage.value = it.localizedMessage ?: "Failed to delete photograph."
                }
        }
    }

    fun saveTimelineEvent(
        existingId: String? = null,
        relationshipId: String,
        title: String,
        eventType: TimelineEventType,
        eventDateEpochDay: Long,
        description: String?,
        privateNotesPlain: String?,
        newPhotoUri: Uri?,
        existingPhotoFile: String?,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val photoFile = try {
                if (newPhotoUri != null) {
                    val file = repository.photoStorage.importPhotoFromUri(currentUserId, newPhotoUri)
                    if (!existingPhotoFile.isNullOrBlank()) {
                        repository.photoStorage.deletePhotoFile(currentUserId, existingPhotoFile)
                    }
                    file
                } else existingPhotoFile
            } catch (e: Exception) {
                _toastMessage.value = e.localizedMessage ?: "Failed to encrypt event photo"
                onComplete(false)
                return@launch
            }

            repository.saveTimelineEvent(
                uid = currentUserId,
                existingId = existingId,
                relationshipId = relationshipId,
                title = title,
                eventType = eventType,
                eventDateEpochDay = eventDateEpochDay,
                description = description,
                privateNotesPlain = privateNotesPlain,
                photoFileName = photoFile
            ).onSuccess {
                refreshStorageStats()
                _toastMessage.value = if (existingId == null) "Milestone added to timeline." else "Timeline event updated."
                onComplete(true)
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to save event."
                onComplete(false)
            }
        }
    }

    fun deleteTimelineEvent(event: TimelineEvent) {
        viewModelScope.launch {
            repository.deleteTimelineEvent(currentUserId, event)
                .onSuccess {
                    refreshStorageStats()
                    _toastMessage.value = "Timeline event deleted."
                }
                .onFailure {
                    _toastMessage.value = it.localizedMessage ?: "Failed to delete timeline event."
                }
        }
    }

    fun saveJournalEntry(
        existingId: String? = null,
        relationshipId: String?,
        title: String,
        contentPlain: String,
        mood: JournalMood,
        entryDateEpochDay: Long,
        newPhotoUri: Uri?,
        existingPhotoFile: String?,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val photoFile = try {
                if (newPhotoUri != null) {
                    val file = repository.photoStorage.importPhotoFromUri(currentUserId, newPhotoUri)
                    if (!existingPhotoFile.isNullOrBlank()) {
                        repository.photoStorage.deletePhotoFile(currentUserId, existingPhotoFile)
                    }
                    file
                } else existingPhotoFile
            } catch (e: Exception) {
                _toastMessage.value = e.localizedMessage ?: "Failed to encrypt journal photo"
                onComplete(false)
                return@launch
            }

            repository.saveJournalEntry(
                uid = currentUserId,
                existingId = existingId,
                relationshipId = relationshipId,
                title = title,
                contentPlain = contentPlain,
                mood = mood,
                entryDateEpochDay = entryDateEpochDay,
                photoFileName = photoFile
            ).onSuccess {
                refreshStorageStats()
                _toastMessage.value = if (existingId == null) "Reflection saved." else "Journal entry updated."
                onComplete(true)
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to save journal entry."
                onComplete(false)
            }
        }
    }

    fun deleteJournalEntry(entry: JournalEntry) {
        viewModelScope.launch {
            repository.deleteJournalEntry(currentUserId, entry)
                .onSuccess {
                    refreshStorageStats()
                    _toastMessage.value = "Journal entry deleted."
                }
                .onFailure {
                    _toastMessage.value = it.localizedMessage ?: "Failed to delete entry."
                }
        }
    }

    fun saveImportantDate(
        existingId: String? = null,
        relationshipId: String?,
        title: String,
        dateType: ImportantDateType,
        month: Int,
        dayOfMonth: Int,
        year: Int?,
        recurringYearly: Boolean,
        reminderEnabled: Boolean,
        notes: String?,
        onComplete: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            repository.saveImportantDate(
                uid = currentUserId,
                existingId = existingId,
                relationshipId = relationshipId,
                title = title,
                dateType = dateType,
                month = month,
                dayOfMonth = dayOfMonth,
                year = year,
                recurringYearly = recurringYearly,
                reminderEnabled = reminderEnabled,
                notes = notes
            ).onSuccess {
                _toastMessage.value = "Important date saved."
                onComplete(true)
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to save important date."
                onComplete(false)
            }
        }
    }

    fun toggleDateReminder(date: ImportantDate) {
        viewModelScope.launch {
            repository.saveImportantDate(
                uid = currentUserId,
                existingId = date.id,
                relationshipId = date.relationshipId,
                title = date.title,
                dateType = date.dateTypeEnum,
                month = date.month.toInt(),
                dayOfMonth = date.dayOfMonth.toInt(),
                year = date.year?.toInt(),
                recurringYearly = date.recurringYearly,
                reminderEnabled = !date.reminderEnabled,
                notes = date.notes
            )
        }
    }

    fun deleteImportantDate(date: ImportantDate) {
        viewModelScope.launch {
            repository.deleteImportantDate(currentUserId, date)
                .onSuccess { _toastMessage.value = "Important date removed." }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to delete date." }
        }
    }

    fun purgeOrphanedStorage() {
        viewModelScope.launch {
            val snapshot = (vaultState.value as? UiState.Success)?.data ?: return@launch
            val referenced = buildSet {
                snapshot.relationships.forEach {
                    it.profilePhotoFile?.let(::add)
                    it.coverPhotoFile?.let(::add)
                }
                snapshot.memories.forEach { add(it.localFileName) }
                snapshot.timelineEvents.forEach { it.photoFileName?.let(::add) }
                snapshot.journalEntries.forEach { it.photoFileName?.let(::add) }
            }
            val removed = repository.photoStorage.purgeUnreferencedFiles(currentUserId, referenced)
            refreshStorageStats()
            _toastMessage.value = if (removed > 0) {
                "Cleaned up $removed unreferenced vault file(s)."
            } else {
                "Vault storage is already clean."
            }
        }
    }

    suspend fun buildExportPayload(): String? {
        val snapshot = (vaultState.value as? UiState.Success)?.data ?: return null
        return repository.exportVaultJson(
            uid = currentUserId,
            relationships = snapshot.relationships,
            memories = snapshot.memories,
            events = snapshot.timelineEvents,
            journal = snapshot.journalEntries,
            dates = snapshot.importantDates
        )
    }

    fun restoreFromBackupJson(json: String) {
        viewModelScope.launch {
            repository.restoreVaultFromJson(currentUserId, json)
                .onSuccess { count ->
                    _toastMessage.value = "Restored $count records into your vault."
                }
                .onFailure {
                    _toastMessage.value = "Invalid backup file or restore failed."
                }
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        val result = repository.deleteEntireAccountData(currentUserId)
        if (result.isSuccess) {
            securityPrefs.clearAllForUser(currentUserId)
        }
        return result
    }

    private companion object {
        const val TAG = "VaultVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
