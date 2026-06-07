package com.calllog.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "repair_records",
    foreignKeys = [ForeignKey(
        entity = Customer::class,
        parentColumns = ["id"],
        childColumns = ["customerId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("customerId")]
)
data class RepairRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    val repairDate: Long,
    val deviceInfo: String = "",
    val notes: String,
    val cost: Double = 0.0,
    val isPaid: Boolean = false,       // legacy, replaced by status
    val status: String = "PENDING",    // PENDING | STARTED | COMPLETED | CANCELLED
    val amountReceived: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis()
)
