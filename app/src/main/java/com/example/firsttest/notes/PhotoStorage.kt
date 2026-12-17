package com.example.firsttest.notes

import android.content.Context
import android.net.Uri
import com.example.firsttest.data.NotesDao
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Копии фото в папке приложения: заметка не зависит от того, удалят ли снимок из галереи. */
class PhotoStorage(private val context: Context, private val dao: NotesDao) {
    private val folder = File(context.filesDir, "photos")

    fun file(name: String) = File(folder, name)

    /** Бросает [IOException], если снимок не удалось прочитать. */
    suspend fun import(uri: Uri): String = withContext(Dispatchers.IO) {
        folder.mkdirs()
        val name = UUID.randomUUID().toString()
        try {
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
            input.use { source -> file(name).outputStream().use(source::copyTo) }
        } catch (e: SecurityException) {
            throw IOException(e)
        } catch (e: IOException) {
            file(name).delete()
            throw e
        }
        name
    }

    /**
     * Удаляет файлы, на которые больше нет ссылок. Только при запуске приложения: сразу при удалении
     * заметки нельзя, её ещё могут вернуть. Свежие файлы не трогаем: их запись в базу могла не завершиться.
     */
    suspend fun cleanUp() = withContext(Dispatchers.IO) {
        val used = dao.photoFiles().toSet()
        val old = System.currentTimeMillis() - HOUR_MILLIS
        folder.listFiles()?.filter { it.name !in used && it.lastModified() < old }?.forEach { it.delete() }
    }

    private companion object {
        const val HOUR_MILLIS = 60 * 60 * 1000L
    }
}
