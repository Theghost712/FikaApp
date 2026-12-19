package com.example.fikaapp.data.account

import android.content.Context
import com.example.fikaapp.R
import com.example.fikaapp.data.ride.RideApiException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Registers a passenger with the Fika backend (POST /api/passengers). */
class AccountRepository(context: Context) {

    private val baseUrl = context.getString(R.string.fika_api_base_url).trimEnd('/')

    suspend fun register(name: String, phone: String): PassengerAccount = withContext(Dispatchers.IO) {
        val body = JSONObject().put("name", name).put("phone", phone)
        val json = send(URL("$baseUrl/passengers"), body)
        PassengerAccount(
            id = json.getString("id"),
            name = json.getString("name"),
            phone = json.getString("phone")
        )
    }

    private fun send(url: URL, body: JSONObject): JSONObject {
        val connection = url.openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val serverMessage = runCatching { JSONObject(text).getString("error") }.getOrNull()
                throw RideApiException(serverMessage ?: "Server error (HTTP $code)")
            }
            JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }
}
