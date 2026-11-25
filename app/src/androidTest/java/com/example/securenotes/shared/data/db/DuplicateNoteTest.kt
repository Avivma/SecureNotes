package com.example.securenotes.shared.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Uses an in-memory database, never the app's notes. */
@RunWith(AndroidJUnit4::class)
class DuplicateNoteTest {

    private lateinit var db: NoteDatabase
    private lateinit var dao: NoteDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, NoteDatabase::class.java).build()
        dao = db.noteDao()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun copy_landsRightBeneathTheOriginal_withTheSameContent() = runBlocking {
        val a = insert("a", sortOrder = 0)
        val b = insert("b", sortOrder = 1)
        val c = insert("c", sortOrder = 2)

        dao.duplicateNote(b, "b - dup", now = 900L)

        val notes = dao.getNotes()
        assertEquals(listOf("a", "b", "b - dup", "c"), notes.map { it.title })
        val original = notes[1]
        val copy = notes[2]
        assertEquals(original.content, copy.content)
        assertEquals(original.plainContent, copy.plainContent)
        assertEquals(900L, copy.lastModified)
        assertNotEquals(original.uuid, copy.uuid)
        assertTrue("the copy is backed up next time", copy.needsBackup)
        assertEquals(listOf(a, b, copy.id, c), notes.map { it.id })
    }

    @Test
    fun copyOfAFavorite_staysInFavorites_evenWhenSortOrdersWereEqual() = runBlocking {
        insert("other", sortOrder = 0)
        insert("fav 1", sortOrder = 0, isFavorite = true)
        val fav2 = insert("fav 2", sortOrder = 0, isFavorite = true)
        val before = dao.getNotes().map { it.title }

        dao.duplicateNote(fav2, "fav 2 - dup", now = 1L)

        val titles = dao.getNotes().map { it.title }
        val at = titles.indexOf("fav 2")
        assertEquals("fav 2 - dup", titles[at + 1])
        assertEquals(before, titles - "fav 2 - dup")
        assertTrue(dao.getNotes().first { it.title == "fav 2 - dup" }.isFavorite)
    }

    @Test
    fun copyOfAMissingNote_doesNothing() = runBlocking {
        assertNull(dao.duplicateNote(42, "x", now = 1L))
        assertTrue(dao.getNotes().isEmpty())
    }

    private suspend fun insert(title: String, sortOrder: Int, isFavorite: Boolean = false): Int =
        dao.insertNote(
            NoteEntity(title = title, content = "rich $title", plainContent = "plain $title", sortOrder = sortOrder, isFavorite = isFavorite)
        ).toInt()
}
