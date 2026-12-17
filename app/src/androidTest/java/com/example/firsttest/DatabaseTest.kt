package com.example.firsttest

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.firsttest.data.AppDatabase
import com.example.firsttest.data.Event
import com.example.firsttest.data.Note
import com.example.firsttest.data.NoteGroup
import com.example.firsttest.data.NotePhoto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseTest {
    private val database = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java
    ).build()
    private val notes = database.notes()

    @After
    fun close() = database.close()

    @Test
    fun groupCountsOpenAndClosedNotes() = runBlocking {
        val empty = notes.insert(NoteGroup(name = "Пустая"))
        val work = notes.insert(NoteGroup(name = "Работа"))
        notes.insert(Note(groupId = work, title = "Отчёт"))
        val closed = notes.insert(Note(groupId = work, title = "Письмо"))
        notes.setClosed(closed, true)

        val groups = notes.groups().first().associateBy { it.group.id }
        assertEquals(0 to 0, groups.getValue(empty).let { it.open to it.closed })
        assertEquals(1 to 1, groups.getValue(work).let { it.open to it.closed })
    }

    @Test
    fun deletedNoteComesBackWithPhotos() = runBlocking {
        val group = notes.insert(NoteGroup(name = "Работа"))
        val id = notes.insert(Note(groupId = group, title = "Чек", text = "Обед", closed = true))
        notes.insert(listOf(NotePhoto(noteId = id, file = "a"), NotePhoto(noteId = id, file = "b")))
        val before = notes.note(id).first()!!

        notes.delete(before.note)
        assertTrue(notes.photoFiles().isEmpty())
        notes.restore(before)

        val restored = notes.notes(group).first().single()
        assertEquals(before.note.copy(id = restored.note.id), restored.note)
        assertEquals(listOf("a", "b"), restored.photos.map { it.file })
    }

    @Test
    fun deletingGroupDeletesItsNotesAndPhotos() = runBlocking {
        val id = notes.insert(NoteGroup(name = "Работа"))
        val note = notes.insert(Note(groupId = id, title = "Чек"))
        notes.insert(listOf(NotePhoto(noteId = note, file = "a")))
        notes.delete(NoteGroup(id, "Работа"))
        assertTrue(notes.notes(id).first().isEmpty())
        assertTrue(notes.photoFiles().isEmpty())
    }

    @Test
    fun remindsOnlyOnce() = runBlocking {
        val events = database.events()
        events.insert(Event(title = "Без напоминания", day = 1, minute = 0))
        val id = events.insert(Event(title = "Встреча", day = 1, minute = 900, remindBefore = 30))
        assertEquals(listOf(id), events.withPendingReminder().map { it.id })
        events.markReminded(id)
        assertTrue(events.withPendingReminder().isEmpty())
    }
}
