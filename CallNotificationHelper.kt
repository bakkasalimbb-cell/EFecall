package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

data class CallNotificationAction(
    val signalId: String,
    val action: String,
    val callerName: String,
    val callerPhone: String,
    val callType: String,
    val serverName: String
)

object CallSignalBus {
    private val _actions = MutableSharedFlow<CallNotificationAction>(extraBufferCapacity = 8)
    val actions = _actions.asSharedFlow()

    fun emit(action: CallNotificationAction) {
        _actions.tryEmit(action)
    }
}

object CallNotificationHelper {
    const val CHANNEL_ID = "efecall_incoming_calls_v1"
    const val ACTION_ANSWER = "com.example.efecall.ACTION_ANSWER_CALL"
    const val ACTION_DECLINE = "com.example.efecall.ACTION_DECLINE_CALL"
    const val EXTRA_SIGNAL_ID = "extra_signal_id"
    const val EXTRA_CALLER_NAME = "extra_caller_name"
    const val EXTRA_CALLER_PHONE = "extra_caller_phone"
    const val EXTRA_CALL_TYPE = "extra_call_type"
    const val EXTRA_SERVER_NAME = "extra_server_name"
    const val EXTRA_ACTION_TYPE = "extra_action_type"
    private const val NOTIFICATION_ID_BASE = 7000

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                val audioAttributes = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .build()
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "EFecall Incoming Calls",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "High-priority heads-up alerts for incoming EFecall voice & video calls"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0L, 450L, 250L, 450L)
                    setSound(ringtoneUri, audioAttributes)
                    lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun showIncomingCallNotification(
        context: Context,
        signalId: String,
        callerName: String,
        callerPhone: String,
        callType: String,
        serverName: String
    ) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val notifId = NOTIFICATION_ID_BASE + (signalId.hashCode() and 0x0FFF)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_SIGNAL_ID, signalId)
            putExtra(EXTRA_CALLER_NAME, callerName)
            putExtra(EXTRA_CALLER_PHONE, callerPhone)
            putExtra(EXTRA_CALL_TYPE, callType)
            putExtra(EXTRA_SERVER_NAME, serverName)
            putExtra(EXTRA_ACTION_TYPE, "OPEN")
        }
        val openPending = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val answerIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            action = ACTION_ANSWER
            putExtra(EXTRA_SIGNAL_ID, signalId)
            putExtra(EXTRA_CALLER_NAME, callerName)
            putExtra(EXTRA_CALLER_PHONE, callerPhone)
            putExtra(EXTRA_CALL_TYPE, callType)
            putExtra(EXTRA_SERVER_NAME, serverName)
            putExtra(EXTRA_ACTION_TYPE, ACTION_ANSWER)
        }
        val answerPending = PendingIntent.getActivity(
            context,
            notifId + 1,
            answerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(context, CallNotificationActionReceiver::class.java).apply {
            action = ACTION_DECLINE
            putExtra(EXTRA_SIGNAL_ID, signalId)
            putExtra(EXTRA_CALLER_NAME, callerName)
            putExtra(EXTRA_CALLER_PHONE, callerPhone)
            putExtra(EXTRA_CALL_TYPE, callType)
            putExtra(EXTRA_SERVER_NAME, serverName)
        }
        val declinePending = PendingIntent.getBroadcast(
            context,
            notifId + 2,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callLabel = if (callType == "VIDEO") "Incoming Free Video Call" else "Incoming Free Voice Call"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("$callerName ($callerPhone)")
            .setContentText("$callLabel • $serverName")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOngoing(true)
            .setContentIntent(openPending)
            .setFullScreenIntent(openPending, true)
            .addAction(0, "Answer", answerPending)
            .addAction(0, "Decline", declinePending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (se: SecurityException) {
            Log.w("EFecallNotif", "Notification permission missing", se)
        }
    }

    fun cancelCallNotification(context: Context, signalId: String) {
        val notifId = NOTIFICATION_ID_BASE + (signalId.hashCode() and 0x0FFF)
        NotificationManagerCompat.from(context).cancel(notifId)
    }
}

class CallNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val signalId = intent.getStringExtra(CallNotificationHelper.EXTRA_SIGNAL_ID) ?: return
        val callerName = intent.getStringExtra(CallNotificationHelper.EXTRA_CALLER_NAME).orEmpty()
        val callerPhone = intent.getStringExtra(CallNotificationHelper.EXTRA_CALLER_PHONE).orEmpty()
        val callType = intent.getStringExtra(CallNotificationHelper.EXTRA_CALL_TYPE) ?: "VOICE"
        val serverName = intent.getStringExtra(CallNotificationHelper.EXTRA_SERVER_NAME) ?: "Muscat Free VoIP #1"

        CallNotificationHelper.cancelCallNotification(context, signalId)

        if (intent.action == CallNotificationHelper.ACTION_DECLINE) {
            val uid = Firebase.auth.currentUser?.uid
            if (!uid.isNullOrBlank()) {
                val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
                db.collection("call_signals").document(signalId).update(
                    mapOf(
                        "status" to "DECLINED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            CallSignalBus.emit(
                CallNotificationAction(
                    signalId = signalId,
                    action = CallNotificationHelper.ACTION_DECLINE,
                    callerName = callerName,
                    callerPhone = callerPhone,
                    callType = callType,
                    serverName = serverName
                )
            )
        }
    }
}
