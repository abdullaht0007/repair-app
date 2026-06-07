package com.calllog.ui.calls

import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.calllog.R
import com.calllog.databinding.ItemCallLogBinding
import com.calllog.model.SystemCallEntry
import com.calllog.util.WhatsAppUtil
import java.text.SimpleDateFormat
import java.util.*

class CallLogAdapter(
    private val onOpenCustomer: (SystemCallEntry) -> Unit,
    private val onAddCustomer:  (SystemCallEntry) -> Unit
) : ListAdapter<SystemCallEntry, CallLogAdapter.VH>(Diff()) {

    private val dateSdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    private val timeSdf = SimpleDateFormat("hh:mm a", Locale.getDefault())

    inner class VH(private val b: ItemCallLogBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(e: SystemCallEntry) {
            // Avatar / initial
            if (e.customer != null) {
                b.tvInitial.text = e.customer.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
                b.tvInitial.setBackgroundResource(
                    if (e.isMissed) R.drawable.circle_missed else R.drawable.circle_bg
                )
                b.tvName.text  = e.customer.name
                b.tvPhone.text = e.phoneNumber
                b.tvPhone.visibility   = View.VISIBLE
                b.btnAdd.visibility    = View.GONE
                b.btnProfile.visibility = View.VISIBLE
                b.btnProfile.setOnClickListener { onOpenCustomer(e) }
            } else {
                b.tvInitial.text = "?"
                b.tvInitial.setBackgroundResource(R.drawable.circle_unknown)
                b.tvName.text = e.phoneNumber.ifEmpty { "Unknown" }
                b.tvPhone.visibility    = View.GONE
                b.btnProfile.visibility = View.GONE
                b.btnAdd.visibility     = View.VISIBLE
                b.btnAdd.setOnClickListener { onAddCustomer(e) }
            }

            // Call type badge
            b.tvType.text = when {
                e.isMissed   -> "MISSED"
                e.isIncoming -> "IN"
                e.isOutgoing -> "OUT"
                else         -> ""
            }
            b.tvType.setBackgroundResource(when {
                e.isMissed   -> R.drawable.badge_missed
                e.isIncoming -> R.drawable.badge_in
                else         -> R.drawable.badge_out
            })

            // Date / time
            b.tvDate.text = "${dateSdf.format(Date(e.callDate))}  ${timeSdf.format(Date(e.callDate))}"

            // Duration
            if (e.isMissed || e.duration == 0L) {
                b.tvDuration.visibility = View.GONE
            } else {
                b.tvDuration.visibility = View.VISIBLE
                val m = e.duration / 60
                val s = e.duration % 60
                b.tvDuration.text = if (m > 0) "${m}m ${s}s" else "${s}s"
            }

            // WA button → open WhatsApp chat
            b.btnWhatsApp.setOnClickListener {
                WhatsAppUtil.openChat(b.root.context, e.phoneNumber)
            }

            // Tap row → open dialer
            b.root.setOnClickListener {
                val number = e.phoneNumber.ifEmpty { return@setOnClickListener }
                b.root.context.startActivity(
                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
                )
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemCallLogBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    class Diff : DiffUtil.ItemCallback<SystemCallEntry>() {
        override fun areItemsTheSame(a: SystemCallEntry, b: SystemCallEntry) =
            a.phoneNumber == b.phoneNumber && a.callDate == b.callDate
        override fun areContentsTheSame(a: SystemCallEntry, b: SystemCallEntry) = a == b
    }
}
