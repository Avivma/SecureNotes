package com.example.securenotes.features.applock.ui

import androidx.lifecycle.ViewModel
import com.example.securenotes.features.applock.domain.Pattern
import com.example.securenotes.features.applock.domain.PatternLock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/** Where the setting of a new pattern stands. */
enum class SetStep { NONE, DRAW, DRAW_AGAIN }

data class AppLockUiState(
    val hasPattern: Boolean = false,
    val step: SetStep = SetStep.NONE,
    /** What was wrong with the last drawing, or `null`. */
    val problem: String? = null,
    /** A pattern was saved a moment ago, on this visit to the screen. */
    val isJustSaved: Boolean = false,
)

@HiltViewModel
class AppLockViewModel @Inject constructor(
    private val patternLock: PatternLock,
) : ViewModel() {

    private val _state = MutableStateFlow(AppLockUiState(hasPattern = patternLock.hasPattern))
    val state: StateFlow<AppLockUiState> = _state.asStateFlow()

    /** The first drawing, kept only until the second one is compared with it. */
    private var first: Pattern? = null

    /** Starts (or starts over) the setting of a new pattern. */
    fun startSetting() {
        first = null
        _state.update { it.copy(step = SetStep.DRAW, problem = null, isJustSaved = false) }
    }

    fun cancelSetting() {
        first = null
        _state.update { it.copy(step = SetStep.NONE, problem = null) }
    }

    fun drawn(pattern: Pattern) {
        when (_state.value.step) {
            SetStep.NONE -> Unit
            SetStep.DRAW ->
                if (PatternLock.isValid(pattern)) {
                    first = pattern
                    _state.update { it.copy(step = SetStep.DRAW_AGAIN, problem = null) }
                } else {
                    _state.update { it.copy(problem = "Connect at least ${PatternLock.MIN_DOTS} dots") }
                }
            SetStep.DRAW_AGAIN ->
                if (pattern == first && patternLock.set(pattern)) {
                    first = null
                    _state.update { AppLockUiState(hasPattern = true, isJustSaved = true) }
                } else {
                    _state.update { it.copy(problem = "Not the same pattern. Try again.") }
                }
        }
    }

    fun remove() {
        patternLock.remove()
        _state.update { AppLockUiState(hasPattern = false) }
    }
}
