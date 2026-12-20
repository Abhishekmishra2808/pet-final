package studio.manjupets.staff.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import studio.manjupets.model.AppRole
import studio.manjupets.model.AssignmentStatus
import studio.manjupets.model.BookingAssignment
import studio.manjupets.model.BookingLifecycle
import studio.manjupets.model.BookingStatus
import studio.manjupets.model.WalkMetrics
import studio.manjupets.model.WalkSessionStatus
import studio.manjupets.model.displayLabel
import studio.manjupets.model.isWalkServiceName
import studio.manjupets.staff.data.PhotoStage
import studio.manjupets.staff.walk.LiveWalkTrackingService
import studio.manjupets.ui.LiveWalkSummaryCard
import studio.manjupets.ui.StudioDarkHeroCard
import studio.manjupets.ui.StudioLoadingBlock
import studio.manjupets.ui.StudioMetricTile
import studio.manjupets.ui.StudioScrollScreen
import studio.manjupets.ui.StudioSectionHeader
import studio.manjupets.ui.StudioStateMessage
import studio.manjupets.ui.StudioStatusPill
import studio.manjupets.ui.StudioSurfaceCard
import studio.manjupets.ui.theme.CreamMuted
import studio.manjupets.ui.theme.Gold
import studio.manjupets.ui.theme.InkSoft

@Composable
fun StaffDashboardScreen(
    staffUid: String,
    viewModel: StaffWorkspaceViewModel,
    onOpenJob: (String) -> Unit,
) {
    LaunchedEffect(staffUid) { viewModel.loadHome(staffUid) }
    val state by viewModel.home.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(StaffJobFilter.PENDING) }

    when (val current = state) {
        StaffLoadState.Loading -> StudioLoadingBlock("Loading assigned schedule...")
        is StaffLoadState.Empty -> StudioStateMessage("Schedule", current.message, "Refresh") {
            viewModel.loadHome(staffUid)
        }
        is StaffLoadState.Failed -> StudioStateMessage("Schedule unavailable", current.message, "Retry") {
            viewModel.loadHome(staffUid)
        }
        is StaffLoadState.Ready -> {
            val data = current.value
            val pending = StaffWorkspaceViewModel.filterAssignments(data.assignments, StaffJobFilter.PENDING)
            val active = StaffWorkspaceViewModel.filterAssignments(data.assignments, StaffJobFilter.ACTIVE)
            val inProgress = StaffWorkspaceViewModel.filterAssignments(data.assignments, StaffJobFilter.IN_PROGRESS)
            val completed = StaffWorkspaceViewModel.filterAssignments(data.assignments, StaffJobFilter.COMPLETED)
            val shown = StaffWorkspaceViewModel.filterAssignments(data.assignments, filter)

            StudioScrollScreen {
                StudioDarkHeroCard(
                    badge = "MANJU PETS STUDIO · ${data.profile.staffRole.name}",
                    title = "Hello, ${data.profile.displayName}",
                    subtitle = "Only bookings explicitly assigned to your account are shown here.",
                ) {
                    OutlinedButton(onClick = { viewModel.loadHome(staffUid) }) { Text("Refresh Schedule") }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StudioMetricTile("New Invites", pending.size.toString(), Modifier.weight(1f), accent = true)
                    StudioMetricTile("Upcoming", active.size.toString(), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StudioMetricTile("In Progress", inProgress.size.toString(), Modifier.weight(1f))
                    StudioMetricTile("Completed", completed.size.toString(), Modifier.weight(1f))
                }

                StudioSectionHeader("Assigned Bookings", trailing = "${shown.size}")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StaffJobFilter.entries.forEach { item ->
                        FilterChip(
                            selected = filter == item,
                            onClick = { filter = item },
                            label = { Text(item.label) },
                        )
                    }
                }

                if (shown.isEmpty()) {
                    StudioSurfaceCard {
                        Text("No ${filter.label.lowercase()} bookings right now.", color = InkSoft)
                    }
                } else {
                    shown.forEach { job ->
                        StaffJobCard(job = job, onOpen = { onOpenJob(job.bookingId) })
                    }
                }
            }
        }
    }
}

