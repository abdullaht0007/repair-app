package com.calllog.ui.calls

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.calllog.databinding.ActivityCallLogBinding
import com.calllog.ui.add.AddCustomerActivity
import com.calllog.ui.detail.CustomerDetailActivity
import com.calllog.viewmodel.CallLogViewModel

class CallLogActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCallLogBinding
    private val viewModel: CallLogViewModel by viewModels()
    private lateinit var adapter: CallLogAdapter

    private val requestPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) loadLog() else showPermissionDenied()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCallLogBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Call History"

        adapter = CallLogAdapter(
            onOpenCustomer = { entry ->
                startActivity(
                    Intent(this, CustomerDetailActivity::class.java)
                        .putExtra("customerId", entry.customer!!.id)
                )
            },
            onAddCustomer = { entry ->
                startActivity(
                    Intent(this, AddCustomerActivity::class.java)
                        .putExtra("phone", entry.phoneNumber)
                )
            }
        )
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter

        // Financial summary
        viewModel.totalBilled.observe(this) { updateFinancials() }
        viewModel.totalReceived.observe(this) { updateFinancials() }
        viewModel.totalPending.observe(this) { updateFinancials() }

        viewModel.loading.observe(this) { loading ->
            binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        }

        viewModel.entries.observe(this) { list ->
            adapter.submitList(list)
            val known   = list.count { it.isKnown }
            val unknown = list.size - known
            binding.tvSummary.text = "${list.size} calls  •  $known customers  •  $unknown unknown"
            binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }

        viewModel.monthlyRevenue.observe(this) { months ->
            if (months.isNotEmpty()) {
                binding.revenueSection.visibility = View.VISIBLE
                binding.revenueChart.setData(months)
            }
        }

        checkAndLoad()
    }

    private fun checkAndLoad() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG)
            == PackageManager.PERMISSION_GRANTED) {
            loadLog()
        } else {
            requestPermission.launch(Manifest.permission.READ_CALL_LOG)
        }
    }

    private fun loadLog() {
        viewModel.load()
    }

    private fun showPermissionDenied() {
        binding.tvEmpty.visibility = View.VISIBLE
        binding.tvEmpty.text = "Call log permission denied.\nGrant it in App Settings to see call history."
    }

    private fun updateFinancials() {
        val billed   = viewModel.totalBilled.value   ?: 0.0
        val received = viewModel.totalReceived.value ?: 0.0
        val pending  = viewModel.totalPending.value  ?: 0.0

        binding.tvTotalBilled.text   = "SAR ${billed.toLong()}"
        binding.tvTotalReceived.text = "SAR ${received.toLong()}"
        binding.tvTotalPending.text  = "SAR ${pending.toLong()}"

        binding.financialsRow.visibility =
            if (billed > 0 || received > 0) View.VISIBLE else View.GONE
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
