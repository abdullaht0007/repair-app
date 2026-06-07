package com.calllog.ui.detail

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.calllog.R
import com.calllog.data.repository.CustomerRepository
import com.calllog.databinding.ActivityCustomerDetailBinding
import com.calllog.ui.add.AddCustomerActivity
import com.calllog.ui.add.AddRepairActivity
import com.calllog.util.WhatsAppUtil
import com.calllog.viewmodel.CustomerDetailViewModel
import kotlinx.coroutines.launch

class CustomerDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCustomerDetailBinding
    private val viewModel: CustomerDetailViewModel by viewModels()
    private lateinit var adapter: TimelineAdapter
    private var customerId: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCustomerDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        customerId = intent.getLongExtra("customerId", -1L)
        if (customerId == -1L) { finish(); return }

        adapter = TimelineAdapter(
            onStatusChange = { record, status, received -> viewModel.updateStatus(record, status, received) },
            onEditRepair = { record ->
                startActivity(Intent(this, AddRepairActivity::class.java)
                    .putExtra("editRepairId", record.id)
                    .putExtra("customerId", customerId))
            },
            onDeleteRepair = { record ->
                AlertDialog.Builder(this)
                    .setTitle("Delete Repair?")
                    .setMessage("This cannot be undone.")
                    .setPositiveButton("Delete") { _, _ -> viewModel.deleteRepair(record) }
                    .setNegativeButton("Cancel", null).show()
            }
        )
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter

        viewModel.load(customerId)

        viewModel.customer.observe(this) { c ->
            c ?: return@observe
            supportActionBar?.title = c.name
            binding.tvPhone.text = c.phoneNumber
            binding.tvInitial.text = c.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"

            if (c.notes.isNotEmpty()) {
                binding.tvCustomerNotes.text = c.notes
                binding.tvCustomerNotes.visibility = android.view.View.VISIBLE
            } else {
                binding.tvCustomerNotes.visibility = android.view.View.GONE
            }

            // tap phone number OR Call button → dial
            val dialIntent = { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${c.phoneNumber}"))) }
            binding.tvPhone.setOnClickListener { dialIntent() }
            binding.btnCall.setOnClickListener { dialIntent() }
            // WhatsApp
            binding.btnWhatsApp.setOnClickListener {
                WhatsAppUtil.openChat(this, c.phoneNumber)
            }
        }

        viewModel.timeline.observe(this) { items ->
            adapter.submitList(items)
            val calls = items.count { it is TimelineItem.Call }
            val repairs = items.filterIsInstance<TimelineItem.Repair>()
            binding.tvStats.text = "${repairs.size} repairs  •  $calls calls"
            binding.tvEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        }

        viewModel.financials.observe(this) { f ->
            if (f.billed > 0) {
                binding.tvPending.visibility = View.VISIBLE
                binding.tvBilled.text = "SAR ${f.billed.toLong()}"
                binding.tvReceived.text = "SAR ${f.received.toLong()}"
                binding.tvPendingAmt.text = "SAR ${f.pending.toLong().coerceAtLeast(0)}"
            } else {
                binding.tvPending.visibility = View.GONE
            }
        }

        binding.fab.setOnClickListener {
            startActivity(Intent(this, AddRepairActivity::class.java).putExtra("customerId", customerId))
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, 1, 0, "Edit Customer").setIcon(android.R.drawable.ic_menu_edit)
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
        menu.add(0, 2, 0, "Delete Customer").setIcon(android.R.drawable.ic_menu_delete)
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            1 -> {
                startActivity(Intent(this, AddCustomerActivity::class.java)
                    .putExtra("editCustomerId", customerId))
                true
            }
            2 -> {
                AlertDialog.Builder(this)
                    .setTitle("Delete Customer?")
                    .setMessage("All repairs and call history for this customer will be deleted. This cannot be undone.")
                    .setPositiveButton("Delete") { _, _ ->
                        lifecycleScope.launch {
                            val repo = CustomerRepository(this@CustomerDetailActivity)
                            val c = repo.findCustomerById(customerId) ?: return@launch
                            repo.deleteCustomer(c)
                            finish()
                        }
                    }
                    .setNegativeButton("Cancel", null).show()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
