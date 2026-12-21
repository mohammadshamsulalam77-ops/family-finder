package com.familyfinder.app.main

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.location.Location
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.familyfinder.app.BuildConfig
import com.familyfinder.app.FamilyFinderApplication
import com.familyfinder.app.R
import com.familyfinder.app.auth.AuthActivity
import com.familyfinder.app.location.LocationForegroundService
import com.familyfinder.app.location.LocationHistory
import com.familyfinder.app.location.LocationSettings
import com.familyfinder.app.notify.FcmTokenManager
import com.familyfinder.app.notify.NotificationHelper
import com.familyfinder.app.util.FamilyLinkUtils
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.textfield.TextInputEditText
import com.google.android.gms.location.LocationServices
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import java.text.DateFormat
import java.util.Date

class MainActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var switchSharing: SwitchMaterial
    private lateinit var switchHighAccuracy: SwitchMaterial
    private lateinit var editAddEmail: TextInputEditText
    private lateinit var buttonAddMember: Button
    private lateinit var progress: ProgressBar
    private lateinit var labelInvitations: TextView
    private lateinit var textEmptyFamily: TextView
    private lateinit var familyAdapter: FamilyMemberAdapter
    private lateinit var invitationAdapter: InvitationAdapter
    private lateinit var mapPreview: MapPreviewView
    private lateinit var textRecentActivity: TextView
    private lateinit var textHistory: TextView
    private lateinit var textSafeZoneStatus: TextView
    private lateinit var textAppVersion: TextView

    private var outgoingLinks = mutableMapOf<String, FamilyLink>()
    private var incomingLinks = mutableMapOf<String, FamilyLink>()
    private val familyMembers = mutableListOf<FamilyMember>()
    private val invitations = mutableListOf<Invitation>()
    private val locationListeners = mutableMapOf<String, ListenerRegistration>()
    private val profileListeners = mutableMapOf<String, ListenerRegistration>()
    private var outgoingListener: ListenerRegistration? = null
    private var incomingListener: ListenerRegistration? = null
    private var ringListener: ListenerRegistration? = null
    private val seenRingIds = mutableSetOf<String>()
    private var currentUid: String? = null
    private var updatingSwitch = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!FamilyFinderApplication.isFirebaseConfigured()) {
            Toast.makeText(this, "Firebase is not configured", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()
        setContentView(R.layout.activity_main)
        bindViews()
        setupLists()
        setupNavigation()

        buttonAddMember.setOnClickListener { addFamilyMember() }
        findViewById<Button>(R.id.buttonLogout).setOnClickListener {
            auth.signOut()
            stopLocationSharing()
            openAuth()
        }
        switchSharing.setOnCheckedChangeListener { _, isChecked ->
            if (updatingSwitch) return@setOnCheckedChangeListener
            if (isChecked) requestLocationAccess() else stopLocationSharing()
        }
        switchHighAccuracy.setOnCheckedChangeListener { _, isChecked ->
            if (updatingSwitch) return@setOnCheckedChangeListener
            if (isChecked && !hasFineLocationPermission()) {
                setHighAccuracySwitch(false)
                requestPermissions(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                    REQUEST_HIGH_ACCURACY_PERMISSION
                )
            } else {
                applyHighAccuracyMode(isChecked)
            }
        }
    }

    private fun bindViews() {
        switchSharing = findViewById(R.id.switchSharing)
        switchHighAccuracy = findViewById(R.id.switchHighAccuracy)
        editAddEmail = findViewById(R.id.editAddEmail)
        buttonAddMember = findViewById(R.id.buttonAddMember)
        progress = findViewById(R.id.progressMain)
        labelInvitations = findViewById(R.id.labelInvitations)
        textEmptyFamily = findViewById(R.id.textEmptyFamily)
        mapPreview = findViewById(R.id.mapPreview)
        textRecentActivity = findViewById(R.id.textRecentActivity)
        textHistory = findViewById(R.id.textHistory)
        textSafeZoneStatus = findViewById(R.id.textSafeZoneStatus)
        textAppVersion = findViewById(R.id.textAppVersion)
        textAppVersion.text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    }

    private fun setupLists() {
        val familyRecycler = findViewById<RecyclerView>(R.id.recyclerFamily)
        val invitationRecycler = findViewById<RecyclerView>(R.id.recyclerInvitations)
        familyRecycler.layoutManager = LinearLayoutManager(this)
        invitationRecycler.layoutManager = LinearLayoutManager(this)
        familyAdapter = FamilyMemberAdapter(
            onMaps = ::openMaps,
            onRing = ::sendRing,
            onDetails = ::showMemberDetails,
            onRemove = ::confirmRemove
        )
        invitationAdapter = InvitationAdapter(
            onAccept = { respondToInvitation(it, true) },
            onDecline = { respondToInvitation(it, false) }
        )
        familyRecycler.adapter = familyAdapter
        invitationRecycler.adapter = invitationAdapter
        findViewById<RecyclerView>(R.id.recyclerFamilyHome).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = familyAdapter
        }
    }

    private fun setupNavigation() {
        findViewById<Button>(R.id.buttonTabHome).setOnClickListener { setSection("home") }
        findViewById<Button>(R.id.buttonTabFamily).setOnClickListener { setSection("family") }
        findViewById<Button>(R.id.buttonTabSafety).setOnClickListener { setSection("safety") }
        findViewById<Button>(R.id.buttonTabHistory).setOnClickListener { setSection("history") }
        findViewById<Button>(R.id.buttonNavHome).setOnClickListener { setSection("home") }
        findViewById<Button>(R.id.buttonNavMap).setOnClickListener { setSection("home") }
        findViewById<Button>(R.id.buttonNavFamily).setOnClickListener { setSection("family") }
        findViewById<Button>(R.id.buttonNavSafety).setOnClickListener { setSection("safety") }
        findViewById<Button>(R.id.buttonNavSettings).setOnClickListener { setSection("settings") }
        findViewById<Button>(R.id.buttonSos).setOnClickListener { confirmSos() }
        findViewById<Button>(R.id.buttonSendAlert).setOnClickListener { confirmSos() }
        findViewById<Button>(R.id.buttonShareLocation).setOnClickListener {
            if (switchSharing.isChecked) {
                Toast.makeText(this, "Location sharing is already active", Toast.LENGTH_SHORT).show()
            } else {
                requestLocationAccess()
            }
        }
        findViewById<Button>(R.id.buttonCallFamily).setOnClickListener { callFamily() }
        findViewById<Button>(R.id.buttonClearHistory).setOnClickListener {
            LocationHistory.clear(this)
            updateHistory()
        }
        findViewById<Button>(R.id.buttonSetSafeZone).setOnClickListener { setSafeZone() }
        findViewById<Button>(R.id.buttonSettingsLocation).setOnClickListener { setSection("home") }
        findViewById<Button>(R.id.buttonSettingsHistory).setOnClickListener { setSection("history") }
        findViewById<Button>(R.id.buttonSettingsFamily).setOnClickListener { setSection("family") }
        findViewById<Button>(R.id.buttonSettingsLogout).setOnClickListener {
            auth.signOut()
            stopLocationSharing()
            openAuth()
        }
        setSection("home")
    }

    private fun setSection(section: String) {
        val home = section == "home"
        val family = section == "family"
        val safety = section == "safety"
        val history = section == "history"
        val settings = section == "settings"
        findViewById<View>(R.id.sectionHome).visibility = if (home) View.VISIBLE else View.GONE
        findViewById<View>(R.id.sectionFamily).visibility = if (family) View.VISIBLE else View.GONE
        findViewById<View>(R.id.sectionSafety).visibility = if (safety) View.VISIBLE else View.GONE
        findViewById<View>(R.id.sectionHistory).visibility = if (history) View.VISIBLE else View.GONE
        findViewById<View>(R.id.sectionSettings).visibility = if (settings) View.VISIBLE else View.GONE
        styleTab(findViewById(R.id.buttonTabHome), home)
        styleTab(findViewById(R.id.buttonTabFamily), family)
        styleTab(findViewById(R.id.buttonTabSafety), safety)
        styleTab(findViewById(R.id.buttonTabHistory), history)
        styleTab(findViewById(R.id.buttonNavHome), home)
        styleTab(findViewById(R.id.buttonNavMap), home)
        styleTab(findViewById(R.id.buttonNavFamily), family)
        styleTab(findViewById(R.id.buttonNavSettings), settings)
        styleTab(findViewById(R.id.buttonNavSafety), safety)
    }

    private fun styleTab(button: Button, selected: Boolean) {
        button.setBackgroundResource(
            if (selected) R.drawable.button_gold_3d else R.drawable.button_navy_3d
        )
        button.setTextColor(
            ContextCompat.getColor(this, if (selected) R.color.background else R.color.white)
        )
        button.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(this, if (selected) R.color.gold else R.color.navy_card)
        )
    }

    private fun confirmSos() {
        AlertDialog.Builder(this)
            .setTitle("Send emergency SOS?")
            .setMessage("This will send an alert with your location to all accepted family members.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Send SOS") { _, _ -> sendSosAlert() }
            .show()
    }

    private fun sendSosAlert() {
        val acceptedMembers = familyMembers.filter { it.status == "accepted" }
        if (acceptedMembers.isEmpty()) {
            Toast.makeText(this, "No accepted family members to alert", Toast.LENGTH_SHORT).show()
            return
        }
        val currentUser = auth.currentUser ?: return
        val batch = db.batch()
        acceptedMembers.forEach { member ->
            val reference = db.collection("ringRequests").document()
            batch.set(
                reference,
                hashMapOf<String, Any>(
                    "targetUid" to member.uid,
                    "fromUid" to currentUser.uid,
                    "fromName" to (currentUser.displayName ?: currentUser.email ?: "Family member"),
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit()
            .addOnSuccessListener {
                Toast.makeText(this, "SOS sent to ${acceptedMembers.size} family members", Toast.LENGTH_LONG).show()
            }
            .addOnFailureListener { showError(it) }
    }

    override fun onStart() {
        super.onStart()
        if (!::auth.isInitialized) return
        val user = auth.currentUser
        if (user == null) {
            openAuth()
            return
        }
        currentUid = user.uid
        ensureUserProfile(user)
        listenToLinks(user)
        listenToRingRequests(user)
        updateSharingSwitch()
        updateHighAccuracySwitch()
        FcmTokenManager.uploadCurrentToken(this)
        requestNotificationPermission()
        updateHistory()
        loadSafeZone()
    }

    override fun onStop() {
        clearListeners()
        super.onStop()
    }

    private fun listenToLinks(user: FirebaseUser) {
        outgoingListener = db.collection("familyLinks")
            .whereEqualTo("requestedBy", user.uid)
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    showError(error)
                    return@addSnapshotListener
                }
                outgoingLinks = snapshots?.documents
                    ?.mapNotNull { it.toFamilyLink() }
                    ?.associateBy { it.id }
                    ?.toMutableMap() ?: mutableMapOf()
                rebuildLists()
            }
        incomingListener = db.collection("familyLinks")
            .whereEqualTo("addresseeUid", user.uid)
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    showError(error)
                    return@addSnapshotListener
                }
                incomingLinks = snapshots?.documents
                    ?.mapNotNull { it.toFamilyLink() }
                    ?.associateBy { it.id }
                    ?.toMutableMap() ?: mutableMapOf()
                rebuildLists()
            }
    }

    private fun ensureUserProfile(user: FirebaseUser) {
        val data = hashMapOf<String, Any>(
            "uid" to user.uid,
            "email" to (user.email ?: ""),
            "displayName" to (user.displayName ?: user.email ?: "Family member")
        )
        db.collection("users").document(user.uid).set(data, SetOptions.merge())
    }

    private fun listenToRingRequests(user: FirebaseUser) {
        ringListener?.remove()
        seenRingIds.clear()
        var initialSnapshot = true
        ringListener = db.collection("ringRequests")
            .whereEqualTo("targetUid", user.uid)
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    showError(error)
                    return@addSnapshotListener
                }
                val documents = snapshots?.documents.orEmpty()
                if (initialSnapshot) {
                    documents.forEach { seenRingIds += it.id }
                    initialSnapshot = false
                    return@addSnapshotListener
                }
                documents.forEach { document ->
                    if (!seenRingIds.add(document.id)) return@forEach
                    if (document.getString("status") != "pending") return@forEach
                    val fromName = document.getString("fromName") ?: "Family member"
                    NotificationHelper.showRing(this, fromName, document.id)
                    document.reference.update(
                        "status",
                        "seen",
                        "seenAt",
                        FieldValue.serverTimestamp()
                    )
                }
            }
    }

    private fun rebuildLists() {
        val uid = currentUid ?: return
        val allLinks = (outgoingLinks.values + incomingLinks.values).distinctBy { it.id }
        familyMembers.clear()
        invitations.clear()

        for (link in allLinks) {
            when {
                link.status == "accepted" -> familyMembers += createFamilyMember(link, uid)
                link.status == "pending" && link.requestedBy == uid -> {
                    familyMembers += createFamilyMember(link, uid)
                }
                link.status == "pending" && link.addresseeUid == uid -> {
                    invitations += Invitation(
                        link.id,
                        link.requestedBy,
                        link.requestedByName,
                        link.requestedByEmail
                    )
                }
            }
        }

        syncLocationListeners()
        familyAdapter.submitList(familyMembers.toList())
        invitationAdapter.submitList(invitations.toList())
        updateMapPreview()
        textRecentActivity.text = if (familyMembers.isEmpty() && invitations.isEmpty()) {
            "No recent activity yet"
        } else {
            "${familyMembers.size} family members • ${invitations.size} pending invitations"
        }
        labelInvitations.visibility = if (invitations.isEmpty()) View.GONE else View.VISIBLE
        textEmptyFamily.visibility = if (familyMembers.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun createFamilyMember(link: FamilyLink, uid: String): FamilyMember {
        val outgoing = link.requestedBy == uid
        val email = if (outgoing) link.addresseeEmail else link.requestedByEmail
        val name = if (outgoing) link.addresseeName else link.requestedByName
        return FamilyMember(
            linkId = link.id,
            uid = FamilyLinkUtils.otherUid(link.requestedBy, link.addresseeUid, uid),
            name = name.ifBlank { email },
            email = email,
            status = link.status
        )
    }

    private fun updateMapPreview() {
        mapPreview.setMembers(
            familyMembers.filter { it.status == "accepted" && it.location?.sharingEnabled == true }
        )
    }

    private fun updateHistory() {
        val entries = LocationHistory.load(this)
        textHistory.text = if (entries.isEmpty()) {
            "No location history yet"
        } else {
            entries.take(10).joinToString("\n\n") { entry ->
                val date = DateFormat.getDateTimeInstance().format(Date(entry.timestamp))
                "$date\n${entry.latitude}, ${entry.longitude}"
            }
        }
    }

    private fun syncLocationListeners() {
        val desiredProfileUids = familyMembers.map { it.uid }.toSet()
        profileListeners.keys.filter { it !in desiredProfileUids }.forEach { uid ->
            profileListeners.remove(uid)?.remove()
        }
        for (uid in desiredProfileUids) {
            if (profileListeners.containsKey(uid)) continue
            val registration = db.collection("users").document(uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) return@addSnapshotListener
                    val member = familyMembers.firstOrNull { it.uid == uid } ?: return@addSnapshotListener
                    val profileName = snapshot?.getString("displayName")
                    if (!profileName.isNullOrBlank()) member.name = profileName
                    val profileEmail = snapshot?.getString("email")
                    if (!profileEmail.isNullOrBlank() && member.email.isBlank()) member.email = profileEmail
                    member.photoData = snapshot?.getString("photoData")
                    member.phoneNumber = snapshot?.getString("phoneNumber")
                    familyAdapter.submitList(familyMembers.toList())
                    updateMapPreview()
                }
            profileListeners[uid] = registration
        }

        val desiredUids = familyMembers
            .filter { it.status == "accepted" }
            .map { it.uid }
            .toSet()

        locationListeners.keys.filter { it !in desiredUids }.forEach { uid ->
            locationListeners.remove(uid)?.remove()
        }

        for (uid in desiredUids) {
            if (locationListeners.containsKey(uid)) continue
            val registration = db.collection("locations").document(uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) return@addSnapshotListener
                    val member = familyMembers.firstOrNull { it.uid == uid } ?: return@addSnapshotListener
                    member.location = snapshot?.toLocationInfo()
                    familyAdapter.submitList(familyMembers.toList())
                    updateMapPreview()
                }
            locationListeners[uid] = registration
        }
    }

    private fun addFamilyMember() {
        val email = editAddEmail.text?.toString()?.trim()?.lowercase() ?: ""
        if (email.isBlank()) {
            editAddEmail.error = "Email is required"
            return
        }
        val currentUser = auth.currentUser ?: return
        setLoading(true)
        db.collection("users")
            .whereEqualTo("email", email)
            .limit(1)
            .get()
            .addOnSuccessListener { result ->
                val target = result.documents.firstOrNull()
                if (target == null) {
                    failLoading("No account exists for this email")
                    return@addOnSuccessListener
                }
                val targetUid = target.id
                if (targetUid == currentUser.uid) {
                    failLoading("You cannot invite yourself")
                    return@addOnSuccessListener
                }
                val existing = (outgoingLinks.values + incomingLinks.values).firstOrNull { link ->
                    (link.requestedBy == currentUser.uid && link.addresseeUid == targetUid) ||
                        (link.requestedBy == targetUid && link.addresseeUid == currentUser.uid)
                }
                if (existing != null && existing.status in listOf("pending", "accepted")) {
                    failLoading("An invitation or connection already exists")
                    return@addOnSuccessListener
                }
                if (existing != null &&
                    (existing.requestedBy != currentUser.uid || existing.addresseeUid != targetUid)
                ) {
                    failLoading("A previous invitation exists for this account")
                    return@addOnSuccessListener
                }

                val data = hashMapOf<String, Any>(
                    "memberIds" to listOf(currentUser.uid, targetUid),
                    "requestedBy" to currentUser.uid,
                    "addresseeUid" to targetUid,
                    "status" to "pending",
                    "requestedByName" to (currentUser.displayName ?: currentUser.email ?: "Family member"),
                    "requestedByEmail" to (currentUser.email ?: ""),
                    "addresseeName" to (target.getString("displayName") ?: target.getString("email") ?: "Family member"),
                    "addresseeEmail" to (target.getString("email") ?: email),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val request = if (existing == null) {
                    data["createdAt"] = FieldValue.serverTimestamp()
                    db.collection("familyLinks")
                        .document(FamilyLinkUtils.linkId(currentUser.uid, targetUid))
                        .set(data)
                } else {
                    db.collection("familyLinks").document(existing.id).update(
                        "status",
                        "pending",
                        "updatedAt",
                        FieldValue.serverTimestamp()
                    )
                }
                request.addOnSuccessListener {
                    editAddEmail.text?.clear()
                    setLoading(false)
                    Toast.makeText(this, "Invitation sent", Toast.LENGTH_SHORT).show()
                }
                    .addOnFailureListener { failLoading(it) }
            }
            .addOnFailureListener { failLoading(it) }
    }

    private fun respondToInvitation(invitation: Invitation, accept: Boolean) {
        setLoading(true)
        db.collection("familyLinks").document(invitation.linkId)
            .update(
                "status",
                if (accept) "accepted" else "declined",
                "updatedAt",
                FieldValue.serverTimestamp()
            )
            .addOnSuccessListener {
                setLoading(false)
                Toast.makeText(
                    this,
                    if (accept) "Invitation accepted" else "Invitation declined",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .addOnFailureListener { failLoading(it) }
    }

    private fun sendRing(member: FamilyMember) {
        if (member.status != "accepted") return
        val currentUser = auth.currentUser ?: return
        val data = hashMapOf<String, Any>(
            "targetUid" to member.uid,
            "fromUid" to currentUser.uid,
            "fromName" to (currentUser.displayName ?: currentUser.email ?: "Family member"),
            "status" to "pending",
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("ringRequests").add(data)
            .addOnSuccessListener {
                Toast.makeText(
                    this,
                    "Ring sent to ${member.name}. Free version alerts while the app is open.",
                    Toast.LENGTH_LONG
                ).show()
            }
            .addOnFailureListener { showError(it) }
    }

    private fun confirmRemove(member: FamilyMember) {
        AlertDialog.Builder(this)
            .setTitle("Remove ${member.name}?")
            .setMessage("This will stop location sharing between you.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Remove") { _, _ -> removeMember(member) }
            .show()
    }

    private fun removeMember(member: FamilyMember) {
        db.collection("familyLinks").document(member.linkId)
            .update("status", "revoked", "updatedAt", FieldValue.serverTimestamp())
            .addOnSuccessListener {
                Toast.makeText(this, "Member removed", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { showError(it) }
    }

    @SuppressLint("MissingPermission")
    private fun setSafeZone() {
        if (!hasLocationPermission()) {
            requestLocationAccess()
            return
        }
        val user = auth.currentUser ?: return
        val location = LocationServices.getFusedLocationProviderClient(this).getLastLocation()
        location.addOnSuccessListener { current ->
            if (current == null) {
                Toast.makeText(this, "Current location is unavailable", Toast.LENGTH_SHORT).show()
                return@addOnSuccessListener
            }
            val data = hashMapOf<String, Any>(
                "safeZoneLatitude" to current.latitude,
                "safeZoneLongitude" to current.longitude,
                "safeZoneRadius" to 100.0,
                "safeZoneUpdatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(user.uid).update(data)
                .addOnSuccessListener { loadSafeZone() }
                .addOnFailureListener { showError(it) }
        }.addOnFailureListener { showError(it) }
    }

    @SuppressLint("MissingPermission")
    private fun loadSafeZone() {
        val user = auth.currentUser ?: return
        db.collection("users").document(user.uid).get().addOnSuccessListener { document ->
            val latitude = document.getDouble("safeZoneLatitude") ?: return@addOnSuccessListener
            val longitude = document.getDouble("safeZoneLongitude") ?: return@addOnSuccessListener
            val radius = document.getDouble("safeZoneRadius") ?: 100.0
            LocationServices.getFusedLocationProviderClient(this).getLastLocation()
                .addOnSuccessListener { current ->
                    val status = if (current == null) {
                        "Safe zone saved"
                    } else {
                        val results = FloatArray(1)
                        Location.distanceBetween(
                            latitude,
                            longitude,
                            current.latitude,
                            current.longitude,
                            results
                        )
                        if (results[0] <= radius.toFloat()) {
                            "Inside safe zone (${results[0].toInt()} m)"
                        } else {
                            "Outside safe zone (${results[0].toInt()} m)"
                        }
                    }
                    textSafeZoneStatus.text = "$status\n$latitude, $longitude (${radius.toInt()} m)"
                }
        }
    }

    private fun showMemberDetails(member: FamilyMember) {
        val location = member.location
        val details = buildString {
            append("Email: ${member.email}")
            if (!member.phoneNumber.isNullOrBlank()) append("\nPhone: ${member.phoneNumber}")
            if (location != null) {
                append("\nLast known location: ${location.latitude}, ${location.longitude}")
                append("\nAccuracy: ${location.accuracy} m")
                location.updatedAt?.let { append("\nUpdated: ${DateFormat.getDateTimeInstance().format(it)}") }
                location.batteryLevel?.let { append("\nBattery: $it%") }
            } else {
                append("\nLocation unavailable")
            }
        }
        AlertDialog.Builder(this)
            .setTitle(member.name)
            .setMessage(details)
            .setNegativeButton("Call") { _, _ -> callMember(member) }
            .setPositiveButton("Remove") { _, _ -> confirmRemove(member) }
            .setNeutralButton("Close", null)
            .show()
    }

    private fun callFamily() {
        val member = familyMembers.firstOrNull { !it.phoneNumber.isNullOrBlank() }
        if (member != null) {
            callMember(member)
        } else {
            Toast.makeText(this, "No family phone number saved", Toast.LENGTH_SHORT).show()
        }
    }

    private fun callMember(member: FamilyMember) {
        val phone = member.phoneNumber?.trim().orEmpty()
        if (phone.isBlank()) {
            Toast.makeText(this, "No phone number saved for ${member.name}", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No dialer available", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openMaps(member: FamilyMember) {
        val location = member.location ?: return
        if (!location.sharingEnabled) return
        val label = Uri.encode(member.name.ifBlank { member.email })
        val geoUri = Uri.parse(
            "geo:${location.latitude},${location.longitude}?q=" +
                "${location.latitude},${location.longitude}($label)"
        )
        val webUri = Uri.parse(
            "https://maps.google.com/?q=${location.latitude},${location.longitude}($label)"
        )
        try {
            startActivity(Intent(Intent.ACTION_VIEW, geoUri))
        } catch (_: ActivityNotFoundException) {
            startActivity(Intent(Intent.ACTION_VIEW, webUri))
        }
    }

    private fun requestLocationAccess() {
        if (!hasLocationPermission()) {
            requestPermissions(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ),
                REQUEST_LOCATION
            )
        } else {
            requestBackgroundLocationIfNeeded()
        }
    }

    private fun requestBackgroundLocationIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
                REQUEST_BACKGROUND_LOCATION
            )
        } else {
            startLocationSharing()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            REQUEST_LOCATION -> {
                if (hasLocationPermission()) {
                    requestBackgroundLocationIfNeeded()
                } else {
                    resetSharingSwitch("Location permission is required to share your location")
                }
            }
            REQUEST_BACKGROUND_LOCATION -> {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                    ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_BACKGROUND_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    startLocationSharing()
                } else {
                    resetSharingSwitch("Background location permission is required for continuous sharing")
                }
            }
            REQUEST_HIGH_ACCURACY_PERMISSION -> {
                if (hasFineLocationPermission()) {
                    applyHighAccuracyMode(true)
                    updateHighAccuracySwitch()
                } else {
                    updateHighAccuracySwitch()
                    Toast.makeText(
                        this,
                        "Precise location permission is required for high accuracy",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
        }
    }

    private fun startLocationSharing() {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHARING, true)
            .apply()
        val intent = Intent(this, LocationForegroundService::class.java)
            .setAction(LocationForegroundService.ACTION_START)
        ContextCompat.startForegroundService(this, intent)
        updateSharingSwitch()
        Toast.makeText(this, "Live location sharing started", Toast.LENGTH_SHORT).show()
    }

    private fun stopLocationSharing() {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHARING, false)
            .apply()
        stopService(Intent(this, LocationForegroundService::class.java))
        auth.currentUser?.uid?.let { uid ->
            db.collection("locations").document(uid).delete()
        }
        updateSharingSwitch()
    }

    private fun resetSharingSwitch(message: String) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHARING, false)
            .apply()
        updateSharingSwitch()
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun updateSharingSwitch() {
        updatingSwitch = true
        switchSharing.isChecked = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .getBoolean(KEY_SHARING, false)
        updatingSwitch = false
    }

    private fun applyHighAccuracyMode(enabled: Boolean) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HIGH_ACCURACY, enabled)
            .apply()
        Toast.makeText(
            this,
            if (enabled) "High accuracy mode enabled" else "Normal battery-saving mode enabled",
            Toast.LENGTH_SHORT
        ).show()
        if (getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getBoolean(KEY_SHARING, false)
        ) {
            val intent = Intent(this, LocationForegroundService::class.java)
                .setAction(LocationForegroundService.ACTION_START)
            ContextCompat.startForegroundService(this, intent)
        }
    }

    private fun setHighAccuracySwitch(checked: Boolean) {
        updatingSwitch = true
        switchHighAccuracy.isChecked = checked
        updatingSwitch = false
    }

    private fun updateHighAccuracySwitch() {
        setHighAccuracySwitch(
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getBoolean(KEY_HIGH_ACCURACY, false)
        )
    }

    private fun hasFineLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun setLoading(loading: Boolean) {
        progress.visibility = if (loading) View.VISIBLE else View.GONE
        buttonAddMember.isEnabled = !loading
    }

    private fun failLoading(message: String) {
        setLoading(false)
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun failLoading(error: Exception) {
        setLoading(false)
        showError(error)
    }

    private fun showError(error: Exception) {
        Toast.makeText(
            this,
            error.localizedMessage ?: "Something went wrong",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun clearListeners() {
        outgoingListener?.remove()
        incomingListener?.remove()
        ringListener?.remove()
        outgoingListener = null
        incomingListener = null
        ringListener = null
        seenRingIds.clear()
        locationListeners.values.forEach { it.remove() }
        locationListeners.clear()
        profileListeners.values.forEach { it.remove() }
        profileListeners.clear()
        outgoingLinks.clear()
        incomingLinks.clear()
    }

    private fun openAuth() {
        startActivity(Intent(this, AuthActivity::class.java))
        finish()
    }

    private fun DocumentSnapshot.toFamilyLink(): FamilyLink? {
        return FamilyLink(
            id = id,
            requestedBy = getString("requestedBy") ?: return null,
            addresseeUid = getString("addresseeUid") ?: return null,
            status = getString("status") ?: return null,
            requestedByName = getString("requestedByName") ?: "",
            requestedByEmail = getString("requestedByEmail") ?: "",
            addresseeName = getString("addresseeName") ?: "",
            addresseeEmail = getString("addresseeEmail") ?: ""
        )
    }

    private fun DocumentSnapshot.toLocationInfo(): LocationInfo? {
        if (!exists()) return null
        val latitude = (get("latitude") as? Number)?.toDouble() ?: return null
        val longitude = (get("longitude") as? Number)?.toDouble() ?: return null
        return LocationInfo(
            latitude = latitude,
            longitude = longitude,
            accuracy = (get("accuracy") as? Number)?.toFloat() ?: 0f,
            updatedAt = getDate("timestamp"),
            sharingEnabled = getBoolean("sharingEnabled") ?: false,
            batteryLevel = (get("batteryLevel") as? Number)?.toInt()
        )
    }

    companion object {
        private const val PREFS_NAME = LocationSettings.PREFS_NAME
        private const val KEY_SHARING = LocationSettings.KEY_SHARING
        private const val KEY_HIGH_ACCURACY = LocationSettings.KEY_HIGH_ACCURACY
        private const val REQUEST_LOCATION = 2001
        private const val REQUEST_BACKGROUND_LOCATION = 2002
        private const val REQUEST_NOTIFICATIONS = 2003
        private const val REQUEST_HIGH_ACCURACY_PERMISSION = 2004
    }
}
