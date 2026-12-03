package com.example.ui

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.CycleRepository
import com.example.model.CycleEntry
import com.example.model.FlowIntensity
import com.example.model.SimpleDate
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
    private val currentUserId: String
) : ViewModel() {

    val profilesState: StateFlow<UiState<List<WomanProfile>>> = repository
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

    private val _selectedProfileId = MutableStateFlow<String?>(null)
    val selectedProfileId: StateFlow<String?> = _selectedProfileId.asStateFlow()

    val selectedProfile: StateFlow<WomanProfile?> = combine(profilesState, _selectedProfileId) { state, requestedId ->
        val profiles = (state as? UiState.Success)?.data ?: return@combine null
        if (profiles.isEmpty()) return@combine null
        profiles.firstOrNull { it.id == requestedId } ?: profiles.first()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    val cyclesState: StateFlow<UiState<List<CycleEntry>>> = selectedProfile
        .flatMapLatest { profile ->
            if (profile == null) {
                flowOf<UiState<List<CycleEntry>>>(UiState.Success(emptyList()))
            } else {
                repository.observeCycles(currentUserId, profile.id)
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

    private val today = SimpleDate.today()
    private val _currentMonth = MutableStateFlow(today.year to today.month)
    val currentMonth: StateFlow<Pair<Int, Int>> = _currentMonth.asStateFlow()

    private val _selectedDayEpochDay = MutableStateFlow(today.toEpochDay())
    val selectedDayEpochDay: StateFlow<Long> = _selectedDayEpochDay.asStateFlow()

    private val _statusMessage = MutableStateFlow<UiText?>(null)
    val statusMessage: StateFlow<UiText?> = _statusMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun ensureAccountInitialized(displayName: String, email: String?) {
        viewModelScope.launch {
            repository.ensureUserAccount(displayName, email)
        }
    }

    fun selectProfile(profileId: String) {
        _selectedProfileId.value = profileId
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
                        _selectedProfileId.value = newId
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
                    if (_selectedProfileId.value == profileId) {
                        _selectedProfileId.value = null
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
        profileId: String,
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
            val entry = CycleEntry(
                id = existingId.orEmpty(),
                userId = currentUserId,
                profileId = profileId,
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay,
                flowIntensity = flowIntensity.name,
                symptoms = symptoms,
                notes = notes?.trim()
            )
            val result = if (existingId.isNullOrBlank()) {
                repository.addCycleEntry(profileId, entry)
            } else {
                repository.updateCycleEntry(profileId, entry)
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

    fun deleteCycleEntry(profileId: String, cycleId: String) {
        viewModelScope.launch {
            repository.deleteCycleEntry(profileId, cycleId)
                .onSuccess { _statusMessage.value = UiText.Resource(R.string.status_cycle_deleted) }
                .onFailure {
                    _statusMessage.value = it.localizedMessage?.let { msg -> UiText.Dynamic(msg) }
                        ?: UiText.Resource(R.string.error_delete_cycle)
                }
        }
    }

    private companion object {
        const val TAG = "CycleVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
