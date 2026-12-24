package com.wedding.guestbook

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinTest {
    @Test
    fun defaultAndCustomPin() {
        assertTrue(Pin.matches("1234", null))
        val stored = Pin.hash("987654")
        assertTrue(Pin.matches("987654", stored))
        assertFalse(Pin.matches("1234", stored))
        assertFalse(Pin.isValidFormat("12a4"))
        assertFalse(Pin.isValidFormat("123"))
    }
}
