package com.jaywasami.livecapsulebridge.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.Icon
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.jaywasami.livecapsulebridge.R
import com.jaywasami.livecapsulebridge.model.CapsuleKind
import com.jaywasami.livecapsulebridge.model.CapsulePayload
import com.jaywasami.livecapsulebridge.ui.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

object LiveCapsuleNotifier {

    const val CHANNEL_LIVE = "live_capsule_v1"
    const val CHANNEL_OTP = "otp_capsule_v1"
    const val CHANNEL_MEDIA_TIMER = "media_timer_v1"

    private const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"
    private const val NOTIFICATION_ID_BASE = 4000

    private data class ActiveEntry(
        val notificationId: Int,
        val payload: CapsulePayload,
        val contentIntent: PendingIntent?,
        val expireRunnable: Runnable?,
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val activeEntries = ConcurrentHashMap<String, ActiveEntry>()

    private val _activeCapsules = MutableStateFlow<List<CapsulePayload>>(emptyList())
    val activeCapsules: StateFlow<List<CapsulePayload>> = _activeCapsules.asStateFlow()

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val liveChannel = NotificationChannel(
            CHANNEL_LIVE,
            context.getString(R.string.channel_live_capsule),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_live_capsule_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
        }

        val otpChannel = NotificationChannel(
            CHANNEL_OTP,
            context.getString(R.string.channel_otp_capsule),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_otp_capsule_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
        }

        val mediaTimerChannel = NotificationChannel(
            CHANNEL_MEDIA_TIMER,
            context.getString(R.string.channel_media_timer),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_media_timer_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
        }

        manager.createNotificationChannels(listOf(liveChannel, otpChannel, mediaTimerChannel))
    }

    fun showOrUpdate(
        context: Context,
        payload: CapsulePayload,
        contentIntent: PendingIntent? = null,
        forceLocked: Boolean? = null,
    ) {
        ensureChannels(context)
        val notificationId = notificationIdFor(payload.sourceKey)

        // 取消舊的自動過期計時器
        activeEntries[payload.sourceKey]?.expireRunnable?.let { mainHandler.removeCallbacks(it) }

        val expireRunnable = payload.autoExpireMs?.let { delayMs ->
            Runnable { dismiss(context, payload.sourceKey) }.also { runnable ->
                mainHandler.postDelayed(runnable, delayMs)
            }
        }

        val resolvedContentIntent = contentIntent ?: buildFallbackLaunchIntent(context, payload.packageName)
        activeEntries[payload.sourceKey] = ActiveEntry(
            notificationId = notificationId,
            payload = payload,
            contentIntent = resolvedContentIntent,
            expireRunnable = expireRunnable,
        )
        publishActiveState()

        val isLocked = forceLocked ?: isDeviceLocked(context)
        val notification = buildNotification(
            context = context,
            notificationId = notificationId,
            payload = payload,
            contentIntent = resolvedContentIntent,
            masked = payload.hideOnLockScreen && isLocked,
        )

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(notificationId, notification)
    }

    fun dismiss(context: Context, sourceKey: String) {
        val removed = activeEntries.remove(sourceKey) ?: return
        removed.expireRunnable?.let { mainHandler.removeCallbacks(it) }
        context.getSystemService(NotificationManager::class.java)?.cancel(removed.notificationId)
        publishActiveState()
    }

    fun dismissAll(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        activeEntries.values.forEach { entry ->
            entry.expireRunnable?.let { mainHandler.removeCallbacks(it) }
            manager?.cancel(entry.notificationId)
        }
        activeEntries.clear()
        publishActiveState()
    }

