package com.jaywasami.livecapsulebridge.service

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

data class PermissionStatus(
    val canPostNotifications: Boolean,
    val hasNotificationListenerAccess: Boolean,
    val canPostPromotedLiveUpdates: Boolean,
) {
    val allReady: Boolean
        get() = canPostNotifications && hasNotificationListenerAccess && canPostPromotedLiveUpdates
}

object PermissionChecker {

    fun check(context: Context): PermissionStatus {
        val manager = context.getSystemService(NotificationManager::class.java)
        val canPost = manager?.areNotificationsEnabled() == true
        val canPromote = runCatching { manager?.canPostPromotedNotifications() == true }.getOrDefault(false)
        val hasListener = isNotificationListenerEnabled(context)

        return PermissionStatus(
            canPostNotifications = canPost,
            hasNotificationListenerAccess = hasListener,
            canPostPromotedLiveUpdates = canPromote,
        )
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners",
        ).orEmpty()
        val expectedComponent = ComponentName(context, LiveCapsuleNotificationListenerService::class.java).flattenToString()
        val shortComponent = ComponentName(context, LiveCapsuleNotificationListenerService::class.java).flattenToShortString()
        return enabledListeners.split(":").any {
            it.equals(expectedComponent, ignoreCase = true) ||
                it.equals(shortComponent, ignoreCase = true)
        }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    fun openPromotedNotificationSettings(context: Context) {
        val promotedIntent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
            data = Uri.parse("package:${context.packageName}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val primaryIntent = Intent("android.settings.MANAGE_APP_PROMOTED_NOTIFICATIONS").apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            data = Uri.parse("package:${context.packageName}")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(primaryIntent) }
            .recoverCatching { openAppNotificationSettings(context) }
            .recoverCatching { context.startActivity(promotedIntent) }
    }
}
