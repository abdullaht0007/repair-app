package com.calllog.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.switchMap
import com.calllog.data.repository.CustomerRepository

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = CustomerRepository(app)
    private val query = MutableLiveData("")

    val customers = query.switchMap { q ->
        if (q.isBlank()) repo.getAllCustomers() else repo.searchCustomers(q)
    }

    val customerCount = repo.getCustomerCount()
    val repairsThisMonth = repo.getRepairsThisMonth()
    val totalPending = repo.getTotalPendingAmount()

    fun search(q: String) { query.value = q }
}
