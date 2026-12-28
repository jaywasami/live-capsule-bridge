package com.jaywasami.livecapsulebridge.service

import android.app.Notification
import android.content.pm.PackageManager
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.jaywasami.livecapsulebridge.LiveCapsuleBridgeApp
import com.jaywasami.livecapsulebridge.engine.NotificationClassifier
import com.jaywasami.livecapsulebridge.model.IncomingNotificationSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LiveCapsuleNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == packageName) return

        val prefs = LiveCapsuleBridgeApp.instance.preferences
        val channelId = sbn.notification.channelId.orEmpty()
        if (channelId.isNotBlank()) {
            prefs.recordObservedChannel(sbn.packageName, channelId)
        }

        val snapshot = toSnapshot(sbn)
        val payload = NotificationClassifier.classify(snapshot, prefs.current)
        if (payload == null) {
            // 若原通知從「下載中」更新成「下載完成（已無進度條）」，立刻清除原本殘留的進度膠囊
            LiveCapsuleNotifier.dismiss(this, sbn.key)
            return
        }

        val replyAction = sbn.notification.actions
            ?.firstOrNull { action -> action.remoteInputs?.isNotEmpty() == true }

        LiveCapsuleNotifier.showOrUpdate(
            context = this,
            payload = payload,
            contentIntent = sbn.notification.contentIntent,
            replyAction = replyAction,
        )

        if (payload.shouldAutoCancelOriginal && sbn.isClearable) {
            runCatching { cancelNotification(sbn.key) }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName == packageName) return
        // 非驗證碼膠囊跟隨原通知消失；驗證碼保留至使用者點複製或自動過期
        LiveCapsuleNotifier.dismiss(this, sbn.key)
    }

    private fun toSnapshot(sbn: StatusBarNotification): IncomingNotificationSnapshot {
        val notification = sbn.notification
        val extras = notification.extras

        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val progress = extras?.getInt(Notification.EXTRA_PROGRESS, -1) ?: -1
        val progressMax = extras?.getInt(Notification.EXTRA_PROGRESS_MAX, 0) ?: 0
        val progressIndeterminate = extras?.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false) ?: false
        val usesChronometer = extras?.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false) ?: false
        val isCountDown = extras?.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false) ?: false

        val mediaToken = extras?.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
        val isMediaStyle = mediaToken != null
        val isMediaPlaying = if (mediaToken != null) {
            runCatching {
                val controller = MediaController(this, mediaToken)
                controller.playbackState?.state == PlaybackState.STATE_PLAYING
            }.getOrDefault(true)
        } else {
            false
        }

        val isCallStyle = extras?.getString(Notification.EXTRA_TEMPLATE) == "android.app.Notification\$CallStyle"

        val appLabel = runCatching {
            val appInfo = packageManager.getApplicationInfo(sbn.packageName, PackageManager.ApplicationInfoFlags.of(0))
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault(sbn.packageName)

        val isPromotedOngoing = (notification.flags and Notification.FLAG_PROMOTED_ONGOING) != 0 ||
            extras?.getBoolean("android.requestPromotedOngoing", false) == true

        val batteryPercent = runCatching {
            val bm = getSystemService(android.os.BatteryManager::class.java)
            bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }
        }.getOrNull()

        return IncomingNotificationSnapshot(
            sourceKey = sbn.key,
            packageName = sbn.packageName,
            appLabel = appLabel,
            title = title,
            text = text,
            bigText = bigText,
            channelId = notification.channelId.orEmpty(),
            progress = progress,
            progressMax = progressMax,
            progressIndeterminate = progressIndeterminate,
            isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0,
            isPromotedOngoing = isPromotedOngoing,
            isMediaStyle = isMediaStyle,
            isMediaPlaying = isMediaPlaying,
            isCallStyle = isCallStyle,
            usesChronometer = usesChronometer,
            isChronometerCountDown = isCountDown,
            whenTimestampMs = notification.`when`,
            category = notification.category,
            batteryPercent = batteryPercent,
        )
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
