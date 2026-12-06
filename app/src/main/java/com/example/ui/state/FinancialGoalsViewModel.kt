package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GoalsAiRepository
import com.example.data.firestore.GoalsDataSource
import com.example.domain.model.FinancialGoal
import com.example.domain.model.GoalCategory
import com.example.domain.model.GoalPriority
import com.example.domain.model.PersonalizedGoalsPlan
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface GoalsDataUiState {
    data object Loading : GoalsDataUiState
    data class Success(val goals: List<FinancialGoal>) : GoalsDataUiState
    data class Error(val message: String) : GoalsDataUiState
}

sealed interface GoalsTipsUiState {
    data object Idle : GoalsTipsUiState
    data object Loading : GoalsTipsUiState
    data class Streaming(val streamedChars: Int) : GoalsTipsUiState
    data class Success(val plan: PersonalizedGoalsPlan) : GoalsTipsUiState
    data class Error(val message: String) : GoalsTipsUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class FinancialGoalsViewModel(
    private val repository: GoalsDataSource,
    private val currentUserId: String,
    private val aiRepository: GoalsAiRepository = GoalsAiRepository(),
    private val onScheduleReminderCheck: () -> Unit = {},
    val isDemoMode: Boolean = false
) : ViewModel() {

    companion object {
        private const val TAG = "FinancialGoalsVM"
    }

    private val retryTrigger = MutableStateFlow(0)

    val goalsState: StateFlow<GoalsDataUiState> = retryTrigger
        .flatMapLatest {
            repository.observeGoals(currentUserId)
                .map<List<FinancialGoal>, GoalsDataUiState> { list ->
                    val currentSelected = _selectedGoalId.value
                    if (currentSelected == null || list.none { it.id == currentSelected }) {
                        _selectedGoalId.value = list.firstOrNull()?.id
                    }
                    GoalsDataUiState.Success(list)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val message = when (firestoreError?.code) {
                        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                            "Access denied for your saved goals. Verify your Google Sign-In session."
                        FirebaseFirestoreException.Code.UNAVAILABLE ->
                            "Firestore is currently unreachable. Check your connection and retry."
                        else -> error.localizedMessage ?: "Failed to load goals from Cloud Firestore."
                    }
                    emit(GoalsDataUiState.Error(message))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = GoalsDataUiState.Loading
        )

    val goals: StateFlow<List<FinancialGoal>> = goalsState
        .map { state -> (state as? GoalsDataUiState.Success)?.goals ?: emptyList() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _selectedGoalId = MutableStateFlow<String?>(null)
    val selectedGoalId: StateFlow<String?> = _selectedGoalId.asStateFlow()

    private val _tipsState = MutableStateFlow<GoalsTipsUiState>(GoalsTipsUiState.Idle)
    val tipsState: StateFlow<GoalsTipsUiState> = _tipsState.asStateFlow()

    private val _lastFocusGoalId = MutableStateFlow<String?>(null)
    val lastFocusGoalId: StateFlow<String?> = _lastFocusGoalId.asStateFlow()

    private val _mutationError = MutableStateFlow<String?>(null)
    val mutationError: StateFlow<String?> = _mutationError.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private var activeTipsJob: Job? = null

    fun selectGoal(goalId: String?) {
        _selectedGoalId.value = goalId
    }

    fun dismissMutationError() {
        _mutationError.value = null
    }

    fun retryObserveGoals() {
        retryTrigger.update { it + 1 }
    }

    fun addGoal(
        name: String,
        category: GoalCategory,
        targetAmount: Double,
        currentAmount: Double,
        targetDate: LocalDate,
        monthlyContribution: Double,
        notes: String = "",
        reminderEnabled: Boolean = true,
        reminderDaysBefore: Int = 30,
        priority: GoalPriority = GoalPriority.MEDIUM
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            _mutationError.value = null
            repository.addGoal(
                userId = currentUserId,
                name = name,
                category = category,
                targetAmount = targetAmount,
                currentAmount = currentAmount,
                targetDate = targetDate,
                monthlyContribution = monthlyContribution,
                notes = notes,
                reminderEnabled = reminderEnabled,
                reminderDaysBefore = reminderDaysBefore,
                priority = priority
            ).onSuccess { createdId ->
                _selectedGoalId.value = createdId
                if (reminderEnabled) {
                    onScheduleReminderCheck()
                }
            }.onFailure { err ->
                _mutationError.value = err.localizedMessage ?: "Failed to save goal to Firestore."
            }
            _isMutating.value = false
        }
    }

    fun updateGoal(
        goalId: String,
        name: String,
        category: GoalCategory,
        targetAmount: Double,
        currentAmount: Double,
        targetDate: LocalDate,
        monthlyContribution: Double,
        notes: String = "",
        reminderEnabled: Boolean = true,
        reminderDaysBefore: Int = 30,
        priority: GoalPriority = GoalPriority.MEDIUM
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            _mutationError.value = null
            repository.updateGoal(
                userId = currentUserId,
                goalId = goalId,
                name = name,
                category = category,
                targetAmount = targetAmount,
                currentAmount = currentAmount,
                targetDate = targetDate,
                monthlyContribution = monthlyContribution,
                notes = notes,
                reminderEnabled = reminderEnabled,
                reminderDaysBefore = reminderDaysBefore,
                priority = priority
            ).onSuccess {
                if (reminderEnabled) {
                    onScheduleReminderCheck()
                }
            }.onFailure { err ->
                _mutationError.value = err.localizedMessage ?: "Failed to update goal in Firestore."
            }
            _isMutating.value = false
        }
    }

    fun updateGoalCurrentAmount(goalId: String, newAmount: Double) {
        val safeAmount = if (newAmount.isFinite()) newAmount.coerceAtLeast(0.0) else 0.0
        viewModelScope.launch {
            _mutationError.value = null
            repository.updateGoalCurrentAmount(
                userId = currentUserId,
                goalId = goalId,
                newAmount = safeAmount
            ).onFailure { err ->
                _mutationError.value = err.localizedMessage ?: "Failed to update saved amount."
            }
        }
    }

    fun incrementGoalProgress(goalId: String, deltaAmount: Double) {
        val currentGoals = (goalsState.value as? GoalsDataUiState.Success)?.goals ?: return
        val target = currentGoals.firstOrNull { it.id == goalId } ?: return
        val nextAmount = (target.currentAmount + deltaAmount).coerceAtLeast(0.0)
        updateGoalCurrentAmount(goalId, nextAmount)
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            _isMutating.value = true
            _mutationError.value = null
            repository.deleteGoal(
                userId = currentUserId,
                goalId = goalId
            ).onSuccess {
                if (_selectedGoalId.value == goalId) {
                    val remaining = (goalsState.value as? GoalsDataUiState.Success)?.goals
                        ?.filterNot { it.id == goalId }
                        .orEmpty()
                    _selectedGoalId.value = remaining.firstOrNull()?.id
                }
            }.onFailure { err ->
                _mutationError.value = err.localizedMessage ?: "Failed to delete goal from Firestore."
            }
            _isMutating.value = false
        }
    }

