package com.kmp.base.core.ui.resources

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Every string shown by the shared UI exists in every language, with the same placeholders. */
class TranslationParityTest {
    @Test
    fun everyTranslationIsComplete() {
        assertEquals(emptyList<String>(), translationProblems(File("src/commonMain/composeResources")))
    }

    // The app shell's own strings (relative to this module, which runs the check for both).
    @Test
    fun everyAppShellTranslationIsComplete() {
        assertEquals(emptyList<String>(), translationProblems(File("../../composeApp/src/commonMain/composeResources")))
    }

    @Test
    fun theCheckReportsWhatIsWrong() {
        val dir = kotlin.io.path
            .createTempDirectory("parity")
            .toFile()
        File(dir, "values").mkdirs()
        File(dir, "values/strings.xml").writeText(
            """<resources><string name="a">A</string><string name="b">Hi %1${'$'}s</string></resources>"""
        )
        File(dir, "values-vi").mkdirs()
        File(dir, "values-vi/strings.xml").writeText("""<resources><string name="b">Chào</string><string name="c">C</string></resources>""")

        assertEquals(
            listOf("values-vi: missing 'a'", "values-vi: 'c' is not in values/", "values-vi: 'b' has different placeholders"),
            translationProblems(dir),
        )
        dir.deleteRecursively()
    }
}
