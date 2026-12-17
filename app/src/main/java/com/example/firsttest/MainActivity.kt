package com.example.firsttest

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.firsttest.auth.AuthGate
import com.example.firsttest.auth.AuthViewModel
import com.example.firsttest.auth.GoogleSignIn
import com.example.firsttest.auth.LocalNetworkAccess
import com.example.firsttest.auth.RemoteAuthRepository
import com.example.firsttest.auth.UrlConnectionTransport
import com.example.firsttest.auth.User
import com.example.firsttest.ui.MainScreen
import com.example.firsttest.ui.theme.FirstTestTheme

class MainActivity : ComponentActivity() {
    /** День, который нужно открыть в календаре после нажатия на уведомление. */
    private var openDay by mutableStateOf<Long?>(null)

    private val auth: AuthViewModel by viewModels {
        viewModelFactory {
            initializer {
                AuthViewModel(
                    RemoteAuthRepository(
                        transport = UrlConnectionTransport(getString(R.string.server_url)),
                        session = applicationContext.getSharedPreferences("session", MODE_PRIVATE),
                    )
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // После поворота экрана уведомление уже обработано
        if (savedInstanceState == null) openDay = intent.day()
        val darkBars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = darkBars, navigationBarStyle = darkBars)
        val google = GoogleSignIn(this)
        val localNetwork = LocalNetworkAccess(this)
        setContent {
            FirstTestTheme {
                if (resources.getBoolean(R.bool.login_enabled)) {
                    AuthGate(
                        viewModel = auth,
                        requestAccount = {
                            localNetwork.require()
                            google.requestAccount()
                        },
                        clearCredentials = google::clear,
                    ) { user, onSignOut ->
                        MainScreen(user, onSignOut, openDay, onDayOpened = { openDay = null })
                    }
                } else {
                    MainScreen(
                        user = User(0, "test@example.com", "Тест"),
                        onSignOut = null,
                        openDay = openDay,
                        onDayOpened = { openDay = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.day()?.let { openDay = it }
    }

    private fun Intent.day(): Long? = if (hasExtra(EXTRA_DAY)) getLongExtra(EXTRA_DAY, 0) else null

    companion object {
        const val EXTRA_DAY = "day"
    }
}
