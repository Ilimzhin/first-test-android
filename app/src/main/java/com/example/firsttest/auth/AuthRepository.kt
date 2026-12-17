package com.example.firsttest.auth

import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONObject

data class User(val id: Long, val email: String, val name: String)

/** Сервер ответил ошибкой; [code] — поле code из его ответа. */
class ServerException(val status: Int, val code: String) : Exception("HTTP $status $code")

interface AuthRepository {
    /** Пользователь, который вошёл на этом устройстве. Отвечает сразу, без обращения к серверу. */
    suspend fun currentUser(): User?

    /** Проверяет на сервере, что сессия ещё действует. Возвращает null, если нужно войти заново. */
    suspend fun refreshUser(): User?

    /** Вход. Возвращает null, если такого человека в базе ещё нет. */
    suspend fun signIn(account: GoogleAccount): User?

    suspend fun register(account: GoogleAccount, name: String): User

    suspend fun signOut()
}

/** Пользователи хранятся на сервере, на устройстве — только текущая сессия. */
class RemoteAuthRepository(
    private val transport: HttpTransport,
    private val session: SharedPreferences,
) : AuthRepository {

    override suspend fun currentUser(): User? {
        if (session.getString(KEY_REFRESH, null) == null) return null
        return User(
            id = session.getLong(KEY_ID, 0),
            email = session.getString(KEY_EMAIL, "").orEmpty(),
            name = session.getString(KEY_NAME, "").orEmpty(),
        )
    }

    override suspend fun refreshUser(): User? {
        val refreshToken = session.getString(KEY_REFRESH, null) ?: return null
        val me = transport.send("GET", "/api/v1/account/me", null, session.getString(KEY_ACCESS, null))
        if (me.status == 200) return me.body.toUser().also { session.edit { putUser(it) } }
        if (me.errorCode == "USER_NOT_REGISTERED") {
            // Аккаунт удалили на сервере
            session.edit { clear() }
            return null
        }
        if (me.status != 401) throw me.toException()

        // Токен доступа живёт 15 минут, поэтому 401 здесь обычное дело: берём новую пару
        val refreshed = transport.send("POST", "/api/v1/auth/refresh", refreshBody(refreshToken), null)
        // Пока ждали ответа, пользователь мог выйти: не открываем сессию снова
        if (session.getString(KEY_REFRESH, null) != refreshToken) return null
        if (refreshed.status == 401) {
            session.edit { clear() }
            return null
        }
        return openSession(refreshed)
    }

    override suspend fun signIn(account: GoogleAccount): User? {
        val response = transport.send(
            "POST", "/api/v1/auth/login", JSONObject().put("idToken", account.idToken), null
        )
        if (response.errorCode == "USER_NOT_REGISTERED") return null
        return openSession(response)
    }

    override suspend fun register(account: GoogleAccount, name: String): User {
        val body = JSONObject().put("idToken", account.idToken).put("name", name.trim())
        val response = transport.send("POST", "/api/v1/auth/register", body, null)
        // Человек мог успеть зарегистрироваться с другого устройства: тогда просто входим
        if (response.errorCode == "USER_ALREADY_REGISTERED") {
            return signIn(account) ?: throw response.toException()
        }
        return openSession(response)
    }

    /** На устройстве выход происходит всегда, даже если сервер недоступен. */
    override suspend fun signOut() {
        val refreshToken = session.getString(KEY_REFRESH, null) ?: return
        session.edit { clear() }
        transport.send("POST", "/api/v1/auth/logout", refreshBody(refreshToken), null)
    }

    private fun openSession(response: HttpResponse): User {
        if (response.status !in 200..299) throw response.toException()
        val user = response.body.getJSONObject("user").toUser()
        session.edit {
            putString(KEY_ACCESS, response.body.getString("accessToken"))
            putString(KEY_REFRESH, response.body.getString("refreshToken"))
            putUser(user)
        }
        return user
    }

    private fun refreshBody(token: String) = JSONObject().put("refreshToken", token)

    private fun JSONObject.toUser() = User(getLong("id"), getString("email"), getString("name"))

    private fun SharedPreferences.Editor.putUser(user: User) {
        putLong(KEY_ID, user.id)
        putString(KEY_EMAIL, user.email)
        putString(KEY_NAME, user.name)
    }

    private val HttpResponse.errorCode: String get() = body.optString("code")

    private fun HttpResponse.toException() = ServerException(status, errorCode)

    private companion object {
        const val KEY_ACCESS = "accessToken"
        const val KEY_REFRESH = "refreshToken"
        const val KEY_ID = "id"
        const val KEY_EMAIL = "email"
        const val KEY_NAME = "name"
    }
}
