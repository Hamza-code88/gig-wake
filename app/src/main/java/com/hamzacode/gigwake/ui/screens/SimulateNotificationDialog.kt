package com.hamzacode.gigwake.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamzacode.gigwake.data.FilterDecision
import com.hamzacode.gigwake.data.GigWakeSettings
import com.hamzacode.gigwake.logic.FilterResult
import com.hamzacode.gigwake.logic.NotificationFilterEngine
import com.hamzacode.gigwake.ui.theme.GigWakeColors
import java.util.Calendar

@Composable
fun SimulateNotificationDialog(
    settings: GigWakeSettings,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("New message from alex_studio") }
    var body by remember { mutableStateOf("Hi, can you start the project today?") }
    var simulateNightTime by remember { mutableStateOf(true) }
    var lastResult by remember { mutableStateOf<FilterResult?>(null) }

    fun evaluateNow() {
        val nowMinutes = if (simulateNightTime) {
            settings.scheduleStartMinutes + 30
        } else {
            val cal = Calendar.getInstance()
            cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        }
        lastResult = NotificationFilterEngine.evaluate(
            packageName = "simulated.app",
            title = title,
            text = body,
            subText = "",
            nowMinutes = nowMinutes,
            settings = settings,
            bypassPackageCheck = true
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GigWakeColors.CardSurface,
        title = {
            Text(
                text = "Test Word Filter",
                fontWeight = FontWeight.Bold,
                color = GigWakeColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Tap a preset or type your own sample alert.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            title = "New message from alex_studio"
                            body = "Can you send an offer for this order?"
                            evaluateNow()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Client", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            title = "Weekend Promo: 20% off"
                            body = "Use discount code SAVE20 on your next order"
                            evaluateNow()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Promo", fontSize = 12.sp)
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Message text") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = simulateNightTime,
                        onCheckedChange = { simulateNightTime = it }
                    )
                    Text(
                        text = "Pretend it is night schedule time",
                        fontSize = 12.sp,
                        color = GigWakeColors.TextPrimary
                    )
                }

                lastResult?.let { res ->
                    val isRing = res.decision == FilterDecision.ALARM_RANG
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isRing) {
                            GigWakeColors.Green.copy(alpha = 0.14f)
                        } else {
                            GigWakeColors.Red.copy(alpha = 0.10f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isRing) GigWakeColors.Green.copy(alpha = 0.35f) else GigWakeColors.Red.copy(alpha = 0.30f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isRing) "Alarm will ring" else "Phone stays quiet",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isRing) GigWakeColors.GreenText else GigWakeColors.RedText
                            )
                            Text(
                                text = res.reason,
                                fontSize = 12.sp,
                                color = GigWakeColors.TextPrimary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { evaluateNow() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = GigWakeColors.Blue,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Check")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
