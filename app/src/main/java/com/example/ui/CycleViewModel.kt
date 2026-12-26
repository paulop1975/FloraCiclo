package com.example.ui

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.CycleRepository
import com.example.model.CycleEntry
import com.example.model.FlowIntensity
import com.example.model.ManagedProfile
import com.example.model.ProfileShare
import com.example.model.ShareRole
import com.example.model.ShareStatus
import com.example.model.SimpleDate
import com.example.model.TpmEntry
import com.example.model.WomanProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface UiText {
    data class Resource(@param:StringRes val resId: Int) : UiText
    data class Dynamic(val text: String) : UiText
}

@OptIn(ExperimentalCoroutinesApi::class)
class CycleViewModel(
    private val repository: CycleRepository,
    private val currentUserId: String,
    private val currentUserDisplayName: String,
    private val currentUserEmail: String?
) : ViewModel() {

    private val ownedProfilesState: StateFlow<UiState<List<WomanProfile>>> = repository
        .observeProfiles(currentUserId)
        .map<List<WomanProfile>, UiState<List<WomanProfile>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profiles", rootError)
            emit(UiState.Error(rootError.message ?: "Não foi possível carregar os perfis."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val outgoingSharesOrNull: StateFlow<List<ProfileShare>?> = repository
        .observeOutgoingShares(currentUserId)
        .map<List<ProfileShare>, List<ProfileShare>?> { it }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val outgoingShares: StateFlow<List<ProfileShare>> = outgoingSharesOrNull
        .map { it ?: emptyList() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    private val incomingSharesState: StateFlow<List<ProfileShare>> = repository
        .observeIncomingShares(currentUserEmail)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val pendingInvites: StateFlow<List<ProfileShare>> = incomingSharesState
        .map { shares -> shares.filter { it.statusEnum == ShareStatus.PENDING } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val incomingActiveShares: StateFlow<List<ProfileShare>> = incomingSharesState
        .map { shares -> shares.filter { it.statusEnum == ShareStatus.ACTIVE } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    private val sharedProfilesState: StateFlow<List<ManagedProfile>> = incomingActiveShares
        .flatMapLatest { active -> repository.observeSharedProfiles(active) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val managedProfilesState: StateFlow<UiState<List<ManagedProfile>>> = combine(
        ownedProfilesState,
        sharedProfilesState
    ) { ownedState, sharedList ->
        when (ownedState) {
            UiState.Loading -> UiState.Loading
            is UiState.Error -> ownedState
            is UiState.Success -> {
                val ownedManaged = ownedState.data.map { profile ->
                    ManagedProfile(
                        profile = profile,
                        ownerUid = currentUserId,
                        ownerDisplayName = currentUserDisplayName,
                        ownerEmail = currentUserEmail,
                        ownedByCurrentUser = true,
                        role = ShareRole.EDITOR
                    )
                }
                UiState.Success(ownedManaged + sharedList)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    private val _selectedProfileKey = MutableStateFlow<String?>(null)

    val selectedManagedProfile: StateFlow<ManagedProfile?> = combine(
        managedProfilesState,
        _selectedProfileKey
    ) { state, requestedKey ->
        val profiles = (state as? UiState.Success)?.data ?: return@combine null
        if (profiles.isEmpty()) return@combine null
        profiles.firstOrNull { it.stableKey == requestedKey || it.profile.id == requestedKey }
            ?: profiles.first()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    val cyclesState: StateFlow<UiState<List<CycleEntry>>> = selectedManagedProfile
        .flatMapLatest { managed ->
            if (managed == null) {
                flowOf<UiState<List<CycleEntry>>>(UiState.Success(emptyList()))
            } else {
                repository.observeCycles(
                    ownerUid = managed.ownerUid,
                    profileId = managed.profile.id,
                    ownedByCurrentUser = managed.ownedByCurrentUser,
                    currentUserEmail = currentUserEmail
                )
                    .map<List<CycleEntry>, UiState<List<CycleEntry>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing cycles", rootError)
                        emit(UiState.Error(rootError.message ?: "Não foi possível carregar os registos do ciclo."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val tpmEntriesState: StateFlow<UiState<List<TpmEntry>>> = selectedManagedProfile
        .flatMapLatest { managed ->
            if (managed == null) {
                flowOf<UiState<List<TpmEntry>>>(UiState.Success(emptyList()))
            } else {
                repository.observeTpmEntries(
                    ownerUid = managed.ownerUid,
                    profileId = managed.profile.id,
                    ownedByCurrentUser = managed.ownedByCurrentUser,
                    currentUserEmail = currentUserEmail
                )
                    .map<List<TpmEntry>, UiState<List<TpmEntry>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing TPM entries", rootError)
                        emit(UiState.Error(rootError.message ?: "Não foi possível carregar os registos de TPM."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val today = SimpleDate.today()
    private val _currentMonth = MutableStateFlow(today.year to today.month)
    val currentMonth: StateFlow<Pair<Int, Int>> = _currentMonth.asStateFlow()

    private val _selectedDayEpochDay = MutableStateFlow(today.toEpochDay())
    val selectedDayEpochDay: StateFlow<Long> = _selectedDayEpochDay.asStateFlow()

    private val _statusMessage = MutableStateFlow<UiText?>(null)
    val statusMessage: StateFlow<UiText?> = _statusMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isManagingShare = MutableStateFlow(false)
    val isManagingShare: StateFlow<Boolean> = _isManagingShare.asStateFlow()

    init {
        viewModelScope.launch {
            combine(ownedProfilesState, outgoingSharesOrNull) { ownedState, shares ->
                val profiles = (ownedState as? UiState.Success)?.data
                if (profiles != null && shares != null) profiles to shares else null
            }.collect { pair ->
                if (pair != null) {
                    repository.reconcileStaleSharedEmails(currentUserId, pair.first, pair.second)
                }
            }
        }
    }

    fun ensureAccountInitialized() {
        viewModelScope.launch {
            repository.ensureUserAccount(currentUserDisplayName, currentUserEmail)
        }
    }

    suspend fun prepareAccountDeletion(userEmail: String?): Result<Unit> {
        return repository.deleteAllUserData(userEmail)
    }

    fun selectProfile(profileKey: String) {
        _selectedProfileKey.value = profileKey
    }

    fun selectAdjacentProfile(step: Int) {
        val profiles = (managedProfilesState.value as? UiState.Success)?.data ?: return
        val nextKey = resolveAdjacentProfileKey(
            profileKeys = profiles.map { it.stableKey },
            currentKey = selectedManagedProfile.value?.stableKey,
            step = step
        ) ?: return
        _selectedProfileKey.value = nextKey
    }

    fun selectDay(epochDay: Long) {
        _selectedDayEpochDay.value = epochDay
    }

    fun previousMonth() {
        val (year, month) = _currentMonth.value
        _currentMonth.value = if (month == 1) (year - 1) to 12 else year to (month - 1)
    }

    fun nextMonth() {
        val (year, month) = _currentMonth.value
        _currentMonth.value = if (month == 12) (year + 1) to 1 else year to (month + 1)
    }

    fun jumpToToday() {
        val now = SimpleDate.today()
        _currentMonth.value = now.year to now.month
        _selectedDayEpochDay.value = now.toEpochDay()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun saveProfile(
        existingId: String?,
        name: String,
        relationshipLabel: String?,
        avatarColorHex: String,
        cycleLength: Int,
        periodLength: Int,
        lutealLength: Int,
        notes: String?,
        onSuccess: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val model = WomanProfile(
                id = existingId.orEmpty(),
                userId = currentUserId,
                name = name.trim(),
                relationshipLabel = relationshipLabel?.trim(),
                avatarColorHex = avatarColorHex,
                averageCycleLength = cycleLength.toLong(),
                averagePeriodLength = periodLength.toLong(),
                lutealPhaseLength = lutealLength.toLong(),
                notes = notes?.trim()
            )
            if (existingId.isNullOrBlank()) {
                repository.createProfile(model)
                    .onSuccess { newId ->
                        _selectedProfileKey.value = "${currentUserId}_$newId"
                        _statusMessage.value = UiText.Resource(R.string.status_profile_created)
                        onSuccess()
                    }
                    .onFailure {
                        _statusMessage.value = it.localizedMessage?.let { msg -> UiText.Dynamic(msg) }
                            ?: UiText.Resource(R.string.error_create_profile)
                    }
            } else {
                repository.updateProfile(model)
                    .onSuccess {
                        _statusMessage.value = UiText.Resource(R.string.status_profile_updated)
                        onSuccess()
                    }
                    .onFailure {
                        _statusMessage.value = it.localizedMessage?.let { msg -> UiText.Dynamic(msg) }
                            ?: UiText.Resource(R.string.error_update_profile)
                    }
            }
            _isSaving.value = false
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            repository.deleteProfile(profileId)
                .onSuccess {
                    val key = "${currentUserId}_$profileId"
                    if (_selectedProfileKey.value == key || _selectedProfileKey.value == profileId) {
                        _selectedProfileKey.value = null
                    }
                    _statusMessage.value = UiText.Resource(R.string.status_profile_deleted)
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage?.let { msg -> UiText.Dynamic(msg) }
                        ?: UiText.Resource(R.string.error_delete_profile)
                }
        }
    }

    fun saveCycleEntry(
        managedProfile: ManagedProfile,
        existingId: String?,
        startDateEpochDay: Long,
        endDateEpochDay: Long?,
        flowIntensity: FlowIntensity,
        symptoms: List<String>,
        notes: String?,
        onSuccess: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val ownerUid = managedProfile.ownerUid
            val profileId = managedProfile.profile.id
            val entry = CycleEntry(
                id = existingId.orEmpty(),
                userId = ownerUid,
                profileId = profileId,
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay,
                flowIntensity = flowIntensity.name,
                symptoms = symptoms,
                notes = notes?.trim()
            )
            val result = if (existingId.isNullOrBlank()) {
                repository.addCycleEntry(
                    ownerUid = ownerUid,
                    profileId = profileId,
                    entry = entry,
                    profileSharedEmails = managedProfile.profile.sharedEmails
                )
            } else {
                repository.updateCycleEntry(ownerUid, profileId, entry)
            }
            result
                .onSuccess {
                    _statusMessage.value = if (existingId.isNullOrBlank()) {
                        UiText.Resource(R.string.status_cycle_created)
                    } else {
                        UiText.Resource(R.string.status_cycle_updated)
                    }
                    onSuccess()
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage?.let { msg -> UiText.Dynamic(msg) }
                        ?: UiText.Resource(R.string.error_save_cycle)
                }
            _isSaving.value = false
        }
    }

    fun deleteCycleEntry(managedProfile: ManagedProfile, cycleId: String) {
        viewModelScope.launch {
            repository.deleteCycleEntry(managedProfile.ownerUid, managedProfile.profile.id, cycleId)
                .onSuccess { _statusMessage.value = UiText.Resource(R.string.status_cycle_deleted) }
                .onFailure {
                    _statusMessage.value = it.localizedMessage?.let { msg -> UiText.Dynamic(msg) }
                        ?: UiText.Resource(R.string.error_delete_cycle)
                }
        }
    }

    fun saveTpmEntry(
        managedProfile: ManagedProfile,
        existingId: String?,
        startDateEpochDay: Long,
        endDateEpochDay: Long?,
        symptoms: List<String>,
        notes: String?,
        onSuccess: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val ownerUid = managedProfile.ownerUid
            val profileId = managedProfile.profile.id
            val entry = TpmEntry(
                id = existingId.orEmpty(),
                userId = ownerUid,
                profileId = profileId,
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay,
                symptoms = symptoms,
                notes = notes?.trim()
            )
            val result = if (existingId.isNullOrBlank()) {
                repository.addTpmEntry(
                    ownerUid = ownerUid,
                    profileId = profileId,
                    entry = entry,
                    profileSharedEmails = managedProfile.profile.sharedEmails
                )
            } else {
                repository.updateTpmEntry(ownerUid, profileId, entry)
            }
            result
                .onSuccess {
                    _statusMessage.value = if (existingId.isNullOrBlank()) {
                        UiText.Resource(R.string.status_tpm_created)
                    } else {
                        UiText.Resource(R.string.status_tpm_updated)
                    }
                    onSuccess()
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage?.let { msg -> UiText.Dynamic(msg) }
                        ?: UiText.Resource(R.string.error_save_tpm)
                }
            _isSaving.value = false
        }
    }

    fun deleteTpmEntry(managedProfile: ManagedProfile, tpmId: String) {
        viewModelScope.launch {
            repository.deleteTpmEntry(managedProfile.ownerUid, managedProfile.profile.id, tpmId)
                .onSuccess { _statusMessage.value = UiText.Resource(R.string.status_tpm_deleted) }
                .onFailure {
                    _statusMessage.value = it.localizedMessage?.let { msg -> UiText.Dynamic(msg) }
                        ?: UiText.Resource(R.string.error_delete_tpm)
                }
        }
    }

    fun shareProfile(
        profile: WomanProfile,
        targetEmail: String,
        role: ShareRole,
        onSuccess: () -> Unit
    ) {
        if (_isManagingShare.value) return
        viewModelScope.launch {
            _isManagingShare.value = true
            repository.shareProfileByEmail(
                profile = profile,
                ownerDisplayName = currentUserDisplayName,
                ownerEmail = currentUserEmail,
                targetEmail = targetEmail,
                role = role
            ).onSuccess {
                _statusMessage.value = UiText.Resource(R.string.share_status_invited)
                onSuccess()
            }.onFailure {
                _statusMessage.value = it.localizedMessage?.let { msg -> UiText.Dynamic(msg) }
                    ?: UiText.Resource(R.string.share_error_invite)
            }
            _isManagingShare.value = false
        }
    }

    fun updateShareRole(share: ProfileShare, newRole: ShareRole) {
        if (_isManagingShare.value) return
        viewModelScope.launch {
            _isManagingShare.value = true
            repository.updateShareRole(share, newRole)
                .onSuccess {
                    _statusMessage.value = UiText.Resource(R.string.share_status_role_updated)
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage?.let { msg -> UiText.Dynamic(msg) }
                        ?: UiText.Resource(R.string.share_error_update_role)
                }
            _isManagingShare.value = false
        }
    }

    fun revokeShare(share: ProfileShare) {
        if (_isManagingShare.value) return
        viewModelScope.launch {
            _isManagingShare.value = true
            repository.revokeShare(share)
                .onSuccess {
                    _statusMessage.value = UiText.Resource(R.string.share_status_revoked)
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage?.let { msg -> UiText.Dynamic(msg) }
                        ?: UiText.Resource(R.string.share_error_revoke)
                }
            _isManagingShare.value = false
        }
    }

    fun acceptInvite(share: ProfileShare) {
        if (_isManagingShare.value) return
        viewModelScope.launch {
            _isManagingShare.value = true
            repository.acceptShare(
                share = share,
                memberDisplayName = currentUserDisplayName,
                memberEmail = currentUserEmail
            ).onSuccess {
                _selectedProfileKey.value = "${share.ownerUid}_${share.profileId}"
                _statusMessage.value = UiText.Resource(R.string.share_status_accepted)
            }.onFailure {
                _statusMessage.value = it.localizedMessage?.let { msg -> UiText.Dynamic(msg) }
                    ?: UiText.Resource(R.string.share_error_accept)
            }
            _isManagingShare.value = false
        }
    }

    fun declineOrLeaveShare(share: ProfileShare, isLeaving: Boolean) {
        if (_isManagingShare.value) return
        viewModelScope.launch {
            _isManagingShare.value = true
            repository.declineOrLeaveShare(share)
                .onSuccess {
                    val key = "${share.ownerUid}_${share.profileId}"
                    if (_selectedProfileKey.value == key) {
                        _selectedProfileKey.value = null
                    }
                    _statusMessage.value = UiText.Resource(
                        if (isLeaving) R.string.share_status_left else R.string.share_status_declined
                    )
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage?.let { msg -> UiText.Dynamic(msg) }
                        ?: UiText.Resource(R.string.share_error_leave)
                }
            _isManagingShare.value = false
        }
    }

    private companion object {
        const val TAG = "CycleVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

internal fun resolveAdjacentProfileKey(
    profileKeys: List<String>,
    currentKey: String?,
    step: Int
): String? {
    if (profileKeys.size <= 1 || step == 0) return null
    val currentIndex = profileKeys.indexOf(currentKey).let { if (it >= 0) it else 0 }
    val nextIndex = ((currentIndex + step) % profileKeys.size + profileKeys.size) % profileKeys.size
    return profileKeys[nextIndex]
}
