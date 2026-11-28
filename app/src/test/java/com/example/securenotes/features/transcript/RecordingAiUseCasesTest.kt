package com.example.securenotes.features.transcript

import com.example.securenotes.features.transcript.domain.AiAnswer
import com.example.securenotes.features.transcript.domain.AiFailure
import com.example.securenotes.features.transcript.domain.AiTaskKind
import com.example.securenotes.features.transcript.domain.RecordingAi
import com.example.securenotes.features.transcript.domain.RecordingTextRepository
import com.example.securenotes.features.transcript.domain.RecordingTexts
import com.example.securenotes.features.transcript.domain.SummarizeRecordingUseCase
import com.example.securenotes.features.transcript.domain.TranscribeRecordingUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RecordingAiUseCasesTest {

    private val ai = FakeAi()
    private val texts = FakeTexts()
    private val sound = File("sound.m4a")

    @Test
    fun transcript_isSaved_trimmed() = runBlocking {
        ai.answer = AiAnswer.Text("  the words \n")

        assertNull(TranscribeRecordingUseCase(ai, texts)(7, sound))

        assertEquals("the words", texts.transcripts[7])
        assertEquals(sound, ai.sentAudio.single())
    }

    @Test
    fun recordingWithoutSpeech_savesNothing() = runBlocking {
        ai.answer = AiAnswer.Text("No speech.")

        assertEquals(AiFailure.NO_SPEECH, TranscribeRecordingUseCase(ai, texts)(7, sound))
        assertEquals(AiFailure.NO_SPEECH, SummarizeRecordingUseCase(ai, texts)(7, sound))

        assertTrue(texts.transcripts.isEmpty() && texts.summaries.isEmpty())
    }

    @Test
    fun emptyAnswer_meansNoSpeech() = runBlocking {
        ai.answer = AiAnswer.Text(" ")

        assertEquals(AiFailure.NO_SPEECH, TranscribeRecordingUseCase(ai, texts)(7, sound))
        assertTrue(texts.transcripts.isEmpty())
    }

    @Test
    fun failure_isPassedOn_andNothingIsSaved() = runBlocking {
        ai.answer = AiAnswer.Failure(AiFailure.LIMIT_REACHED)

        assertEquals(AiFailure.LIMIT_REACHED, TranscribeRecordingUseCase(ai, texts)(7, sound))
        assertTrue(texts.transcripts.isEmpty())
    }

    @Test
    fun summary_ofARecordingNotTranscribed_sendsTheSound() = runBlocking {
        ai.answer = AiAnswer.Text("About the roof.")

        assertNull(SummarizeRecordingUseCase(ai, texts)(7, sound))

        assertEquals("About the roof.", texts.summaries[7])
        assertEquals(sound, ai.sentAudio.single())
    }

    @Test
    fun summary_ofATranscribedRecording_sendsTheTextOnly() = runBlocking {
        texts.transcripts[7] = "long talk about the roof"
        ai.answer = AiAnswer.Text("About the roof.")

        assertNull(SummarizeRecordingUseCase(ai, texts)(7, sound))

        assertEquals("About the roof.", texts.summaries[7])
        assertNull("the sound is not sent again", ai.sentAudio.single())
        assertTrue(ai.sentRequests.single().endsWith("long talk about the roof"))
    }

    @Test
    fun summary_longerThanFiveWords_isCutToFiveWords_onOneLine() = runBlocking {
        ai.answer = AiAnswer.Text("Fixing the roof,\nbefore winter, with Dan and Noa.")

        assertNull(SummarizeRecordingUseCase(ai, texts)(7, sound))

        assertEquals("Fixing the roof, before winter", texts.summaries[7])
    }

    @Test
    fun summary_isAskedFor_asOneToFiveWords() = runBlocking {
        ai.answer = AiAnswer.Text("Roof repair")

        SummarizeRecordingUseCase(ai, texts)(7, sound)

        assertTrue(ai.sentRequests.single().contains("1 to 5 words"))
        assertEquals("Roof repair", texts.summaries[7])
    }

    private class FakeAi : RecordingAi {
        var answer: AiAnswer = AiAnswer.Text("")
        val sentRequests = mutableListOf<String>()
        val sentAudio = mutableListOf<File?>()

        override suspend fun ask(job: AiTaskKind, request: String, audio: File?): AiAnswer {
            sentRequests += request
            sentAudio += audio
            return answer
        }
    }

    private class FakeTexts : RecordingTextRepository {
        val transcripts = mutableMapOf<Int, String>()
        val summaries = mutableMapOf<Int, String>()

        override fun observeAll(): Flow<Map<Int, RecordingTexts>> = flowOf(emptyMap())
        override suspend fun transcriptOf(recordingId: Int) = transcripts[recordingId]
        override suspend fun saveTranscript(recordingId: Int, text: String) { transcripts[recordingId] = text }
        override suspend fun saveSummary(recordingId: Int, text: String) { summaries[recordingId] = text }
    }
}
