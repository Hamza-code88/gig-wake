package com.hamzacode.gigwake

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hamzacode.gigwake.alarm.AlarmLauncher
import com.hamzacode.gigwake.billing.AccessStatus
import com.hamzacode.gigwake.billing.DeviceIdHelper
import com.hamzacode.gigwake.billing.RemoteBillingState
import com.hamzacode.gigwake.billing.SupabaseBillingClient
import com.hamzacode.gigwake.data.GigWakeSettings
import com.hamzacode.gigwake.data.SettingsRepository
import com.hamzacode.gigwake.permissions.PermissionHelper
import com.hamzacode.gigwake.ui.screens.AppsAndFilterScreen
import com.hamzacode.gigwake.ui.screens.HistoryScreen
import com.hamzacode.gigwake.ui.screens.HomeScreen
import com.hamzacode.gigwake.ui.screens.OnboardingScreens
import com.hamzacode.gigwake.ui.screens.PaywallScreen
import com.hamzacode.gigwake.ui.screens.PermissionsScreen
import com.hamzacode.gigwake.ui.screens.SettingsScreen
import com.hamzacode.gigwake.ui.screens.SimulateNotificationDialog
import com.hamzacode.gigwake.ui.screens.SplashScreen
import com.hamzacode.gigwake.ui.theme.GigWakeColors
import com.hamzacode.gigwake.ui.theme.GigWakeTheme
import com.hamzacode.gigwake.worker.NightlyCheckScheduler
import kotlinx.coroutines.launch

