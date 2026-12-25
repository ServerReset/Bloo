package com.bloo.bluelink.widget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** How often the widgets are really redrawn, counted on a fake sink. */
@RunWith(RobolectricTestRunner::class)
class WidgetUpdatesTest {
    private class FakeSink : WidgetSink {
        var widgets = mapOf(1 to "a", 2 to "b")
        val draws = mutableListOf<Int>()
        var passes = 0
        var running = 0
        var mostRunning = 0
        var failing = false
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun placed() = widgets.also { passes++ }

        override suspend fun draw(id: Int) {
            mostRunning = maxOf(mostRunning, ++running)
            try {
                gate?.await()
                check(!failing)
                draws += id
            } finally {
                running--
            }
        }
    }

    private val store = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("drawn", Context.MODE_PRIVATE)
    private val sink = FakeSink()
    private val updates = WidgetUpdates(sink, store)

    @Test
    fun onlyAChangedWidgetIsDrawn() = runBlocking {
        updates.update()
        updates.update()
        assertEquals(listOf(1, 2), sink.draws)
        sink.widgets = mapOf(1 to "a", 2 to "c")
        updates.update()
        assertEquals(listOf(1, 2, 2), sink.draws)
    }

    @Test
    fun aNewProcessDrawsNothingThatIsAlreadyShown() = runBlocking {
        updates.update()
        WidgetUpdates(sink, store).update()
        assertEquals(listOf(1, 2), sink.draws)
    }

    @Test
    fun aWidgetTheSystemDrewIsDrawnAgain() = runBlocking {
        updates.update()
        updates.forget(intArrayOf(2))
        updates.update()
        assertEquals(listOf(1, 2, 2), sink.draws)
    }

    @Test
    fun aFailedDrawIsTriedAgain() = runBlocking {
        sink.failing = true
        updates.update()
        sink.failing = false
        updates.update()
        assertEquals(listOf(1, 2), sink.draws)
    }

    @Test
    fun nothingIsDrawnWhileNoWidgetIsPlaced() = runBlocking {
        sink.widgets = emptyMap()
        updates.update()
        assertEquals(emptyList<Int>(), sink.draws)
    }

    @Test
    fun callsDuringAPassShareOneFollowingPass() = runBlocking {
        val gate = CompletableDeferred<Unit>().also { sink.gate = it }
        launch { updates.update() }
        yield()
        sink.widgets = mapOf(1 to "c", 2 to "b")
        repeat(5) { launch { updates.update() } }
        yield()
        gate.complete(Unit)
        coroutineContext[kotlinx.coroutines.Job]!!.children.forEach { it.join() }
        assertEquals(2, sink.passes)
        assertEquals(1, sink.mostRunning)
        assertEquals(listOf(1, 2, 1), sink.draws)
    }
}
