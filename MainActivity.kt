package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.notifications.CallNotificationAction
import com.example.notifications.CallNotificationHelper
import com.example.notifications.CallSignalBus
import com.example.ui.EfecallApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CallNotificationHelper.ensureChannel(this)
        dispatchNotificationIntent(intent)
        setContent {
            EfecallApp()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchNotificationIntent(intent)
    }

    private fun dispatchNotificationIntent(intent: Intent?) {
        if (intent == null) return
        val signalId = intent.getStringExtra(CallNotificationHelper.EXTRA_SIGNAL_ID) ?: return
        val actionType = intent.getStringExtra(CallNotificationHelper.EXTRA_ACTION_TYPE) ?: return
        if (actionType == CallNotificationHelper.ACTION_ANSWER) {
            CallSignalBus.emit(
                CallNotificationAction(
                    signalId = signalId,
                    action = CallNotificationHelper.ACTION_ANSWER,
                    callerName = intent.getStringExtra(CallNotificationHelper.EXTRA_CALLER_NAME).orEmpty(),
                    callerPhone = intent.getStringExtra(CallNotificationHelper.EXTRA_CALLER_PHONE).orEmpty(),
                    callType = intent.getStringExtra(CallNotificationHelper.EXTRA_CALL_TYPE) ?: "VOICE",
                    serverName = intent.getStringExtra(CallNotificationHelper.EXTRA_SERVER_NAME) ?: "Muscat Free VoIP #1"
                )
            )
        }
    }
}
