package com.example.securenotes.shared

import com.example.securenotes.shared.domain.usecase.DuplicateNoteUseCase
import org.junit.Assert.assertEquals
import org.junit.Test

class DuplicateNoteUseCaseTest {

    @Test
    fun copyTitle_isTheOriginalTitleMarkedAsDuplicate() {
        assertEquals("Shopping - dup", DuplicateNoteUseCase.titleOfCopy("Shopping"))
    }

    @Test
    fun copyOfAnUntitledNote_staysUntitled() {
        assertEquals("", DuplicateNoteUseCase.titleOfCopy(""))
    }
}
