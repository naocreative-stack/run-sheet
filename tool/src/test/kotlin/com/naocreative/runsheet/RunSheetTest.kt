package com.naocreative.runsheet

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RunSheetTest {
    private val welcome = Cue("a", 600, "Welcome", "Mic one")
    private val worship = Cue("b", 605, "Worship")
    private val notices = Cue("c", 625, "Notices")
    private val talk = Cue("d", 630, "Talk")
    private val close = Cue("e", 660, "Close")
    private val ready = RunSheet(listOf(welcome, worship, notices, talk, close))

    @Test
    fun handlesBothEndsAndAllowsBackFromFinished() {
        assertEquals(ready, ready.back())
        assertEquals(RunSheet(), RunSheet().advance())
        assertEquals(welcome, ready.next)
        assertEquals(ready, ready.advance().back())
        val last = (1..5).fold(ready) { sheet, _ -> sheet.advance() }
        assertEquals(close, last.current)
        assertNull(last.next)
        val finished = last.advance()
        assertTrue(finished.isFinished)
        assertEquals(finished, finished.advance())
        assertEquals(last, finished.back())
        assertEquals(ready, finished.prepareNewRun())
    }

    @Test
    fun delaysAreCumulativeAndRestoringPreservesCompletedTimes() {
        val delayed = ready.advance().delay(5).advance().delay(3)
        assertEquals(listOf(5L, 8L, 8L, 8L, 8L), delayed.cues.map { it.delayMinutes })
        assertEquals("10:13", delayed.current?.scheduledTime)
        assertEquals(605, delayed.current?.plannedMinute)
        val restored = delayed.restorePlannedTimes()
        assertEquals(listOf(5L, 0L, 0L, 0L, 0L), restored.cues.map { it.delayMinutes })
        assertEquals(welcome.copy(delayMinutes = 5), restored.back().current)
    }

    @Test
    fun savedStateRoundTripsAndNewRunResetsSchedules() {
        val inProgress = ready.advance().advance().delay(12)
        val reopened = Json.decodeFromString<RunSheet>(Json.encodeToString(inProgress))
        assertEquals(inProgress, reopened)
        assertEquals("10:17", reopened.current?.scheduledTime)
        assertEquals("10:37", reopened.next?.scheduledTime)
        val finished = (1..4).fold(reopened) { sheet, _ -> sheet.advance() }
        assertEquals(ready, finished.prepareNewRun())
    }

    @Test
    fun editsOrderingAndDeletionOnlyWhileReady() {
        val edited = ready.deleteCue(notices.id).moveCue(worship.id, -1)
            .saveCue(welcome.copy(title = "Opening"))
        assertEquals(listOf("Worship", "Opening", "Talk", "Close"), edited.cues.map { it.title })
        assertEquals(edited, edited.moveCue(worship.id, -1))
        val started = edited.advance()
        assertEquals(started, started.deleteCue(worship.id))
        assertEquals(started, started.moveCue(worship.id, 1))
        assertEquals(started, started.saveCue(notices))
    }

    @Test
    fun jumpingChangesOnlyTheCurrentPosition() {
        val running = ready.advance().delay(5).advance().delay(3)
        val jumped = running.goToCue(talk.id)
        assertEquals(talk.id, jumped.current?.id)
        assertEquals("10:38 · planned 10:30", jumped.current?.timingLabel)
        assertEquals(running.cues, jumped.cues)
        assertEquals("10:05 · planned 10:00", jumped.goToCue(welcome.id).current?.timingLabel)
        assertEquals(jumped, jumped.goToCue("missing"))
        assertEquals(ready, ready.goToCue(talk.id))
        assertEquals("10:30", talk.timingLabel)
    }

    @Test
    fun validates24HourTimeAndFormatsMidnightRollover() {
        assertEquals(542, parseTime("9:02"))
        assertNull(parseTime("24:00"))
        assertNull(parseTime("09:60"))
        assertNull(parseTime("9:2"))
        assertEquals("00:05 (+1d)", Cue("late", 1435, "Close", delayMinutes = 10).scheduledTime)
    }
}
