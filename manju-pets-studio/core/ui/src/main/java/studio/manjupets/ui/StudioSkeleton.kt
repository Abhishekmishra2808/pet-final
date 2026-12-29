package studio.manjupets.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.manjupets.ui.theme.OffWhite
import studio.manjupets.ui.theme.SoftGray

@Composable
fun rememberShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer",
    )
    return Brush.linearGradient(
        colors = listOf(SoftGray, OffWhite, SoftGray),
        start = Offset(shift - 300f, 0f),
        end = Offset(shift, 300f),
    )
}

@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    widthFraction: Float = 1f,
) {
    Box(
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(rememberShimmerBrush()),
    )
}

@Composable
fun StudioLoadingBlock(message: String = "") {
    StudioSkeletonScreen()
}

@Composable
fun StudioSkeletonScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhite)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SkeletonBlock(height = 132.dp)
        SkeletonBlock(height = 52.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            SkeletonBlock(modifier = Modifier.weight(1f), height = 48.dp)
            SkeletonBlock(modifier = Modifier.weight(1f), height = 48.dp)
        }
        SkeletonBlock(height = 18.dp, widthFraction = 0.42f)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBlock(modifier = Modifier.width(168.dp), height = 148.dp)
            SkeletonBlock(modifier = Modifier.width(168.dp), height = 148.dp)
        }
        SkeletonBlock(height = 18.dp, widthFraction = 0.36f)
        SkeletonBlock(height = 88.dp)
        SkeletonBlock(height = 88.dp)
        Spacer(Modifier.height(8.dp))
    }
}
