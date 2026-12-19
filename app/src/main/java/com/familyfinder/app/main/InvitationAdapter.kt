package com.familyfinder.app.main

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.familyfinder.app.R

class InvitationAdapter(
    private val onAccept: (Invitation) -> Unit,
    private val onDecline: (Invitation) -> Unit
) : RecyclerView.Adapter<InvitationAdapter.ViewHolder>() {
    private var items: List<Invitation> = emptyList()

    fun submitList(newItems: List<Invitation>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_invitation, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val textName = itemView.findViewById<TextView>(R.id.textName)
        private val textEmail = itemView.findViewById<TextView>(R.id.textEmail)
        private val buttonAccept = itemView.findViewById<Button>(R.id.buttonAccept)
        private val buttonDecline = itemView.findViewById<Button>(R.id.buttonDecline)

        fun bind(invitation: Invitation) {
            textName.text = invitation.name.ifBlank { invitation.email }
            textEmail.text = invitation.email
            buttonAccept.setOnClickListener { onAccept(invitation) }
            buttonDecline.setOnClickListener { onDecline(invitation) }
        }
    }
}
