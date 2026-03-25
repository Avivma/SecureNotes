package com.example.securenotes.features.recent.domain.repository

import com.example.securenotes.shared.domain.model.NoteModel
import kotlinx.coroutines.flow.Flow

interface RecentNotesRepository {
    fun getRecentNotesStream(): Flow<List<NoteModel>>
}
