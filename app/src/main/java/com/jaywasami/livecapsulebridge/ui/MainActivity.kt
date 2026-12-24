package com.jaywasami.livecapsulebridge.ui

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jaywasami.livecapsulebridge.LiveCapsuleBridgeApp
import com.jaywasami.livecapsulebridge.service.LiveCapsuleNotificationListenerService
import com.jaywasami.livecapsulebridge.service.LiveCapsuleNotifier
import com.jaywasami.livecapsulebridge.service.PermissionChecker
import com.jaywasami.livecapsulebridge.ui.tabs.AppsTab
import com.jaywasami.livecapsulebridge.ui.tabs.HomeTab
import com.jaywasami.livecapsulebridge.ui.tabs.RulesTab
import com.jaywasami.livecapsulebridge.ui.tabs.TestCenterTab
import com.jaywasami.livecapsulebridge.ui.theme.LiveCapsuleBridgeTheme
import com.jaywasami.livecapsulebridge.ui.theme.rememberHapticAction

private enum class BridgeTab(val label: String, val icon: ImageVector) {
    HOME("總覽", Icons.Rounded.Home),
    APPS("App 管理", Icons.Rounded.Apps),
    RULES("自訂規則", Icons.Rounded.AutoAwesome),
    TEST("測試中心", Icons.Rounded.Science),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LiveCapsuleBridgeTheme {
                LiveCapsuleBridgeRoot()
            }
        }
    }
}

@Composable
private fun LiveCapsuleBridgeRoot() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = LiveCapsuleBridgeApp.instance.preferences

    val settings by prefs.settings.collectAsState()
    val listenerConnected by LiveCapsuleNotificationListenerService.isConnected.collectAsState()
    val activeCapsules by LiveCapsuleNotifier.activeCapsules.collectAsState()
    var permissionStatus by remember { mutableStateOf(PermissionChecker.check(context)) }
    var currentTab by remember { mutableStateOf(BridgeTab.HOME) }
    val haptic = rememberHapticAction(settings.hapticFeedbackEnabled)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        permissionStatus = PermissionChecker.check(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionStatus = PermissionChecker.check(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                BridgeTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = {
                            haptic()
                            currentTab = tab
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (currentTab) {
                BridgeTab.HOME -> HomeTab(
                    settings = settings,
                    permissionStatus = permissionStatus,
                    listenerConnected = listenerConnected,
                    activeCapsules = activeCapsules,
                    onToggleService = { enabled ->
                        prefs.update { it.copy(serviceEnabled = enabled) }
                        if (!enabled) LiveCapsuleNotifier.dismissAll(context)
                    },
                    onToggleOtp = { enabled -> prefs.update { it.copy(otpEnabled = enabled) } },
                    onToggleOtpHideLock = { enabled -> prefs.update { it.copy(otpHideOnLockScreen = enabled) } },
                    onToggleProgress = { enabled -> prefs.update { it.copy(progressEnabled = enabled) } },
                    onToggleTextRules = { enabled -> prefs.update { it.copy(textRulesEnabled = enabled) } },
                    onToggleMediaTimer = { enabled -> prefs.update { it.copy(mediaTimerEnabled = enabled) } },
                    onToggleCall = { enabled -> prefs.update { it.copy(callEnabled = enabled) } },
                    onChangeBriefMessageDuration = { seconds ->
                        prefs.update { it.copy(briefMessageDurationSeconds = seconds) }
                    },
                    onToggleHaptic = { enabled -> prefs.update { it.copy(hapticFeedbackEnabled = enabled) } },
                    onRequestPostNotification = {
                        if (permissionStatus.canPostNotifications) {
                            PermissionChecker.openAppNotificationSettings(context)
                        } else {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenListenerSettings = { PermissionChecker.openNotificationListenerSettings(context) },
                    onOpenPromotedSettings = { PermissionChecker.openPromotedNotificationSettings(context) },
                )

                BridgeTab.APPS -> AppsTab(
                    settings = settings,
                    onChangeFilterMode = { mode -> prefs.update { it.copy(filterMode = mode) } },
                    onUpdateAppOverride = { pkg, transform -> prefs.updateAppOverride(pkg, transform) },
                )

                BridgeTab.RULES -> RulesTab(
                    settings = settings,
                    onSaveRule = { rule -> prefs.addOrUpdateRule(rule) },
                    onDeleteRule = { id -> prefs.deleteRule(id) },
                    onToggleRule = { id, enabled -> prefs.toggleRuleEnabled(id, enabled) },
                )

                BridgeTab.TEST -> TestCenterTab(settings = settings)
            }
        }
    }
}
