package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AlertSoundType
import com.example.data.TransitMode

fun TransitMode.icon(): ImageVector = when (this) {
    TransitMode.TRAIN -> Icons.Filled.Train
    TransitMode.BUS -> Icons.Filled.DirectionsBus
    TransitMode.CAR -> Icons.Filled.DirectionsCar
    TransitMode.WALK -> Icons.Filled.DirectionsWalk
}

fun AlertSoundType.icon(): ImageVector = when (this) {
    AlertSoundType.ALARM_URGENT -> Icons.Filled.NotificationsActive
    AlertSoundType.TRANSIT_BELL -> Icons.Filled.GraphicEq
    AlertSoundType.GENTLE_CHIME -> Icons.Filled.NotificationsNone
    AlertSoundType.SILENT_VIBRATE -> Icons.Filled.VolumeOff
}

@Composable
fun PulsingRadarIndicator(
    active: Boolean,
    centerIcon: ImageVector = Icons.Filled.Vibration,
    size: Dp = 64.dp,
    ringColor: Color = MaterialTheme.colorScheme.secondary,
    coreColor: Color = MaterialTheme.colorScheme.primary,
    contentDescription: String? = null,
) {
    val transition = rememberInfiniteTransition(label = "radar")
    val pulse by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse",
    )

    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxR = this.size.minDimension / 2f
            if (active) {
                drawCircle(
                    color = ringColor.copy(alpha = (1f - pulse) * 0.65f),
                    radius = maxR * pulse,
                    style = Stroke(width = 2.5.dp.toPx()),
                )
                drawCircle(
                    color = ringColor.copy(alpha = 0.16f),
                    radius = maxR * 0.72f,
                )
            } else {
                drawCircle(
                    color = ringColor.copy(alpha = 0.25f),
                    radius = maxR * 0.72f,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
            drawCircle(
                color = if (active) coreColor else coreColor.copy(alpha = 0.35f),
                radius = maxR * 0.42f,
            )
        }
        Icon(
            imageVector = centerIcon,
            contentDescription = contentDescription,
            tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(size * 0.36f),
        )
    }
}
