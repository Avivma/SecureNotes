package com.example.securenotes.features.reminder.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securenotes.core.di.IODispatcher
import com.example.securenotes.features.reminder.data.ReminderNotifier
import com.example.securenotes.features.reminder.domain.DeleteReminderUseCase
import com.example.securenotes.features.reminder.domain.ObserveRemindersUseCase
import com.example.securenotes.features.reminder.domain.Reminder
import com.example.securenotes.features.reminder.domain.ReminderScheduler
import com.example.securenotes.features.reminder.domain.RescheduleRemindersUseCase
import com.example.securenotes.features.reminder.domain.SaveReminderUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RemindersUiState(
    val isLoading: Boolean = true,
    /** Earliest first. */
    val reminders: List<Reminder> = emptyList(),
    /** `false`: the phone only allows approximate times, so reminders may come late. */
    val isExactTimeAllowed: Boolean = true,
)

sealed class RemindersIntention {
    /** [id] `null` creates a new reminder. */
    data class Save(val id: Int?, val text: String, val remindAt: Long) : RemindersIntention()
    data class Delete(val id: Int) : RemindersIntention()
    /** The user may have changed the phone's settings meanwhile. */
    object RefreshPermissions : RemindersIntention()
}

sealed class RemindersEvent {
    data class ShowMessage(val message: String) : RemindersEvent()
}

@HiltViewModel
class RemindersViewModel @Inject constructor(
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
    observeReminders: ObserveRemindersUseCase,
    private val saveReminder: SaveReminderUseCase,
    private val deleteReminder: DeleteReminderUseCase,
    private val rescheduleReminders: RescheduleRemindersUseCase,
    private val scheduler: ReminderScheduler,
    private val notifier: ReminderNotifier,
) : ViewModel() {

    private val _state = MutableStateFlow(RemindersUiState(isExactTimeAllowed = scheduler.isExactTimeAllowed))
    val state: StateFlow<RemindersUiState> = _state.asStateFlow()

    private val _event = MutableSharedFlow<RemindersEvent>(extraBufferCapacity = 4)
    val event: SharedFlow<RemindersEvent> = _event.asSharedFlow()

    init {
        viewModelScope.launch {
            observeReminders().collect { reminders ->
                _state.update { it.copy(isLoading = false, reminders = reminders) }
            }
        }
    }

    fun action(intention: RemindersIntention) {
        when (intention) {
            is RemindersIntention.Save -> save(intention)
            is RemindersIntention.Delete -> delete(intention.id)
            RemindersIntention.RefreshPermissions -> refreshPermissions()
        }
    }

    private fun save(intention: RemindersIntention.Save) {
        viewModelScope.launch(ioDispatcher) {
            val message = when (saveReminder(intention.id, intention.text, intention.remindAt)) {
                SaveReminderUseCase.Result.EMPTY_TEXT -> "Write what to remind you of"
                SaveReminderUseCase.Result.TIME_PASSED -> "Pick a time in the future"
                SaveReminderUseCase.Result.NOT_FOUND -> "This reminder no longer exists"
                SaveReminderUseCase.Result.SAVED ->
                    if (notifier.canNotify) {
                        "Reminder saved"
                    } else {
                        "Reminder saved, but notifications are turned off for this app"
                    }
            }
            _event.emit(RemindersEvent.ShowMessage(message))
        }
    }

    private fun delete(id: Int) {
        viewModelScope.launch(ioDispatcher) {
            deleteReminder(id)
            notifier.dismiss(id)
            _event.emit(RemindersEvent.ShowMessage("Reminder deleted"))
        }
    }

    private fun refreshPermissions() {
        val isAllowedNow = scheduler.isExactTimeAllowed
        val wasAllowed = _state.value.isExactTimeAllowed
        _state.update { it.copy(isExactTimeAllowed = isAllowedNow) }
        // Reminders scheduled while only approximate times were allowed become exact.
        if (isAllowedNow && !wasAllowed) viewModelScope.launch(ioDispatcher) { rescheduleReminders() }
    }
}
