package com.calllog.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "customers",
    indices = [Index(value = ["phoneLong"])]   // fast integer lookup for incoming calls
)
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phoneNumber: String,
    val notes: String = "",         // device / issue reminder
    val phoneLong: Long = 0L,       // last 9 digits as Long — the O(1) lookup key
    val createdAt: Long = System.currentTimeMillis()
)
