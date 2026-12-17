package com.example.firsttest.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** [color] — номер цвета в палитре групп. */
@Entity(tableName = "note_groups")
data class NoteGroup(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Int = 0,
)

/** Закрытая ([closed]) заметка остаётся в группе вычеркнутой. */
@Entity(
    tableName = "notes",
    foreignKeys = [ForeignKey(NoteGroup::class, ["id"], ["groupId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("groupId")],
)
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long,
    val title: String,
    val text: String = "",
    val closed: Boolean = false,
)

/** Фото заметки; [file] — имя файла в папке приложения. */
@Entity(
    tableName = "note_photos",
    foreignKeys = [ForeignKey(Note::class, ["id"], ["noteId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("noteId")],
)
data class NotePhoto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    val file: String,
)

data class NoteWithPhotos(
    @Embedded val note: Note,
    @Relation(parentColumn = "id", entityColumn = "noteId") val photos: List<NotePhoto>,
)

data class GroupSummary(@Embedded val group: NoteGroup, val open: Int, val closed: Int)

@Dao
interface NotesDao {
    @Query(
        """
        SELECT g.*, COALESCE(SUM(n.closed = 0), 0) AS open, COALESCE(SUM(n.closed), 0) AS closed
        FROM note_groups g LEFT JOIN notes n ON n.groupId = g.id
        GROUP BY g.id ORDER BY g.id DESC
        """
    )
    fun groups(): Flow<List<GroupSummary>>

    @Query("SELECT * FROM note_groups WHERE id = :id")
    fun group(id: Long): Flow<NoteGroup?>

    @Transaction
    @Query("SELECT * FROM notes WHERE groupId = :groupId ORDER BY id DESC")
    fun notes(groupId: Long): Flow<List<NoteWithPhotos>>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :id")
    fun note(id: Long): Flow<NoteWithPhotos?>

    @Insert
    suspend fun insert(group: NoteGroup): Long

    @Update
    suspend fun update(group: NoteGroup)

    @Delete
    suspend fun delete(group: NoteGroup)

    @Insert
    suspend fun insert(note: Note): Long

    @Query("UPDATE notes SET title = :title, text = :text WHERE id = :id")
    suspend fun updateText(id: Long, title: String, text: String)

    @Query("UPDATE notes SET closed = :closed WHERE id = :id")
    suspend fun setClosed(id: Long, closed: Boolean)

    @Delete
    suspend fun delete(note: Note)

    @Insert
    suspend fun insert(photos: List<NotePhoto>)

    @Delete
    suspend fun delete(photo: NotePhoto)

    @Query("SELECT file FROM note_photos")
    suspend fun photoFiles(): List<String>

    /** Возвращает удалённую заметку вместе с фото. */
    @Transaction
    suspend fun restore(deleted: NoteWithPhotos) {
        val id = insert(deleted.note.copy(id = 0))
        insert(deleted.photos.map { it.copy(id = 0, noteId = id) })
    }
}
