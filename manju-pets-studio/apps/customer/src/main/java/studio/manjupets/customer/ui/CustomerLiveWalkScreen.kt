package studio.manjupets.customer.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import studio.manjupets.firebase.WalkTrackingRepository
import studio.manjupets.model.WalkSession
import studio.manjupets.ui.LiveWalkSummaryCard
import studio.manjupets.ui.StudioScrollScreen
import studio.manjupets.ui.StudioSectionHeader
import studio.manjupets.ui.StudioSurfaceCard
import studio.manjupets.ui.theme.InkSoft
import javax.inject.Inject

@HiltViewModel
class CustomerLiveWalkViewModel @Inject constructor(
    private val walkTrackingRepository: WalkTrackingRepository,
) : ViewModel() {
    fun observeWalk(bookingId: String): Flow<WalkSession?> =
        walkTrackingRepository.observeWalkSession(bookingId)
}

@Composable
fun CustomerLiveWalkScreen(
    bookingId: String,
    onBack: () -> Unit,
    viewModel: CustomerLiveWalkViewModel = hiltViewModel(),
) {
    val walkSession by remember(bookingId) { viewModel.observeWalk(bookingId) }
        .collectAsStateWithLifecycle(initialValue = null)

    StudioScrollScreen {
        OutlinedButton(onClick = onBack) { Text("Back to Booking") }
        StudioSectionHeader("Live Pet Walk Map")
        val session = walkSession
        if (session == null) {
            StudioSurfaceCard {
                Text("Walk not started yet")
                Text(
                    "Once your walker uploads the before-service photo and taps Start Live Walk, the elapsed timer and live OpenStreetMap route will appear here automatically.",
                    color = InkSoft,
                )
            }
        } else {
            LiveWalkSummaryCard(
                session = session,
                mapHeight = 460.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
