package com.example.firsttest.auth

import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.firsttest.R
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

sealed interface AuthState {
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class Registration(val account: GoogleAccount) : AuthState
    data class SignedIn(val user: User) : AuthState
}

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {
    var state by mutableStateOf<AuthState>(AuthState.Loading)
        private set
    var busy by mutableStateOf(false)
        private set

    @get:StringRes
    var error by mutableStateOf<Int?>(null)
        private set

    init {
        viewModelScope.launch {
            val user = repository.currentUser()
            state = user?.let(AuthState::SignedIn) ?: AuthState.SignedOut
            if (user != null) checkSession()
        }
    }

    /** Если сервер недоступен, пользователь остаётся в приложении с сохранёнными данными. */
    private suspend fun checkSession() {
        try {
            val user = repository.refreshUser()
            // Пока шла проверка, пользователь мог выйти сам
            if (state is AuthState.SignedIn) {
                state = user?.let(AuthState::SignedIn) ?: AuthState.SignedOut
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not check session", e)
        }
    }

    fun signIn(requestAccount: suspend () -> GoogleAccount) = attempt {
        val account = requestAccount()
        state = repository.signIn(account)?.let(AuthState::SignedIn) ?: AuthState.Registration(account)
    }

    fun register(name: String) {
        val account = (state as? AuthState.Registration)?.account ?: return
        attempt { state = AuthState.SignedIn(repository.register(account, name)) }
    }

    fun cancelRegistration() {
        error = null
        state = AuthState.SignedOut
    }

    fun signOut(clearCredentials: suspend () -> Unit) = attempt {
        state = AuthState.SignedOut
        // Из приложения пользователь уже вышел, об ошибках здесь показывать нечего
        ignoringErrors { repository.signOut() }
        ignoringErrors { clearCredentials() }
    }

    private suspend fun ignoringErrors(action: suspend () -> Unit) {
        try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Sign-out cleanup failed", e)
        }
    }

    private fun attempt(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: GetCredentialCancellationException) {
                // Пользователь закрыл окно. Сюда же Google относит часть ошибок настройки, поэтому лог.
                Log.w(TAG, "Sign-in cancelled", e)
            } catch (e: Exception) {
                Log.w(TAG, "Auth failed", e)
                error = when (e) {
                    is SignInNotConfiguredException -> R.string.auth_error_not_configured
                    is NoCredentialException -> R.string.auth_error_no_account
                    is LocalNetworkDeniedException -> R.string.auth_error_local_network
                    is IOException -> R.string.auth_error_server
                    is ServerException ->
                        if (e.code == "INVALID_GOOGLE_TOKEN") R.string.auth_error_google_token
                        else R.string.auth_error_unknown
                    else -> R.string.auth_error_unknown
                }
            } finally {
                busy = false
            }
        }
    }

    private companion object {
        const val TAG = "Auth"
    }
}
