package com.example.securenotes.features.recordings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securenotes.core.di.IODispatcher
import com.example.securenotes.features.recordings.audio.VoicePlayer
import com.example.securenotes.features.recordings.audio.VoiceRecorder
import com.example.securenotes.features.recordings.domain.DeleteRecordingUseCase
import com.example.securenotes.features.recordings.domain.NoteRecordings
import com.example.securenotes.features.recordings.domain.ObserveRecordingsByNoteUseCase
import com.example.securenotes.features.recordings.domain.ObserveRecordingsUseCase
import com.example.securenotes.features.recordings.domain.InlineState
import com.example.securenotes.features.recordings.domain.Recording
import com.example.securenotes.features.recordings.domain.RecordingRepository
import com.example.securenotes.features.transcript.domain.AiTaskKind
import com.example.securenotes.features.transcript.domain.RecordingAiTasks
import com.example.securenotes.features.transcript.domain.RecordingTextRepository
import com.example.securenotes.features.transcript.domain.RecordingTexts
import com.example.securenotes.shared.domain.repository.NoteRepository
import com.example.securenotes.shared.utils.Consts
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/** How the recording that is loaded in the player stands. */
data class RecordingPlayback(val isPaused: Boolean, val positionMs: Long)

data class RecordingsUiState(
    val isLoading: Boolean = true,
    /** The recordings of the shown note (the note's own screen and the editor's chip). */
    val recordings: List<Recording> = emptyList(),
    /**
     * Recordings of the shown note that were deleted while this was alive, by
     * uuid. The editor takes their lines out of the note's text, also when the
     * deleting was done in another screen while the editor was not shown.
     */
    val deletedRecordingUuids: Set<String> = emptySet(),
    /** Title of the shown note. */
    val noteTitle: String = "",
    /** Every note that has recordings (the Recordings tab). */
    val notesWithRecordings: List<NoteRecordings> = emptyList(),
    /**
     * The recording that was just made, by uuid. A recordings screen scrolls
     * to it and lights it up for a moment, then tells so with
     * [RecordingsIntention.NewRecordingShown]. The note screen lights up its
     * recordings chip and hands it to the note's recordings screen when that
     * is opened. Not set for a recording made for a note's text.
     */
    val newRecordingUuid: String? = null,
    val isRecording: Boolean = false,
    /** The running recording is paused: it is kept open and goes on in the same file. */
    val isRecordingPaused: Boolean = false,
    /** Length of the running recording so far. */
    val recordingElapsedMs: Long = 0L,
    /** Id of the recording that is playing or paused, or `null`. */
    val playingId: Int? = null,
    val isPlaybackPaused: Boolean = false,
    val playPositionMs: Long = 0L,
    /** The running recording was started from the Recordings tab, where the note is picked while it runs. */
    val isQuickRecording: Boolean = false,
    /** The note the quick recording will belong to; `null` is no note. */
    val quickRecordingNoteId: Int? = null,
    /** Every note, for picking where a quick recording belongs. */
    val noteChoices: List<NoteChoice> = emptyList(),
    /** What the AI wrote about each recording, by recording id. */
    val texts: Map<Int, RecordingTexts> = emptyMap(),
    /** The AI work running right now, by recording id. */
    val aiTasks: Map<Int, AiTaskKind> = emptyMap(),
) {
    /** `null` unless [recording] is the one playing or paused. */
    fun playbackOf(recording: Recording): RecordingPlayback? =
        if (playingId == recording.id) RecordingPlayback(isPlaybackPaused, playPositionMs) else null
}

data class NoteChoice(val id: Int, val title: String)

