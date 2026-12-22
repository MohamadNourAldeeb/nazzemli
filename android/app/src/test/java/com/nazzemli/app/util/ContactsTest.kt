package com.nazzemli.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContactsTest {
    @Test fun samePhoneDifferentFormats() {
        assertEquals(Contacts.key("+963 944 123 456"), Contacts.key("0944123456"))
        assertEquals("963944123456", Contacts.international("0944 123 456"))
        assertEquals("971501123344", Contacts.international("+971 50 112 3344"))
        assertNull(Contacts.key("123"))
    }

    @Test fun personCardRoundTrip() {
        val c = PersonCard.Card("رامز خوري", "+963933555210", "مطور")
        assertEquals(c, PersonCard.decode("scan: " + PersonCard.encode(c)))
        assertNull(PersonCard.decode("NZT1:abc"))
    }
}
