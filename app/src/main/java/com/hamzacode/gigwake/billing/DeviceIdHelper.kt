package com.hamzacode.gigwake.billing

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import java.security.MessageDigest

object DeviceIdHelper {

    @SuppressLint("HardwareIds")
    fun getDeviceCode(context: Context): String {
        val rawId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "UNKNOWN_DEVICE"

        val digest = MessageDigest.getInstance("SHA-256")
            .digest("GIGWAKE:$rawId".toByteArray(Charsets.UTF_8))

        val hex = digest.take(4).joinToString("") { "%02X".format(it) }
        return "GW-${hex.substring(0, 4)}-${hex.substring(4, 8)}"
    }
}
