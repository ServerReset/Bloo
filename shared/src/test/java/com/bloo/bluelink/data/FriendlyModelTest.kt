package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals

/** What a car is called: the account's model line, with a platform code turned into the name owners know. */
class FriendlyModelTest {
    @Test fun `known platform codes become model names`() {
        assertEquals("IONIQ 5", friendlyModel("NE1"))
        assertEquals("IONIQ 6", friendlyModel("CE"))
        assertEquals("IONIQ 9", friendlyModel("me"))
        assertEquals("EV6", friendlyModel("cv"))
        assertEquals("EV9", friendlyModel("MV"))
    }

    @Test fun `anything that is not a known code is returned as it came`() {
        assertEquals("EV9", friendlyModel("EV9"), "trailing digits are trimmed, but EV is no code")
        assertEquals("Sportage", friendlyModel("Sportage"))
        // As it came: the one caller (the account's paint read) already trims.
        assertEquals(" Sportage ", friendlyModel(" Sportage "))
        assertEquals("", friendlyModel(""))
    }

    @Test fun `a model line adds the friendly hint only when the account named no model`() {
        assertEquals("2024 IONIQ 5", modelWithName("2024", "NE1"), "a bare year gets the hint")
        assertEquals("EV6 GT", modelWithName("EV6 GT", "CV"), "the account already named it")
        assertEquals("2024", modelWithName("2024", null))
    }
}
