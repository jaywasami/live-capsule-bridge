package com.jaywasami.livecapsulebridge

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.jaywasami.livecapsulebridge.data.BridgePreferences
import com.jaywasami.livecapsulebridge.service.LiveCapsuleNotifier

class LiveCapsuleBridgeApp : Application() {

    lateinit var preferences: BridgePreferences
        private set

    private val lockStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    LiveCapsuleNotifier.refreshAllForLockState(context, forceLocked = true)
                }
                Intent.ACTION_USER_PRESENT -> {
                    LiveCapsuleNotifier.refreshAllForLockState(context, forceLocked = false)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        preferences = BridgePreferences(this)
        LiveCapsuleNotifier.ensureChannels(this)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(lockStateReceiver, filter, RECEIVER_NOT_EXPORTED)
    }

    companion object {
        lateinit var instance: LiveCapsuleBridgeApp
            private set
    }
}
