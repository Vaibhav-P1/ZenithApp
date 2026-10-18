package com.example.zenith.domain.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class MonogramTest {

    @Test fun twoWordsGiveTheTwoFirstLetters() {
        assertEquals("VP", Monogram.of("Vaibhav Pandey"))
    }

    @Test fun moreThanTwoWordsUseTheFirstAndLast() {
        assertEquals("AC", Monogram.of("Ada King Countess"))
    }

    @Test fun oneWordGivesOneLetter() {
        assertEquals("V", Monogram.of("Vaibhav"))
    }

    @Test fun lettersAreUpperCased() {
        assertEquals("VP", Monogram.of("vaibhav pandey"))
    }

    @Test fun extraSpacesAreIgnored() {
        assertEquals("VP", Monogram.of("  vaibhav    pandey  "))
    }

    @Test fun aBlankOrMissingNameFallsBackToZ() {
        assertEquals("Z", Monogram.of(""))
        assertEquals("Z", Monogram.of("   "))
        assertEquals("Z", Monogram.of(null))
    }

    @Test fun anEmojiFirstCharacterIsNotSplitInHalf() {
        assertEquals("😀P", Monogram.of("😀 Pandey"))
    }

    @Test fun punctuationOnlyWordsAreSkipped() {
        assertEquals("VP", Monogram.of("Vaibhav - Pandey"))
    }
}
