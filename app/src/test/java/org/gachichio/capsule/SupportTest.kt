package org.gachichio.capsule

import org.gachichio.capsule.data.Bech32m
import org.gachichio.capsule.data.Support
import org.junit.Assert.*
import org.junit.Test

/** builder §6.1: values present, address checksum valid, and a typo fails. */
class SupportTest {
    @Test fun valuesPresent() {
        listOf(Support.PAYSTACK_URL, Support.LIGHTNING, Support.BTC_TAPROOT, Support.SIGN_OFF_NAME, Support.SIGN_OFF_URL).forEach { assertTrue(it.isNotBlank()) }
        assertTrue(Support.PAYSTACK_URL.startsWith("https://")); assertTrue(Support.SIGN_OFF_URL.startsWith("https://"))
    }
    @Test fun taprootChecksum() = assertTrue(Bech32m.isValid(Support.BTC_TAPROOT))
    @Test fun typoFails() = assertFalse(Bech32m.isValid(Support.BTC_TAPROOT.dropLast(1) + "7"))
    @Test fun taprootPrefix() = assertTrue(Support.BTC_TAPROOT.startsWith("bc1p"))
}
