package com.bloo.bluelink.ui

import com.bloo.bluelink.data.PrefKeys
import com.bloo.bluelink.data.UiState
import com.bloo.bluelink.data.Vehicle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The automatic floor of the search index ([addCatalogReadOnlyEntries]): every searchable
 * catalog family the control entries did not already provide gets a read-only result, and
 * stored keys the catalog does not know at all are still findable by name — so coverage is
 * driven by what was actually built, never by a hand-kept claim list.
 *
 * Entry contents are composables and cannot run here; titles and haystacks are the contract.
 */
class SearchIndexFallbackTest {

    private val daisy = Vehicle(
        vin = "V1", regId = "r1", name = "Daisy", model = "IONIQ 5",
        generation = "5", brandIndicator = "H", isEv = true,
    )

    private fun fallback(
        prefs: Map<String, Any> = emptyMap(),
        covered: Set<String> = emptySet(),
        mode: String = "advanced",
        vehicles: List<Vehicle> = listOf(daisy),
    ): List<SearchEntry> {
        val entries = ArrayList<SearchEntry>()
        addCatalogReadOnlyEntries(entries, UiState(vehicles = vehicles), prefs, mode, covered)
        return entries
    }

    @Test fun uncoveredFamiliesAppearReadOnlyPerCar() {
        val entries = fallback()
        val titles = entries.map { it.title }
        assertTrue("Head-unit generation · Daisy" in titles, "platform_ has no control entry in this call: $titles")
        assertTrue("Powertrain · Daisy" in titles)
        assertTrue("Licence plate · Daisy" in titles)
    }

    @Test fun coveredFamiliesAreNotDuplicated() {
        val entries = fallback(covered = setOf("head_unit_", "ptrain_", "plate_"))
        val titles = entries.map { it.title }
        assertFalse(titles.any { it.startsWith("Head-unit generation") }, titles.toString())
        assertFalse(titles.any { it.startsWith("Powertrain") }, titles.toString())
        assertFalse(titles.any { it.startsWith("Licence plate") }, titles.toString())
        // ...while unrelated families still appear.
        assertTrue(titles.any { it.startsWith("Seat heat and cooling") }, titles.toString())
    }

    @Test fun advancedOnlyFamiliesRespectTheMode() {
        val simple = fallback(mode = "simple")
        assertFalse(simple.map { it.title }.any { it == "Temperature unit" })
        val advanced = fallback(mode = "advanced")
        assertTrue(advanced.map { it.title }.contains("Temperature unit"))
    }

    @Test fun unknownStoredKeysAreStillFindableByName() {
        val entries = fallback(prefs = mapOf("mystery_setting" to "dark", "flag_key" to true))
        val mystery = entries.singleOrNull { it.title == "Mystery setting" }
        assertTrue(mystery != null, "unknown keys get a humanised-name entry: ${entries.map { it.title }}")
        assertTrue("mystery_setting" in mystery.haystack)
        assertTrue(entries.map { it.title }.contains("Flag key"))
    }

    @Test fun catalogBookkeepingKeysStayHidden() {
        // onboarding_seen is catalog-known but untitled bookkeeping: familyOf resolves it, so the
        // unknown-key fallback must not surface it under a humanised name.
        val entries = fallback(prefs = mapOf(PrefKeys.ONBOARDING_SEEN to "1"))
        assertFalse(entries.map { it.title }.any { it.contains("Onboarding seen", ignoreCase = true) })
        assertEquals(
            true,
            entries.none { it.haystack.contains("onboarding_seen") },
        )
    }
}
