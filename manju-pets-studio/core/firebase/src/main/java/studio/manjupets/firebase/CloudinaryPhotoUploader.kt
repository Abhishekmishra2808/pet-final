package studio.manjupets.firebase

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import studio.manjupets.common.AppResult
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Free-tier image uploader backed by Cloudinary unsigned upload presets.
 *
 * Configure `cloudinary.cloudName` and `cloudinary.uploadPreset` in `local.properties`
 * (gitignored). No API secret is stored in the Android application.
 */
@Singleton
class CloudinaryPhotoUploader @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val isConfigured: Boolean
        get() = BuildConfig.CLOUDINARY_CLOUD_NAME.isNotBlank() &&
            BuildConfig.CLOUDINARY_UPLOAD_PRESET.isNotBlank()

    suspend fun uploadImage(
        uri: Uri,
        folder: String,
    ): AppResult<String> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext AppResult.Failure(
                "Cloudinary is not configured yet. Add cloudinary.cloudName and cloudinary.uploadPreset to manju-pets-studio/local.properties and rebuild.",
            )
        }

        val bytes = try {
            readBoundedBytes(uri, MAX_BYTES)
        } catch (error: Exception) {
            return@withContext AppResult.Failure(error.message ?: "Could not read selected image.", error)
        }

        val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
        val boundary = "----ManjuPetsBoundary${UUID.randomUUID().toString().replace("-", "")}"
        val endpoint = URL("https://api.cloudinary.com/v1_1/${BuildConfig.CLOUDINARY_CLOUD_NAME}/image/upload")

        val connection = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }

        try {
            DataOutputStream(connection.outputStream).use { out ->
                writeFormField(out, boundary, "upload_preset", BuildConfig.CLOUDINARY_UPLOAD_PRESET)
                writeFormField(out, boundary, "folder", "manju-pets-studio/$folder")

                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"upload.jpg\"\r\n")
                out.writeBytes("Content-Type: $mimeType\r\n\r\n")
                out.write(bytes)
                out.writeBytes("\r\n")
                out.writeBytes("--$boundary--\r\n")
                out.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (code !in 200..299) {
                return@withContext AppResult.Failure("Cloudinary upload failed ($code): $responseText")
            }

            val secureUrl = JSONObject(responseText).optString("secure_url")
            if (secureUrl.isBlank()) {
                return@withContext AppResult.Failure("Cloudinary did not return an image URL.")
            }
            AppResult.Success(secureUrl)
        } catch (error: Exception) {
            AppResult.Failure(error.message ?: "Image upload failed.", error)
        } finally {
            connection.disconnect()
        }
    }

    private fun readBoundedBytes(uri: Uri, maxBytes: Int): ByteArray {
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Could not open the selected image.")
        return input.use { stream ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(chunk)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    error("Image is larger than 5 MB. Choose a smaller photo.")
                }
                buffer.write(chunk, 0, read)
            }
            buffer.toByteArray()
        }
    }

    private fun writeFormField(out: DataOutputStream, boundary: String, name: String, value: String) {
        out.writeBytes("--$boundary\r\n")
        out.writeBytes("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
        out.writeBytes("$value\r\n")
    }

    private companion object {
        const val MAX_BYTES = 5 * 1024 * 1024
    }
}
