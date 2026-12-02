package com.example.zenith.ui.theme

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

// DesignTokensTest covers the theme; this catches font sizes written straight into a screen.
// Nothing in the app may be smaller than 12 sp.
class NoSmallTextLiteralsTest {

    @Test
    fun noFontSizeLiteralBelowTwelveSp() {
        val literal = Regex("""fontSize\s*=\s*(\d+(?:\.\d+)?)\.sp""")
        val sources = File("src/main/java")
        assertTrue("source folder not found from ${File(".").absolutePath}", sources.isDirectory)
        val offenders = sources.walk().filter { it.extension == "kt" }.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line ->
                literal.find(line)?.groupValues?.get(1)?.toFloat()
                    ?.takeIf { it < 12f }
                    ?.let { "${file.name}:${i + 1} is $it sp" }
            }
        }.toList()
        assertTrue(offenders.joinToString("\n"), offenders.isEmpty())
    }
}
