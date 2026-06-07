package com.calllog.ui.main

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import android.view.View
import com.calllog.data.db.Customer
import com.calllog.databinding.ItemCustomerBinding

class CustomerAdapter(private val onClick: (Customer) -> Unit) :
    ListAdapter<Customer, CustomerAdapter.VH>(Diff()) {

    inner class VH(private val b: ItemCustomerBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(c: Customer) {
            b.tvName.text = c.name
            b.tvPhone.text = c.phoneNumber
            b.tvInitial.text = c.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
            if (c.notes.isNotEmpty()) {
                b.tvNotes.text = c.notes
                b.tvNotes.visibility = View.VISIBLE
            } else {
                b.tvNotes.visibility = View.GONE
            }
            b.root.setOnClickListener { onClick(c) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemCustomerBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    class Diff : DiffUtil.ItemCallback<Customer>() {
        override fun areItemsTheSame(a: Customer, b: Customer) = a.id == b.id
        override fun areContentsTheSame(a: Customer, b: Customer) = a == b
    }
}
