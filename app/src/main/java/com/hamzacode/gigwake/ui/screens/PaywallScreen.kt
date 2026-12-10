package com.hamzacode.gigwake.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamzacode.gigwake.billing.AccessStatus
import com.hamzacode.gigwake.billing.RemoteBillingState
import com.hamzacode.gigwake.billing.SupabaseBillingClient
import com.hamzacode.gigwake.ui.theme.GigWakeColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PaywallScreen(
    billingState: RemoteBillingState,
    canDismiss: Boolean,
    onStateUpdated: (RemoteBillingState) -> Unit,
    onApproved: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var localOverrideRejectedToUpload by remember(billingState.status) { mutableStateOf(false) }

    // Live polling every 3 seconds while waiting for admin approval
    LaunchedEffect(billingState.status, billingState.deviceCode) {
        if (billingState.status == AccessStatus.PENDING) {
            while (true) {
                val result = SupabaseBillingClient.fetchOrRegisterDevice(billingState.deviceCode)
                result.onSuccess { fresh ->
                    onStateUpdated(fresh)
                    if (fresh.status == AccessStatus.APPROVED) {
                        onApproved()
                        return@LaunchedEffect
                    }
                }
                delay(3_000L)
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(GigWakeColors.GroupedBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (canDismiss) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Back to app", color = GigWakeColors.Blue, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        when {
            billingState.status == AccessStatus.PENDING -> {
                item {
                    PendingApprovalCard(
                        deviceCode = billingState.deviceCode,
                        onCheckNow = {
                            scope.launch {
                                SupabaseBillingClient.fetchOrRegisterDevice(billingState.deviceCode)
                                    .onSuccess { fresh ->
                                        onStateUpdated(fresh)
                                        if (fresh.status == AccessStatus.APPROVED) {
                                            onApproved()
                                        }
                                    }
                            }
                        }
                    )
                }
            }

            billingState.status == AccessStatus.REJECTED && !localOverrideRejectedToUpload -> {
                item {
                    PaymentRejectedCard(
                        reason = billingState.rejectReason.ifBlank {
                            "No payment received for this screenshot."
                        },
                        priceLabel = billingState.priceLabel,
                        onRetryUpload = { localOverrideRejectedToUpload = true }
                    )
                }
            }

            else -> {
                item {
                    PaymentUploadFlow(
                        billingState = billingState,
                        onSubmitted = {
                            onStateUpdated(billingState.copy(status = AccessStatus.PENDING, rejectReason = ""))
                            localOverrideRejectedToUpload = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentUploadFlow(
    billingState: RemoteBillingState,
    onSubmitted: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var selectedMethod by remember { mutableStateOf("Easypaisa") }
    var senderNumber by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var isUploading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            errorMessage = null
        }
    }

    val activeNumber = if (selectedMethod == "Easypaisa") {
        billingState.easypaisaNumber
    } else {
        billingState.jazzcashNumber
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Price Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = GigWakeColors.CardSurface,
            border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "One-Time Payment",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GigWakeColors.Blue
                    )
                    Text(
                        text = billingState.priceLabel,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = GigWakeColors.TextPrimary
                    )
                }
                Text(
                    text = "Pay once to keep GigWake unlocked for life on this phone. No monthly fee.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Device Code: ${billingState.deviceCode}",
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    color = GigWakeColors.TextSecondary
                )
            }
        }

        // Step 1: Payment Account
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = GigWakeColors.CardSurface,
            border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "1. Send ${billingState.priceLabel} to one account",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = GigWakeColors.TextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MethodButton(
                        label = "Easypaisa",
                        selected = selectedMethod == "Easypaisa",
                        accent = GigWakeColors.GreenText,
                        onClick = { selectedMethod = "Easypaisa" },
                        modifier = Modifier.weight(1f)
                    )
                    MethodButton(
                        label = "JazzCash",
                        selected = selectedMethod == "JazzCash",
                        accent = GigWakeColors.RedText,
                        onClick = { selectedMethod = "JazzCash" },
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GigWakeColors.GroupedBackground,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = activeNumber.ifBlank { "Loading..." },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = GigWakeColors.TextPrimary
                            )
                            Text(
                                text = billingState.accountTitle,
                                fontSize = 12.sp,
                                color = GigWakeColors.TextSecondary
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = GigWakeColors.CardSurface,
                            border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    clipboard.setText(AnnotatedString(activeNumber))
                                    Toast.makeText(context, "Number copied", Toast.LENGTH_SHORT).show()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy",
                                    tint = GigWakeColors.Blue,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Copy",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = GigWakeColors.Blue
                                )
                            }
                        }
                    }
                }
            }
        }

        // Step 2: Upload Proof
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = GigWakeColors.CardSurface,
            border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "2. Enter your number and upload screenshot",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = GigWakeColors.TextPrimary
                )

                OutlinedTextField(
                    value = senderNumber,
                    onValueChange = { senderNumber = it },
                    label = { Text("Your $selectedMethod number") },
                    placeholder = { Text("03XX-XXXXXXX") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GigWakeColors.Blue,
                        unfocusedBorderColor = GigWakeColors.HairlineBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selectedImageUri != null) {
                        GigWakeColors.Green.copy(alpha = 0.12f)
                    } else {
                        GigWakeColors.Blue.copy(alpha = 0.08f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (selectedImageUri != null) GigWakeColors.Green else GigWakeColors.Blue.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isUploading) { imagePicker.launch("image/*") }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (selectedImageUri != null) Icons.Rounded.CheckCircle else Icons.Rounded.UploadFile,
                            contentDescription = null,
                            tint = if (selectedImageUri != null) GigWakeColors.GreenText else GigWakeColors.Blue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (selectedImageUri != null) {
                                "Screenshot selected. Tap to change"
                            } else {
                                "Pick screenshot from gallery"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selectedImageUri != null) GigWakeColors.GreenText else GigWakeColors.Blue
                        )
                    }
                }

                errorMessage?.let { err ->
                    Text(
                        text = err,
                        fontSize = 12.sp,
                        color = GigWakeColors.RedText
                    )
                }

                Button(
                    onClick = {
                        val uri = selectedImageUri ?: return@Button
                        isUploading = true
                        errorMessage = null
                        scope.launch {
                            val res = SupabaseBillingClient.uploadProofAndSubmit(
                                context = context,
                                deviceCode = billingState.deviceCode,
                                paymentMethod = selectedMethod,
                                senderNumber = senderNumber,
                                imageUri = uri
                            )
                            isUploading = false
                            res.onSuccess {
                                onSubmitted()
                            }.onFailure { ex ->
                                errorMessage = ex.message ?: "Upload failed. Check your internet and try again."
                            }
                        }
                    },
                    enabled = selectedImageUri != null && senderNumber.trim().length >= 7 && !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GigWakeColors.Blue,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(
                            text = "Submit for Instant Check",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MethodButton(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.12f) else GigWakeColors.GroupedBackground,
        border = BorderStroke(1.dp, if (selected) accent else Color.Transparent),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) accent else GigWakeColors.TextSecondary
            )
        }
    }
}

