package com.jaywasami.livecapsulebridge.service

import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.PersistableBundle
import android.view.KeyEvent
import android.widget.Toast

class CapsuleActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val sourceKey = intent.getStringExtra(EXTRA_SOURCE_KEY).orEmpty()
        when (intent.action) {
            ACTION_COPY_OTP -> {
                val otp = intent.getStringExtra(EXTRA_OTP_CODE).orEmpty()
                if (otp.isNotBlank()) {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    val clip = ClipData.newPlainText("驗證碼", otp).apply {
                        description.extras = PersistableBundle().apply {
                            putBoolean("android.content.extra.IS_SENSITIVE", true)
                        }
                    }
                    clipboard?.setPrimaryClip(clip)
                    Toast.makeText(context, "已複製驗證碼 $otp", Toast.LENGTH_SHORT).show()
                }
                if (sourceKey.isNotBlank()) {
                    LiveCapsuleNotifier.dismiss(context, sourceKey)
                }
            }

            ACTION_SIMULATED_REPLY -> {
                val remoteResults = RemoteInput.getResultsFromIntent(intent)
                val replyText = remoteResults?.getCharSequence(KEY_SIMULATED_REPLY_TEXT)?.toString().orEmpty()
                if (replyText.isNotBlank()) {
                    Toast.makeText(context, "已快速回覆：「$replyText」", Toast.LENGTH_SHORT).show()
                }
                if (sourceKey.isNotBlank()) {
                    LiveCapsuleNotifier.dismiss(context, sourceKey)
                }
            }

            ACTION_DISMISS_CAPSULE -> {
                if (sourceKey.isNotBlank()) {
                    LiveCapsuleNotifier.dismiss(context, sourceKey)
                }
            }

            ACTION_TOGGLE_MEDIA -> {
                if (sourceKey.startsWith("sim:")) {
                    LiveCapsuleNotifier.toggleSimulatedMedia(context, sourceKey)
                } else {
                    val audioManager = context.getSystemService(AudioManager::class.java)
                    audioManager?.dispatchMediaKeyEvent(
                        KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE),
                    )
                    audioManager?.dispatchMediaKeyEvent(
                        KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE),
                    )
                }
            }
        }
    }

    companion object {
        const val ACTION_COPY_OTP = "com.jaywasami.livecapsulebridge.ACTION_COPY_OTP"
        const val ACTION_SIMULATED_REPLY = "com.jaywasami.livecapsulebridge.ACTION_SIMULATED_REPLY"
        const val ACTION_DISMISS_CAPSULE = "com.jaywasami.livecapsulebridge.ACTION_DISMISS_CAPSULE"
        const val ACTION_TOGGLE_MEDIA = "com.jaywasami.livecapsulebridge.ACTION_TOGGLE_MEDIA"
        const val EXTRA_SOURCE_KEY = "extra_source_key"
        const val EXTRA_OTP_CODE = "extra_otp_code"
        const val KEY_SIMULATED_REPLY_TEXT = "key_simulated_reply_text"
    }
}