sealed class RecordingsIntention {
    /** The note the screen shows; [Consts.NO_ID] for a note that was not saved yet. */
    data class ShowNote(val noteId: Int) : RecordingsIntention()
    /** The screen lists the recordings of every note. */
    object ShowAllNotes : RecordingsIntention()
    /**
     * Needs the microphone permission to be granted already.
     * @param placeInText the recording is also shown inside the note's text: once
     * it is saved, [RecordingsEvent.PlaceInText] says so.
     */
    data class StartRecording(val noteId: Int, val placeInText: Boolean = false) : RecordingsIntention()
    /** Starts a recording whose note is picked while it runs. Needs the microphone permission too. */
    object StartQuickRecording : RecordingsIntention()
    /** Where the running quick recording will belong; `null` is no note. */
    data class ChooseQuickRecordingNote(val noteId: Int?) : RecordingsIntention()
    /** Pauses the running recording; goes on if it is paused. */
    object ToggleRecordingPause : RecordingsIntention()
    /** The screen showed the new recording ([RecordingsUiState.newRecordingUuid]). */
    object NewRecordingShown : RecordingsIntention()
    /** A recording made elsewhere a moment ago is shown here as the new one. */
    data class ShowAsNew(val recordingUuid: String) : RecordingsIntention()
    /** Stops and saves the running recording. */
    object StopRecording : RecordingsIntention()
    /** Stops the running recording and throws it away. */
    object DiscardRecording : RecordingsIntention()
    /** Plays the recording; pauses it if it is playing; goes on if it is paused. */
    data class TogglePlay(val recording: Recording) : RecordingsIntention()
    /** Stops the playing and goes back to the start. */
    object StopPlaying : RecordingsIntention()
    /** Jumps to a place in the recording. One that is not playing is made ready there, paused. */
    data class Seek(val recording: Recording, val positionMs: Long) : RecordingsIntention()
    data class Delete(val recording: Recording) : RecordingsIntention()
    /** How the recording is shown inside a note's text. It is remembered. */
    data class SetInlineState(val recording: Recording, val state: InlineState) : RecordingsIntention()
    /** Turns the recording into text, word for word. */
    data class Transcribe(val recording: Recording) : RecordingsIntention()
    /** Writes one very short sentence about the recording. */
    data class Summarize(val recording: Recording) : RecordingsIntention()
    /** The screen is no longer visible: a running recording is saved, playback stops. */
    object StopEverything : RecordingsIntention()
}

sealed class RecordingsEvent {
    data class ShowMessage(val message: String) : RecordingsEvent()
    /** A recording that was asked to be shown inside the note's text was saved. */
    data class PlaceInText(val recordingUuid: String) : RecordingsEvent()
}

/**
 * The microphone and the speaker are used on the main thread (their Android
 * classes call back there); files and the database on [ioDispatcher].
 */
