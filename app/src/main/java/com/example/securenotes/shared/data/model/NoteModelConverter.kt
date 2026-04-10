package com.example.securenotes.shared.data.model

import com.example.securenotes.shared.data.db.NoteEntity
import com.example.securenotes.shared.domain.model.NoteModel

object NoteModelConverter {
    /**
     * Domain → DB.
     *
     * - `notes.content` column gets the rich JSON if present, otherwise the
     *   plain text (legacy/empty notes).
     * - `notes.plainContent` column always gets the plain text — this is the
     *   canonical search/preview source.
     */
    fun domainToDb(note: NoteModel): NoteEntity {
        return NoteEntity(
            id = note.id,
            title = note.title,
            content = if (note.richContentJson.isNotEmpty()) note.richContentJson else note.content,
            plainContent = note.content,
            lastModified = note.updatedAt,
            createdAt = note.creationTime
        )
    }

    /**
     * DB → Domain.
     *
     * - `NoteModel.content` is loaded from `plainContent` so all consumers get
     *   pure text without parsing JSON.
     * - `NoteModel.richContentJson` carries the raw `notes.content` (which may
     *   be JSON or legacy plain text). The modify-note converter parses it.
     */
    fun dbToDomain(dbNote: NoteEntity): NoteModel {
        return NoteModel(
            id = dbNote.id,
            title = dbNote.title,
            content = dbNote.plainContent,
            richContentJson = dbNote.content,
            updatedAt = dbNote.lastModified,
            creationTime = dbNote.createdAt,
            isFavorite = dbNote.isFavorite,
        )
    }
}