package com.example.ui.alarm

import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.geofence.AlarmActionReceiver
import com.example.geofence.AlarmPlayer
import com.example.geofence.GeoUtils
import com.example.geofence.NotificationHelper
import com.example.ui.theme.StopWakeTheme
import android.content.Intent

/** Full-screen lock-screen wake-up activity launched when a commuter enters their destination geofence. */
class AlarmRingingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenFlags()

        val alarmId = intent.getLongExtra(NotificationHelper.EXTRA_ALARM_ID, -1L)
        val alarmName = intent.getStringExtra(NotificationHelper.EXTRA_ALARM_NAME) ?: "Your Stop"
        val customMessage = intent.getStringExtra(NotificationHelper.EXTRA_CUSTOM_MESSAGE)
            ?: "You are entering your geofence zone. Prepare to get off!"
        val isTest = intent.getBooleanExtra(NotificationHelper.EXTRA_IS_TEST, false)
        val distanceMeters = intent.getDoubleExtra(NotificationHelper.EXTRA_DISTANCE_METERS, 0.0)

        setContent {
            StopWakeTheme(darkTheme = true) {
                AlarmRingingContent(
                    alarmName = alarmName,
                    customMessage = customMessage,
                    distanceText = if (distanceMeters > 0) GeoUtils.formatDistance(distanceMeters, true) else "Arriving now",
                    isTest = isTest,
                    onDismiss = {
                        AlarmPlayer.stop()
                        if (alarmId > 0) NotificationHelper.cancelAlarmNotification(this, alarmId)
                        finish()
                    },
                    onSnooze = {
                        sendBroadcast(
                            Intent(this, AlarmActionReceiver::class.java).apply {
                                action = NotificationHelper.ACTION_SNOOZE
                                putExtra(NotificationHelper.EXTRA_ALARM_ID, alarmId)
                            },
                        )
                        finish()
                    },
                )
            }
        }
    }

    private fun configureLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(KeyguardManager::class.java)
            keyguardManager?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
private fun AlarmRingingContent(
    alarmName: String,
    customMessage: String,
    distanceText: String,
    isTest: Boolean,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
) {
    val bgTop = MaterialTheme.colorScheme.background
    val accent = MaterialTheme.colorScheme.primary
    val coral = MaterialTheme.colorScheme.tertiary

    val transition = rememberInfiniteTransition(label = "alarm_pulse")
    val pulse1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse1",
    )
    val pulse2 by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse2",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(coral.copy(alpha = 0.30f), bgTop, bgTop),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top status badge
            Surface(
                shape = RoundedCornerShape(50),
                color = coral.copy(alpha = 0.2f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = coral,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (isTest) "TEST WAKE-UP ALARM" else "DESTINATION ARRIVAL ALARM",
                        style = MaterialTheme.typography.labelMedium,
                        color = coral,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Center pulsing radar beacon & stop details
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(210.dp),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val maxR = size.minDimension / 2f
                        drawCircle(
                            color = coral.copy(alpha = (1f - pulse1) * 0.55f),
                            radius = maxR * pulse1,
                            style = Stroke(width = 4.dp.toPx()),
                        )
                        drawCircle(
                            color = accent.copy(alpha = (1f - pulse2) * 0.45f),
                            radius = maxR * pulse2,
                            style = Stroke(width = 3.dp.toPx()),
                        )
                        drawCircle(
                            color = accent.copy(alpha = 0.16f),
                            radius = maxR * 0.46f,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = accent,
                        modifier = Modifier.size(88.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = "Arrived at stop",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(46.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Wake up!",
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = alarmName,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = "$distanceText from center",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = customMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }

            // Bottom giant high-contrast wake actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("alarm_dismiss_button"),
                    shape = MaterialTheme.shapes.large,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(Icons.Filled.AlarmOff, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "I'm Awake — Dismiss",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (!isTest) {
                    OutlinedButton(
                        onClick = onSnooze,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("alarm_snooze_button"),
                        shape = MaterialTheme.shapes.large,
                    ) {
                        Icon(Icons.Filled.Snooze, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Snooze 5 Minutes", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Text(
                        text = "Preview mode — no active geofence was cleared",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
