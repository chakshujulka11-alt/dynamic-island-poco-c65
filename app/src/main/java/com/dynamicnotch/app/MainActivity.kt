package com.dynamicnotch.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.dynamicnotch.app.data.IslandConfig
import com.dynamicnotch.app.data.IslandEventBus
import com.dynamicnotch.app.data.IslandPrefs
import com.dynamicnotch.app.data.NotificationInfo
import com.dynamicnotch.app.service.IslandOverlayService
import com.dynamicnotch.app.ui.screens.CustomizeScreen
import com.dynamicnotch.app.ui.screens.FeaturesScreen
import com.dynamicnotch.app.ui.screens.HomeScreen
import com.dynamicnotch.app.ui.screens.SetupScreen
import com.dynamicnotch.app.ui.theme.AccentBlue
import com.dynamicnotch.app.ui.theme.BgDark
import com.dynamicnotch.app.ui.theme.DynamicNotchTheme
import com.dynamicnotch.app.ui.theme.SurfaceCard
import com.dynamicnotch.app.ui.theme.TextSecondary
import com.dynamicnotch.app.util.PermissionUtils

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        IslandPrefs.init(this)

        setContent {
            DynamicNotchTheme {
                DynamicNotchRoot()
            }
        }
    }
}

@Composable
private fun DynamicNotchRoot() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val config by IslandPrefs.config.collectAsState()
    val serviceRunning by IslandEventBus.serviceRunning.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var hasOverlay by remember { mutableStateOf(PermissionUtils.hasOverlayPermission(context)) }
    var hasNotifAccess by remember { mutableStateOf(PermissionUtils.hasNotificationListenerPermission(context)) }
    var hasPostNotif by remember { mutableStateOf(PermissionUtils.hasPostNotificationPermission(context)) }
    var ignoringBattery by remember { mutableStateOf(PermissionUtils.isIgnoringBatteryOptimizations(context)) }

    fun refreshPermissions() {
        hasOverlay = PermissionUtils.hasOverlayPermission(context)
        hasNotifAccess = PermissionUtils.hasNotificationListenerPermission(context)
        hasPostNotif = PermissionUtils.hasPostNotificationPermission(context)
        ignoringBattery = PermissionUtils.isIgnoringBatteryOptimizations(context)
    }

    val postNotifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        refreshPermissions()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
                if (IslandPrefs.config.value.enabled && PermissionUtils.hasOverlayPermission(context)) {
                    try {
                        IslandOverlayService.start(context)
                    } catch (_: Exception) {
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = BgDark,
        bottomBar = {
            NavigationBar(containerColor = SurfaceCard) {
                val items = listOf(
                    Triple("Home", Icons.Rounded.Home, 0),
                    Triple("Customize", Icons.Rounded.Tune, 1),
                    Triple("Features", Icons.Rounded.Apps, 2),
                    Triple("Setup", Icons.Rounded.Security, 3)
                )
                items.forEach { (label, icon, idx) ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = AccentBlue,
                            indicatorColor = AccentBlue.copy(alpha = 0.25f),
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .background(BgDark)
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> HomeScreen(
                    config = config,
                    hasOverlay = hasOverlay,
                    hasNotifAccess = hasNotifAccess,
                    serviceRunning = serviceRunning,
                    onToggleEnabled = { enable ->
                        IslandPrefs.update { it.copy(enabled = enable) }
                        if (enable) {
                            if (PermissionUtils.hasOverlayPermission(context)) {
                                IslandOverlayService.start(context)
                            } else {
                                selectedTab = 3
                            }
                        } else {
                            IslandOverlayService.stop(context)
                        }
                    },
                    onTestNotification = {
                        if (!config.enabled || !hasOverlay) {
                            Toast.makeText(
                                context,
                                "Enable Dynamic Island first (grant Overlay in Setup)",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            val icon = try {
                                context.packageManager.getApplicationIcon(context.packageName)
                            } catch (_: Exception) {
                                null
                            }
                            IslandEventBus.triggerTestNotification(
                                NotificationInfo(
                                    key = "test-${System.currentTimeMillis()}",
                                    packageName = context.packageName,
                                    appName = "Dynamic Island",
                                    title = "Poco C65 Preview",
                                    text = "Tap to expand, open, or dismiss!",
                                    appIcon = icon
                                )
                            )
                        }
                    },
                    onApplyPocoPreset = {
                        IslandPrefs.update { IslandConfig.pocoC65Preset(it) }
                        Toast.makeText(context, "Poco C65 teardrop preset applied!", Toast.LENGTH_SHORT).show()
                    },
                    onGoToSetup = { selectedTab = 3 }
                )

                1 -> CustomizeScreen(
                    config = config,
                    onUpdateConfig = { transform -> IslandPrefs.update(transform) }
                )

                2 -> FeaturesScreen(
                    config = config,
                    onUpdateConfig = { transform -> IslandPrefs.update(transform) }
                )

                3 -> SetupScreen(
                    config = config,
                    hasOverlay = hasOverlay,
                    hasNotifAccess = hasNotifAccess,
                    hasPostNotif = hasPostNotif,
                    ignoringBattery = ignoringBattery,
                    onAcceptDisclosure = {
                        IslandPrefs.update { it.copy(disclosureAccepted = true) }
                    },
                    onRequestPostNotif = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }
        }
    }
}
