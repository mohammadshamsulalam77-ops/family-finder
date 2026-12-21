package com.familyfinder.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FamilyLinkUtilsTest {
    @Test
    fun linkIdPreservesRequesterOrder() {
        assertEquals("first_second", FamilyLinkUtils.linkId("first", "second"))
    }

    @Test
    fun otherUidReturnsAddresseeForRequester() {
        assertEquals("second", FamilyLinkUtils.otherUid("first", "second", "first"))
    }

    @Test
    fun otherUidReturnsRequesterForAddressee() {
        assertEquals("first", FamilyLinkUtils.otherUid("first", "second", "second"))
    }
}
