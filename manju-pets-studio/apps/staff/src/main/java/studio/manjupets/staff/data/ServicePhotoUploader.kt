package studio.manjupets.staff.data

import android.net.Uri
import studio.manjupets.common.AppResult
import studio.manjupets.firebase.CloudinaryPhotoUploader
import javax.inject.Inject
import javax.inject.Singleton

enum class PhotoStage {
    BEFORE_SERVICE,
    AFTER_SERVICE,
}

data class PhotoUploadRequest(
    val bookingId: String,
    val stage: PhotoStage,
    val localUri: String,
    val caption: String,
)

data class PhotoUploadReceipt(
    val storagePath: String,
    val uploadedAtMillis: Long,
)

/**
 * Abstraction for before/after service photo uploads.
 * Backed by Cloudinary Free Tier unsigned uploads (no Firebase Blaze required).
 */
interface ServicePhotoUploader {
    val binaryUploadAvailable: Boolean
    suspend fun upload(request: PhotoUploadRequest): AppResult<PhotoUploadReceipt>
}

@Singleton
class CloudinaryServicePhotoUploader @Inject constructor(
    private val cloudinary: CloudinaryPhotoUploader,
) : ServicePhotoUploader {
    override val binaryUploadAvailable: Boolean
        get() = cloudinary.isConfigured

    override suspend fun upload(request: PhotoUploadRequest): AppResult<PhotoUploadReceipt> {
        if (request.localUri.isBlank()) {
            return AppResult.Failure("Select a photo from your device first.")
        }
        val stageFolder = if (request.stage == PhotoStage.BEFORE_SERVICE) "before" else "after"
        return when (val result = cloudinary.uploadImage(Uri.parse(request.localUri), "bookings/${request.bookingId}/$stageFolder")) {
            is AppResult.Success -> AppResult.Success(
                PhotoUploadReceipt(
                    storagePath = result.value,
                    uploadedAtMillis = System.currentTimeMillis(),
                ),
            )
            is AppResult.Failure -> result
        }
    }
}
