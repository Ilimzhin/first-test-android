package com.example.firsttest.auth

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

data class HttpResponse(val status: Int, val body: JSONObject)

/** Один запрос к серверу. Бросает [IOException], если сервер недоступен. */
fun interface HttpTransport {
    suspend fun send(method: String, path: String, body: JSONObject?, accessToken: String?): HttpResponse
}

class UrlConnectionTransport(private val baseUrl: String) : HttpTransport {

    override suspend fun send(method: String, path: String, body: JSONObject?, accessToken: String?): HttpResponse =
        withContext(Dispatchers.IO) {
            val connection = URL(baseUrl + path).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = TIMEOUT_MILLIS
                connection.readTimeout = TIMEOUT_MILLIS
                if (accessToken != null) connection.setRequestProperty("Authorization", "Bearer $accessToken")
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.outputStream.use { it.write(body.toString().toByteArray()) }
                }
                val status = connection.responseCode
                val stream = if (status < 400) connection.inputStream else connection.errorStream
                val text = stream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
                HttpResponse(status, if (text.isBlank()) JSONObject() else JSONObject(text))
            } catch (e: JSONException) {
                throw IOException("Unexpected response from $baseUrl$path", e)
            } finally {
                connection.disconnect()
            }
        }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000
    }
}
