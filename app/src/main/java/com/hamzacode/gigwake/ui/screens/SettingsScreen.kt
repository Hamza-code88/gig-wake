package com.hamzacode.gigwake.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamzacode.gigwake.data.GigWakeSettings
import com.hamzacode.gigwake.ui.TimeFormatters
import com.hamzacode.gigwake.ui.theme.GigWakeColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: GigWakeSettings,
    onAlwaysArmedChange: (Boolean) -> Unit,
    onScheduleChange: (Int, Int) -> Unit,
    onAlarmSoundChange: (String) -> Unit,
    onTtsChange: (Boolean) -> Unit,
    onReadTextChange: (Boolean) -> Unit,
    onFlashlightChange: (Boolean) -> Unit,
    onHoldSecondsChange: (Int) -> Unit,
    onEditKeywordsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editingStartTime by remember { mutableStateOf(false) }
    var editingEndTime by remember { mutableStateOf(false) }

    val soundPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            onAlarmSoundChange(pickedUri?.toString().orEmpty())
        }
    }

    val ringtoneTitle = remember(settings.alarmSoundUri) {
        val uri = if (settings.alarmSoundUri.isNotBlank()) {
            runCatching { Uri.parse(settings.alarmSoundUri) }.getOrNull()
        } else {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        }
        if (uri == null) {
            "Phone default"
        } else {
            runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() } ?: "Phone default"
        }
    }

    if (editingStartTime || editingEndTime) {
        val initialMinutes = if (editingStartTime) {
            settings.scheduleStartMinutes
        } else {
            settings.scheduleEndMinutes
        }
        val pickerState = rememberTimePickerState(
            initialHour = initialMinutes / 60,
            initialMinute = initialMinutes % 60,
            is24Hour = false
        )

        AlertDialog(
            onDismissRequest = {
                editingStartTime = false
                editingEndTime = false
            },
            containerColor = GigWakeColors.CardSurface,
            title = {
                Text(
                    text = if (editingStartTime) "Night start time" else "Morning end time",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                TimePicker(state = pickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedMinutes = pickerState.hour * 60 + pickerState.minute
                        if (editingStartTime) {
                            onScheduleChange(pickedMinutes, settings.scheduleEndMinutes)
                        } else {
                            onScheduleChange(settings.scheduleStartMinutes, pickedMinutes)
                        }
                        editingStartTime = false
                        editingEndTime = false
                    }
                ) {
                    Text("Save", color = GigWakeColors.Blue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        editingStartTime = false
                        editingEndTime = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(GigWakeColors.GroupedBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SettingsGroup(title = "Schedule") {
                ToggleRow(
                    title = "Watch all day and night",
                    subtitle = "Ignore the clock and ring anytime.",
                    checked = settings.alwaysArmed,
                    onCheckedChange = onAlwaysArmedChange
                )
                if (!settings.alwaysArmed) {
                    HorizontalDivider(
                        color = GigWakeColors.HairlineBorder,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    ValueRow(
                        title = "Start at night",
                        value = TimeFormatters.formatMinutesOfDay(settings.scheduleStartMinutes),
                        onClick = { editingStartTime = true }
                    )
                    HorizontalDivider(
                        color = GigWakeColors.HairlineBorder,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    ValueRow(
                        title = "Stop in morning",
                        value = TimeFormatters.formatMinutesOfDay(settings.scheduleEndMinutes),
                        onClick = { editingEndTime = true }
                    )
                }
            }
        }

        item {
            SettingsGroup(title = "Sound and Voice") {
                ValueRow(
                    title = "Alarm sound",
                    value = ringtoneTitle,
                    onClick = {
                        val existingUri = settings.alarmSoundUri
                            .takeIf { it.isNotBlank() }
                            ?.let { runCatching { Uri.parse(it) }.getOrNull() }
                            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)

                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Choose alarm sound")
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
                        }
                        soundPickerLauncher.launch(intent)
                    }
                )
                HorizontalDivider(
                    color = GigWakeColors.HairlineBorder,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                ToggleRow(
                    title = "Speak wake-up message",
                    subtitle = "Repeats a spoken alert while ringing.",
                    checked = settings.ttsEnabled,
                    onCheckedChange = onTtsChange
                )
                HorizontalDivider(
                    color = GigWakeColors.HairlineBorder,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                ToggleRow(
                    title = "Read message text aloud",
                    subtitle = "Speaks the client title and text when enabled.",
                    checked = settings.readNotificationText,
                    onCheckedChange = onReadTextChange
                )
            }
        }

        item {
            SettingsGroup(title = "Alarm Behavior") {
                ToggleRow(
                    title = "Blink camera flash",
                    subtitle = "Flashes your phone light while ringing.",
                    checked = settings.flashlightEnabled,
                    onCheckedChange = onFlashlightChange
                )
                HorizontalDivider(
                    color = GigWakeColors.HairlineBorder,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Hold time to stop",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = GigWakeColors.TextPrimary
                        )
                        Text(
                            text = "${settings.holdToStopSeconds} seconds",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GigWakeColors.Blue
                        )
                    }
                    Slider(
                        value = settings.holdToStopSeconds.toFloat(),
                        onValueChange = { onHoldSecondsChange(it.roundToInt()) },
                        valueRange = 2f..8f,
                        steps = 5,
                        colors = SliderDefaults.colors(
                            thumbColor = GigWakeColors.Blue,
                            activeTrackColor = GigWakeColors.Blue
                        )
                    )
                }
            }
        }

        item {
            SettingsGroup(title = "Word Filters") {
                ValueRow(
                    title = "Wake and skip words",
                    value = "${settings.alarmKeywords.size} wake / ${settings.ignoreKeywords.size} skip",
                    onClick = onEditKeywordsClick
                )
            }
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = GigWakeColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = GigWakeColors.CardSurface,
            border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                content()
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = GigWakeColors.TextPrimary
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = GigWakeColors.TextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = GigWakeColors.Green
            )
        )
    }
}

@Composable
private fun ValueRow(
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = GigWakeColors.TextPrimary
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = GigWakeColors.Blue
        )
    }
}