@Composable
fun StaffHistoryScreen(
    staffUid: String,
    viewModel: StaffWorkspaceViewModel,
    onOpenJob: (String) -> Unit,
) {
    LaunchedEffect(staffUid) { viewModel.loadHome(staffUid) }
    val state by viewModel.home.collectAsStateWithLifecycle()

    when (val current = state) {
        StaffLoadState.Loading -> StudioLoadingBlock("Loading completed history...")
        is StaffLoadState.Empty -> StudioStateMessage("History", current.message)
        is StaffLoadState.Failed -> StudioStateMessage("History unavailable", current.message, "Retry") {
            viewModel.loadHome(staffUid)
        }
        is StaffLoadState.Ready -> {
            val completed = StaffWorkspaceViewModel.filterAssignments(current.value.assignments, StaffJobFilter.COMPLETED)
            StudioScrollScreen {
                StudioSectionHeader("Completed Booking History", trailing = "${completed.size}")
                if (completed.isEmpty()) {
                    StudioSurfaceCard {
                        Text("Completed jobs will appear here after you finish service.", color = InkSoft)
                    }
                } else {
                    completed.forEach { job ->
                        StaffJobCard(job = job, onOpen = { onOpenJob(job.bookingId) })
                    }
                }
            }
        }
    }
}

