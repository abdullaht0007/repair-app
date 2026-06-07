package com.calllog.data.repository

import android.content.Context
import android.provider.CallLog
import androidx.lifecycle.LiveData
import com.calllog.data.cache.CustomerPhoneIndex
import com.calllog.data.db.*
import com.calllog.model.MonthlyRevenue
import com.calllog.model.SystemCallEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class CustomerRepository(context: Context) {
    private val db         = AppDatabase.getInstance(context)
    private val customerDao = db.customerDao()
    private val repairDao   = db.repairRecordDao()
    private val callDao     = db.callRecordDao()

    // ── LiveData queries (unchanged) ─────────────────────────────────────────

    fun getAllCustomers(): LiveData<List<Customer>>             = customerDao.getAllCustomers()
    fun searchCustomers(query: String): LiveData<List<Customer>> = customerDao.searchCustomers(query)
    fun getCustomerById(id: Long): LiveData<Customer?>         = customerDao.findByIdLive(id)
    fun getRepairsForCustomer(id: Long): LiveData<List<RepairRecord>> = repairDao.getRecordsForCustomer(id)
    fun getCallsForCustomer(id: Long): LiveData<List<CallRecord>>    = callDao.getCallsForCustomer(id)
    fun getCustomerCount(): LiveData<Int>                      = customerDao.getCount()
    fun getRepairsThisMonth(): LiveData<Int>                   = repairDao.countThisMonth(startOfMonth())
    fun getPendingAmount(customerId: Long): LiveData<Double>   = repairDao.getPendingAmount(customerId)
    fun getTotalPendingAmount(): LiveData<Double>               = repairDao.getTotalPendingAmount()
    fun getTotalBilled(): LiveData<Double>                     = repairDao.getTotalBilled()
    fun getTotalReceived(): LiveData<Double>                    = repairDao.getTotalReceived()
    fun countRepairsByStatus(status: String): LiveData<Int>    = repairDao.countByStatus(status)

    // ── Phone lookup — three-tier lookup ─────────────────────────────────────
    //
    //  Tier 1 (O(1))   : in-memory ConcurrentHashMap keyed by phoneLong
    //  Tier 2 (O(log n)): DB indexed integer query — phoneLong = ?
    //  Tier 3 (O(n))   : legacy LIKE scan — only if phoneLong is 0 (old rows not yet migrated)

    suspend fun findCustomerByPhone(phone: String): Customer? {
        val key = CustomerPhoneIndex.phoneToKey(phone)

        // Tier 1: warm in-memory index
        if (CustomerPhoneIndex.loaded) {
            return if (key > 0L) CustomerPhoneIndex.find(phone) else null
        }

        // Cold start: load all customers into the index once, then return from it
        val allCustomers = customerDao.getAllCustomersSync()
        CustomerPhoneIndex.loadAll(allCustomers)
        if (key > 0L) return CustomerPhoneIndex.find(phone)

        // Tier 3 fallback for rows with phoneLong = 0 (should never happen after M6_7)
        val digits = phone.replace(Regex("[^0-9]"), "")
        val last9  = if (digits.length >= 9) digits.takeLast(9) else digits
        return if (last9.isNotEmpty()) customerDao.findByPhoneLast9(last9) else null
    }

    // ── Sync reads ────────────────────────────────────────────────────────────

    suspend fun getRepairsForCustomerSync(id: Long): List<RepairRecord> = repairDao.getRecordsForCustomerSync(id)
    suspend fun findRepairById(id: Long): RepairRecord?                 = repairDao.findById(id)
    suspend fun findCustomerById(id: Long): Customer?                   = customerDao.findById(id)

    // ── Mutations — keep the index in sync ───────────────────────────────────

    suspend fun addCustomer(name: String, phone: String, notes: String = ""): Long {
        val key = CustomerPhoneIndex.phoneToKey(phone).coerceAtLeast(0L)
        val c   = Customer(name = name.trim(), phoneNumber = phone.trim(), notes = notes.trim(), phoneLong = key)
        val id  = customerDao.insert(c)
        CustomerPhoneIndex.put(c.copy(id = id))
        return id
    }

    suspend fun updateCustomer(customer: Customer) {
        val key     = CustomerPhoneIndex.phoneToKey(customer.phoneNumber).coerceAtLeast(0L)
        val updated = customer.copy(phoneLong = key)
        customerDao.update(updated)
        CustomerPhoneIndex.put(updated)
    }

    suspend fun deleteCustomer(customer: Customer) {
        customerDao.delete(customer)
        CustomerPhoneIndex.remove(customer)
    }

    // ── Repair mutations ─────────────────────────────────────────────────────

    suspend fun addRepair(customerId: Long, repairDate: Long, deviceInfo: String, notes: String, cost: Double): Long =
        repairDao.insert(RepairRecord(customerId = customerId, repairDate = repairDate,
            deviceInfo = deviceInfo, notes = notes, cost = cost))

    suspend fun updateRepair(record: RepairRecord)  = repairDao.update(record)
    suspend fun togglePayment(record: RepairRecord) = repairDao.update(record.copy(isPaid = !record.isPaid))
    suspend fun updateStatus(record: RepairRecord, status: String, amountReceived: Double) =
        repairDao.update(record.copy(status = status, amountReceived = amountReceived))
    suspend fun deleteRepair(record: RepairRecord)  = repairDao.delete(record)

    suspend fun logCall(customerId: Long) = callDao.insert(CallRecord(customerId = customerId))

    // ── System call log — reuses the in-memory index ─────────────────────────

    suspend fun getSystemCallLog(context: Context): List<SystemCallEntry> {
        // Ensure the index is warm before iterating 500 calls
        if (!CustomerPhoneIndex.loaded) {
            CustomerPhoneIndex.loadAll(customerDao.getAllCustomersSync())
        }

        val entries = mutableListOf<SystemCallEntry>()
        val cursor  = context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.TYPE, CallLog.Calls.DURATION),
            null, null,
            "${CallLog.Calls.DATE} DESC"   // LIMIT not supported on all Android versions
        ) ?: return emptyList()

        cursor.use {
            val numIdx  = it.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
            val dateIdx = it.getColumnIndexOrThrow(CallLog.Calls.DATE)
            val typeIdx = it.getColumnIndexOrThrow(CallLog.Calls.TYPE)
            val durIdx  = it.getColumnIndexOrThrow(CallLog.Calls.DURATION)
            while (it.moveToNext()) {
                val number   = it.getString(numIdx) ?: ""
                val customer = CustomerPhoneIndex.find(number)   // O(1) per call entry
                entries.add(SystemCallEntry(
                    phoneNumber = number,
                    callDate    = it.getLong(dateIdx),
                    duration    = it.getLong(durIdx),
                    callType    = it.getInt(typeIdx),
                    customer    = customer
                ))
            }
        }
        return entries.take(500)
    }

    // ── Analytics ────────────────────────────────────────────────────────────

    suspend fun getMonthlyRevenue(): List<MonthlyRevenue> {
        val repairs  = repairDao.getAllNonCancelledSync()
        val sortFmt  = SimpleDateFormat("yyyy-MM", Locale.ENGLISH)
        val labelFmt = SimpleDateFormat("MMM", Locale.ENGLISH)
        return repairs
            .groupBy { sortFmt.format(Date(it.repairDate)) }
            .map { (key, group) ->
                MonthlyRevenue(
                    sortKey     = key,
                    label       = labelFmt.format(Date(group.first().repairDate)),
                    billed      = group.sumOf { it.cost },
                    received    = group.sumOf { it.amountReceived },
                    repairCount = group.size
                )
            }
            .sortedBy { it.sortKey }
            .takeLast(6)
    }

    suspend fun getAllDataForExport(): List<Triple<Customer, List<RepairRecord>, Int>> {
        val customers = customerDao.getAllCustomersSync()
        return customers.map { c ->
            Triple(c, repairDao.getRecordsForCustomerSync(c.id), callDao.getCallCountSync(c.id))
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun startOfMonth(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
