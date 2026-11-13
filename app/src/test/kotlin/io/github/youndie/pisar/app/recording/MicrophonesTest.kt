package io.github.youndie.pisar.app.recording

import io.github.youndie.pisar.app.companion.ControlMessage
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal val builtIn = ControlMessage.Input("BuiltInMicrophoneDevice", "MacBook Pro Microphone", isDefault = true)
internal val jabra = ControlMessage.Input("AppleUSBAudioEngine:Jabra", "Jabra Evolve2")

/** The sheet's microphone through the companion (B-35), on a companion over pipes. */
class MicrophonesTest {
    @Test
    fun `the inputs come from a companion of their own, closed after the question`() {
        val companion = FakeCompanion(emptyList(), inputs = listOf(builtIn, jabra))
        assertEquals(listOf(builtIn, jabra), CompanionMicrophones { companion }.inputs())
        assertTrue(companion.destroyed)
    }

    @Test
    fun `a monitor hands on the chosen microphone's levels until it is closed`() {
        val companion = FakeCompanion(emptyList(), monitorLevels = listOf(0.25f, 0.5f))
        val levels = CopyOnWriteArrayList<Float>()
        val monitor = CompanionMicrophones { companion }.monitor(jabra.id) { levels += it }
        repeat(100) { if (levels.size < 2) Thread.sleep(10) }
        monitor.close()
        assertEquals(listOf(0.25f, 0.5f), levels)
        assertEquals(listOf(jabra.id), companion.monitored)
        assertTrue(companion.destroyed)
    }
}
