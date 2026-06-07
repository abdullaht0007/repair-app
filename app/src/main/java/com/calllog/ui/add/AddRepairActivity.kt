package com.calllog.ui.add

import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.calllog.data.db.RepairRecord
import com.calllog.data.repository.CustomerRepository
import com.calllog.databinding.ActivityAddRepairBinding
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class AddRepairActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddRepairBinding
    private var selectedDate = System.currentTimeMillis()
    private val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    private var editRecord: RepairRecord? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddRepairBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val editRepairId = intent.getLongExtra("editRepairId", -1L)
        val customerId = intent.getLongExtra("customerId", -1L)

        binding.tvDate.text = sdf.format(Date(selectedDate))

        if (editRepairId != -1L) {
            supportActionBar?.title = "Edit Repair"
            lifecycleScope.launch {
                val repo = CustomerRepository(this@AddRepairActivity)
                val r = repo.findRepairById(editRepairId) ?: return@launch
                editRecord = r
                selectedDate = r.repairDate
                binding.tvDate.text = sdf.format(Date(selectedDate))
                binding.etDevice.setText(r.deviceInfo)
                binding.etNotes.setText(r.notes)
                binding.etCost.setText(if (r.cost > 0) r.cost.toLong().toString() else "")
                binding.btnSave.text = "Save Changes"
            }
        } else {
            supportActionBar?.title = "Add Repair"
        }

        binding.btnPickDate.setOnClickListener {
            val cal = Calendar.getInstance().apply { timeInMillis = selectedDate }
            DatePickerDialog(this, { _, y, m, d ->
                cal.set(y, m, d)
                selectedDate = cal.timeInMillis
                binding.tvDate.text = sdf.format(Date(selectedDate))
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }

        binding.btnSave.setOnClickListener { save(customerId) }
    }

    private fun save(customerId: Long) {
        val notes = binding.etNotes.text.toString().trim()
        val device = binding.etDevice.text.toString().trim()
        val costStr = binding.etCost.text.toString().trim()
        val cost = costStr.toDoubleOrNull() ?: 0.0

        if (notes.isEmpty()) { binding.etNotes.error = "Please describe the repair"; return }

        lifecycleScope.launch {
            val repo = CustomerRepository(this@AddRepairActivity)
            val existing = editRecord
            if (existing != null) {
                repo.updateRepair(existing.copy(repairDate = selectedDate, deviceInfo = device, notes = notes, cost = cost))
                Toast.makeText(this@AddRepairActivity, "Repair updated", Toast.LENGTH_SHORT).show()
            } else {
                if (customerId == -1L) { finish(); return@launch }
                repo.addRepair(customerId, selectedDate, device, notes, cost)
                Toast.makeText(this@AddRepairActivity, "Repair saved", Toast.LENGTH_SHORT).show()
            }
            finish()
        }
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}
