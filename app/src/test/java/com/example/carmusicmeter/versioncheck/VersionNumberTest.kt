package com.example.carmusicmeter.versioncheck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionNumberTest {

    @Test
    fun `равные номера не новее друг друга`() {
        val left = VersionNumber.parse("1.2.0")
        val right = VersionNumber.parse("v1.2.0")
        assertEquals(left, right)
        assertFalse(left!!.newerThan(right!!))
        assertFalse(right.newerThan(left))
    }

    @Test
    fun `более новый номер строго больше`() {
        val current = VersionNumber.parse("0.2.1")!!
        val published = VersionNumber.parse("v0.3.0")!!
        assertTrue(published.newerThan(current))
        assertFalse(current.newerThan(published))
        assertEquals("0.3.0", published.toString())
    }

    @Test
    fun `неразбираемая строка не становится номером`() {
        assertNull(VersionNumber.parse(""))
        assertNull(VersionNumber.parse("1.2"))
        assertNull(VersionNumber.parse("1.2.3-beta"))
        assertNull(VersionNumber.parse("vv1.2.0"))
        assertNull(VersionNumber.parse("v"))
    }
}
