package com.hamzacode.gigwake.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import com.hamzacode.gigwake.data.HistoryEntry
import com.hamzacode.gigwake.ui.TimeFormatters
import com.hamzacode.gigwake.ui.theme.GigWakeColors

@Composable
fun HistoryScreen(
    entries: List<HistoryEntry>,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showClearConfirm by remember { mutableStateOf(false) }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear history?") },
            text = { Text("This deletes all saved notification logs on this phone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearHistory()
                        showClearConfirm = false
                    }
                ) {
                    Text("Clear", color = GigWakeColors.RedText)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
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
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saved only on your phone (${entries.size})",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (entries.isNotEmpty()) {
                    TextButton(onClick = { showClearConfirm = true }) {
                        Text(
                            text = "Clear",
                            color = GigWakeColors.RedText,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        if (entries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = GigWakeColors.CardSurface,
                    border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No alerts logged yet. Messages from watched apps appear here.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                HistoryItemCard(entry = entry)
            }
        }
    }
}

@Composable
private fun HistoryItemCard(entry: HistoryEntry) {
    val badgeBg: Color
    val badgeText: Color

    when (entry.decision) {
        FilterDecision.ALARM_RANG -> {
            badgeBg = GigWakeColors.Green.copy(alpha = 0.14f)
            badgeText = GigWakeColors.GreenText
        }
        FilterDecision.IGNORED_FILTER -> {
            badgeBg = Color(0xFFFF9500).copy(alpha = 0.15f)
            badgeText = Color(0xFFB25000)
        }
        FilterDecision.OUTSIDE_HOURS, FilterDecision.NOT_WATCHED -> {
            badgeBg = GigWakeColors.GroupedBackground
            badgeText = GigWakeColors.TextSecondary
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = GigWakeColors.CardSurface,
        border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${entry.appName} · ${TimeFormatters.formatTimestamp(entry.timestampMillis)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = GigWakeColors.TextSecondary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = entry.decision.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = entry.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = GigWakeColors.TextPrimary
            )

            if (entry.textPreview.isNotBlank()) {
                Text(
                    text = entry.textPreview,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            val ackLine = if (entry.acknowledgedAtMillis != null) {
                "Stopped at ${TimeFormatters.formatTimestamp(entry.acknowledgedAtMillis)}"
            } else {
                entry.reason
            }
            Text(
                text = ackLine,
                fontSize = 11.sp,
                color = GigWakeColors.TextMuted
            )
        }
    }
}
