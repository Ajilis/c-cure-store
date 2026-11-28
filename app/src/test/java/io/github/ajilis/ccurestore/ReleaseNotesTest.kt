package io.github.ajilis.ccurestore

import io.github.ajilis.ccurestore.data.ReleaseNotes
import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseNotesTest {

    @Test
    fun githubReleaseNotesBecomePlainText() {
        val markdown = """
            ## What's Changed
            * Translation: Update hu.json by @summoner001 in https://github.com/ImranR98/Obtainium/pull/3480
            * **Fix** crash with [large files](https://example.org/doc) and `null` values
            <!-- commentaire caché -->


            **Full Changelog**: https://github.com/ImranR98/Obtainium/compare/v1.7.4...v1.7.5
        """.trimIndent()
        val expected = """
            What's Changed
            • Translation: Update hu.json by @summoner001 in #3480
            • Fix crash with large files and null values

            Full Changelog: https://github.com/ImranR98/Obtainium/compare/v1.7.4...v1.7.5
        """.trimIndent()
        assertEquals(expected, ReleaseNotes.toPlainText(markdown))
    }

    @Test
    fun plainTextIsUnchanged() {
        val text = "- Corrections de bugs\n- Traductions"
        assertEquals("• Corrections de bugs\n• Traductions", ReleaseNotes.toPlainText(text))
    }
}