    fun loadStarterGoals() {
        viewModelScope.launch {
            _isMutating.value = true
            _mutationError.value = null
            repository.seedStarterGoals(currentUserId)
                .onSuccess {
                    onScheduleReminderCheck()
                }
                .onFailure { err ->
                    _mutationError.value = err.localizedMessage ?: "Failed to create sample goals in Firestore."
                }
            _isMutating.value = false
        }
    }

    fun generateInvestmentTips(
        focusGoalId: String? = null,
        userContextNote: String = ""
    ) {
        val snapshot = (goalsState.value as? GoalsDataUiState.Success)?.goals ?: emptyList()
        if (snapshot.isEmpty()) {
            _tipsState.value = GoalsTipsUiState.Error(
                "Add at least one financial goal before generating personalized Gemini investment tips."
            )
            return
        }

        activeTipsJob?.cancel()
        _lastFocusGoalId.value = focusGoalId
        _tipsState.value = GoalsTipsUiState.Loading

        activeTipsJob = viewModelScope.launch {
            try {
                val plan = aiRepository.generateInvestmentTips(
                    goals = snapshot,
                    focusGoalId = focusGoalId,
                    userContextNote = userContextNote.trim(),
                    onFirstChunk = {
                        _tipsState.value = GoalsTipsUiState.Streaming(0)
                    },
                    onStreamProgress = { chars ->
                        _tipsState.value = GoalsTipsUiState.Streaming(chars)
                    }
                )
                _tipsState.value = GoalsTipsUiState.Success(plan)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini tips request timed out after fallback attempt", e)
                _tipsState.value = GoalsTipsUiState.Error(
                    "Gemini request timed out after primary and fallback attempts. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate Gemini investment planning tips", e)
                _tipsState.value = GoalsTipsUiState.Error(
                    GoalsAiRepository.formatGeminiUserError(
                        error = e,
                        fallbackMessage = "Failed to fetch personalized investment tips from Gemini."
                    )
                )
            }
        }
    }

    fun retryLastTipsRequest() {
        generateInvestmentTips(focusGoalId = _lastFocusGoalId.value)
    }
}
