package com.calllog.service

import android.app.*
import android.content.Intent
import android.os.IBinder
import com.calllog.data.repository.CustomerRepository
import com.calllog.ui.main.MainActivity
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

class CallOverlayService : Service() {

    companion object {
        const val ACTION_SHOW = "action_show"
        const val ACTION_HIDE = "action_hide"
        const val EXTRA_PHONE = "extra_phone"
        const val NOTIFICATION_ID = 1001        // active call (ongoing, foreground)
        const val PERSISTENT_NOTIF_ID = 1002    // post-call (non-ongoing, stays until cleared)
        const val CHANNEL_ID = "call_history_channel"
    }

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var callLogged = false

    // Stored so we can build the persistent notification when the call ends
    private var lastPhone = ""
    private var lastCustomerName: String? = null
    private var lastHistoryBody: String? = null
    private var lastCustomerId: Long? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW -> {
                val phone = intent.getStringExtra(EXTRA_PHONE) ?: "Unknown"
                lastPhone = phone
                startForeground(NOTIFICATION_ID, buildInitialNotification(phone))
                lookUpAndNotify(phone)
            }
            ACTION_HIDE -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                if (callLogged && lastCustomerName != null) {
                    postPersistentNotification()
                }
                callLogged = false
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun lookUpAndNotify(phoneNumber: String) {
        scope.launch {
            val repo = CustomerRepository(this@CallOverlayService)
            val customer = withContext(Dispatchers.IO) { repo.findCustomerByPhone(phoneNumber) }
            val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

            val title: String
            val body: String
            val customerId: Long?

            if (customer != null) {
                // Fire both in parallel — they're independent once we have the customer id
                val repairsDeferred = async(Dispatchers.IO) { repo.getRepairsForCustomerSync(customer.id) }
                if (!callLogged) {
                    launch(Dispatchers.IO) { repo.logCall(customer.id) }
                    callLogged = true
                }
                val repairs = repairsDeferred.await()
                title = customer.name
                customerId = customer.id
                body = when {
                    repairs.isEmpty() -> "No repairs on record"
                    repairs.size == 1 -> "Last repair: ${sdf.format(Date(repairs[0].repairDate))}\n${repairs[0].notes}"
                    else -> "${repairs.size} repairs — Last: ${sdf.format(Date(repairs[0].repairDate))}\n${repairs[0].notes}"
                }
            } else {
                title = "New Customer"
                customerId = null
                body = "No previous repairs found"
            }

            lastCustomerName = if (customer != null) title else null
            lastHistoryBody = body
            lastCustomerId = customerId

            getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID, buildCallerNotification(phoneNumber, title, body, customerId))
        }
    }

    private fun postPersistentNotification() {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            lastCustomerId?.let { putExtra("openCustomerId", it) }
        }
        val pi = PendingIntent.getActivity(
            this, 2, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val titleText = if (lastPhone.isNotEmpty() && lastPhone != "Unknown")
            "📞 ${lastPhone} — ${lastCustomerName} called"
        else
            "📞 ${lastCustomerName} called"

        val notif = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle(titleText)
            .setContentText(lastHistoryBody)
            .setStyle(Notification.BigTextStyle().bigText(lastHistoryBody))
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setContentIntent(pi)
            .setAutoCancel(true)   // tap to open + dismiss
            .setOngoing(false)     // user can swipe to clear
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()

        getSystemService(NotificationManager::class.java).notify(PERSISTENT_NOTIF_ID, notif)
    }

    private fun buildInitialNotification(phone: String): Notification {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Incoming: $phone")
            .setContentText("Looking up customer history…")
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setContentIntent(pi)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
    }

    private fun buildCallerNotification(
        phone: String, customerName: String, history: String, customerId: Long?
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            customerId?.let { putExtra("openCustomerId", it) }
                ?: putExtra("addCustomerPhone", phone)
        }
        val pi = PendingIntent.getActivity(this, 1, openIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val title = if (phone.isEmpty() || phone == "Unknown") "📞 $customerName"
                    else "📞 $phone — $customerName"
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(history)
            .setStyle(Notification.BigTextStyle().bigText(history))
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setContentIntent(pi)
            .setAutoCancel(false)
            .setOngoing(true)
            .setFullScreenIntent(pi, true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, "Caller History", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Shows repair history for incoming calls"
            enableLights(true)
            enableVibration(false)
            setBypassDnd(true)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
