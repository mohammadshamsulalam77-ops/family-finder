package com.familyfinder.app.main

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.familyfinder.app.R
import java.text.DateFormat

class FamilyMemberAdapter(
    private val onMaps: (FamilyMember) -> Unit,
    private val onRing: (FamilyMember) -> Unit,
    private val onRemove: (FamilyMember) -> Unit
) : RecyclerView.Adapter<FamilyMemberAdapter.ViewHolder>() {
    private var items: List<FamilyMember> = emptyList()

    fun submitList(newItems: List<FamilyMember>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_family_member, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val textName = itemView.findViewById<TextView>(R.id.textName)
        private val textEmail = itemView.findViewById<TextView>(R.id.textEmail)
        private val textStatus = itemView.findViewById<TextView>(R.id.textStatus)
        private val textLocation = itemView.findViewById<TextView>(R.id.textLocation)
        private val buttonMaps = itemView.findViewById<Button>(R.id.buttonMaps)
        private val buttonRing = itemView.findViewById<Button>(R.id.buttonRing)
        private val buttonRemove = itemView.findViewById<Button>(R.id.buttonRemove)

        fun bind(member: FamilyMember) {
            textName.text = member.name.ifBlank { member.email }
            textEmail.text = member.email
            textStatus.text = if (member.status == "accepted") "Connected" else "Invitation pending"

            val location = member.location
            if (location != null && location.sharingEnabled) {
                val updated = location.updatedAt?.let {
                    DateFormat.getDateTimeInstance().format(it)
                } ?: "Updating..."
                textLocation.text = "Latitude: ${location.latitude}\n" +
                    "Longitude: ${location.longitude}\n" +
                    "Accuracy: ${location.accuracy} m\n" +
                    "Updated: $updated"
            } else {
                textLocation.text = "Location sharing is off or unavailable"
            }

            buttonMaps.isEnabled = location != null && location.sharingEnabled
            buttonRing.isEnabled = member.status == "accepted"
            buttonMaps.setOnClickListener { onMaps(member) }
            buttonRing.setOnClickListener { onRing(member) }
            buttonRemove.setOnClickListener { onRemove(member) }
        }
    }
}
