package com.example.firsttest

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.firsttest.auth.AuthGate
import com.example.firsttest.auth.AuthViewModel
import com.example.firsttest.auth.GoogleSignIn
import com.example.firsttest.auth.LocalNetworkAccess
import com.example.firsttest.auth.RemoteAuthRepository
import com.example.firsttest.auth.UrlConnectionTransport
import com.example.firsttest.auth.User
import com.example.firsttest.home.HomeScreen
import com.example.firsttest.ui.theme.FirstTestTheme

class MainActivity : ComponentActivity() {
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
                        HomeScreen(user = user, onSignOut = onSignOut)
                    }
                } else {
                    HomeScreen(user = User(0, "test@example.com", "Тест"), onSignOut = null)
                }
            }
        }
    }
}
