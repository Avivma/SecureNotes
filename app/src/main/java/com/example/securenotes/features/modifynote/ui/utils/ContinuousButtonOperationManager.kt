package com.example.securenotes.features.modifynote.ui.utils

import androidx.lifecycle.LiveData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Drives press-and-hold buttons (undo / redo). Tap → operation runs once.
 * Press-and-hold (>= 750ms) → operation repeats every 100ms while
 * [continuouslyAdditionCondition] stays true.
 *
 * ## Race-free contract
 *
 *  - [start] always cancels any previous job before launching a new one, so
 *    orphan jobs from earlier rapid taps can never enter the continuous loop.
 *  - The first operation is wrapped in [NonCancellable], so even if [stop]
 *    arrives before the coroutine reaches its first suspension point, the
 *    user's tap still registers as exactly one operation.
 *  - The launch dispatches directly on [Dispatchers.Main]. The previous
 *    implementation hopped IO → Main, which opened a wide window where rapid
 *    taps would race start/stop and either drop operations entirely or leak
 *    into the auto-repeat loop, causing the "jumping" symptom (a single tap
 *    auto-undoing several entries).
 */
class ContinuousButtonOperationManager(
    val scope: CoroutineScope,
    val continuouslyAdditionCondition: LiveData<Boolean>,
) {
    private var operationJob: Job? = null

    fun start(operation: suspend () -> Unit) {
        // Cancel any previous job so a fast tap-tap can't leave an orphan
        // running its delay/loop.
        operationJob?.cancel()
        operationJob = scope.launch(Dispatchers.Main) {
            // First fire is unconditional — even on an immediate stop, the
            // user's tap must still produce exactly one operation.
            withContext(NonCancellable) {
                operation()
            }
            // Hold-to-repeat threshold; cancellable so a release within this
            // window keeps the tap as a single operation.
            delay(HOLD_THRESHOLD_MS)
            while (isActive && continuouslyAdditionCondition.value == true) {
                operation()
                delay(REPEAT_INTERVAL_MS)
            }
        }
    }

    fun stop() {
        operationJob?.cancel()
        operationJob = null
    }

    companion object {
        private const val HOLD_THRESHOLD_MS = 750L
        private const val REPEAT_INTERVAL_MS = 100L
    }
}