@Composable
fun StaffJobDetailScreen(
    staffUid: String,
    bookingId: String,
    viewModel: StaffWorkspaceViewModel,
    onBack: () -> Unit,
) {
    LaunchedEffect(staffUid, bookingId) { viewModel.loadAssignment(staffUid, bookingId) }
    val context = LocalContext.current
    val state by viewModel.detail.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val walkSession by remember(bookingId) { viewModel.observeWalkSession(bookingId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val trackerState by LiveWalkTrackingService.trackerState.collectAsStateWithLifecycle()

    var responseNote by remember { mutableStateOf("") }
    var statusNote by remember { mutableStateOf("") }
    var beforeNote by remember { mutableStateOf("") }
    var afterNote by remember { mutableStateOf("") }
    var pendingPhotoStage by remember { mutableStateOf(PhotoStage.BEFORE_SERVICE) }
    var pendingWalkJob by remember { mutableStateOf<BookingAssignment?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val jobToStart = pendingWalkJob
        pendingWalkJob = null
        if (granted && jobToStart != null) {
            viewModel.startLiveWalk(staffUid, jobToStart) {
                LiveWalkTrackingService.start(context, jobToStart.bookingId, staffUid, jobToStart.petName)
            }
        } else if (!granted) {
            viewModel.reportNotice("Location permission is required to share the live walk route.")
        } else if (jobToStart != null) {
            viewModel.startLiveWalk(staffUid, jobToStart) {
                LiveWalkTrackingService.start(context, jobToStart.bookingId, staffUid, jobToStart.petName)
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val caption = if (pendingPhotoStage == PhotoStage.BEFORE_SERVICE) beforeNote else afterNote
            viewModel.uploadSelectedPhoto(staffUid, bookingId, pendingPhotoStage, uri.toString(), caption)
        }
    }

    when (val current = state) {
        StaffLoadState.Loading -> StudioLoadingBlock("Loading job details...")
        is StaffLoadState.Empty -> StudioStateMessage("Job", current.message, "Back", onBack)
        is StaffLoadState.Failed -> StudioStateMessage("Job unavailable", current.message, "Retry") {
            viewModel.loadAssignment(staffUid, bookingId)
        }
        is StaffLoadState.Ready -> {
            val job = current.value
            val walkJob = isWalkServiceName(job.serviceName) || walkSession != null
            val nextStatuses = BookingLifecycle.allowedNextStatuses(job.bookingStatus, AppRole.STAFF)
                .filterNot { walkJob && it == BookingStatus.IN_PROGRESS }

            StudioScrollScreen {
                OutlinedButton(onClick = onBack) { Text("Back to Schedule") }

                notice?.let { msg ->
                    StudioSurfaceCard {
                        Text(msg, color = Gold)
                        OutlinedButton(onClick = viewModel::clearNotice) { Text("Dismiss") }
                    }
                }

                StudioDarkHeroCard(
                    badge = "JOB #${job.bookingId.take(10)}",
                    title = job.serviceName,
                    subtitle = "${job.scheduledDate} at ${job.scheduledStart} · ${job.bookingStatus.displayLabel()}",
                ) {
                    StudioStatusPill("Assignment: ${job.assignmentStatus.name}", highlighted = true)
                }

                StudioSurfaceCard {
                    StudioSectionHeader("Customer, Pet & Location")
                    Text("Customer: ${job.customerName.ifBlank { "Customer" }}", style = MaterialTheme.typography.bodyMedium)
                    Text("Pet: ${job.petName} (${job.petType}, ${job.breed})", style = MaterialTheme.typography.bodyMedium)
                    Text("Location: ${job.addressSummary}", style = MaterialTheme.typography.bodyMedium)
                    if (job.specialInstructions.isNotBlank()) {
                        Text("Customer instructions: ${job.specialInstructions}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
                    }
                    if (job.notes.isNotBlank()) {
                        Text("Admin notes: ${job.notes}", style = MaterialTheme.typography.bodySmall, color = Gold)
                    }
                }

                if (job.assignmentStatus == AssignmentStatus.PENDING) {
                    StudioSurfaceCard {
                        StudioSectionHeader("Accept or Reject Assignment")
                        OutlinedTextField(
                            value = responseNote,
                            onValueChange = { responseNote = it },
                            label = { Text("Note (required if rejecting)") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { viewModel.respond(staffUid, job.bookingId, AssignmentStatus.ACCEPTED, responseNote) },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                            ) { Text("Accept Job") }
                            OutlinedButton(
                                onClick = { viewModel.respond(staffUid, job.bookingId, AssignmentStatus.REJECTED, responseNote) },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                            ) { Text("Reject") }
                        }
                    }
                }

                if (job.assignmentStatus == AssignmentStatus.ACCEPTED) {
                    StudioSurfaceCard {
                        StudioSectionHeader("Job Progress")
                        if (nextStatuses.isEmpty()) {
                            Text(
                                when {
                                    job.bookingStatus == BookingStatus.COMPLETED -> "Service completed."
                                    walkJob && job.bookingStatus == BookingStatus.CONFIRMED ->
                                        "This is a walking job. Upload the before photo, then tap Start Live Walk."
                                    else ->
                                        "Waiting for booking confirmation (${job.bookingStatus.displayLabel()}). Staff can start once status is CONFIRMED."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSoft,
                            )
                        } else {
                            OutlinedTextField(
                                value = statusNote,
                                onValueChange = { statusNote = it },
                                label = { Text("Progress note (optional)") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            nextStatuses.forEach { target ->
                                Button(
                                    onClick = {
                                        if (target == BookingStatus.COMPLETED) {
                                            viewModel.completeJob(
                                                staffUid = staffUid,
                                                bookingId = job.bookingId,
                                                note = statusNote,
                                                walkSession = walkSession,
                                            ) {
                                                LiveWalkTrackingService.stop(context)
                                            }
                                        } else {
                                            viewModel.updateStatus(staffUid, job.bookingId, target, statusNote)
                                        }
                                    },
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        when (target) {
                                            BookingStatus.IN_PROGRESS -> "Start Service (In Progress)"
                                            BookingStatus.COMPLETED -> "Mark Service Completed"
                                            else -> "Update to ${target.displayLabel()}"
                                        },
                                    )
                                }
                            }
                        }
                    }

                    StudioSurfaceCard {
                        StudioSectionHeader("Before & After Service Documentation")
                        Text(
                            if (viewModel.binaryPhotoUploadAvailable) {
                                "Cloudinary Free Tier photo uploads are active. Pick a before/after photo from your device."
                            } else {
                                "Add cloudinary.cloudName and cloudinary.uploadPreset to local.properties to enable free Cloudinary photo uploads, or save text notes below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSoft,
                        )
                        if (job.beforePhotoUrl.isNotBlank()) {
                            Text("Before photo uploaded: ${job.beforePhotoUrl}", style = MaterialTheme.typography.bodySmall, color = Gold)
                        }
                        if (job.beforePhotoNote.isNotBlank()) {
                            Text("Recorded before-service note: ${job.beforePhotoNote}", style = MaterialTheme.typography.bodySmall, color = Gold)
                        }
                        OutlinedTextField(
                            value = beforeNote,
                            onValueChange = { beforeNote = it },
                            label = { Text("Before-service inspection / photo note") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    viewModel.savePhotoNote(staffUid, job.bookingId, true, beforeNote)
                                    beforeNote = ""
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                            ) { Text("Save Before Note") }
                            OutlinedButton(
                                onClick = {
                                    pendingPhotoStage = PhotoStage.BEFORE_SERVICE
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                            ) { Text("Upload Before Photo") }
                        }

                        HorizontalDivider(color = CreamMuted)

                        if (job.afterPhotoUrl.isNotBlank()) {
                            Text("After photo uploaded: ${job.afterPhotoUrl}", style = MaterialTheme.typography.bodySmall, color = Gold)
                        }
                        if (job.afterPhotoNote.isNotBlank()) {
                            Text("Recorded after-service note: ${job.afterPhotoNote}", style = MaterialTheme.typography.bodySmall, color = Gold)
                        }
                        OutlinedTextField(
                            value = afterNote,
                            onValueChange = { afterNote = it },
                            label = { Text("After-service completion / photo note") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    viewModel.savePhotoNote(staffUid, job.bookingId, false, afterNote)
                                    afterNote = ""
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                            ) { Text("Save After Note") }
                            OutlinedButton(
                                onClick = {
                                    pendingPhotoStage = PhotoStage.AFTER_SERVICE
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                            ) { Text("Upload After Photo") }
                        }
                    }

                    if (walkJob) {
                    StudioSurfaceCard {
                        StudioSectionHeader("Live Pet Walk & GPS Tracking")
                        val currentWalk = walkSession
                        val isActiveWalk = currentWalk?.status == WalkSessionStatus.ACTIVE
                        val isThisJobTracking = trackerState.isTracking && trackerState.bookingId == job.bookingId
                        val canStartWalk = job.bookingStatus == BookingStatus.CONFIRMED ||
                            job.bookingStatus == BookingStatus.IN_PROGRESS

                        if (!canStartWalk && currentWalk == null) {
                            Text(
                                "Live walk unlocks after the booking is confirmed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSoft,
                            )
                        } else if (job.beforePhotoUrl.isBlank() && currentWalk == null) {
                            Text(
                                "Upload the before-service photo above first to unlock Start Live Walk.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSoft,
                            )
                        } else if (!isActiveWalk && currentWalk?.status != WalkSessionStatus.COMPLETED) {
                            Text(
                                "Before photo verified. Tap Start Live Walk to begin the elapsed timer and share live OpenStreetMap GPS location with the customer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSoft,
                            )
                            Button(
                                onClick = {
                                    val fineGranted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    val coarseGranted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    val notificationsGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                                        ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        ) == PackageManager.PERMISSION_GRANTED
                                    if ((fineGranted || coarseGranted) && notificationsGranted) {
                                        viewModel.startLiveWalk(staffUid, job) {
                                            LiveWalkTrackingService.start(context, job.bookingId, staffUid, job.petName)
                                        }
                                    } else {
                                        pendingWalkJob = job
                                        val perms = buildList {
                                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                add(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }.toTypedArray()
                                        locationPermissionLauncher.launch(perms)
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Start Live Walk (GPS + Timer)") }
                        }

                        if (currentWalk != null && currentWalk.status == WalkSessionStatus.ACTIVE) {
                            Text(
                                if (isThisJobTracking) {
                                    "Foreground GPS tracking is active (${trackerState.pointsSent} updates sent)."
                                } else {
                                    "Walk is marked active in Firestore. Tap Resume GPS if tracking paused."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Gold,
                            )
                            if (!isThisJobTracking) {
                                OutlinedButton(
                                    onClick = {
                                        LiveWalkTrackingService.start(context, job.bookingId, staffUid, job.petName)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Resume GPS Streaming") }
                            }
                            Button(
                                onClick = {
                                    val finalDistance = maxOf(
                                        currentWalk.totalDistanceMeters,
                                        trackerState.totalDistanceMeters,
                                        WalkMetrics.totalDistanceMeters(currentWalk.points),
                                    )
                                    viewModel.endLiveWalk(staffUid, job.bookingId, finalDistance) {
                                        LiveWalkTrackingService.stop(context)
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("End Live Walk") }
                        }

                        trackerState.lastError?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }

                    walkSession?.let { activeSession ->
                        LiveWalkSummaryCard(session = activeSession)
                    }
                    }
                }
            }
        }
    }
}

@Composable
fun StaffProfileAndAlertsScreen(
    staffUid: String,
    viewModel: StaffWorkspaceViewModel,
    onSignOut: () -> Unit,
) {
    LaunchedEffect(staffUid) { viewModel.loadHome(staffUid) }
    val state by viewModel.home.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()

    when (val current = state) {
        StaffLoadState.Loading -> StudioLoadingBlock("Loading staff profile...")
        is StaffLoadState.Empty -> StudioStateMessage("Profile", current.message)
        is StaffLoadState.Failed -> StudioStateMessage("Profile unavailable", current.message, "Retry") {
            viewModel.loadHome(staffUid)
        }
        is StaffLoadState.Ready -> {
            val staff = current.value.profile
            val notifications = current.value.notifications
            var phone by remember(staff) { mutableStateOf(staff.phone) }
            var availability by remember(staff) { mutableStateOf(staff.availabilityNote) }

            StudioScrollScreen {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StudioSectionHeader("Staff Profile & Alerts")
                    OutlinedButton(onClick = onSignOut) { Text("Sign Out") }
                }

                notice?.let { msg ->
                    StudioSurfaceCard {
                        Text(msg, color = Gold)
                        OutlinedButton(onClick = viewModel::clearNotice) { Text("Dismiss") }
                    }
                }

                StudioSurfaceCard {
                    Text(staff.displayName, style = MaterialTheme.typography.titleMedium)
                    Text("${staff.staffRole.name} · ${staff.email}", style = MaterialTheme.typography.bodySmall, color = Gold)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone number") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = availability, onValueChange = { availability = it }, label = { Text("Availability note (e.g., Mon-Sat 9am-6pm)") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { viewModel.updateAvailability(staffUid, phone, availability) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Update Availability") }
                }

                StudioSectionHeader("Assignment Notifications", trailing = "${notifications.size}")
                if (notifications.isEmpty()) {
                    StudioSurfaceCard {
                        Text("No notifications yet. New assignment alerts appear here.", color = InkSoft)
                    }
                } else {
                    StudioSurfaceCard {
                        notifications.forEachIndexed { idx, item ->
                            if (idx > 0) HorizontalDivider(color = CreamMuted)
                            Text(item.title, style = MaterialTheme.typography.titleSmall)
                            Text(item.body, style = MaterialTheme.typography.bodySmall, color = InkSoft)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffJobCard(job: BookingAssignment, onOpen: () -> Unit) {
    StudioSurfaceCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(job.serviceName, style = MaterialTheme.typography.titleMedium)
            StudioStatusPill(job.assignmentStatus.name, highlighted = job.assignmentStatus == AssignmentStatus.PENDING)
        }
        Text("${job.scheduledDate} at ${job.scheduledStart} · ${job.bookingStatus.displayLabel()}", style = MaterialTheme.typography.bodySmall, color = Gold)
        Text("Pet: ${job.petName} (${job.petType}, ${job.breed})", style = MaterialTheme.typography.bodyMedium)
        Text("Location: ${job.addressSummary}", style = MaterialTheme.typography.bodySmall, color = InkSoft)
        Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
            Text("Open Job")
        }
    }
}
