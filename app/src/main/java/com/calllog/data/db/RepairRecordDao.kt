package com.calllog.data.db

import androidx.lifecycle.LiveData
import androidx.room.*

@Dao
interface RepairRecordDao {
    @Query("SELECT * FROM repair_records WHERE customerId = :customerId ORDER BY repairDate DESC")
    fun getRecordsForCustomer(customerId: Long): LiveData<List<RepairRecord>>

    @Query("SELECT * FROM repair_records WHERE customerId = :customerId ORDER BY repairDate DESC")
    suspend fun getRecordsForCustomerSync(customerId: Long): List<RepairRecord>

    @Query("SELECT * FROM repair_records WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): RepairRecord?

    @Query("SELECT COUNT(*) FROM repair_records WHERE repairDate >= :startOfMonth")
    fun countThisMonth(startOfMonth: Long): LiveData<Int>

    @Query("SELECT COALESCE(SUM(cost - amountReceived), 0) FROM repair_records WHERE customerId = :customerId AND status NOT IN ('CANCELLED','COMPLETED')")
    fun getPendingAmount(customerId: Long): LiveData<Double>

    @Query("SELECT COALESCE(SUM(cost - amountReceived), 0) FROM repair_records WHERE status NOT IN ('CANCELLED','COMPLETED')")
    fun getTotalPendingAmount(): LiveData<Double>

    @Query("SELECT COALESCE(SUM(cost), 0) FROM repair_records WHERE status != 'CANCELLED'")
    fun getTotalBilled(): LiveData<Double>

    @Query("SELECT COALESCE(SUM(amountReceived), 0) FROM repair_records")
    fun getTotalReceived(): LiveData<Double>

    @Query("SELECT COUNT(*) FROM repair_records WHERE status = :status")
    fun countByStatus(status: String): LiveData<Int>

    @Query("SELECT * FROM repair_records WHERE status != 'CANCELLED' ORDER BY repairDate ASC")
    suspend fun getAllNonCancelledSync(): List<RepairRecord>

    @Insert
    suspend fun insert(record: RepairRecord): Long

    @Update
    suspend fun update(record: RepairRecord)

    @Delete
    suspend fun delete(record: RepairRecord)
}
