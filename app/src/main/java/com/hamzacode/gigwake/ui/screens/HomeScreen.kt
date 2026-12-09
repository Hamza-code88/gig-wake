package com.hamzacode.gigwake.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamzacode.gigwake.ui.theme.GigWakeColors

private data class SetupChecklistRow(
    val label: String,
    val statusText: String,
    val isReady: Boolean
)

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    var selectedFeedback by remember { mutableStateOf<String?>(null) }

    val checklist = remember {
        listOf(
            SetupChecklistRow("Read app notifications", "Setup next", false),
            SetupChecklistRow("Show GigWake alerts", "Setup next", false),
            SetupChecklistRow("Wake your lock screen", "Setup next", false),
            SetupChecklistRow("Run all night", "Setup next", false)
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
            HeroStatusCard()
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActionTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.NotificationsActive,
                    iconTint = GigWakeColors.Red,
                    iconBackground = GigWakeColors.Red.copy(alpha = 0.12f),
                    title = "Test Alarm",
                    subtitle = "Hear loud ring",
                    onClick = {
                        selectedFeedback = "Your app build works. Full loud alarm comes in Phase 4."
                    }
                )
                ActionTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Apps,
                    iconTint = GigWakeColors.Blue,
                    iconBackground = GigWakeColors.Blue.copy(alpha = 0.12f),
                    title = "Watched Apps",
                    subtitle = "Pick work apps",
                    onClick = {
                        selectedFeedback = "App picker for Fiverr, Upwork, and Gmail comes in Phase 2."
                    }
                )
            }
        }

        item {
            AnimatedVisibility(visible = selectedFeedback != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GigWakeColors.Blue.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, GigWakeColors.Blue.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = selectedFeedback.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GigWakeColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }
        }

        item {
            ChecklistSection(rows = checklist)
        }

        item {
            Text(
                text = "Everything stays on your phone. Messages are never sent online.",
                style = MaterialTheme.typography.labelMedium,
                color = GigWakeColors.TextMuted,
                fontWeight = FontWeight.Normal,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun HeroStatusCard() {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = GigWakeColors.CardSurface,
        border = BorderStroke(1.dp, GigWakeColors.Green.copy(alpha = 0.35f)),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(GigWakeColors.Green)
                    )
                    Text(
                        text = "Build ready",
                        style = MaterialTheme.typography.labelMedium,
                        color = GigWakeColors.GreenText
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = GigWakeColors.GroupedBackground
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = GigWakeColors.TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "11:00 PM to 7:00 AM",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GigWakeColors.TextSecondary
                        )
                    }
                }
            }

            Text(
                text = "GigWake is installed",
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text = "Your phone build pipeline works. Next, we will add permission setup and the app picker for Fiverr, Upwork, and Gmail.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun ActionTile(
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tileScale"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = GigWakeColors.CardSurface,
        border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
        shadowElevation = 1.dp,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = GigWakeColors.TextPrimary
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = GigWakeColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun ChecklistSection(rows: List<SetupChecklistRow>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Phone Setup",
            style = MaterialTheme.typography.labelMedium,
            color = GigWakeColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = GigWakeColors.CardSurface,
            border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                rows.forEachIndexed { index, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = row.label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = GigWakeColors.TextPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = row.statusText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (row.isReady) GigWakeColors.GreenText else GigWakeColors.Blue
                        )
                    }
                    if (index < rows.lastIndex) {
                        HorizontalDivider(
                            color = GigWakeColors.HairlineBorder,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}
