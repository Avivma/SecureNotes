package com.example.securenotes.features.modifynote.ui

import androidx.lifecycle.ViewModel
import com.example.securenotes.features.transcript.domain.AiAnswer
import com.example.securenotes.features.transcript.domain.AiFailure
import com.example.securenotes.features.transcript.domain.SuggestTitleUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Gets a suggested short line for a folded part from the AI service. */
@HiltViewModel
class FoldTitleViewModel @Inject constructor(
    private val suggestTitle: SuggestTitleUseCase,
) : ViewModel() {

    /** `null` when a suggestion can be asked for; otherwise what to tell the user. */
    val whyNotAvailable: String? get() = if (suggestTitle.isAvailable) null else AiFailure.NO_KEY.message

    /** The suggestion, or `Result.failure` with a message for the user. */
    suspend fun suggest(text: String, notLike: String): Result<String> =
        when (val answer = suggestTitle(text, notLike)) {
            is AiAnswer.Text -> Result.success(answer.text)
            is AiAnswer.Failure -> Result.failure(IllegalStateException(answer.reason.message))
        }
}
