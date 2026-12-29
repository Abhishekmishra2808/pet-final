package studio.manjupets.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StudioColors = lightColorScheme(
    primary = Orange,
    onPrimary = Color.White,
    secondary = Navy,
    onSecondary = Color.White,
    background = OffWhite,
    onBackground = Navy,
    surface = CardWhite,
    onSurface = Navy,
    surfaceVariant = SoftGray,
    onSurfaceVariant = Muted,
    error = Danger,
    onError = Color.White,
)

private val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ManjuPetsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioColors,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content,
    )
}
