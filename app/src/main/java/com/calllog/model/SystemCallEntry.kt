package com.calllog.model

import android.provider.CallLog
import com.calllog.data.db.Customer

data class SystemCallEntry(
    val phoneNumber: String,
    val callDate: Long,
    val duration: Long,   // seconds
    val callType: Int,    // CallLog.Calls.INCOMING_TYPE / OUTGOING_TYPE / MISSED_TYPE
    val customer: Customer?
) {
    val isIncoming get() = callType == CallLog.Calls.INCOMING_TYPE
    val isMissed   get() = callType == CallLog.Calls.MISSED_TYPE
    val isOutgoing get() = callType == CallLog.Calls.OUTGOING_TYPE
    val isKnown    get() = customer != null
}
