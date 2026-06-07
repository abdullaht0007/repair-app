package com.calllog.ui.detail

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.calllog.data.db.RepairRecord
import com.calllog.databinding.ItemRepairBinding
import java.text.SimpleDateFormat
import java.util.*

class RepairAdapter(private val onDelete: (RepairRecord) -> Unit) :
    ListAdapter<RepairRecord, RepairAdapter.VH>(Diff()) {

    private val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    inner class VH(private val b: ItemRepairBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(r: RepairRecord) {
            b.tvDate.text = sdf.format(Date(r.repairDate))
            b.tvNotes.text = r.notes
            b.btnDelete.setOnClickListener { onDelete(r) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemRepairBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    class Diff : DiffUtil.ItemCallback<RepairRecord>() {
        override fun areItemsTheSame(a: RepairRecord, b: RepairRecord) = a.id == b.id
        override fun areContentsTheSame(a: RepairRecord, b: RepairRecord) = a == b
    }
}