@Composable
private fun PendingApprovalCard(
    deviceCode: String,
    onCheckNow: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = GigWakeColors.CardSurface,
        border = BorderStroke(1.dp, GigWakeColors.HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF9500).copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.HourglassTop,
                    contentDescription = null,
                    tint = Color(0xFFB25000),
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = "Checking your payment",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = GigWakeColors.TextPrimary
            )

            Text(
                text = "Your screenshot is sent. This screen unlocks automatically as soon as your payment is approved. You do not need to message anyone.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GigWakeColors.GroupedBackground
            ) {
                Text(
                    text = "Device Code: $deviceCode",
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = GigWakeColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            TextButton(onClick = onCheckNow) {
                Text("Check status now", color = GigWakeColors.Blue, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PaymentRejectedCard(
    reason: String,
    priceLabel: String,
    onRetryUpload: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = GigWakeColors.CardSurface,
        border = BorderStroke(1.dp, GigWakeColors.Red.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(GigWakeColors.Red.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Rejected",
                    tint = GigWakeColors.RedText,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = "Payment not approved",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = GigWakeColors.RedText
            )

            Text(
                text = reason,
                fontSize = 14.sp,
                color = GigWakeColors.TextPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Send $priceLabel and upload a clear payment receipt to unlock GigWake.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )

            Button(
                onClick = onRetryUpload,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GigWakeColors.Blue,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = "Upload New Screenshot",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
