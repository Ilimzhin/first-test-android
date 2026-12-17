package com.example.firsttest

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.firsttest.auth.GoogleAccount
import com.example.firsttest.auth.HttpResponse
import com.example.firsttest.auth.RemoteAuthRepository
import com.example.firsttest.auth.User
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RemoteAuthRepositoryTest {
    private val session = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("test-session", Context.MODE_PRIVATE)
    private val account = GoogleAccount("sub-1", "anna@example.com", "Анна", "token")
    private val anna = User(1, "anna@example.com", "Анна")

    /** Ответы сервера по пути запроса; отсутствующий путь означает, что сервер недоступен. */
    private val answers = mutableMapOf<String, HttpResponse>()
    private val repository = RemoteAuthRepository(
        transport = { _, path, _, _ -> answers[path.substringAfterLast('/')] ?: throw IOException("offline") },
        session = session,
    )

    @Before
    fun setUp() {
        session.edit().clear().commit()
    }

    private fun tokens(suffix: String) = HttpResponse(
        200,
        JSONObject("""{"accessToken":"a$suffix","refreshToken":"r$suffix",
            "user":{"id":1,"email":"anna@example.com","name":"Анна"}}""")
    )

    private fun error(status: Int, code: String = "") = HttpResponse(status, JSONObject().put("code", code))

    @Test
    fun unknownUserIsNull() = runBlocking {
        answers["login"] = error(404, "USER_NOT_REGISTERED")
        assertNull(repository.signIn(account))
        assertNull(repository.currentUser())
    }

    @Test
    fun registeredElsewhereSignsInInstead() = runBlocking {
        answers["register"] = error(409, "USER_ALREADY_REGISTERED")
        answers["login"] = tokens("1")
        assertEquals(anna, repository.register(account, "Анна"))
    }

    @Test
    fun expiredAccessTokenIsRefreshed() = runBlocking {
        answers["login"] = tokens("1")
        repository.signIn(account)
        answers["me"] = error(401)
        answers["refresh"] = tokens("2")
        assertEquals(anna, repository.refreshUser())
        assertEquals("r2", session.getString("refreshToken", null))
    }

    @Test
    fun closedSessionSignsOut() = runBlocking {
        answers["login"] = tokens("1")
        repository.signIn(account)
        answers["me"] = error(401)
        answers["refresh"] = error(401, "INVALID_REFRESH_TOKEN")
        assertNull(repository.refreshUser())
        assertNull(repository.currentUser())
    }

    @Test
    fun offlineKeepsSessionButSignOutStillWorks() {
        answers["login"] = tokens("1")
        runBlocking { repository.signIn(account) }
        assertThrows(IOException::class.java) { runBlocking { repository.refreshUser() } }
        assertEquals(anna, runBlocking { repository.currentUser() })
        assertThrows(IOException::class.java) { runBlocking { repository.signOut() } }
        assertNull(runBlocking { repository.currentUser() })
    }
}
