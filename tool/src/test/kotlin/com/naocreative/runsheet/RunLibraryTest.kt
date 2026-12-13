package com.naocreative.runsheet

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RunLibraryTest {
    private val order = RunSheet(listOf(Cue("welcome", 600, "Welcome", "Mic one")))

    @Test
    fun keepAwakeDefaultsOffForExistingSavedRunsAndPersistsWhenEnabled() {
        val oldJson = """{"runs":[],"selectedId":null}"""
        assertEquals(false, Json.decodeFromString<RunLibrary>(oldJson).keepScreenAwake)
        val library = RunLibrary(keepScreenAwake = true)
        assertEquals(library, Json.decodeFromString<RunLibrary>(Json.encodeToString(library)))
    }

    @Test
    fun migrationKeepsRunningOrderPositionAndDelay() {
        val active = order.advance().delay(7)
        val library = RunLibrary.fromSingleSheet(active)
        val reopened = Json.decodeFromString<RunLibrary>(Json.encodeToString(library))
        assertEquals("My running order", reopened.selectedRun?.name)
        assertEquals(active, reopened.selectedRun?.sheet)
    }

    @Test
    fun switchingRunsAndRenamingPreservesIndependentProgress() {
        val library = RunLibrary().create("service", "Sunday")
            .updateRun("service") { order.advance().delay(5) }
            .create("event", "Setup").rename("service", "Sunday morning")
        assertTrue(library.selectedRun?.sheet?.isReady == true)
        assertEquals(0, library.selectedRun?.sheet?.cues?.size)
        val service = library.open("service").selectedRun
        assertEquals("Sunday morning", service?.name)
        assertEquals("10:05", service?.sheet?.current?.scheduledTime)
        assertNull(library.close().selectedRun)
    }

    @Test
    fun duplicationCopiesThePlanAndDeletionOnlyRemovesTheChosenRun() {
        val library = RunLibrary().create("original", "Service")
            .updateRun("original") { order.advance().delay(5) }
            .duplicate("original", "copy1").duplicate("original", "copy2")
        assertEquals(listOf("Service copy 2", "Service copy", "Service"), library.runs.map { it.name })
        assertEquals(order, library.open("copy1").selectedRun?.sheet)
        assertEquals(5L, library.selectedRun?.sheet?.current?.delayMinutes)
        val remaining = library.delete("original")
        assertNull(remaining.selectedRun)
        assertEquals(listOf("copy2", "copy1"), remaining.runs.map { it.id })
    }
}
