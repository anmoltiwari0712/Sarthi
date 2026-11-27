package `in`.sarthi.guide

import org.junit.Assert.assertEquals
import org.junit.Test

class TrialPrivacyTest {
    @Test fun masksIdentifiersAndSensitiveDestinations() {
        listOf("name@example.com", "code 9281", "खाता १२३४", "Saved passwords", "https://example.org").forEach {
            assertEquals("", cleanLabel(it))
        }
    }
    @Test fun keepsOrdinaryVisibleControlsAndLimitsLength() {
        assertEquals("ஒலி", cleanLabel("  ஒலி "))
        assertEquals(64, cleanLabel("a".repeat(100)).length)
    }
}
