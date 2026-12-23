package com.bloo.bluelink.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.builtins.serializer
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A setting another device sends: held at once, kept as JSON, loaded once per process, with a legacy fallback. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PrefsMirrorTest {
    private lateinit var context: Context
    private val name = "mirror_test"

    @Before
    fun reset() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun prefs() = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    private fun mirror() = PrefsMirror(name, String.serializer(), initial = "initial")

    @Test
    fun `loads what the last process stored`() {
        assertTrue(mirror().apply(context, "sent"))
        val next = mirror() // a new process
        assertEquals("initial", next.value.value)
        next.load(context)
        assertEquals("sent", next.value.value)
    }

    @Test
    fun `loads once, then never again`() {
        mirror().apply(context, "sent")
        val m = mirror()
        m.load(context)
        prefs().edit().putString("json", "\"newer\"").commit()
        m.load(context)
        assertEquals("sent", m.value.value, "a second load must not re-read the disk")
    }

    @Test
    fun `a legacy key is read when nothing was stored`() {
        prefs().edit().putString("old", "from-v1").commit()
        val m = PrefsMirror(name, String.serializer(), initial = "initial", legacy = { it.getString("old", null) })
        m.load(context)
        assertEquals("from-v1", m.value.value)
    }

    @Test
    fun `a stored value that no longer parses is ignored`() {
        prefs().edit().putString("json", "not-json").commit()
        val m = mirror()
        m.load(context)
        assertEquals("initial", m.value.value)
    }

    @Test
    fun `apply ignores nothing sent and the same value`() {
        val m = mirror()
        assertFalse(m.apply(context, null))
        assertFalse(m.apply(context, "initial"), "the same value is not a change")
        assertEquals("initial", m.value.value)
        assertTrue(m.apply(context, "sent"))
        assertEquals("sent", m.value.value)
        assertFalse(m.apply(context, "sent"))
        assertEquals("sent", mirror().also { it.load(context) }.value.value, "and the change is on disk")
    }
}
