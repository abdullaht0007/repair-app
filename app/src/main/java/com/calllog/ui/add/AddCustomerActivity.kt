package com.calllog.ui.add

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.calllog.R
import com.calllog.data.db.Customer
import com.calllog.data.repository.CustomerRepository
import com.calllog.databinding.ActivityAddCustomerBinding
import com.calllog.ui.detail.CustomerDetailActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AddCustomerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddCustomerBinding
    private var editCustomerId: Long = -1L
    private var duplicateCustomer: Customer? = null
    private var phoneCheckJob: Job? = null

    private val defaultChips = listOf(
        "iPhone", "Samsung", "Huawei", "iPad",
        "Laptop", "MacBook", "PS5", "Xbox",
        "Printer", "TV", "Tablet", "AC",
        "Washing Machine", "Fridge", "Other"
    )

    private val prefs by lazy { getSharedPreferences("calllog_prefs", Context.MODE_PRIVATE) }

    private fun loadChips(): MutableList<String> {
        val saved = prefs.getString("quick_chips", null) ?: return defaultChips.toMutableList()
        return saved.split("||").filter { it.isNotEmpty() }.toMutableList()
    }

    private fun saveChips(chips: List<String>) {
        prefs.edit().putString("quick_chips", chips.joinToString("||")).apply()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddCustomerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        editCustomerId = intent.getLongExtra("editCustomerId", -1L)
        val isEdit = editCustomerId != -1L
        supportActionBar?.title = if (isEdit) "Edit Customer" else "Add Customer"

        buildChipRow()
        setupPhoneDuplicateCheck()

        intent.getStringExtra("phone")?.let {
            binding.etPhone.setText(it)
            checkDuplicate(it)
        }

        if (isEdit) {
            lifecycleScope.launch {
                val repo = CustomerRepository(this@AddCustomerActivity)
                val c = repo.findCustomerById(editCustomerId) ?: return@launch
                binding.etName.setText(c.name)
                binding.etPhone.setText(c.phoneNumber)
                binding.etNotes.setText(c.notes)
                binding.btnSave.text = "Save Changes"
            }
        }

        binding.btnSave.setOnClickListener { save() }
    }

    // ── Duplicate phone detection ─────────────────────────────────────────────

    private fun setupPhoneDuplicateCheck() {
        binding.etPhone.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val phone = s?.toString()?.trim() ?: ""
                // Clear warning immediately on edit
                if (phone.length < 7) { hideDuplicateWarning(); return }
                // Debounce 500ms so we don't hammer the DB on every keystroke
                phoneCheckJob?.cancel()
                phoneCheckJob = lifecycleScope.launch {
                    delay(500)
                    checkDuplicate(phone)
                }
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    private fun checkDuplicate(phone: String) {
        lifecycleScope.launch {
            val repo = CustomerRepository(this@AddCustomerActivity)
            val found = repo.findCustomerByPhone(phone)
            // Ignore if it's the same customer being edited
            if (found != null && found.id != editCustomerId) {
                duplicateCustomer = found
                showDuplicateWarning(found)
            } else {
                duplicateCustomer = null
                hideDuplicateWarning()
            }
        }
    }

    private fun showDuplicateWarning(existing: Customer) {
        binding.duplicateWarning.visibility = View.VISIBLE
        binding.tvDuplicateMsg.text = "⚠  Already saved as \"${existing.name}\""
        binding.btnViewExisting.setOnClickListener {
            startActivity(
                Intent(this, CustomerDetailActivity::class.java)
                    .putExtra("customerId", existing.id)
            )
        }
    }

    private fun hideDuplicateWarning() {
        binding.duplicateWarning.visibility = View.GONE
        duplicateCustomer = null
    }

    // ── Quick-fill chip row ───────────────────────────────────────────────────

    private fun buildChipRow() {
        binding.chipRow.removeAllViews()
        val chips = loadChips()
        chips.forEach { label -> binding.chipRow.addView(makeChip(label, chips)) }
        binding.chipRow.addView(makeAddChip(chips))
    }

    private fun makeChip(label: String, chips: MutableList<String>): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.stat_chip_bg)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).also { it.marginEnd = dp(8) }
            layoutParams = lp
            setPadding(dp(10), dp(6), dp(6), dp(6))
        }
        val tvLabel = TextView(this).apply {
            text = label; textSize = 12f
            setTextColor(getColor(R.color.text_primary))
            setOnClickListener { fillName(label, chips) }
            setOnLongClickListener { showDeleteDialog(label, chips); true }
        }
        val tvDelete = TextView(this).apply {
            text = " ×"; textSize = 13f
            setTextColor(getColor(R.color.accent_red))
            setPadding(0, 0, dp(4), 0)
            setOnClickListener { showDeleteDialog(label, chips) }
        }
        row.addView(tvLabel)
        row.addView(tvDelete)
        return row
    }

    private fun makeAddChip(chips: MutableList<String>): TextView =
        TextView(this).apply {
            text = "+ Add"; textSize = 12f
            setTextColor(getColor(R.color.accent_green))
            setBackgroundResource(R.drawable.stat_chip_bg)
            setPadding(dp(14), dp(6), dp(14), dp(6))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { showAddDialog(chips) }
        }

    private fun fillName(label: String, chips: List<String>) {
        val current = binding.etName.text.toString()
        if (current.isEmpty() || chips.any { current.trimEnd() == it })
            binding.etName.setText("$label ")
        else
            binding.etName.setText("$current $label ")
        binding.etName.setSelection(binding.etName.text?.length ?: 0)
        binding.etName.requestFocus()
    }

    private fun showDeleteDialog(label: String, chips: MutableList<String>) {
        AlertDialog.Builder(this)
            .setTitle("Remove \"$label\"?")
            .setMessage("It will be removed from the quick-fill list.")
            .setPositiveButton("Remove") { _, _ -> chips.remove(label); saveChips(chips); buildChipRow() }
            .setNegativeButton("Cancel", null).show()
    }

    private fun showAddDialog(chips: MutableList<String>) {
        val et = EditText(this).apply {
            hint = "e.g. Router, Microwave…"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }
        AlertDialog.Builder(this)
            .setTitle("Add device type")
            .setView(et)
            .setPositiveButton("Add") { _, _ ->
                val v = et.text.toString().trim()
                if (v.isNotEmpty() && !chips.contains(v)) { chips.add(v); saveChips(chips); buildChipRow() }
                else if (v.isEmpty()) Toast.makeText(this, "Enter a device name", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null).show()
    }

    // ── Save ──────────────────────────────────────────────────────────────────

    private fun save() {
        val phone   = binding.etPhone.text.toString().trim()
        val notes   = binding.etNotes.text.toString().trim()
        val rawName = binding.etName.text.toString().trim()
        if (phone.isEmpty()) { binding.etPhone.error = "Phone number required"; return }

        val name = when {
            rawName.isNotEmpty() -> rawName
            notes.isNotEmpty()   -> notes.take(30)
            else                 -> phone
        }

        // If a duplicate was detected, ask before saving
        val dup = duplicateCustomer
        if (dup != null && dup.id != editCustomerId) {
            AlertDialog.Builder(this)
                .setTitle("Duplicate Number")
                .setMessage("\"${dup.name}\" already uses this number.\n\nSave as a separate customer anyway?")
                .setPositiveButton("Save Anyway") { _, _ -> doSave(name, phone, notes) }
                .setNeutralButton("View Existing") { _, _ ->
                    startActivity(Intent(this, CustomerDetailActivity::class.java)
                        .putExtra("customerId", dup.id))
                }
                .setNegativeButton("Cancel", null).show()
            return
        }
        doSave(name, phone, notes)
    }

    private fun doSave(name: String, phone: String, notes: String) {
        lifecycleScope.launch {
            val repo = CustomerRepository(this@AddCustomerActivity)
            if (editCustomerId != -1L) {
                val existing = repo.findCustomerById(editCustomerId) ?: return@launch
                repo.updateCustomer(existing.copy(name = name, phoneNumber = phone, notes = notes))
                Toast.makeText(this@AddCustomerActivity, "Customer updated", Toast.LENGTH_SHORT).show()
            } else {
                repo.addCustomer(name, phone, notes)
                Toast.makeText(this@AddCustomerActivity, "Customer saved", Toast.LENGTH_SHORT).show()
            }
            finish()
        }
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
