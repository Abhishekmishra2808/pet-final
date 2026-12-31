package studio.manjupets.customer.ui

import studio.manjupets.ui.studioCardBorder
import studio.manjupets.ui.StudioCardShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import studio.manjupets.ui.StudioButton
import studio.manjupets.ui.StudioOutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import studio.manjupets.ui.StudioSkeletonScreen
import studio.manjupets.ui.theme.CreamMuted
import studio.manjupets.ui.theme.Gold
import studio.manjupets.ui.theme.Ink

@Composable
fun StudioCard(modifier: Modifier = Modifier.fillMaxWidth(), content: @Composable () -> Unit) {
    Card(
        modifier = modifier,
        shape = StudioCardShape,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = studioCardBorder(),
        content = { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() } },
    )
}

@Composable
fun ScreenColumn(content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 18 },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
            Spacer(Modifier.height(56.dp))
        }
    }
}

@Composable
fun StateMessage(title: String, body: String, onRetry: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Ink)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodySmall)
        if (onRetry != null) {
            Spacer(Modifier.height(16.dp))
            StudioButton(onClick = onRetry) { Text("Try again") }
        }
    }
}

@Composable
fun LoadingBlock() {
    StudioSkeletonScreen()
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = Ink)
}

@Composable
fun PriceText(amountMinorUnits: Long, currencyCode: String) {
    Text(formatMinorUnits(amountMinorUnits, currencyCode), color = Gold, style = MaterialTheme.typography.titleSmall)
}

@Composable
fun ActionRow(primary: String, onPrimary: () -> Unit, secondary: String? = null, onSecondary: (() -> Unit)? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        StudioButton(onClick = onPrimary, modifier = Modifier.weight(1f).height(48.dp)) { Text(primary) }
        if (secondary != null && onSecondary != null) {
            StudioOutlinedButton(onClick = onSecondary, modifier = Modifier.weight(1f).height(48.dp)) { Text(secondary) }
        }
    }
}
