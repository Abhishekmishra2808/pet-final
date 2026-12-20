package studio.manjupets.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val StudioColors = lightColorScheme(
    primary = Ink,
    onPrimary = Cream,
    secondary = Gold,
    onSecondary = Ink,
    background = Cream,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = CreamMuted,
    onSurfaceVariant = InkSoft,
)

@Composable
fun ManjuPetsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioColors,
        content = content,
    )
}
