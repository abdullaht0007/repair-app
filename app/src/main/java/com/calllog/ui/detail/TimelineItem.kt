package com.calllog.ui.detail

import com.calllog.data.db.CallRecord
import com.calllog.data.db.RepairRecord

sealed class TimelineItem {
    data class Call(val record: CallRecord) : TimelineItem()
    data class Repair(val record: RepairRecord) : TimelineItem()

    fun timestamp(): Long = when (this) {
        is Call -> record.calledAt
        is Repair -> record.repairDate
    }
}
