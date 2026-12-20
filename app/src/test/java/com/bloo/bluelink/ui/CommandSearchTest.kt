package com.bloo.bluelink.ui

import com.bloo.bluelink.data.CarCommandIds
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.ui.strings.StringsEn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The command palette's integration layer over [commandSearchScore] (pinned tier by tier in
 * CommandSearchScoreTest): availability by fleet, blank-query passthrough, AND-token matching
 * and relevance ordering over the real catalog.
 */
class CommandSearchTest {

    private val car = Vehicle(
        vin = "V1", regId = "r1", name = "Car", model = "IONIQ 5",
        generation = "5", brandIndicator = "H", isEv = true,
    )

    @Test fun noVehiclesNoCommandsEvenAppWideOnes() {
        assertTrue(getAvailableCommands(emptyList(), StringsEn).isEmpty())
        assertTrue(searchCommands("lock", emptyList(), strings = StringsEn).isEmpty())
    }

    @Test fun everyCatalogCommandIsAvailableToAFleetOfOne() {
        val available = getAvailableCommands(listOf(car), StringsEn)
        assertEquals(commandCatalog(StringsEn).map { it.id }, available.map { it.id })
    }

    @Test fun aBlankQueryReturnsTheWholeCatalogInOrder() {
        val all = getAvailableCommands(listOf(car), StringsEn)
        assertEquals(all.map { it.id }, searchCommands("", listOf(car), strings = StringsEn).map { it.id })
        assertEquals(all.map { it.id }, searchCommands("   ", listOf(car), strings = StringsEn).map { it.id })
    }

    @Test fun lockRanksLockItselfAheadOfUnlock() {
        val results = searchCommands("lock", listOf(car), strings = StringsEn)
        assertEquals(CarCommandIds.LOCK, results.first().id)
        assertEquals(setOf(CarCommandIds.LOCK, CarCommandIds.UNLOCK), results.map { it.id }.toSet())
    }

    @Test fun everyTokenMustMatch() {
        val both = searchCommands("lock car", listOf(car), strings = StringsEn)
        assertEquals(setOf(CarCommandIds.LOCK, CarCommandIds.UNLOCK), both.map { it.id }.toSet())
        assertEquals(CarCommandIds.LOCK, both.first().id)
        assertTrue(searchCommands("lock elephant", listOf(car), strings = StringsEn).isEmpty())
    }
}
