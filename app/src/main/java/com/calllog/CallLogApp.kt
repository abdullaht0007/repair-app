package com.calllog

import android.app.Application
import com.calllog.data.cache.CustomerPhoneIndex
import com.calllog.data.db.AppDatabase
import kotlinx.coroutines.*

class CallLogApp : Application() {

    companion object {
        // Application-scoped scope — outlives any activity, service, or receiver
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    override fun onCreate() {
        super.onCreate()
        // Warm the phone index as early as possible so the very first incoming call
        // hits the O(1) hash map instead of a full table scan.
        appScope.launch {
            if (!CustomerPhoneIndex.loaded) {
                CustomerPhoneIndex.loadAll(
                    AppDatabase.getInstance(this@CallLogApp).customerDao().getAllCustomersSync()
                )
            }
        }
    }
}