private enum class AppTab(val title: String, val navLabel: String, val icon: ImageVector) {
    TONIGHT("GigWake", "Tonight", Icons.Rounded.Home),
    SETUP("Setup Steps", "Setup", Icons.Rounded.CheckCircle),
    APPS("Apps & Words", "Apps", Icons.Rounded.Apps),
    HISTORY("History", "History", Icons.Rounded.History),
    SETTINGS("Settings", "Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            GigWakeTheme {
                var showSplash by remember { mutableStateOf(true) }
                Crossfade(
                    targetState = showSplash,
                    animationSpec = tween(durationMillis = 300),
                    label = "splashTransition"
                ) { splash ->
                    if (splash) {
                        SplashScreen(onFinished = { showSplash = false })
                    } else {
                        GigWakeAppRoot()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GigWakeAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { SettingsRepository(context.applicationContext) }
    val settings by repository.settingsFlow.collectAsStateWithLifecycle(initialValue = GigWakeSettings())
    val history by repository.historyFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var currentTab by remember { mutableStateOf(AppTab.TONIGHT) }
    var permissions by remember { mutableStateOf(PermissionHelper.getAllStatuses(context)) }
    var showSimulateDialog by remember { mutableStateOf(false) }
    var finishedOnboardingIntro by remember { mutableStateOf(false) }

    val deviceCode = remember { DeviceIdHelper.getDeviceCode(context.applicationContext) }
    var billingState by remember { mutableStateOf(RemoteBillingState(deviceCode = deviceCode)) }

    fun syncBilling() {
        scope.launch {
            SupabaseBillingClient.fetchOrRegisterDevice(deviceCode).onSuccess { fresh ->
                billingState = fresh
                if (fresh.status == AccessStatus.APPROVED && !settings.isLifetimeUnlocked) {
                    repository.setLifetimeUnlocked(true)
                }
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissions = PermissionHelper.getAllStatuses(context)
        syncBilling()
    }

    LaunchedEffect(Unit) {
        syncBilling()
    }

    LaunchedEffect(settings.scheduleStartMinutes) {
        NightlyCheckScheduler.scheduleNext(context, settings.scheduleStartMinutes)
    }

    val isLocked = !settings.isLifetimeUnlocked && billingState.paywallEnabled

    if (isLocked) {
        if (billingState.status == AccessStatus.TRIAL && !finishedOnboardingIntro) {
            OnboardingScreens(
                priceLabel = billingState.priceLabel,
                onContinueToPaywall = { finishedOnboardingIntro = true }
            )
            return
        }

        Scaffold(
            containerColor = GigWakeColors.GroupedBackground,
            topBar = {
                Surface(color = GigWakeColors.GroupedBackground.copy(alpha = 0.94f)) {
                    TopAppBar(
                        title = {
                            Text(
                                text = when (billingState.status) {
                                    AccessStatus.REJECTED -> "Payment Declined"
                                    else -> "Unlock Lifetime"
                                },
                                style = MaterialTheme.typography.headlineMedium
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            titleContentColor = GigWakeColors.TextPrimary
                        )
                    )
                }
            }
        ) { paywallPadding ->
            PaywallScreen(
                billingState = billingState,
                canDismiss = false,
                onStateUpdated = { updated -> billingState = updated },
                onApproved = {
                    scope.launch { repository.setLifetimeUnlocked(true) }
                    currentTab = AppTab.TONIGHT
                    android.widget.Toast.makeText(
                        context,
                        "Lifetime access unlocked!",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                },
                onDismiss = {},
                modifier = Modifier.padding(paywallPadding)
            )
        }
        return
    }

    if (showSimulateDialog) {
        SimulateNotificationDialog(
            settings = settings,
            onDismiss = { showSimulateDialog = false }
        )
    }

    Scaffold(
        containerColor = GigWakeColors.GroupedBackground,
        topBar = {
            Surface(
                color = GigWakeColors.GroupedBackground.copy(alpha = 0.94f),
                shadowElevation = 0.dp
            ) {
                TopAppBar(
                    title = {
                        Text(
                            text = currentTab.title,
                            style = MaterialTheme.typography.headlineMedium
                        )
                    },
                    actions = {
                        if (currentTab == AppTab.TONIGHT) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (settings.isArmed) {
                                    GigWakeColors.Green.copy(alpha = 0.16f)
                                } else {
                                    GigWakeColors.TextMuted.copy(alpha = 0.15f)
                                },
                                onClick = {
                                    scope.launch { repository.setArmed(!settings.isArmed) }
                                },
                                modifier = Modifier.padding(end = 12.dp)
                            ) {
                                Text(
                                    text = if (settings.isArmed) "On" else "Paused",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (settings.isArmed) GigWakeColors.GreenText else GigWakeColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = GigWakeColors.TextPrimary
                    )
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = GigWakeColors.CardSurface.copy(alpha = 0.96f),
                tonalElevation = 0.dp
            ) {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(imageVector = tab.icon, contentDescription = tab.navLabel)
                        },
                        label = {
                            Text(text = tab.navLabel, fontSize = 11.sp)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = GigWakeColors.Blue,
                            selectedTextColor = GigWakeColors.Blue,
                            indicatorColor = GigWakeColors.Blue.copy(alpha = 0.10f),
                            unselectedIconColor = GigWakeColors.TextMuted,
                            unselectedTextColor = GigWakeColors.TextMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        when (currentTab) {
            AppTab.TONIGHT -> HomeScreen(
                settings = settings,
                permissions = permissions,
                billingState = billingState,
                onOpenPermissions = { currentTab = AppTab.SETUP },
                onOpenApps = { currentTab = AppTab.APPS },
                onTestAlarmClick = {
                    AlarmLauncher.triggerTestAlarm(context, settings.watchedPackages)
                },
                onSimulateClick = { showSimulateDialog = true },
                modifier = Modifier.padding(innerPadding)
            )
            AppTab.SETUP -> PermissionsScreen(
                permissions = permissions,
                onRefreshPermissions = { permissions = PermissionHelper.getAllStatuses(context) },
                modifier = Modifier.padding(innerPadding)
            )
            AppTab.APPS -> AppsAndFilterScreen(
                settings = settings,
                onTogglePackage = { pkg ->
                    scope.launch { repository.toggleWatchedPackage(pkg) }
                },
                onUpdateAlarmKeywords = { list ->
                    scope.launch { repository.setAlarmKeywords(list) }
                },
                onUpdateIgnoreKeywords = { list ->
                    scope.launch { repository.setIgnoreKeywords(list) }
                },
                modifier = Modifier.padding(innerPadding)
            )
            AppTab.HISTORY -> HistoryScreen(
                entries = history,
                onClearHistory = {
                    scope.launch { repository.clearHistory() }
                },
                modifier = Modifier.padding(innerPadding)
            )
            AppTab.SETTINGS -> SettingsScreen(
                settings = settings,
                onAlwaysArmedChange = { always ->
                    scope.launch { repository.setAlwaysArmed(always) }
                },
                onScheduleChange = { start, end ->
                    scope.launch {
                        repository.setSchedule(start, end)
                        NightlyCheckScheduler.scheduleNext(context, start)
                    }
                },
                onAlarmSoundChange = { uri ->
                    scope.launch { repository.setAlarmSoundUri(uri) }
                },
                onTtsChange = { enabled ->
                    scope.launch { repository.setTtsEnabled(enabled) }
                },
                onReadTextChange = { enabled ->
                    scope.launch { repository.setReadNotificationText(enabled) }
                },
                onFlashlightChange = { enabled ->
                    scope.launch { repository.setFlashlightEnabled(enabled) }
                },
                onHoldSecondsChange = { seconds ->
                    scope.launch { repository.setHoldToStopSeconds(seconds) }
                },
                onEditKeywordsClick = { currentTab = AppTab.APPS },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
