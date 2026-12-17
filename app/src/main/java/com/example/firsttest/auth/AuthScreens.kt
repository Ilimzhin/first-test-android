package com.example.firsttest.auth

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.firsttest.R
import com.example.firsttest.home.accentContainer
import com.example.firsttest.home.flowingBackground
import com.example.firsttest.home.rememberAnimationClock
import com.example.firsttest.ui.theme.FirstTestTheme

/** Пускает к [content] только вошедшего пользователя, остальным показывает вход или регистрацию. */
@Composable
fun AuthGate(
    viewModel: AuthViewModel,
    requestAccount: suspend () -> GoogleAccount,
    clearCredentials: suspend () -> Unit,
    content: @Composable (user: User, onSignOut: () -> Unit) -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        AnimatedContent(viewModel.state, label = "auth") { state ->
            when (state) {
                AuthState.Loading -> Box(Modifier.fillMaxSize())
                AuthState.SignedOut -> SignInScreen(
                    busy = viewModel.busy,
                    error = viewModel.error,
                    onSignIn = { viewModel.signIn(requestAccount) },
                )
                is AuthState.Registration -> RegistrationScreen(
                    account = state.account,
                    busy = viewModel.busy,
                    error = viewModel.error,
                    onRegister = viewModel::register,
                    onCancel = viewModel::cancelRegistration,
                )
                is AuthState.SignedIn -> content(state.user) { viewModel.signOut(clearCredentials) }
            }
        }
    }
}

@Composable
private fun SignInScreen(busy: Boolean, @StringRes error: Int?, onSignIn: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val clock = rememberAnimationClock()
    AuthLayout {
        Column(
            verticalArrangement = Arrangement.Bottom,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp)
                .clip(RoundedCornerShape(32.dp))
                .flowingBackground(clock, colors.primaryContainer, colors.accentContainer, colors.secondaryContainer)
                .padding(24.dp),
        ) {
            Text(
                text = stringResource(R.string.sign_in_title),
                style = MaterialTheme.typography.displaySmall,
                color = colors.onPrimaryContainer,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.sign_in_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onPrimaryContainer,
            )
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onSignIn,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1F1F1F)),
        ) {
            if (busy) {
                ButtonProgress()
            } else {
                Image(painterResource(R.drawable.ic_google), null, Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.sign_in_google), style = MaterialTheme.typography.titleMedium)
            }
        }
        ErrorText(error)
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.sign_in_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun RegistrationScreen(
    account: GoogleAccount,
    busy: Boolean,
    @StringRes error: Int?,
    onRegister: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(account.name) }
    val canSubmit = name.isNotBlank() && !busy
    AuthLayout {
        Text(
            text = stringResource(R.string.register_title),
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.register_subtitle, account.email),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.register_name)) },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { if (canSubmit) onRegister(name) }),
        )
        ErrorText(error)
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { onRegister(name) },
            enabled = canSubmit,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            if (busy) {
                ButtonProgress()
            } else {
                Text(stringResource(R.string.register_submit), style = MaterialTheme.typography.titleMedium)
            }
        }
        TextButton(
            onClick = onCancel,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.register_cancel))
        }
    }
}

@Composable
private fun AuthLayout(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.widthIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(16.dp),
            content = content,
        )
    }
}

@Composable
private fun ButtonProgress() =
    CircularProgressIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.primary, strokeWidth = 3.dp)

@Composable
private fun ErrorText(@StringRes error: Int?) {
    if (error == null) return
    Text(
        text = stringResource(error),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier
            .padding(start = 8.dp, end = 8.dp, top = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Preview
@Composable
private fun SignInPreview() {
    FirstTestTheme { Surface { SignInScreen(busy = false, error = null, onSignIn = {}) } }
}

@Preview
@Composable
private fun RegistrationPreview() {
    FirstTestTheme {
        Surface {
            RegistrationScreen(
                account = GoogleAccount("1", "anna@example.com", "Анна", ""),
                busy = false,
                error = null,
                onRegister = {},
                onCancel = {},
            )
        }
    }
}
