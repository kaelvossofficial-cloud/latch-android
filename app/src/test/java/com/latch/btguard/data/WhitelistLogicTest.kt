package com.latch.btguard.data

import com.latch.btguard.ui.LatchViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhitelistLogicTest {

    @Test
    fun trustedMacCheck_isCaseInsensitive() {
        val state = LatchSettingsState(
            trustedMacs = setOf("A4:C1:38:9F:20:1E")
        )
        assertTrue(state.isTrustedOrTempApproved("a4:c1:38:9f:20:1e"))
        assertFalse(state.isTrustedOrTempApproved("7C:9A:1D:44:B2:01"))
    }

    @Test
    fun tempApprovedMac_respectsExpirationWindow() {
        val now = 1_000_000L
        val state = LatchSettingsState(
            tempApprovedUntil = mapOf(
                "7C:9A:1D:44:B2:01" to (now + 60_000L),
                "D8:5B:2A:89:C3:14" to (now - 1_000L)
            )
        )
        assertTrue(state.isTrustedOrTempApproved("7c:9a:1d:44:b2:01", now))
        assertFalse(state.isTrustedOrTempApproved("D8:5B:2A:89:C3:14", now))
    }

    @Test
    fun macAddressRegex_validatesFormatStrictly() {
        assertTrue(LatchViewModel.MAC_REGEX.matches("A4:C1:38:9F:20:1E"))
        assertFalse(LatchViewModel.MAC_REGEX.matches("A4-C1-38-9F-20-1E"))
        assertFalse(LatchViewModel.MAC_REGEX.matches("NOT_A_MAC"))
    }
}
