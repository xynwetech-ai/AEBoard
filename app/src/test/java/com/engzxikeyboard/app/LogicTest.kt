package com.engzxikeyboard.app

import org.junit.Assert.*
import org.junit.Test

class LogicTest {
    @Test fun surrogatePairDeletedWhole() = assertEquals(2, Logic.lastGraphemeLength("a😀"))
    @Test fun wordDeleteKeepsPreviousWord() = assertEquals(6, Logic.lastWordLength("halo dunia "))
    @Test fun suggestionKeepsCapital() = assertTrue("Selamat" in Logic.suggest("Sel"))
    @Test fun swappedLettersCorrected() = assertEquals("yang", Logic.correct("yagn"))
    @Test fun knownWordUntouched() = assertNull(Logic.correct("yang"))
    @Test fun otpIsSensitive() = assertTrue(Logic.looksSensitive("482913"))
    @Test fun sentenceIsNotSensitive() = assertFalse(Logic.looksSensitive("besok kita rapat"))
    @Test fun doubleTapLocksShift() = assertEquals(Shift.LOCK, Logic.nextShift(Shift.ONCE, true))
}
