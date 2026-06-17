package com.calllog.receiver

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import com.calllog.CallLogApp
import com.calllog.data.cache.CustomerPhoneIndex
import com.calllog.data.db.AppDatabase
import com.calllog.service.CallOverlayService
import com.calllog.ui.main.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER) ?: ""
                // Belt-and-suspenders: ensure the index is warm before the service starts.
                // CallLogApp.onCreate() already fires this, but on a fresh process start the
                // coroutine may not have finished yet — kick it again from the IO scope.
                if (!CustomerPhoneIndex.loaded) {
                    CallLogApp.appScope.launch(Dispatchers.IO) {
                        if (!CustomerPhoneIndex.loaded) {
                            CustomerPhoneIndex.loadAll(
                                AppDatabase.getInstance(context).customerDao().getAllCustomersSync()
                            )
                        }
                    }
                }
                showInstantNotification(context, number)
                try {
                    context.startForegroundService(
                        Intent(context, CallOverlayService::class.java).apply {
                            action = CallOverlayService.ACTION_SHOW
                            putExtra(CallOverlayService.EXTRA_PHONE, number)
                        }
                    )
                } catch (_: Exception) { /* foreground service start denied — notification already shown */ }
            }

            TelephonyManager.EXTRA_STATE_IDLE,
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                // Try to let the service clean up and post the persistent notification.
                // On Android 12+ this can fail if the app is in the background, so we
                // fall back to just cancelling the active notification ourselves.
                val started = try {
                    context.startService(
                        Intent(context, CallOverlayService::class.java).apply {
                            action = CallOverlayService.ACTION_HIDE
                        }
                    )
                    true
                } catch (_: Exception) { false }

                if (!started) {
                    context.getSystemService(NotificationManager::class.java)
                        .cancel(CallOverlayService.NOTIFICATION_ID)
                }
            }
        }
    }

    private fun showInstantNotification(context: Context, phone: String) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CallOverlayService.CHANNEL_ID, "Caller History",
                NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(false)
                setBypassDnd(true)
            }
        )
        val pi = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        nm.notify(
            CallOverlayService.NOTIFICATION_ID,
            Notification.Builder(context, CallOverlayService.CHANNEL_ID)
                .setContentTitle("📞 $phone")
                .setContentText("Checking repair history…")
                .setSmallIcon(android.R.drawable.ic_menu_call)
                .setContentIntent(pi)
                .setOngoing(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .build()
        )
    }
}
