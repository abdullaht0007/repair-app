package com.calllog.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.calllog.data.repository.CustomerRepository
import com.calllog.model.MonthlyRevenue
import com.calllog.model.SystemCallEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CallLogViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = CustomerRepository(app)

    private val _entries = MutableLiveData<List<SystemCallEntry>>()
    val entries: LiveData<List<SystemCallEntry>> = _entries

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _monthlyRevenue = MutableLiveData<List<MonthlyRevenue>>()
    val monthlyRevenue: LiveData<List<MonthlyRevenue>> = _monthlyRevenue

    val totalBilled   = repo.getTotalBilled()
    val totalReceived = repo.getTotalReceived()
    val totalPending  = repo.getTotalPendingAmount()

    fun load() {
        _loading.value = true
        viewModelScope.launch(Dispatchers.IO) {
            val calls   = repo.getSystemCallLog(getApplication())
            val revenue = repo.getMonthlyRevenue()
            _entries.postValue(calls)
            _monthlyRevenue.postValue(revenue)
            _loading.postValue(false)
        }
    }
}
