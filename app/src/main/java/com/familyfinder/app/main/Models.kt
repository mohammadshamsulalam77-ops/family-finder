package com.familyfinder.app.main

import java.util.Date

data class FamilyLink(
    val id: String,
    val requestedBy: String,
    val addresseeUid: String,
    val status: String,
    val requestedByName: String,
    val requestedByEmail: String,
    val addresseeName: String,
    val addresseeEmail: String
)

data class LocationInfo(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    val updatedAt: Date?,
    val sharingEnabled: Boolean,
    val batteryLevel: Int? = null
)

data class FamilyMember(
    val linkId: String,
    val uid: String,
    var name: String,
    var email: String,
    val status: String,
    var location: LocationInfo? = null,
    var photoData: String? = null,
    var phoneNumber: String? = null
)

data class Invitation(
    val linkId: String,
    val fromUid: String,
    val name: String,
    val email: String
)
