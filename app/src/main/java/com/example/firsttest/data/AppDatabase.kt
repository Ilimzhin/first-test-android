package com.example.firsttest.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** Завершённая фокус-сессия. */
@Entity(tableName = "focus_sessions")
data class FocusSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long,
    val minutes: Int,
)

@Dao
interface FocusDao {
    @Insert
    suspend fun insert(session: FocusSession)

    @Query("SELECT COALESCE(SUM(minutes), 0) FROM focus_sessions WHERE day BETWEEN :from AND :to")
    fun minutes(from: Long, to: Long): Flow<Int>
}

@Database(
    entities = [
        NoteGroup::class, Note::class, NotePhoto::class, Event::class, Habit::class, HabitCheck::class, FocusSession::class,
    ],
    version = 1,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun notes(): NotesDao
    abstract fun events(): EventsDao
    abstract fun habits(): HabitsDao
    abstract fun focus(): FocusDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "first-test.db").build()
    }
}
