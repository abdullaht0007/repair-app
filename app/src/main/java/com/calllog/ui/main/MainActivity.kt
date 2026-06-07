package com.calllog.ui.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.calllog.R
import com.calllog.data.repository.CustomerRepository
import com.calllog.databinding.ActivityMainBinding
import com.calllog.ui.add.AddCustomerActivity
import com.calllog.ui.calls.CallLogActivity
import com.calllog.ui.detail.CustomerDetailActivity
import com.calllog.viewmodel.MainViewModel
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()
    private lateinit var adapter: CustomerAdapter

    private val requestPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupSearch()
        observeCustomers()
        observeStats()
        checkPermissions()

        binding.fab.setOnClickListener {
            startActivity(Intent(this, AddCustomerActivity::class.java))
        }

        binding.btnCallLog.setOnClickListener {
            startActivity(Intent(this, CallLogActivity::class.java))
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOverlayIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        handleOverlayIntent(intent)
    }

    private fun handleOverlayIntent(intent: Intent?) {
        intent?.getLongExtra("openCustomerId", -1L)?.takeIf { it != -1L }?.let { id ->
            startActivity(Intent(this, CustomerDetailActivity::class.java).putExtra("customerId", id))
            intent.removeExtra("openCustomerId")
        }
        intent?.getStringExtra("addCustomerPhone")?.let { phone ->
            startActivity(Intent(this, AddCustomerActivity::class.java).putExtra("phone", phone))
            intent.removeExtra("addCustomerPhone")
        }
    }

    private fun setupRecyclerView() {
        adapter = CustomerAdapter { customer ->
            startActivity(Intent(this, CustomerDetailActivity::class.java).putExtra("customerId", customer.id))
        }
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter

        // Swipe left to delete
        val swipeColor = ContextCompat.getColor(this, R.color.error)
        ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, t: RecyclerView.ViewHolder) = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val customer = adapter.currentList[viewHolder.bindingAdapterPosition]
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Delete ${customer.name}?")
                    .setMessage("All their repairs and call history will be deleted.")
                    .setPositiveButton("Delete") { _, _ ->
                        lifecycleScope.launch {
                            CustomerRepository(this@MainActivity).deleteCustomer(customer)
                        }
                    }
                    .setNegativeButton("Cancel") { _, _ -> adapter.notifyItemChanged(viewHolder.bindingAdapterPosition) }
                    .setOnCancelListener { adapter.notifyItemChanged(viewHolder.bindingAdapterPosition) }
                    .show()
            }

            override fun onChildDraw(c: Canvas, rv: RecyclerView, vh: RecyclerView.ViewHolder,
                dX: Float, dY: Float, actionState: Int, isActive: Boolean) {
                val itemView = vh.itemView
                val paint = Paint().apply { color = swipeColor }
                val bg = RectF(itemView.right + dX, itemView.top.toFloat(),
                    itemView.right.toFloat(), itemView.bottom.toFloat())
                c.drawRoundRect(bg, 12f, 12f, paint)
                super.onChildDraw(c, rv, vh, dX, dY, actionState, isActive)
            }
        }).attachToRecyclerView(binding.recyclerView)
    }

    private fun setupSearch() {
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { viewModel.search(s?.toString() ?: "") }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    private fun observeCustomers() {
        viewModel.customers.observe(this) { list ->
            adapter.submitList(list)
            binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }
    }


    private fun observeStats() {
        viewModel.customerCount.observe(this) { updateStats() }
        viewModel.repairsThisMonth.observe(this) { updateStats() }
        viewModel.totalPending.observe(this) { updateStats() }
    }

    private fun updateStats() {
        val c = viewModel.customerCount.value ?: 0
        val r = viewModel.repairsThisMonth.value ?: 0
        val p = viewModel.totalPending.value ?: 0.0
        binding.tvStatCustomers.text = "$c"
        binding.tvStatRepairs.text = "$r"
        if (p > 0) {
            binding.chipPending.visibility = View.VISIBLE
            binding.tvStatPending.text = "${p.toLong()}"
        } else {
            binding.chipPending.visibility = View.GONE
        }
    }


    private fun checkPermissions() {
        val perms = mutableListOf<String>()
        if (!hasPermission(Manifest.permission.READ_PHONE_STATE)) perms.add(Manifest.permission.READ_PHONE_STATE)
        if (!hasPermission(Manifest.permission.READ_CALL_LOG)) perms.add(Manifest.permission.READ_CALL_LOG)
        if (!hasPermission(Manifest.permission.POST_NOTIFICATIONS)) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        if (perms.isNotEmpty()) requestPermissions.launch(perms.toTypedArray())

        if (!Settings.canDrawOverlays(this)) {
            AlertDialog.Builder(this)
                .setTitle("One-time Setup")
                .setMessage("Enable 'Display over other apps' so caller history can pop up during calls.")
                .setPositiveButton("Open Settings") { _, _ ->
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")))
                }
                .setNegativeButton("Later", null).show()
        }
    }

    private fun hasPermission(perm: String) =
        ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
}
