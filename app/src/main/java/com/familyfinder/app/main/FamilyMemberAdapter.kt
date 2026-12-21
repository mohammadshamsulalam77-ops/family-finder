package com.familyfinder.app.main

import android.graphics.BitmapFactory
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.familyfinder.app.R
import java.text.DateFormat

class FamilyMemberAdapter(
    private val onMaps: (FamilyMember) -> Unit,
    private val onRing: (FamilyMember) -> Unit,
    private val onDetails: (FamilyMember) -> Unit,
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
        private val textAvatar = itemView.findViewById<TextView>(R.id.textAvatar)
        private val imagePhoto = itemView.findViewById<ImageView>(R.id.imagePhoto)
        private val textName = itemView.findViewById<TextView>(R.id.textName)
        private val textEmail = itemView.findViewById<TextView>(R.id.textEmail)
        private val textStatus = itemView.findViewById<TextView>(R.id.textStatus)
        private val textLocation = itemView.findViewById<TextView>(R.id.textLocation)
        private val buttonMaps = itemView.findViewById<Button>(R.id.buttonMaps)
        private val buttonRing = itemView.findViewById<Button>(R.id.buttonRing)
        private val buttonCall = itemView.findViewById<Button>(R.id.buttonCall)
        private val buttonRemove = itemView.findViewById<Button>(R.id.buttonRemove)

        fun bind(member: FamilyMember) {
            textName.text = member.name.ifBlank { member.email }
            textAvatar.text = member.name.trim().take(2).uppercase().ifBlank { "?" }
            val photoBytes = member.photoData
                ?.takeIf { it.isNotBlank() }
                ?.let { encoded -> runCatching { Base64.decode(encoded, Base64.DEFAULT) }.getOrNull() }
            val bitmap = photoBytes?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
            if (bitmap != null) {
                imagePhoto.setImageBitmap(bitmap)
                imagePhoto.visibility = View.VISIBLE
            } else {
                imagePhoto.setImageDrawable(null)
                imagePhoto.visibility = View.GONE
            }
            textEmail.text = member.email
            val location = member.location
            textStatus.text = when {
                member.status != "accepted" -> "Invitation pending"
                location == null || !location.sharingEnabled -> "Location sharing off"
                location.updatedAt == null -> "Location updating"
                System.currentTimeMillis() - location.updatedAt.time > 15 * 60 * 1000 -> "Outdated location"
                else -> "Location shared"
            }
            if (location != null && location.sharingEnabled) {
                val updated = location.updatedAt?.let {
                    DateFormat.getDateTimeInstance().format(it)
                } ?: "Updating..."
                val battery = location.batteryLevel?.let { "\nBattery: $it%" } ?: ""
                textLocation.text = "Accuracy: ${location.accuracy} m\n" +
                    "Updated: $updated$battery"
            } else {
                textLocation.text = "Location sharing is off or unavailable"
            }

            buttonMaps.isEnabled = location != null && location.sharingEnabled
            buttonRing.isEnabled = member.status == "accepted"
            buttonMaps.setOnClickListener { onMaps(member) }
            buttonRing.setOnClickListener { onRing(member) }
            buttonCall.setOnClickListener { onDetails(member) }
            buttonRemove.setOnClickListener { onRemove(member) }
        }
    }
}
