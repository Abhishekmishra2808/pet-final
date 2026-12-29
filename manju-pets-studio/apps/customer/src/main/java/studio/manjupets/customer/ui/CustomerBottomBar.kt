package studio.manjupets.customer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import studio.manjupets.ui.studioPressScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import studio.manjupets.ui.theme.CardWhite
import studio.manjupets.ui.theme.InkSoft
import studio.manjupets.ui.theme.Orange

@Composable
fun CustomerBottomBar(
    selected: String,
    onHome: () -> Unit,
    onBookings: () -> Unit,
    onBook: () -> Unit,
    onAlerts: () -> Unit,
    onMe: () -> Unit,
) {
    Box(Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .shadow(10.dp, RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            color = CardWhite,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomItem("Home", Icons.Outlined.Home, selected == "home", Modifier.weight(1f), onHome)
                BottomItem("Booking", Icons.Outlined.CalendarMonth, selected == "bookings", Modifier.weight(1f), onBookings)
                Spacer(Modifier.weight(0.9f))
                BottomItem("Alerts", Icons.Outlined.Notifications, selected == "alerts", Modifier.weight(1f), onAlerts)
                BottomItem("Me", Icons.Outlined.Person, selected == "me", Modifier.weight(1f), onMe)
            }
        }
        val bookInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-10).dp)
                .size(62.dp)
                .studioPressScale(bookInteraction)
                .shadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(CardWhite)
                .clickable(interactionSource = bookInteraction, indication = null, onClick = onBook),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Orange),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Pets, contentDescription = "Book a service", tint = Color.White)
            }
        }
    }
}

@Composable
private fun BottomItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .studioPressScale(interactionSource)
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) Orange else InkSoft)
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) Orange else InkSoft)
    }
}
