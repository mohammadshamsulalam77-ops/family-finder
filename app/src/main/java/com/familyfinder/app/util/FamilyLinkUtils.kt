package com.familyfinder.app.util

object FamilyLinkUtils {
    fun linkId(firstUid: String, secondUid: String): String = "${firstUid}_${secondUid}"

    fun otherUid(requestedBy: String, addresseeUid: String, currentUid: String): String {
        return if (requestedBy == currentUid) addresseeUid else requestedBy
    }
}
