package io.github.ajilis.ccurestore

import io.github.ajilis.ccurestore.data.Formatting
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class FormattingTest {

    @Test
    fun androidVersions() {
        assertEquals("8.0", Formatting.androidVersion(26))
        assertEquals("9", Formatting.androidVersion(28))
        assertEquals("10", Formatting.androidVersion(29))
        assertEquals("12", Formatting.androidVersion(32))
        assertEquals("13", Formatting.androidVersion(33))
        assertEquals("15", Formatting.androidVersion(35))
    }

    @Test
    fun compactCounts() {
        val fr = Locale.FRANCE
        assertEquals("950", Formatting.compactCount(950, fr))
        assertEquals("1,2 k", Formatting.compactCount(1_234, fr))
        assertEquals("2 k", Formatting.compactCount(2_000, fr))
        assertEquals("22 k", Formatting.compactCount(22_010, fr))
        assertEquals("1.5 M", Formatting.compactCount(1_500_000, Locale.US))
    }

    @Test
    fun splitsValueAndUnit() {
        assertEquals("36" to "Mo", Formatting.splitValueUnit("36 Mo"))
        assertEquals("12,5" to "MB", Formatting.splitValueUnit("12,5 MB"))
        assertEquals("—" to "", Formatting.splitValueUnit("—"))
    }
}
