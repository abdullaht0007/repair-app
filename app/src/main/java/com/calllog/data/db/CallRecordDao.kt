package com.calllog.data.db

import androidx.lifecycle.LiveData
import androidx.room.*

@Dao
interface CallRecordDao {
    @Query("SELECT * FROM call_records WHERE customerId = :customerId ORDER BY calledAt DESC")
    fun getCallsForCustomer(customerId: Long): LiveData<List<CallRecord>>

    @Query("SELECT COUNT(*) FROM call_records WHERE customerId = :customerId")
    suspend fun getCallCountSync(customerId: Long): Int

    @Insert
    suspend fun insert(record: CallRecord): Long
}