    fun refreshAllForLockState(context: Context, forceLocked: Boolean) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        activeEntries.values.forEach { entry ->
            if (entry.payload.hideOnLockScreen) {
                val updated = buildNotification(
                    context = context,
                    notificationId = entry.notificationId,
                    payload = entry.payload,
                    contentIntent = entry.contentIntent,
                    masked = forceLocked,
                )
                manager.notify(entry.notificationId, updated)
            }
        }
    }

    fun toggleSimulatedMedia(context: Context, sourceKey: String): Boolean {
        val entry = activeEntries[sourceKey] ?: return false
        if (entry.payload.kind != CapsuleKind.MEDIA) return false
        val nextPlaying = !(entry.payload.isPlayingMedia ?: true)
        val updated = entry.payload.copy(
            isPlayingMedia = nextPlaying,
            shortCriticalText = if (nextPlaying) "播放中" else "已暫停",
            subtitle = if (nextPlaying) "正在播放模擬音軌" else "已暫停播放",
        )
        showOrUpdate(context, updated, entry.contentIntent)
        return true
    }

    private fun buildNotification(
        context: Context,
        notificationId: Int,
        payload: CapsulePayload,
        contentIntent: PendingIntent?,
        masked: Boolean,
    ): Notification {
        val channelId = when (payload.kind) {
            CapsuleKind.OTP -> CHANNEL_OTP
            CapsuleKind.MEDIA, CapsuleKind.TIMER -> CHANNEL_MEDIA_TIMER
            else -> CHANNEL_LIVE
        }

        val displayTitle = when {
            masked && payload.kind == CapsuleKind.OTP -> "已收到驗證碼"
            masked -> payload.title
            else -> payload.title
        }

        val displaySubtitle = when {
            masked && payload.kind == CapsuleKind.OTP -> "解鎖後檢視並一鍵複製"
            masked && payload.kind == CapsuleKind.MESSAGE -> "收到新訊息，解鎖後檢視"
            masked -> "解鎖後檢視詳細內容"
            else -> payload.subtitle
        }

        val displayShortText = when {
            masked && payload.kind == CapsuleKind.OTP -> "驗證碼"
            masked && payload.kind == CapsuleKind.MESSAGE -> "新訊息"
            masked -> "已隱藏"
            else -> payload.shortCriticalText
        }

        val extras = Bundle().apply {
            putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true)
        }

        val builder = Notification.Builder(context, channelId)
            .setSmallIcon(iconFor(payload.kind))
            .setLargeIcon(resolveLargeIcon(context, payload))
            .setContentTitle(displayTitle)
            .setContentText(displaySubtitle)
            .setShortCriticalText(displayShortText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setColor(accentColorFor(payload.kind))
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addExtras(extras)

        if (contentIntent != null) {
            builder.setContentIntent(contentIntent)
        }

        // 進度條樣式（使用 Android 16 原生 ProgressStyle，支援三星 Now Bar）
        val progress = payload.progress
        if (progress != null && !masked) {
            val clamped = progress.coerceIn(0, 100)
            val progressStyle = Notification.ProgressStyle()
                .setProgress(clamped)
                .addProgressSegment(
                    Notification.ProgressStyle.Segment(100)
                        .setColor(accentColorFor(payload.kind)),
                )
            builder.setStyle(progressStyle)
        }

        // 計時器與通話計時支援
        if ((payload.kind == CapsuleKind.TIMER || payload.kind == CapsuleKind.CALL) &&
            payload.chronometerTargetMs != null &&
            !masked
        ) {
            builder.setWhen(payload.chronometerTargetMs)
            builder.setShowWhen(true)
            builder.setUsesChronometer(true)
            builder.setChronometerCountDown(payload.isCountdown)
        }

        // 互動按鈕
        if (payload.kind == CapsuleKind.OTP && !masked && !payload.otpCode.isNullOrBlank()) {
            val copyIntent = Intent(context, CapsuleActionReceiver::class.java).apply {
                action = CapsuleActionReceiver.ACTION_COPY_OTP
                putExtra(CapsuleActionReceiver.EXTRA_SOURCE_KEY, payload.sourceKey)
                putExtra(CapsuleActionReceiver.EXTRA_OTP_CODE, payload.otpCode)
            }
            val copyPending = PendingIntent.getBroadcast(
                context,
                notificationId * 10 + 1,
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                Notification.Action.Builder(null, "一鍵複製 ${payload.otpCode}", copyPending).build(),
            )
        }

        if (payload.kind == CapsuleKind.MEDIA && !masked) {
            val toggleIntent = Intent(context, CapsuleActionReceiver::class.java).apply {
                action = CapsuleActionReceiver.ACTION_TOGGLE_MEDIA
                putExtra(CapsuleActionReceiver.EXTRA_SOURCE_KEY, payload.sourceKey)
            }
            val togglePending = PendingIntent.getBroadcast(
                context,
                notificationId * 10 + 2,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val actionLabel = if (payload.isPlayingMedia == true) "暫停" else "繼續播放"
            builder.addAction(
                Notification.Action.Builder(null, actionLabel, togglePending).build(),
            )
        }

        // 任何膠囊都附上「關閉」快捷鍵
        val dismissIntent = Intent(context, CapsuleActionReceiver::class.java).apply {
            action = CapsuleActionReceiver.ACTION_DISMISS_CAPSULE
            putExtra(CapsuleActionReceiver.EXTRA_SOURCE_KEY, payload.sourceKey)
        }
        val dismissPending = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 3,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        builder.addAction(
            Notification.Action.Builder(null, "關閉", dismissPending).build(),
        )

        return builder.build()
    }

    private fun buildFallbackLaunchIntent(context: Context, packageName: String): PendingIntent {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        return PendingIntent.getActivity(
            context,
            notificationIdFor(packageName),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun resolveLargeIcon(context: Context, payload: CapsulePayload): Icon {
        val isRealOtherApp = payload.packageName.isNotBlank() &&
            payload.packageName != context.packageName &&
            !payload.packageName.startsWith("com.example.")

        if (isRealOtherApp) {
            val appDrawable = runCatching {
                context.packageManager.getApplicationIcon(payload.packageName)
            }.getOrNull()
            if (appDrawable != null) {
                val sizePx = 96
                val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                appDrawable.setBounds(0, 0, sizePx, sizePx)
                appDrawable.draw(canvas)
                return Icon.createWithBitmap(bitmap)
            }
        }

        return Icon.createWithBitmap(buildScenarioBadgeBitmap(context, payload.kind))
    }

    private fun buildScenarioBadgeBitmap(context: Context, kind: CapsuleKind): Bitmap {
        val sizePx = 96
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColorFor(kind)
            style = Paint.Style.FILL
        }
        val radius = sizePx / 2f
        canvas.drawCircle(radius, radius, radius, bgPaint)

        val vectorDrawable = context.getDrawable(iconFor(kind))?.mutate()
        if (vectorDrawable != null) {
            vectorDrawable.setTint(Color.WHITE)
            val inset = 22
            vectorDrawable.setBounds(inset, inset, sizePx - inset, sizePx - inset)
            vectorDrawable.draw(canvas)
        }
        return bitmap
    }

    private fun iconFor(kind: CapsuleKind): Int = when (kind) {
        CapsuleKind.OTP -> R.drawable.ic_capsule_otp
        CapsuleKind.PROGRESS -> R.drawable.ic_capsule_progress
        CapsuleKind.DELIVERY -> R.drawable.ic_capsule_delivery
        CapsuleKind.TAXI -> R.drawable.ic_capsule_taxi
        CapsuleKind.PARCEL -> R.drawable.ic_capsule_parcel
        CapsuleKind.TIMER -> R.drawable.ic_capsule_timer
        CapsuleKind.MEDIA -> R.drawable.ic_capsule_media
        CapsuleKind.CALL -> R.drawable.ic_capsule_call
        CapsuleKind.MESSAGE -> R.drawable.ic_capsule_message
        CapsuleKind.CUSTOM_RULE -> R.drawable.ic_capsule_default
    }

    private fun accentColorFor(kind: CapsuleKind): Int = when (kind) {
        CapsuleKind.OTP -> Color.parseColor("#0EA5E9")
        CapsuleKind.PROGRESS -> Color.parseColor("#2563EB")
        CapsuleKind.DELIVERY -> Color.parseColor("#10B981")
        CapsuleKind.TAXI -> Color.parseColor("#F59E0B")
        CapsuleKind.PARCEL -> Color.parseColor("#8B5CF6")
        CapsuleKind.TIMER -> Color.parseColor("#EC4899")
        CapsuleKind.MEDIA -> Color.parseColor("#6366F1")
        CapsuleKind.CALL -> Color.parseColor("#22C55E")
        CapsuleKind.MESSAGE -> Color.parseColor("#06B6D4")
        CapsuleKind.CUSTOM_RULE -> Color.parseColor("#14B8A6")
    }

    private fun isDeviceLocked(context: Context): Boolean {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return keyguard?.isKeyguardLocked == true
    }

    private fun notificationIdFor(sourceKey: String): Int {
        return NOTIFICATION_ID_BASE + (abs(sourceKey.hashCode()) % 5000)
    }

    private fun publishActiveState() {
        _activeCapsules.value = activeEntries.values.map { it.payload }
    }
}
