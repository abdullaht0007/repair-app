package com.calllog.viewmodel

import android.app.Application
import androidx.lifecycle.*
import com.calllog.data.db.RepairRecord
import com.calllog.data.repository.CustomerRepository
import com.calllog.ui.detail.TimelineItem
import kotlinx.coroutines.launch

class CustomerDetailViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = CustomerRepository(app)
    private val customerId = MutableLiveData<Long>()

    val customer = customerId.switchMap { repo.getCustomerById(it) }
    val pendingAmount = customerId.switchMap { repo.getPendingAmount(it) }

    private val repairs = customerId.switchMap { repo.getRepairsForCustomer(it) }
    private val calls   = customerId.switchMap { repo.getCallsForCustomer(it) }

    val timeline: LiveData<List<TimelineItem>> = MediatorLiveData<List<TimelineItem>>().apply {
        var latestRepairs = emptyList<RepairRecord>()
        var latestCalls   = emptyList<com.calllog.data.db.CallRecord>()
        fun merge() {
            value = (latestRepairs.map { TimelineItem.Repair(it) } +
                     latestCalls.map   { TimelineItem.Call(it)   })
                .sortedByDescending { it.timestamp() }
        }
        addSource(repairs) { latestRepairs = it; merge() }
        addSource(calls)   { latestCalls   = it; merge() }
    }

    // Financial summary derived from timeline — no extra DB query
    data class Financials(val billed: Double, val received: Double, val pending: Double)

    val financials: LiveData<Financials> = timeline.map { items ->
        val rs = items.filterIsInstance<TimelineItem.Repair>()
        val billed   = rs.filter { it.record.status != "CANCELLED" }.sumOf { it.record.cost }
        val received = rs.sumOf { it.record.amountReceived }
        Financials(billed, received, billed - received)
    }

    fun load(id: Long) { customerId.value = id }

    fun deleteRepair(record: RepairRecord)  = viewModelScope.launch { repo.deleteRepair(record) }
    fun togglePayment(record: RepairRecord) = viewModelScope.launch { repo.togglePayment(record) }
    fun updateStatus(record: RepairRecord, status: String, received: Double) =
        viewModelScope.launch { repo.updateStatus(record, status, received) }
}
