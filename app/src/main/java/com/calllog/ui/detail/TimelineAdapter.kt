package com.calllog.ui.detail

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.calllog.R
import com.calllog.data.db.RepairRecord
import com.calllog.databinding.ItemTimelineBinding
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.textfield.TextInputEditText
import java.text.SimpleDateFormat
import java.util.*

class TimelineAdapter(
    private val onStatusChange: (RepairRecord, String, Double) -> Unit,
    private val onEditRepair: (RepairRecord) -> Unit,
    private val onDeleteRepair: (RepairRecord) -> Unit
) : ListAdapter<TimelineItem, TimelineAdapter.VH>(Diff()) {

    private val sdf     = SimpleDateFormat("dd MMM yyyy  hh:mm a", Locale.getDefault())
    private val dateSdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    inner class VH(private val b: ItemTimelineBinding) : RecyclerView.ViewHolder(b.root) {

        fun bind(item: TimelineItem) {
            when (item) {
                is TimelineItem.Call -> {
                    b.tvTitle.text = "Incoming Call"
                    b.tvTitle.setTextColor(color(R.color.accent_teal))
                    b.tvSubtitle.visibility = View.GONE
                    b.tvDate.text = sdf.format(Date(item.record.calledAt))
                    b.ivIcon.setImageResource(android.R.drawable.ic_menu_call)
                    b.ivIcon.setBackgroundResource(R.drawable.circle_call)
                    b.btnPayment.visibility = View.GONE
                    b.btnEdit.visibility    = View.GONE
                    b.btnDelete.visibility  = View.GONE
                }

                is TimelineItem.Repair -> {
                    val r = item.record
                    b.tvTitle.setTextColor(color(R.color.status_completed))
                    b.tvTitle.text = r.deviceInfo.ifEmpty { "Repair" }
                    b.tvSubtitle.text = r.notes
                    b.tvSubtitle.visibility = if (r.notes.isNotEmpty()) View.VISIBLE else View.GONE

                    val parts = mutableListOf(dateSdf.format(Date(r.repairDate)))
                    if (r.cost > 0) parts.add("SAR ${r.cost.toLong()}")
                    if (r.amountReceived > 0 && r.amountReceived < r.cost)
                        parts.add("Received: SAR ${r.amountReceived.toLong()}")
                    b.tvDate.text = parts.joinToString("  •  ")

                    b.ivIcon.setImageResource(android.R.drawable.ic_menu_manage)
                    b.ivIcon.setBackgroundResource(R.drawable.circle_repair)

                    b.btnPayment.visibility = View.VISIBLE
                    b.btnPayment.text = statusLabel(r.status)
                    b.btnPayment.setBackgroundColor(statusColor(r.status))
                    b.btnPayment.setOnClickListener { showStatusDialog(r) }

                    b.btnEdit.visibility   = View.VISIBLE
                    b.btnDelete.visibility = View.VISIBLE
                    b.btnEdit.setOnClickListener   { onEditRepair(r) }
                    b.btnDelete.setOnClickListener { onDeleteRepair(r) }
                }
            }
        }

        // ── Status bottom-sheet dialog ──────────────────────────────────────

        private fun showStatusDialog(r: RepairRecord) {
            val ctx  = b.root.context
            val view = LayoutInflater.from(ctx).inflate(R.layout.dialog_update_status, null)

            val dialog = BottomSheetDialog(ctx)
            dialog.setContentView(view)

            // Transparent container so our rounded bg shows
            dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                ?.setBackgroundColor(Color.TRANSPARENT)

            // Device name subtitle
            view.findViewById<TextView>(R.id.tvDeviceName).text =
                r.deviceInfo.ifEmpty { r.notes.take(40).ifEmpty { "Repair" } }

            // ── Status option cards ─────────────────────────────────────────

            data class Option(
                val status: String,
                val card:   LinearLayout,
                val check:  TextView,
                val bgRes:  Int,
                val bgColor: Int
            )

            val options = listOf(
                Option("PENDING",   view.findViewById(R.id.optionPending),   view.findViewById(R.id.checkPending),   R.color.status_pending_bg,   R.color.status_pending),
                Option("STARTED",   view.findViewById(R.id.optionStarted),   view.findViewById(R.id.checkStarted),   R.color.status_started_bg,   R.color.status_started),
                Option("COMPLETED", view.findViewById(R.id.optionCompleted), view.findViewById(R.id.checkCompleted), R.color.status_completed_bg, R.color.status_completed),
                Option("CANCELLED", view.findViewById(R.id.optionCancelled), view.findViewById(R.id.checkCancelled), R.color.status_cancelled_bg, R.color.status_cancelled)
            )

            var selectedStatus = r.status

            val receivedSection = view.findViewById<View>(R.id.receivedSection)
            val etReceived      = view.findViewById<TextInputEditText>(R.id.etReceived)
            val tvCostInfo      = view.findViewById<TextView>(R.id.tvCostInfo)

            if (r.cost > 0) tvCostInfo.text = "Total: SAR ${r.cost.toLong()}"

            fun applySelection() {
                options.forEach { opt ->
                    if (opt.status == selectedStatus) {
                        opt.card.setBackgroundColor(ctx.getColor(opt.bgRes))
                        opt.check.visibility = View.VISIBLE
                    } else {
                        opt.card.setBackgroundResource(R.drawable.stat_chip_bg)
                        opt.check.visibility = View.GONE
                    }
                }
                // Show/hide amount field
                receivedSection.visibility =
                    if (selectedStatus == "CANCELLED") View.GONE else View.VISIBLE
                // Auto-fill full amount when switching to Completed
                if (selectedStatus == "COMPLETED" && etReceived.text.isNullOrBlank())
                    etReceived.setText(r.cost.toLong().toString())
            }

            options.forEach { opt ->
                opt.card.setOnClickListener {
                    selectedStatus = opt.status
                    applySelection()
                }
            }

            // Pre-fill received amount
            etReceived.setText(
                if (r.amountReceived > 0) r.amountReceived.toLong().toString() else ""
            )

            // Quick-fill buttons
            view.findViewById<View>(R.id.btnFull).setOnClickListener {
                etReceived.setText(r.cost.toLong().toString())
                etReceived.setSelection(etReceived.text?.length ?: 0)
            }
            view.findViewById<View>(R.id.btnHalf).setOnClickListener {
                etReceived.setText((r.cost / 2).toLong().toString())
                etReceived.setSelection(etReceived.text?.length ?: 0)
            }
            view.findViewById<View>(R.id.btnZero).setOnClickListener {
                etReceived.setText("0")
            }

            applySelection()

            // Save
            view.findViewById<View>(R.id.btnSave).setOnClickListener {
                val received = etReceived.text.toString().toDoubleOrNull()
                    ?: if (selectedStatus == "CANCELLED") 0.0 else r.amountReceived
                onStatusChange(r, selectedStatus, received)
                dialog.dismiss()
            }

            dialog.show()
        }

        // ── Helpers ──────────────────────────────────────────────────────────

        private fun statusLabel(s: String) = when (s) {
            "PENDING"   -> "Pending"
            "STARTED"   -> "Started"
            "COMPLETED" -> "Completed"
            "CANCELLED" -> "Cancelled"
            else        -> s
        }

        private fun statusColor(s: String) = when (s) {
            "PENDING"   -> color(R.color.status_pending)
            "STARTED"   -> color(R.color.status_started)
            "COMPLETED" -> color(R.color.status_completed)
            "CANCELLED" -> color(R.color.status_cancelled)
            else        -> color(R.color.status_cancelled)
        }

        private fun color(id: Int) = b.root.context.getColor(id)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemTimelineBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    class Diff : DiffUtil.ItemCallback<TimelineItem>() {
        override fun areItemsTheSame(a: TimelineItem, b: TimelineItem) =
            a.javaClass == b.javaClass && a.timestamp() == b.timestamp()
        override fun areContentsTheSame(a: TimelineItem, b: TimelineItem) = a == b
    }
}
