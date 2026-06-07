package com.calllog.model

data class MonthlyRevenue(
    val sortKey: String,     // "2025-06" — for ordering
    val label: String,       // "Jun" — shown on chart axis
    val billed: Double,
    val received: Double,
    val repairCount: Int
)
