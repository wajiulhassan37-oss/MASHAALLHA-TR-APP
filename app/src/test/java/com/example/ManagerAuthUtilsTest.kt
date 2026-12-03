package com.example

import com.example.auth.ManagerAuthUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ManagerAuthUtilsTest {

    @Test
    fun normalizeMobile_handlesPakistanFormatsConsistently() {
        assertEquals("03001234567", ManagerAuthUtils.normalizeMobile("03001234567"))
        assertEquals("03001234567", ManagerAuthUtils.normalizeMobile("0300-1234567"))
        assertEquals("03001234567", ManagerAuthUtils.normalizeMobile("+92 300 1234567"))
        assertEquals("03001234567", ManagerAuthUtils.normalizeMobile("00923001234567"))
        assertEquals("03001234567", ManagerAuthUtils.normalizeMobile("3001234567"))
        assertTrue(ManagerAuthUtils.isValidMobile("03001234567"))
        assertFalse(ManagerAuthUtils.isValidMobile("12345"))
    }

    @Test
    fun computeLoginToken_isDeterministic64HexAndPasswordSensitive() {
        val t1 = ManagerAuthUtils.computeLoginToken("03001234567", "secret123")
        val t2 = ManagerAuthUtils.computeLoginToken("03001234567", "secret123")
        val t3 = ManagerAuthUtils.computeLoginToken("03001234567", "secret124")

        assertEquals(64, t1.length)
        assertEquals(t1, t2)
        assertNotEquals(t1, t3)
        assertTrue(t1.matches(Regex("^[a-f0-9]{64}$")))
    }

    @Test
    fun verifyAdminPassword_matchesExpectedPasscodeOnly() {
        assertTrue(ManagerAuthUtils.verifyAdminPassword("waji1234"))
        assertFalse(ManagerAuthUtils.verifyAdminPassword(""))
        assertFalse(ManagerAuthUtils.verifyAdminPassword("waji123"))
        assertFalse(ManagerAuthUtils.verifyAdminPassword("WAJI1234"))
        assertFalse(ManagerAuthUtils.verifyAdminPassword("wrongpass"))
    }
}
