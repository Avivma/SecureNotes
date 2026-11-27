package com.example.securenotes.features.transcript.domain

import com.example.securenotes.core.di.IODispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class AiTaskKind { TRANSCRIBE, SUMMARIZE }

/**
 * Runs the AI work on recordings. It lives as long as the app, so a transcript
 * that was asked for is finished and saved even if its screen was left.
 */
@Singleton
class RecordingAiTasks @Inject constructor(
    private val transcribe: TranscribeRecordingUseCase,
    private val summarize: SummarizeRecordingUseCase,
    private val keyStore: AiKeyStore,
    @IODispatcher ioDispatcher: CoroutineDispatcher,
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val _running = MutableStateFlow<Map<Int, AiTaskKind>>(emptyMap())

    /** What is being done right now, by recording id. */
    val running: StateFlow<Map<Int, AiTaskKind>> = _running.asStateFlow()

    private val _failures = MutableSharedFlow<AiFailure>(extraBufferCapacity = 4)
    val failures: SharedFlow<AiFailure> = _failures.asSharedFlow()

    val hasKey: Boolean get() = !keyStore.key().isNullOrBlank()

    /** Does nothing if that recording is already being worked on. */
    fun start(recordingId: Int, audio: File, kind: AiTaskKind) {
        if (recordingId in _running.value) return
        _running.update { it + (recordingId to kind) }
        scope.launch {
            val failure = try {
                when (kind) {
                    AiTaskKind.TRANSCRIBE -> transcribe(recordingId, audio)
                    AiTaskKind.SUMMARIZE -> summarize(recordingId, audio)
                }
            } finally {
                _running.update { it - recordingId }
            }
            failure?.let { _failures.emit(it) }
        }
    }
}
