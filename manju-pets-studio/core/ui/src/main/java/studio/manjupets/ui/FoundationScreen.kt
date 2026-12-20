package studio.manjupets.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun FoundationScreen(
    appName: String,
    roleLabel: String,
    firebaseReady: Boolean,
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(text = "MANJU PETS STUDIO", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            Text(text = appName, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(text = roleLabel, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            Text(
                text = if (firebaseReady) {
                    "Firebase project configuration is present on this build."
                } else {
                    "Firebase credentials are not in this build. Add each app's google-services.json before connecting Auth, Firestore, or Messaging."
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Services and prices are loaded from the business catalogue. This build does not include prices.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
