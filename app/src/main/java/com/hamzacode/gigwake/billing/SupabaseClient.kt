package com.hamzacode.gigwake.billing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.hamzacode.gigwake.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max

enum class AccessStatus {
    TRIAL,
    PENDING,
    APPROVED,
    REJECTED;

    companion object {
        fun fromRaw(raw: String): AccessStatus = when (raw.lowercase()) {
            "pending" -> PENDING
            "approved" -> APPROVED
            "rejected" -> REJECTED
            else -> TRIAL
        }
    }
}

data class RemoteBillingState(
    val deviceCode: String,
    val status: AccessStatus = AccessStatus.TRIAL,
    val trialAlarmsUsed: Int = 0,
    val trialAlarmsLimit: Int = 2,
    val rejectReason: String = "",
    val priceLabel: String = "Rs. 1,500",
    val easypaisaNumber: String = "0300-0000000",
    val jazzcashNumber: String = "0300-0000000",
    val accountTitle: String = "Hamza",
    val paywallEnabled: Boolean = true
) {
    val trialAlarmsLeft: Int
        get() = (trialAlarmsLimit - trialAlarmsUsed).coerceAtLeast(0)

    val isTrialExhausted: Boolean
        get() = paywallEnabled && status == AccessStatus.TRIAL && trialAlarmsUsed >= trialAlarmsLimit
}

object SupabaseBillingClient {

    private val baseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val anonKey = BuildConfig.SUPABASE_ANON_KEY

    suspend fun fetchOrRegisterDevice(deviceCode: String): Result<RemoteBillingState> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("p_device_code", deviceCode)
                }
                val response = postJson("/rest/v1/rpc/get_or_register_device", payload.toString())
                val obj = JSONObject(response)
                RemoteBillingState(
                    deviceCode = obj.optString("device_code", deviceCode),
                    status = AccessStatus.fromRaw(obj.optString("status", "trial")),
                    trialAlarmsUsed = obj.optInt("trial_alarms_used", 0),
                    trialAlarmsLimit = obj.optInt("trial_alarms_limit", 2),
                    rejectReason = obj.optString("reject_reason", ""),
                    priceLabel = obj.optString("price_label", "Rs. 1,500"),
                    easypaisaNumber = obj.optString("easypaisa_number", ""),
                    jazzcashNumber = obj.optString("jazzcash_number", ""),
                    accountTitle = obj.optString("account_title", ""),
                    paywallEnabled = obj.optBoolean("paywall_enabled", true)
                )
            }
        }

    suspend fun consumeTrialAlarm(deviceCode: String): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("p_device_code", deviceCode)
                }
                val response = postJson("/rest/v1/rpc/consume_trial_alarm", payload.toString())
                JSONObject(response).optInt("trial_alarms_used", 1)
            }
        }

    suspend fun uploadProofAndSubmit(
        context: Context,
        deviceCode: String,
        paymentMethod: String,
        senderNumber: String,
        imageUri: Uri
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
                ?: error("Could not read selected image.")

            val compressedBytes = compressScreenshotToJpeg(rawBytes)
            val objectPath = "$deviceCode/proof_${System.currentTimeMillis()}.jpg"
            uploadStorageObject(objectPath, compressedBytes, "image/jpeg")

            val publicUrl = "$baseUrl/storage/v1/object/public/payment-proofs/$objectPath"
            val payload = JSONObject().apply {
                put("p_device_code", deviceCode)
                put("p_payment_method", paymentMethod)
                put("p_sender_number", senderNumber.trim())
                put("p_proof_url", publicUrl)
            }
            postJson("/rest/v1/rpc/submit_payment_proof", payload.toString())
            Unit
        }
    }

    private fun compressScreenshotToJpeg(rawBytes: ByteArray): ByteArray {
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return rawBytes
        val maxSide = 1280
        val largest = max(decoded.width, decoded.height)
        val scaled = if (largest > maxSide) {
            val ratio = maxSide.toFloat() / largest.toFloat()
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            decoded
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        return out.toByteArray()
    }

    private fun postJson(path: String, jsonBody: String): String {
        val conn = (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("apikey", anonKey)
            setRequestProperty("Authorization", "Bearer $anonKey")
            setRequestProperty("Content-Type", "application/json")
        }
        conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }

        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            error("HTTP $code: $text")
        }
        return text
    }

    private fun uploadStorageObject(objectPath: String, bytes: ByteArray, mimeType: String) {
        val conn = (URL("$baseUrl/storage/v1/object/payment-proofs/$objectPath").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("apikey", anonKey)
            setRequestProperty("Authorization", "Bearer $anonKey")
            setRequestProperty("Content-Type", mimeType)
            setRequestProperty("x-upsert", "true")
        }
        conn.outputStream.use { it.write(bytes) }

        val code = conn.responseCode
        if (code !in 200..299) {
            val err = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            error("Upload failed ($code): $err")
        }
    }
}
