package com.bloo.bluelink.ui.strings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResolveLanguageTest {
    @Test
    fun explicitPreferenceWins() {
        assertEquals(Language.SPANISH, resolveLanguage("es", "en"))
        assertEquals(Language.ENGLISH, resolveLanguage("en", "es"))
    }

    @Test
    fun systemFollowsDeviceLocale() {
        assertEquals(Language.SPANISH, resolveLanguage("system", "es"))
        assertEquals(Language.SPANISH, resolveLanguage("system", "es-MX"))
        assertEquals(Language.ENGLISH, resolveLanguage("system", "fr"))
        assertEquals(Language.ENGLISH, resolveLanguage("system", "en"))
    }

    @Test
    fun unknownPreferenceFallsBackToSystem() {
        assertEquals(Language.SPANISH, resolveLanguage("xx", "es"))
        assertEquals(Language.ENGLISH, resolveLanguage("", "de"))
    }

    @Test
    fun spanishRecordIsComplete() {
        // Every field shipped non-blank: a missing translation must fail here, not on screen.
        fun fields(s: BlooStrings) = listOf(
            s.welcomeTitle, s.welcomeSubtitle,
            s.tipLiveStatusTitle, s.tipLiveStatusDesc, s.tipClimateTitle, s.tipClimateDesc,
            s.tipLockTitle, s.tipLockDesc, s.tipFindTitle, s.tipFindDesc,
            s.tipWidgetsTitle, s.tipWidgetsDesc, s.tipCarsTitle, s.tipCarsDesc,
            s.nextDismiss, s.nextDone, s.nextEnter, s.nextGetStarted, s.nextNext,
            s.languageTitle, s.languageSystem,
        )
        assertTrue(fields(StringsEs).all { it.isNotBlank() })
        assertTrue(fields(StringsEn).all { it.isNotBlank() })
    }
}
