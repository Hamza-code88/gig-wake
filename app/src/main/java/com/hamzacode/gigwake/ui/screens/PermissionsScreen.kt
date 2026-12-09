package com.hamzacode.gigwake.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamzacode.gigwake.data.PermissionKind
import com.hamzacode.gigwake.data.PermissionStatus
import com.hamzacode.gigwake.permissions.PermissionHelper
import com.hamzacode.gigwake.ui.theme.GigWakeColors

@Composable
fun PermissionsScreen(
    permissions: List<PermissionStatus>,
    onRefreshPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val postNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(GigWakeColors.GroupedBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Turn on each step below so Android lets the alarm wake you at night.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        itemsIndexed(permissions, key = { _, item -> item.kind.name }) { index, item ->
            PermissionStepCard(
                stepNumber = index + 1,
                status = item,
                onActionClick = {
                    if (
                        item.kind == PermissionKind.POST_NOTIFICATIONS &&
                        !item.isGranted &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        PermissionHelper.openSettingsFor(context, item.kind)
                    }
                }
            )
        }

        item {
            Text(
                text = "Note: If Android blocks Notification Access for a sideloaded APK, open App Info, tap the top-right three dots, and tap Allow restricted settings.",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Normal,
                color = GigWakeColors.TextSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun PermissionStepCard(
    stepNumber: Int,
    status: PermissionStatus,
    onActionClick: () -> Unit
) {
    val badgeBg = when {
        status.isGranted -> GigWakeColors.Green.copy(alpha = 0.14f)
        status.isRequired -> GigWakeColors.Red.copy(alpha = 0.12f)
        else -> GigWakeColors.GroupedBackground
    }
    val badgeText = when {
        status.isGranted -> "Ready"
        status.isRequired -> "Needed"
        else -> "Optional"
    }
    val badgeColor = when {
        status.isGranted -> GigWakeColors.GreenText
        status.isRequired -> GigWakeColors.RedText
        else -> GigWakeColors.TextSecondary
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = GigWakeColors.CardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (status.isGranted) GigWakeColors.Green.copy(alpha = 0.25f) else GigWakeColors.HairlineBorder
        ),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$stepNumber. ${status.title}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = GigWakeColors.TextPrimary
                    )
                    Text(
                        text = status.description,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Button(
                onClick = onActionClick,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (status.isGranted) GigWakeColors.GroupedBackground else GigWakeColors.Blue,
                    contentColor = if (status.isGranted) GigWakeColors.TextPrimary else Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (status.isGranted) "Review in Phone Settings" else "Open Phone Setting",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}
