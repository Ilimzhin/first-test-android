package com.example.firsttest.auth

import android.app.Activity
import android.util.Base64
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.example.firsttest.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import org.json.JSONObject

data class GoogleAccount(
    val googleId: String,
    val email: String,
    val name: String,
    /** Подписанный Google токен: его нужно отправлять на сервер и проверять там. */
    val idToken: String,
) {
    companion object {
        /** Читает данные аккаунта из JWT. Подпись не проверяет. */
        fun fromIdToken(idToken: String): GoogleAccount {
            val payload = Base64.decode(idToken.split(".")[1], Base64.URL_SAFE or Base64.NO_WRAP)
            val json = JSONObject(String(payload, Charsets.UTF_8))
            return GoogleAccount(
                googleId = json.getString("sub"),
                email = json.getString("email"),
                name = json.optString("name"),
                idToken = idToken,
            )
        }
    }
}

class SignInNotConfiguredException : IllegalStateException("google_web_client_id is empty")

/** Системное окно выбора аккаунта Google. */
class GoogleSignIn(private val activity: Activity) {
    private val credentials = CredentialManager.create(activity)

    suspend fun requestAccount(): GoogleAccount {
        val clientId = activity.getString(R.string.google_web_client_id)
        if (clientId.isBlank()) throw SignInNotConfiguredException()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
            .build()
        val credential = credentials.getCredential(activity, request).credential
        check(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) { "Unexpected credential type: ${credential.type}" }
        return GoogleAccount.fromIdToken(GoogleIdTokenCredential.createFrom(credential.data).idToken)
    }

    suspend fun clear() = credentials.clearCredentialState(ClearCredentialStateRequest())
}
