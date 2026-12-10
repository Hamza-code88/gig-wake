package com.hamzacode.gigwake.ui.screens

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamzacode.gigwake.billing.RemoteBillingState
import com.hamzacode.gigwake.data.GigWakeSettings
import com.hamzacode.gigwake.data.PermissionStatus
import com.hamzacode.gigwake.ui.TimeFormatters
import com.hamzacode.gigwake.ui.theme.GigWakeColors

@Composable
fun HomeScreen(
    settings: GigWakeSettings,
    permissions: List<PermissionStatus>,
    billingState: RemoteBillingState? = null,
    onOpenPaywall: (() -> Unit)? = null,
    onOpenPermissions: () -> Unit,
    onOpenApps: () -> Unit,
    onTestAlarmClick: (() -> Unit)? = null,
    onSimulateClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val missingRequired = remember(permissions) {
        permissions.filter { it.isRequired && !it.isGranted }
    }
    val watchedCount = settings.watchedPackages.size
    val isProtected = settings.isArmed && missingRequired.isEmpty() && watchedCount > 0

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(GigWakeColors.GroupedBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HeroStatusCard(
                settings = settings,
                missingRequired = missingRequired,
                watchedCount = watchedCount,
                isProtected = isProtected,
                onFixPermissions = onOpenPermissions,
                onOpenApps = onOpenApps
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (onTestAlarmClick != null) {
                    ActionTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.NotificationsActive,
                        iconTint = GigWakeColors.Red,
                        iconBackground = GigWakeColors.Red.copy(alpha = 0.12f),
                        title = "Test Alarm",
                        subtitle = "Hear loud ring",
                        onClick = onTestAlarmClick
                    )
                }
                ActionTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Apps,
                    iconTint = GigWakeColors.Blue,
                    iconBackground = GigWakeColors.Blue.copy(alpha = 0.12f),
                    title = "Watched Apps",
                    subtitle = "$watchedCount selected",
                    onClick = onOpenApps
                )
            }
        }

        if (onSimulateClick != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = GigWakeColors.CardSurface,
                    border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onSimulateClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Test Word Filter",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = GigWakeColors.TextPrimary
                            )
                            Text(
                                text = "Check client message vs promo alert",
                                fontSize = 12.sp,
                                color = GigWakeColors.TextSecondary
                            )
                        }
                        Text(
                            text = "Try now",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GigWakeColors.Blue
                        )
                    }
                }
            }
        }

        item {
            ChecklistSection(
                permissions = permissions,
                onEditClick = onOpenPermissions
            )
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
private fun HeroStatusCard(
    settings: GigWakeSettings,
    missingRequired: List<PermissionStatus>,
    watchedCount: Int,
    isProtected: Boolean,
    onFixPermissions: () -> Unit,
    onOpenApps: () -> Unit
) {
    val scheduleText = if (settings.alwaysArmed) {
        "All day and night"
    } else {
        "${TimeFormatters.formatMinutesOfDay(settings.scheduleStartMinutes)} to ${
            TimeFormatters.formatMinutesOfDay(settings.scheduleEndMinutes)
        }"
    }

    val statusBadge = when {
        !settings.isArmed -> "Paused"
        isProtected -> "Armed"
        else -> "Not ready"
    }

    val headline = when {
        !settings.isArmed -> "GigWake is paused"
        missingRequired.isNotEmpty() -> "Tonight you are NOT protected"
        watchedCount == 0 -> "Pick an app to watch"
        else -> "Ready for tonight"
    }

    val body = when {
        !settings.isArmed -> "Tap On in the top corner when you want night alarms again."
        missingRequired.isNotEmpty() -> {
            val firstMissing = missingRequired.first().title
            "Missing: $firstMissing. Fix all red items below so the alarm can wake you."
        }
        watchedCount == 0 -> "Open Apps and select Fiverr, Upwork, Gmail, or another work app."
        else -> "You will hear a loud alarm for matching messages from $watchedCount app${if (watchedCount == 1) "" else "s"}."
    }

    val borderColor = when {
        !settings.isArmed -> GigWakeColors.HairlineBorder
        isProtected -> GigWakeColors.Green.copy(alpha = 0.4f)
        else -> GigWakeColors.Red.copy(alpha = 0.45f)
    }

    val dotColor = when {
        !settings.isArmed -> GigWakeColors.TextMuted
        isProtected -> GigWakeColors.Green
        else -> GigWakeColors.Red
    }

    val badgeTextColor = when {
        !settings.isArmed -> GigWakeColors.TextSecondary
        isProtected -> GigWakeColors.GreenText
        else -> GigWakeColors.RedText
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = GigWakeColors.CardSurface,
        border = BorderStroke(1.dp, borderColor),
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
                            .background(dotColor)
                    )
                    Text(
                        text = statusBadge,
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeTextColor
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
                            text = scheduleText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GigWakeColors.TextSecondary
                        )
                    }
                }
            }

            Text(
                text = headline,
                style = MaterialTheme.typography.titleMedium,
                color = if (missingRequired.isNotEmpty() && settings.isArmed) GigWakeColors.RedText else GigWakeColors.TextPrimary
            )

            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium
            )

            if (settings.isArmed && missingRequired.isNotEmpty()) {
                Button(
                    onClick = onFixPermissions,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GigWakeColors.Red,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Fix ${missingRequired.size} missing step${if (missingRequired.size == 1) "" else "s"}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else if (settings.isArmed && watchedCount == 0) {
                Button(
                    onClick = onOpenApps,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GigWakeColors.Blue,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Pick apps to watch",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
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
private fun ChecklistSection(
    permissions: List<PermissionStatus>,
    onEditClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Phone Setup",
                style = MaterialTheme.typography.labelMedium,
                color = GigWakeColors.TextSecondary
            )
            TextButton(
                onClick = onEditClick,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
            ) {
                Text(
                    text = "Open Setup",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = GigWakeColors.Blue
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = GigWakeColors.CardSurface,
            border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                permissions.forEachIndexed { index, item ->
                    val statusLabel = when {
                        item.isGranted -> "Ready"
                        item.isRequired -> "Fix"
                        else -> "Optional"
                    }
                    val statusColor = when {
                        item.isGranted -> GigWakeColors.GreenText
                        item.isRequired -> GigWakeColors.RedText
                        else -> GigWakeColors.TextMuted
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onEditClick)
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = GigWakeColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = statusLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                    }
                    if (index < permissions.lastIndex) {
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
