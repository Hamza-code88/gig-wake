package com.hamzacode.gigwake.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import com.hamzacode.gigwake.R
import com.hamzacode.gigwake.billing.DeviceIdHelper
import com.hamzacode.gigwake.billing.SupabaseBillingClient
import com.hamzacode.gigwake.data.GigWakeSettings
import com.hamzacode.gigwake.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

class AlarmForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var repository: SettingsRepository

    private var wakeLock: PowerManager.WakeLock? = null
    private var mediaPlayer: MediaPlayer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false
    private var vibrator: Vibrator? = null

    private var rampJob: Job? = null
    private var ttsJob: Job? = null
    private var flashJob: Job? = null
    private var torchCameraId: String? = null

    private var hasSavedVolume = false
    private var savedAlarmVolume = 0

    private var currentHistoryId = ""
    private var currentSourcePackage = ""
    private var currentAppName = "Work App"

    override fun onCreate() {
        super.onCreate()
        repository = SettingsRepository(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALARM -> {
                val openSource = intent.getBooleanExtra(EXTRA_OPEN_SOURCE_APP, true)
                stopEverythingAndExit(openSourceApp = openSource)
                return START_NOT_STICKY
            }
            ACTION_START_ALARM, null -> {
                val historyId = intent?.getStringExtra(EXTRA_HISTORY_ID).orEmpty()
                val sourcePackage = intent?.getStringExtra(EXTRA_SOURCE_PACKAGE).orEmpty()
                val appName = intent?.getStringExtra(EXTRA_APP_NAME).orEmpty().ifBlank { "Work App" }
                val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty()
                val text = intent?.getStringExtra(EXTRA_TEXT).orEmpty()
                val isTest = intent?.getBooleanExtra(EXTRA_IS_TEST, false) ?: false

                startAlarmSequence(
                    historyId = historyId,
                    sourcePackage = sourcePackage,
                    appName = appName,
                    title = title,
                    text = text,
                    isTest = isTest
                )
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        releaseHardwareResources()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startAlarmSequence(
        historyId: String,
        sourcePackage: String,
        appName: String,
        title: String,
        text: String,
        isTest: Boolean
    ) {
        currentHistoryId = historyId
        currentSourcePackage = sourcePackage
        currentAppName = appName

        acquireWakeLock()

        val fullScreenIntent = Intent(this, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            ALARM_NOTIFICATION_ID,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        ensureAlarmChannel()
        val notification = NotificationCompat.Builder(this, ALARM_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Client message on $appName")
            .setContentText(title.ifBlank { "Tap to open alarm" })
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                ALARM_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(ALARM_NOTIFICATION_ID, notification)
        }

        serviceScope.launch {
            val settings = repository.getCurrentSettings()
            if (!settings.isLifetimeUnlocked) {
                repository.incrementLocalTrialAlarmsUsed()
                launch(Dispatchers.IO) {
                    val code = DeviceIdHelper.getDeviceCode(applicationContext)
                    SupabaseBillingClient.consumeTrialAlarm(code)
                }
            }

            AlarmStateHolder.set(
                ActiveAlarmState(
                    historyEntryId = historyId,
                    sourcePackage = sourcePackage,
                    appName = appName,
                    title = title,
                    text = text,
                    readTextAloud = settings.readNotificationText,
                    holdToStopSeconds = settings.holdToStopSeconds,
                    elapsedSeconds = 0,
                    isEscalated = false,
                    isTest = isTest
                )
            )

            runCatching { startActivity(fullScreenIntent) }

            startLoopingAudio(settings)
            startVolumeRampAndEscalation()
            startStrongVibration()
            if (settings.ttsEnabled) {
                startTtsLoop(appName, title, text, settings.readNotificationText)
            }
            if (settings.flashlightEnabled) {
                startFlashlightBlink()
            }
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "GigWake::AlarmWakeLock"
        ).apply {
            acquire(15 * 60 * 1000L)
        }
    }

    private fun startLoopingAudio(settings: GigWakeSettings) {
        stopAudioPlayer()
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        if (!hasSavedVolume) {
            savedAlarmVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
            hasSavedVolume = true
        }
        val startVol = (maxVol * 0.55f).roundToInt().coerceAtLeast(1).coerceAtMost(maxVol)
        runCatching { audioManager.setStreamVolume(AudioManager.STREAM_ALARM, startVol, 0) }

        val candidateUris = buildList<Uri> {
            if (settings.alarmSoundUri.isNotBlank()) {
                runCatching { Uri.parse(settings.alarmSoundUri) }.getOrNull()?.let { add(it) }
            }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let { add(it) }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)?.let { add(it) }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)?.let { add(it) }
        }

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        for (uri in candidateUris) {
            val created = runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    setDataSource(applicationContext, uri)
                    isLooping = true
                    prepare()
                    start()
                }
            }.getOrNull()

            if (created != null) {
                mediaPlayer = created
                break
            }
        }
    }

    private fun startVolumeRampAndEscalation() {
        rampJob?.cancel()
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val startVol = (maxVol * 0.55f).roundToInt().coerceAtLeast(1).coerceAtMost(maxVol)

        rampJob = serviceScope.launch {
            var elapsed = 0
            while (isActive) {
                val escalated = elapsed >= ESCALATION_SECONDS
                if (escalated) {
                    runCatching { audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxVol, 0) }
                } else {
                    val progress = (elapsed.toFloat() / RAMP_SECONDS.toFloat()).coerceIn(0f, 1f)
                    val targetVol = (startVol + (maxVol - startVol) * progress).roundToInt()
                    runCatching { audioManager.setStreamVolume(AudioManager.STREAM_ALARM, targetVol, 0) }
                }
                AlarmStateHolder.updateProgress(elapsedSeconds = elapsed, isEscalated = escalated)
                delay(1_000L)
                elapsed += 1
            }
        }
    }

    private fun startTtsLoop(
        appName: String,
        title: String,
        text: String,
        readNotificationText: Boolean
    ) {
        ttsJob?.cancel()
        stopTts()

        val spokenText = buildString {
            append("Wake up. New client message on ")
            append(appName)
            append(".")
            if (readNotificationText) {
                val snippet = listOf(title, text)
                    .filter { it.isNotBlank() }
                    .joinToString(". ")
                    .take(160)
                if (snippet.isNotBlank()) {
                    append(" ")
                    append(snippet)
                }
            }
        }

        val ttsAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        textToSpeech = TextToSpeech(applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech?.language = Locale.US
                textToSpeech?.setAudioAttributes(ttsAttrs)
                isTtsReady = true
            }
        }

        ttsJob = serviceScope.launch {
            var attempts = 0
            while (!isTtsReady && attempts < 20 && isActive) {
                delay(250L)
                attempts++
            }
            while (isActive) {
                if (isTtsReady) {
                    runCatching {
                        textToSpeech?.speak(
                            spokenText,
                            TextToSpeech.QUEUE_FLUSH,
                            null,
                            "gigwake_tts_${System.currentTimeMillis()}"
                        )
                    }
                }
                delay(6_000L)
            }
        }
    }

    private fun startStrongVibration() {
        stopVibration()
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator = vib
        if (!vib.hasVibrator()) return

        val pattern = longArrayOf(0L, 800L, 300L, 800L, 300L, 1200L, 500L)
        val effect = VibrationEffect.createWaveform(pattern, 0)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        @Suppress("DEPRECATION")
        runCatching { vib.vibrate(effect, attrs) }
    }

    private fun startFlashlightBlink() {
        flashJob?.cancel()
        val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val flashId = runCatching {
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull() ?: return

        torchCameraId = flashId
        flashJob = serviceScope.launch(Dispatchers.IO) {
            var torchOn = false
            while (isActive) {
                torchOn = !torchOn
                runCatching { cameraManager.setTorchMode(flashId, torchOn) }
                delay(450L)
            }
        }
    }

    private fun stopEverythingAndExit(openSourceApp: Boolean) {
        val ackMillis = System.currentTimeMillis()
        val historyIdToUpdate = currentHistoryId
        val pkgToOpen = currentSourcePackage

        releaseHardwareResources()
        AlarmStateHolder.set(null)

        serviceScope.launch(Dispatchers.IO) {
            if (historyIdToUpdate.isNotBlank()) {
                repository.markHistoryAcknowledged(historyIdToUpdate, ackMillis)
            }
        }

        if (openSourceApp && pkgToOpen.isNotBlank()) {
            val launchIntent = packageManager.getLaunchIntentForPackage(pkgToOpen)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            if (launchIntent != null) {
                runCatching { startActivity(launchIntent) }
            }
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releaseHardwareResources() {
        rampJob?.cancel()
        ttsJob?.cancel()
        flashJob?.cancel()

        stopAudioPlayer()
        stopTts()
        stopVibration()
        turnOffTorch()

        if (hasSavedVolume) {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            runCatching { audioManager.setStreamVolume(AudioManager.STREAM_ALARM, savedAlarmVolume, 0) }
            hasSavedVolume = false
        }

        if (wakeLock?.isHeld == true) {
            runCatching { wakeLock?.release() }
        }
        wakeLock = null
    }

    private fun stopAudioPlayer() {
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        mediaPlayer = null
    }

    private fun stopTts() {
        isTtsReady = false
        textToSpeech?.let { tts ->
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
        textToSpeech = null
    }

    private fun stopVibration() {
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun turnOffTorch() {
        val id = torchCameraId ?: return
        val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        runCatching { cameraManager.setTorchMode(id, false) }
        torchCameraId = null
    }

    private fun ensureAlarmChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(ALARM_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    ALARM_CHANNEL_ID,
                    "Client Wake-Up Alarms",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Full-screen alarm alerts for incoming client messages."
                    setSound(null, null)
                    enableVibration(false)
                    setBypassDnd(true)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        const val ACTION_START_ALARM = "com.hamzacode.gigwake.action.START_ALARM"
        const val ACTION_STOP_ALARM = "com.hamzacode.gigwake.action.STOP_ALARM"

        const val EXTRA_HISTORY_ID = "extra_history_id"
        const val EXTRA_SOURCE_PACKAGE = "extra_source_package"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TEXT = "extra_text"
        const val EXTRA_IS_TEST = "extra_is_test"
        const val EXTRA_OPEN_SOURCE_APP = "extra_open_source_app"

        private const val ALARM_CHANNEL_ID = "gigwake_alarm_channel"
        private const val ALARM_NOTIFICATION_ID = 9001
        private const val RAMP_SECONDS = 20
        private const val ESCALATION_SECONDS = 120
    }
}
