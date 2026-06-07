package com.calllog.data.db

import androidx.lifecycle.LiveData
import androidx.room.*

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY createdAt DESC")
    fun getAllCustomers(): LiveData<List<Customer>>

    @Query("SELECT * FROM customers WHERE id = :id")
    fun findByIdLive(id: Long): LiveData<Customer?>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): Customer?

    @Query("""
        SELECT DISTINCT c.* FROM customers c
        LEFT JOIN repair_records r ON c.id = r.customerId
        WHERE c.name LIKE '%' || :q || '%'
           OR replace(replace(replace(c.phoneNumber,' ',''),'-',''),'+','') LIKE '%' || :q || '%'
           OR c.notes LIKE '%' || :q || '%'
           OR r.notes LIKE '%' || :q || '%'
           OR r.deviceInfo LIKE '%' || :q || '%'
        ORDER BY c.createdAt DESC
    """)
    fun searchCustomers(q: String): LiveData<List<Customer>>

    // Legacy slow path (kept as ultimate fallback only)
    @Query("SELECT * FROM customers WHERE replace(replace(replace(replace(phoneNumber,' ',''),'-',''),'+',''),'(','') LIKE '%' || :last9 LIMIT 1")
    suspend fun findByPhoneLast9(last9: String): Customer?

    // Fast indexed integer lookup — used when phoneLong is populated
    @Query("SELECT * FROM customers WHERE phoneLong = :key LIMIT 1")
    suspend fun findByPhoneLong(key: Long): Customer?

    @Query("SELECT COUNT(*) FROM customers")
    fun getCount(): LiveData<Int>

    @Query("SELECT * FROM customers ORDER BY createdAt DESC")
    suspend fun getAllCustomersSync(): List<Customer>

    @Insert
    suspend fun insert(customer: Customer): Long

    @Update
    suspend fun update(customer: Customer)

    @Delete
    suspend fun delete(customer: Customer)
}
