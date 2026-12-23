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

    @Test
    fun openWithTakesAReadableFileOfATakenType() {
        assertTrue(acceptsOpenWith("content://com.android.providers.downloads.documents/document/1", "application/json"))
        assertTrue(acceptsOpenWith("file:///sdcard/Download/bloo.json", "text/json"))
        assertFalse(acceptsOpenWith("content://x/1", "text/plain"))
        assertFalse(acceptsOpenWith("https://example.com/bloo.json", "application/json"))
        assertFalse(acceptsOpenWith(null, "application/json"))
    }
}
