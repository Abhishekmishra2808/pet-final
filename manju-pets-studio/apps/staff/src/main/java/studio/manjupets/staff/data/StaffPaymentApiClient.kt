package studio.manjupets.staff.data

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import studio.manjupets.common.AppResult
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StaffPaymentApiClient @Inject constructor() {
    suspend fun post(baseUrl: String, path: String, body: JSONObject): AppResult<JSONObject> = withContext(Dispatchers.IO) {
        val token = FirebaseAuth.getInstance().currentUser?.getIdToken(true)?.await()?.token
            ?: return@withContext AppResult.Failure("Sign in again before paying.")
        val connection = (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 20000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $token")
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
            val json = runCatching { JSONObject(text.ifBlank { "{}" }) }.getOrElse { JSONObject() }
            if (connection.responseCode in 200..299) {
                AppResult.Success(json)
            } else {
                AppResult.Failure(
                    json.optString("error").ifBlank { "Payment could not be completed. Please try again." },
                )
            }
        } catch (error: Exception) {
            AppResult.Failure("Could not reach the payment server. Check your connection and try again.")
        } finally {
            connection.disconnect()
        }
    }
}
