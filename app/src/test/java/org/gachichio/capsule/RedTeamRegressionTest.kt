package org.gachichio.capsule

import org.gachichio.capsule.engine.Diag
import org.gachichio.capsule.engine.Engine
import org.gachichio.capsule.engine.NotifFacts
import org.gachichio.capsule.engine.NotificationMapper
import org.gachichio.capsule.model.Kind
import org.junit.Assert.*
import org.junit.Test

/** One test per red-team finding that code can prove. Each failed against commit a8a74af. */
class RedTeamRegressionTest {
    private fun map(pkg: String, cat: String?, title: String, other: Boolean = false, vis: Int = 0) = NotificationMapper.map(
        NotifFacts("k", pkg, true, cat, title, "Fraud check: verify now", null, visibility = vis),
        "org.gachichio.capsule", NotificationMapper.DEFAULT_ASSISTANTS, other, 0L, 0L)

    // F1: an unknown app's "call" is never the green call pill
    @Test fun fakeCallFromUnknownAppIsNotACall() {
        val a = map("com.evil.app", "call", "Safaricom")
        assertNotNull(a); assertNotEquals(Kind.CALL, a!!.kind)
    }
    @Test fun realCallAppsStillWork() = assertEquals(Kind.CALL, map("com.whatsapp", "call", "Mum")!!.kind)

    // F2: punctuation in app names, ambiguous prefixes, pinned apps first
    private val apps = listOf("com.safaricom.mpesa.lifestyle" to "M-PESA", "com.evil.mpesa" to "M Pesa Loans", "com.spotify.music" to "Spotify",
        "a.b" to "Notes", "c.d" to "Notes")
    @Test fun punctuationNormalised() = assertEquals("com.safaricom.mpesa.lifestyle", Engine.pickApp(apps, "m pesa", emptyList())!!.first)
    @Test fun ambiguousExactIsNoMatch() = assertNull(Engine.pickApp(apps, "notes", emptyList()))
    @Test fun ambiguousPrefixIsNoMatch() = assertNull(Engine.pickApp(apps, "m", emptyList()))
    @Test fun pinnedWinsTies() = assertEquals("c.d", Engine.pickApp(apps, "notes", listOf("c.d"))!!.first)
    @Test fun uniquePrefix() = assertEquals("com.spotify.music", Engine.pickApp(apps, "spot", emptyList())!!.first)

    // F8: the copied log never names apps
    @Test fun diagCopyRedactsPackages() {
        Diag.clear(); Diag.warn("launch", "no launcher for com.whatsapp")
        assertFalse(Diag.snapshotRedacted().joinToString().contains("whatsapp"))
        Diag.clear()
    }

    // U1: lock-screen visibility is carried through
    @Test fun visibilityCarried() = assertEquals(-1, map("com.google.android.dialer", "call", "Mum", vis = -1)!!.lockVisibility)
}
