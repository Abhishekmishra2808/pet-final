package studio.manjupets.staff.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.manjupets.common.AppResult
import studio.manjupets.firebase.WalkTrackingRepository
import studio.manjupets.model.AssignmentStatus
import studio.manjupets.model.BookingAssignment
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.WalkSession
import studio.manjupets.model.WalkSessionStatus
import studio.manjupets.staff.data.PhotoStage
import studio.manjupets.staff.data.PhotoUploadRequest
import studio.manjupets.staff.data.ServicePhotoUploader
import studio.manjupets.staff.data.StaffHomeSnapshot
import studio.manjupets.staff.data.StaffRepository
import javax.inject.Inject

sealed interface StaffLoadState<out T> {
    data object Loading : StaffLoadState<Nothing>
    data class Ready<T>(val value: T) : StaffLoadState<T>
    data class Empty(val message: String) : StaffLoadState<Nothing>
    data class Failed(val message: String) : StaffLoadState<Nothing>
}

enum class StaffJobFilter(val label: String) {
    PENDING("Pending"),
    ACTIVE("Active"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
}

@HiltViewModel
class StaffWorkspaceViewModel @Inject constructor(
    private val repository: StaffRepository,
    private val photoUploader: ServicePhotoUploader,
    private val walkTrackingRepository: WalkTrackingRepository,
) : ViewModel() {
    val binaryPhotoUploadAvailable: Boolean
        get() = photoUploader.binaryUploadAvailable

    private val _home = MutableStateFlow<StaffLoadState<StaffHomeSnapshot>>(StaffLoadState.Loading)
    val home: StateFlow<StaffLoadState<StaffHomeSnapshot>> = _home.asStateFlow()

    private val _detail = MutableStateFlow<StaffLoadState<BookingAssignment>>(StaffLoadState.Loading)
    val detail: StateFlow<StaffLoadState<BookingAssignment>> = _detail.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    fun clearNotice() {
        _notice.value = null
    }

    fun reportNotice(message: String) {
        _notice.value = message
    }

    private var homeJob: Job? = null

    fun loadHome(staffUid: String) {
        homeJob?.cancel()
        homeJob = viewModelScope.launch {
            if (_home.value !is StaffLoadState.Ready) {
                _home.value = StaffLoadState.Loading
            }
            repository.observeHome(staffUid).collect { res ->
                when (res) {
                    is AppResult.Success -> _home.value = StaffLoadState.Ready(res.value)
                    is AppResult.Failure -> if (_home.value !is StaffLoadState.Ready) {
                        _home.value = StaffLoadState.Failed(res.message)
                    }
                }
            }
        }
    }

    fun loadAssignment(staffUid: String, bookingId: String) {
        viewModelScope.launch {
            val current = _detail.value
            if (current !is StaffLoadState.Ready || current.value.bookingId != bookingId) {
                _detail.value = StaffLoadState.Loading
                when (val cached = repository.loadAssignment(staffUid, bookingId, fromCache = true)) {
                    is AppResult.Success -> _detail.value = StaffLoadState.Ready(cached.value)
                    is AppResult.Failure -> Unit
                }
            }
            when (val res = repository.loadAssignment(staffUid, bookingId)) {
                is AppResult.Success -> _detail.value = StaffLoadState.Ready(res.value)
                is AppResult.Failure -> if (_detail.value !is StaffLoadState.Ready) {
                    _detail.value = StaffLoadState.Failed(res.message)
                }
            }
        }
    }

    fun respond(staffUid: String, bookingId: String, decision: AssignmentStatus, note: String) {
        runJobMutation(staffUid, bookingId, "Assignment ${decision.name.lowercase()}.") {
            repository.respondToAssignment(staffUid, bookingId, decision, note)
        }
    }

    fun updateStatus(staffUid: String, bookingId: String, newStatus: BookingStatus, note: String) {
        runJobMutation(staffUid, bookingId, "Job updated to ${newStatus.name}.") {
            repository.updateJobStatus(staffUid, bookingId, newStatus, note)
        }
    }

    fun savePhotoNote(staffUid: String, bookingId: String, isBeforePhoto: Boolean, note: String) {
        runJobMutation(
            staffUid,
            bookingId,
            if (isBeforePhoto) "Before-service note saved." else "After-service note saved.",
        ) {
            repository.saveServicePhotoNote(staffUid, bookingId, isBeforePhoto, note)
        }
    }

    fun uploadSelectedPhoto(staffUid: String, bookingId: String, stage: PhotoStage, localUri: String, caption: String) {
        viewModelScope.launch {
            _busy.value = true
            when (val res = photoUploader.upload(PhotoUploadRequest(bookingId, stage, localUri, caption))) {
                is AppResult.Success -> {
                    val isBefore = stage == PhotoStage.BEFORE_SERVICE
                    when (val saved = repository.saveServicePhotoUrl(staffUid, bookingId, isBefore, res.value.storagePath)) {
                        is AppResult.Success -> {
                            _notice.value = if (isBefore) "Before-service photo uploaded." else "After-service photo uploaded."
                            loadAssignment(staffUid, bookingId)
                        }
                        is AppResult.Failure -> _notice.value = saved.message
                    }
                }
                is AppResult.Failure -> _notice.value = res.message
            }
            _busy.value = false
        }
    }

    fun updateAvailability(staffUid: String, phone: String, availabilityNote: String) {
        viewModelScope.launch {
            _busy.value = true
            when (val res = repository.updateOwnAvailability(staffUid, phone, availabilityNote)) {
                is AppResult.Success -> {
                    _notice.value = "Profile availability updated."
                    loadHome(staffUid)
                }
                is AppResult.Failure -> _notice.value = res.message
            }
            _busy.value = false
        }
    }

    fun observeWalkSession(bookingId: String): Flow<WalkSession?> =
        walkTrackingRepository.observeWalkSession(bookingId)

    fun startLiveWalk(
        staffUid: String,
        job: BookingAssignment,
        onStarted: () -> Unit,
    ) {
        if (job.beforePhotoUrl.isBlank()) {
            _notice.value = "Upload the before-service photo first before starting the live walk."
            return
        }
        if (job.bookingStatus != BookingStatus.CONFIRMED && job.bookingStatus != BookingStatus.IN_PROGRESS) {
            _notice.value = "The booking must be confirmed before a live walk can start."
            return
        }
        viewModelScope.launch {
            _busy.value = true
            if (job.bookingStatus == BookingStatus.CONFIRMED) {
                when (val started = repository.updateJobStatus(staffUid, job.bookingId, BookingStatus.IN_PROGRESS, "Live walk started.")) {
                    is AppResult.Failure -> {
                        _notice.value = started.message
                        _busy.value = false
                        return@launch
                    }
                    is AppResult.Success -> Unit
                }
            }
            when (
                val res = walkTrackingRepository.startWalk(
                    bookingId = job.bookingId,
                    customerId = job.customerId,
                    staffId = staffUid,
                    staffName = job.staffName,
                    petName = job.petName,
                    beforePhotoUrl = job.beforePhotoUrl,
                )
            ) {
                is AppResult.Success -> {
                    _notice.value = "Live walk started. Streaming GPS to the customer."
                    onStarted()
                    loadAssignment(staffUid, job.bookingId)
                }
                is AppResult.Failure -> _notice.value = res.message
            }
            _busy.value = false
        }
    }

    fun endLiveWalk(
        staffUid: String,
        bookingId: String,
        totalDistanceMeters: Double,
        onEnded: () -> Unit,
    ) {
        viewModelScope.launch {
            _busy.value = true
            onEnded()
            when (val res = walkTrackingRepository.endWalk(bookingId, staffUid, totalDistanceMeters)) {
                is AppResult.Success -> {
                    _notice.value = "Live walk ended. Upload the after-service photo and mark the job completed."
                    loadAssignment(staffUid, bookingId)
                }
                is AppResult.Failure -> _notice.value = res.message
            }
            _busy.value = false
        }
    }

    fun completeJob(
        staffUid: String,
        bookingId: String,
        note: String,
        walkSession: WalkSession?,
        onWalkEnded: () -> Unit,
    ) {
        viewModelScope.launch {
            _busy.value = true
            if (walkSession?.status == WalkSessionStatus.ACTIVE) {
                onWalkEnded()
                when (
                    val ended = walkTrackingRepository.endWalk(
                        bookingId,
                        staffUid,
                        walkSession.totalDistanceMeters,
                    )
                ) {
                    is AppResult.Failure -> {
                        _notice.value = ended.message
                        _busy.value = false
                        return@launch
                    }
                    is AppResult.Success -> Unit
                }
            }
            val assignment = repository.loadAssignment(staffUid, bookingId)
            val afterPhoto = (assignment as? AppResult.Success)?.value?.afterPhotoUrl.orEmpty()
            val isWalk = (assignment as? AppResult.Success)?.value?.serviceName?.contains("walk", ignoreCase = true) == true ||
                walkSession != null
            if (isWalk && afterPhoto.isBlank()) {
                _notice.value = "Upload the after-walk photo before completing the job."
                _busy.value = false
                return@launch
            }
            when (val res = repository.updateJobStatus(staffUid, bookingId, BookingStatus.COMPLETED, note)) {
                is AppResult.Success -> {
                    _notice.value = "Job updated to COMPLETED."
                    loadAssignment(staffUid, bookingId)
                    loadHome(staffUid)
                }
                is AppResult.Failure -> _notice.value = res.message
            }
            _busy.value = false
        }
    }

    private fun runJobMutation(
        staffUid: String,
        bookingId: String,
        successMessage: String,
        block: suspend () -> AppResult<Unit>,
    ) {
        viewModelScope.launch {
            _busy.value = true
            when (val res = block()) {
                is AppResult.Success -> {
                    _notice.value = successMessage
                    loadAssignment(staffUid, bookingId)
                    loadHome(staffUid)
                }
                is AppResult.Failure -> _notice.value = res.message
            }
            _busy.value = false
        }
    }

    companion object {
        fun filterAssignments(items: List<BookingAssignment>, filter: StaffJobFilter): List<BookingAssignment> =
            when (filter) {
                StaffJobFilter.PENDING -> items.filter {
                    it.assignmentStatus == AssignmentStatus.PENDING &&
                        it.bookingStatus !in setOf(BookingStatus.CANCELLED, BookingStatus.REJECTED, BookingStatus.COMPLETED)
                }
                StaffJobFilter.ACTIVE -> items.filter {
                    it.assignmentStatus == AssignmentStatus.ACCEPTED &&
                        it.bookingStatus in setOf(BookingStatus.ASSIGNED, BookingStatus.PAYMENT_PENDING, BookingStatus.CONFIRMED)
                }
                StaffJobFilter.IN_PROGRESS -> items.filter { it.bookingStatus == BookingStatus.IN_PROGRESS }
                StaffJobFilter.COMPLETED -> items.filter { it.bookingStatus == BookingStatus.COMPLETED }
            }
    }
}