@HiltViewModel
class RecordingsViewModel @Inject constructor(
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
    private val observeRecordings: ObserveRecordingsUseCase,
    private val observeRecordingsByNote: ObserveRecordingsByNoteUseCase,
    private val noteRepository: NoteRepository,
    private val deleteRecording: DeleteRecordingUseCase,
    private val repository: RecordingRepository,
    private val recorder: VoiceRecorder,
    private val player: VoicePlayer,
    private val aiTasks: RecordingAiTasks,
    private val recordingTexts: RecordingTextRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(RecordingsUiState())
    val state: StateFlow<RecordingsUiState> = _state.asStateFlow()

    private val _event = MutableSharedFlow<RecordingsEvent>(extraBufferCapacity = 4)
    val event: SharedFlow<RecordingsEvent> = _event.asSharedFlow()

    private val noteId = MutableStateFlow(Consts.NO_ID)
    private var allNotesJob: Job? = null

    /** The file and note of the running recording. */
    private var recordingFile: File? = null

    /** `null` for a quick recording: its note is known only when it is stopped. */
    private var recordingNoteId: Int? = null
    private var placeRecordingInText = false
    private var ticker: Job? = null

    /** Not cancelled with the screen: a recording that was made is always saved. */
    private val saveScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    init {
        observeShownNote()
        observeAi()
    }

    fun action(intention: RecordingsIntention) {
        when (intention) {
            is RecordingsIntention.ShowNote -> noteId.value = intention.noteId
            RecordingsIntention.ShowAllNotes -> observeAllNotes()
            is RecordingsIntention.StartRecording -> startRecording(intention.noteId, intention.placeInText)
            RecordingsIntention.StartQuickRecording -> startRecording(noteId = null)
            is RecordingsIntention.ChooseQuickRecordingNote ->
                _state.update { it.copy(quickRecordingNoteId = intention.noteId) }
            RecordingsIntention.ToggleRecordingPause -> toggleRecordingPause()
            RecordingsIntention.NewRecordingShown -> _state.update { it.copy(newRecordingUuid = null) }
            is RecordingsIntention.ShowAsNew -> _state.update { it.copy(newRecordingUuid = intention.recordingUuid) }
            RecordingsIntention.StopRecording -> stopRecording()
            RecordingsIntention.DiscardRecording -> discardRecording()
            is RecordingsIntention.TogglePlay -> togglePlay(intention.recording)
            RecordingsIntention.StopPlaying -> stopPlaying()
            is RecordingsIntention.Seek -> seek(intention.recording, intention.positionMs)
            is RecordingsIntention.Delete -> delete(intention.recording)
            is RecordingsIntention.SetInlineState -> viewModelScope.launch(ioDispatcher) {
                repository.setInlineState(intention.recording.id, intention.state)
            }
            is RecordingsIntention.Transcribe -> startAi(intention.recording, AiTaskKind.TRANSCRIBE)
            is RecordingsIntention.Summarize -> startAi(intention.recording, AiTaskKind.SUMMARIZE)
            RecordingsIntention.StopEverything -> {
                stopRecording()
                stopPlaying()
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeShownNote() {
        viewModelScope.launch {
            noteId
                .flatMapLatest { id -> if (id == Consts.NO_ID) flowOf(emptyList()) else observeRecordings(id) }
                .collect { recordings ->
                    _state.update { state ->
                        val stillThere = recordings.mapTo(mutableSetOf()) { it.uuid }
                        val deleted = state.recordings.map { it.uuid }.filterNot { it in stillThere }
                        state.copy(
                            recordings = recordings,
                            deletedRecordingUuids = state.deletedRecordingUuids + deleted,
                            isLoading = false,
                        )
                    }
                }
        }
        viewModelScope.launch(ioDispatcher) {
            noteId.collect { id ->
                val title = if (id == Consts.NO_ID) "" else noteRepository.getNote(id)?.title.orEmpty()
                _state.update { it.copy(noteTitle = title) }
            }
        }
    }

    private fun observeAllNotes() {
        if (allNotesJob != null) return
        allNotesJob = viewModelScope.launch {
            observeRecordingsByNote().collect { groups ->
                _state.update { it.copy(notesWithRecordings = groups, isLoading = false) }
            }
        }
        viewModelScope.launch {
            noteRepository.getNotesStream().collect { notes ->
                _state.update { state -> state.copy(noteChoices = notes.map { NoteChoice(it.id, it.title) }) }
            }
        }
    }

    /** @param noteId the note the recording belongs to, or `null` for a quick recording. */
    private fun startRecording(noteId: Int?, placeInText: Boolean = false) {
        if (recorder.isRecording || noteId == Consts.NO_ID) return
        stopPlaying()
        val file = repository.newFile()
        if (!recorder.start(file, onLimitReached = ::stopRecording)) {
            repository.discard(file)
            _event.tryEmit(RecordingsEvent.ShowMessage("Could not start recording. Is the microphone in use?"))
            return
        }
        recordingFile = file
        recordingNoteId = noteId
        placeRecordingInText = placeInText
        _state.update {
            it.copy(
                isRecording = true,
                isRecordingPaused = false,
                recordingElapsedMs = 0L,
                isQuickRecording = noteId == null,
                quickRecordingNoteId = null,
            )
        }
        tick { _state.update { it.copy(recordingElapsedMs = recorder.elapsedMs) } }
    }

    private fun toggleRecordingPause() {
        if (!recorder.isRecording) return
        val done = if (recorder.isPaused) recorder.resume() else recorder.pause()
        if (!done) {
            _event.tryEmit(RecordingsEvent.ShowMessage("Could not go on recording. Is the microphone in use?"))
        }
        _state.update { it.copy(isRecordingPaused = recorder.isPaused, recordingElapsedMs = recorder.elapsedMs) }
    }

    private fun stopRecording() {
        val file = recordingFile ?: return
        val noteId = recordingNoteId ?: _state.value.quickRecordingNoteId
        recordingFile = null
        ticker?.cancel()
        val placeInText = placeRecordingInText
        val durationMs = recorder.stop()
        _state.update { it.copy(isRecording = false, isRecordingPaused = false, recordingElapsedMs = 0L, isQuickRecording = false) }
        saveScope.launch {
            if (durationMs == null) {
                repository.discard(file)
                _event.emit(RecordingsEvent.ShowMessage("The recording was too short"))
            } else {
                val uuid = repository.add(noteId ?: Recording.NO_NOTE, file, durationMs)
                if (placeInText) {
                    _event.emit(RecordingsEvent.PlaceInText(uuid))
                } else {
                    _state.update { it.copy(newRecordingUuid = uuid) }
                }
            }
        }
    }

    private fun discardRecording() {
        val file = recordingFile ?: return
        recordingFile = null
        ticker?.cancel()
        recorder.stop()
        _state.update { it.copy(isRecording = false, isRecordingPaused = false, recordingElapsedMs = 0L, isQuickRecording = false) }
        saveScope.launch { repository.discard(file) }
        _event.tryEmit(RecordingsEvent.ShowMessage("Recording discarded"))
    }

    private fun togglePlay(recording: Recording) {
        val state = _state.value
        when {
            state.playingId != recording.id -> load(recording, atMs = 0L, paused = false)
            state.isPlaybackPaused -> {
                if (recorder.isRecording) return
                player.resume()
                _state.update { it.copy(isPlaybackPaused = false) }
                followPlaying()
            }
            else -> {
                player.pause()
                ticker?.cancel()
                _state.update { it.copy(isPlaybackPaused = true, playPositionMs = player.positionMs) }
            }
        }
    }

    private fun seek(recording: Recording, positionMs: Long) {
        val to = positionMs.coerceIn(0L, recording.durationMs)
        if (_state.value.playingId == recording.id) {
            player.seekTo(to)
            _state.update { it.copy(playPositionMs = to) }
        } else {
            load(recording, atMs = to, paused = true)
        }
    }

    /** Puts [recording] in the player, in place of whatever was there. */
    private fun load(recording: Recording, atMs: Long, paused: Boolean) {
        stopPlaying()
        if (recorder.isRecording) return
        if (!player.play(recording.file, onFinished = ::stopPlaying, startAtMs = atMs, paused = paused)) {
            _event.tryEmit(RecordingsEvent.ShowMessage("This recording cannot be played"))
            return
        }
        _state.update { it.copy(playingId = recording.id, playPositionMs = atMs, isPlaybackPaused = paused) }
        if (!paused) followPlaying()
    }

    private fun followPlaying() = tick { _state.update { it.copy(playPositionMs = player.positionMs) } }

    private fun stopPlaying() {
        if (_state.value.playingId == null) return
        ticker?.cancel()
        player.stop()
        _state.update { it.copy(playingId = null, playPositionMs = 0L, isPlaybackPaused = false) }
    }

    private fun observeAi() {
        viewModelScope.launch {
            recordingTexts.observeAll().collect { texts -> _state.update { it.copy(texts = texts) } }
        }
        viewModelScope.launch {
            aiTasks.running.collect { running -> _state.update { it.copy(aiTasks = running) } }
        }
        viewModelScope.launch {
            aiTasks.failures.collect { _event.emit(RecordingsEvent.ShowMessage(it.message)) }
        }
    }

    private fun startAi(recording: Recording, kind: AiTaskKind) = aiTasks.start(recording.id, recording.file, kind)

    private fun delete(recording: Recording) {
        if (_state.value.playingId == recording.id) stopPlaying()
        viewModelScope.launch(ioDispatcher) { deleteRecording(recording.id) }
    }

    /** Runs [update] several times a second, for the running clock of a recording or playback. */
    private fun tick(update: () -> Unit) {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (isActive) {
                update()
                delay(TICK_MS)
            }
        }
    }

    override fun onCleared() {
        // Going back throws the recording away before this; anything else that ends the screen keeps it.
        stopRecording()
        player.stop()
        super.onCleared()
    }

    private companion object {
        const val TICK_MS = 200L
    }
}
