package com.hamzacode.gigwake.alarm

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamzacode.gigwake.ui.TimeFormatters
import com.hamzacode.gigwake.ui.theme.GigWakeColors
import com.hamzacode.gigwake.ui.theme.GigWakeTheme
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.max

class AlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLockScreenBehavior()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        setContent {
            GigWakeTheme {
                val alarmState by AlarmStateHolder.activeAlarm.collectAsStateWithLifecycle()

                LaunchedEffect(alarmState) {
                    if (alarmState == null) {
                        finish()
                    }
                }

                alarmState?.let { state ->
                    AlarmFullScreenContent(
                        state = state,
                        onConfirmedStop = {
                            dismissKeyguardIfNeeded()
                            AlarmLauncher.stopAlarm(
                                context = this@AlarmActivity,
                                openSourceApp = !state.isTest || state.sourcePackage.isNotBlank()
                            )
                            finish()
                        }
                    )
                }
            }
        }
    }

    private fun enableLockScreenBehavior() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    private fun dismissKeyguardIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            if (km.isKeyguardLocked) {
                km.requestDismissKeyguard(this, null)
            }
        }
    }
}

@Composable
private fun AlarmFullScreenContent(
    state: ActiveAlarmState,
    onConfirmedStop: () -> Unit
) {
    BackHandler(enabled = true) {
        // Prevent accidental back swipe from hiding an active wake-up alarm.
    }

    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTimeMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "alarmPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isHolding, state.holdToStopSeconds) {
        if (!isHolding) {
            holdProgress = 0f
            return@LaunchedEffect
        }
        val totalMs = (state.holdToStopSeconds.coerceAtLeast(2) * 1000L).toFloat()
        val startMs = System.currentTimeMillis()
        while (isHolding) {
            val elapsed = (System.currentTimeMillis() - startMs).toFloat()
            val progress = (elapsed / totalMs).coerceIn(0f, 1f)
            holdProgress = progress
            if (progress >= 1f) {
                onConfirmedStop()
                break
            }
            delay(16L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFFF8F8))
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (state.isTest) "Test Alarm" else "Client Message",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = GigWakeColors.RedText
                )
                Text(
                    text = TimeFormatters.formatClockOnly(currentTimeMillis),
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.5).sp,
                    color = GigWakeColors.TextPrimary
                )
                Text(
                    text = if (state.isEscalated) {
                        "Maximum volume active"
                    } else {
                        "Sound getting louder"
                    },
                    fontSize = 13.sp,
                    color = GigWakeColors.TextSecondary
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                        .clip(CircleShape)
                        .background(GigWakeColors.Red.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = GigWakeColors.CardSurface,
                        border = BorderStroke(2.dp, GigWakeColors.Red),
                        modifier = Modifier.size(80.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = "Alarm",
                                tint = GigWakeColors.Red,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = GigWakeColors.CardSurface,
                    border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = state.appName,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = GigWakeColors.Blue
                        )
                        Text(
                            text = "Wake up. New client message on ${state.appName}.",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = GigWakeColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        if (state.readTextAloud && (state.title.isNotBlank() || state.text.isNotBlank())) {
                            Text(
                                text = listOf(state.title, state.text)
                                    .filter { it.isNotBlank() }
                                    .joinToString(": "),
                                fontSize = 14.sp,
                                color = GigWakeColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val remainingSeconds = max(
                    0.0,
                    state.holdToStopSeconds * (1f - holdProgress).toDouble()
                )
                val buttonLabel = if (isHolding) {
                    String.format(Locale.US, "Keep holding (%.1fs)", remainingSeconds)
                } else if (state.sourcePackage.isNotBlank()) {
                    "Hold ${state.holdToStopSeconds}s to stop and open ${state.appName}"
                } else {
                    "Hold ${state.holdToStopSeconds}s to stop"
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(GigWakeColors.Red)
                        .pointerInput(state.holdToStopSeconds) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                isHolding = true
                                waitForUpOrCancellation()
                                isHolding = false
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(holdProgress)
                            .align(Alignment.CenterStart)
                            .background(GigWakeColors.Green)
                    )
                    Text(
                        text = buttonLabel,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "A single tap will not turn this off.",
                    fontSize = 12.sp,
                    color = GigWakeColors.TextSecondary
                )
            }
        }
    }
}
