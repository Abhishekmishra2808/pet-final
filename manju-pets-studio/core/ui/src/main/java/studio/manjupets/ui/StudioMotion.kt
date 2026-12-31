package studio.manjupets.ui

import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer

@Composable
fun rememberPressScale(interactionSource: MutableInteractionSource): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "press-scale",
    )
    return scale
}

@Composable
fun Modifier.studioPressScale(interactionSource: MutableInteractionSource): Modifier {
    val scale = rememberPressScale(interactionSource)
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun StudioButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier.studioPressScale(interactionSource),
        enabled = enabled,
        shape = shape,
        colors = colors,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
fun StudioOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.studioPressScale(interactionSource),
        enabled = enabled,
        interactionSource = interactionSource,
        border = if (danger && enabled) {
            androidx.compose.foundation.BorderStroke(1.dp, studio.manjupets.ui.theme.Danger)
        } else {
            androidx.compose.material3.ButtonDefaults.outlinedButtonBorder(enabled)
        },
        colors = if (danger) {
            androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = studio.manjupets.ui.theme.Danger)
        } else {
            androidx.compose.material3.ButtonDefaults.outlinedButtonColors()
        },
        content = content,
    )
}
