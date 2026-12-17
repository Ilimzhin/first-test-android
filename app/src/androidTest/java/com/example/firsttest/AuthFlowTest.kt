package com.example.firsttest

import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.firsttest.auth.AuthGate
import com.example.firsttest.auth.AuthRepository
import com.example.firsttest.auth.AuthViewModel
import com.example.firsttest.auth.GoogleAccount
import com.example.firsttest.auth.SignInNotConfiguredException
import com.example.firsttest.auth.User
import com.example.firsttest.home.HomeScreen
import com.example.firsttest.ui.theme.FirstTestTheme
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Экраны входа и регистрации; вместо окна Google и сервера подставлены заглушки. */
@RunWith(AndroidJUnit4::class)
class AuthFlowTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val anna = GoogleAccount("sub-1", "anna@example.com", "Анна", "token")
    private val repository = FakeRepository()
    private lateinit var viewModel: AuthViewModel

    private class FakeRepository : AuthRepository {
        val registered = mutableMapOf<String, User>()
        var current: User? = null

        override suspend fun currentUser() = current
        override suspend fun refreshUser() = current
        override suspend fun signIn(account: GoogleAccount) = registered[account.googleId].also { current = it }
        override suspend fun register(account: GoogleAccount, name: String) =
            User(1, account.email, name).also {
                registered[account.googleId] = it
                current = it
            }

        override suspend fun signOut() {
            current = null
        }
    }

    @Before
    fun setUp() {
        viewModel = AuthViewModel(repository)
    }

    private fun text(id: Int) = compose.activity.getString(id)

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun show(requestAccount: suspend () -> GoogleAccount) = compose.setContent {
        FirstTestTheme {
            AuthGate(viewModel, requestAccount, {}) { user, onSignOut ->
                HomeScreen(user, onSignOut)
            }
        }
    }

    @Test
    fun newUserRegistersOnceAndThenSignsInDirectly() {
        show { anna }
        waitFor(text(R.string.sign_in_google))
        compose.onNodeWithText(text(R.string.sign_in_google)).performClick()

        waitFor(text(R.string.register_title))
        compose.onNodeWithText("Анна").performTextReplacement("Аня")
        compose.onNodeWithText(text(R.string.register_submit)).performClick()

        waitFor(text(R.string.focus_title))
        assertEquals("Аня", repository.current?.name)

        compose.onNodeWithContentDescription(text(R.string.account_menu)).performClick()
        compose.onNodeWithText(text(R.string.sign_out)).performClick()
        waitFor(text(R.string.sign_in_google))
        assertNull(repository.current)

        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.sign_in_google)).performClick()
        waitFor(text(R.string.focus_title))
    }

    @Test
    fun missingClientIdShowsMessage() {
        show { throw SignInNotConfiguredException() }
        waitFor(text(R.string.sign_in_google))
        compose.onNodeWithText(text(R.string.sign_in_google)).performClick()
        waitFor(text(R.string.auth_error_not_configured))
    }

    @Test
    fun unavailableServerShowsMessage() {
        show { throw IOException("offline") }
        waitFor(text(R.string.sign_in_google))
        compose.onNodeWithText(text(R.string.sign_in_google)).performClick()
        waitFor(text(R.string.auth_error_server))
    }

    @Test
    fun readsAccountFromIdToken() {
        val payload = """{"sub":"42","email":"ivan@example.com","name":"Иван"}"""
        val encoded = Base64.encodeToString(
            payload.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        val token = "header.$encoded.signature"
        assertEquals(GoogleAccount("42", "ivan@example.com", "Иван", token), GoogleAccount.fromIdToken(token))
    }
}
