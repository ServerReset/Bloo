package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What Bloo takes from a share or a drop: pictures and settings files, nothing else. */
class AcceptsShareTest {
    @Test
    fun picturesAndSettingsFilesAreTaken() {
        assertTrue(acceptsShare(listOf("image/png")))
        assertTrue(acceptsShare(listOf("image/*")))
        assertTrue(acceptsShare(listOf("application/json")))
        assertTrue(acceptsShare(listOf("text/json")))
        assertTrue(acceptsShare(listOf("text/plain", "image/jpeg")))
    }

    @Test
    fun anythingElseIsNot() {
        assertFalse(acceptsShare(emptyList()))
        assertFalse(acceptsShare(listOf("text/plain")))
        assertFalse(acceptsShare(listOf("application/pdf")))
    }
}
