package com.naocreative.runsheet

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RunSheetTransferTest {
    private val valid = """{"format":"run-sheet","version":1,"name":"Sunday","cues":[{"time":"9:04","title":"Welcome"}]}"""

    @Test
    fun validatesAndNormalizesTheTransfer() {
        val result = assertIs<TransferResult.Valid>(validateTransfer(valid.encodeToByteArray()))
        assertEquals("Sunday", result.run.name)
        assertEquals(9 * 60 + 4, result.run.sheet.next?.plannedMinute)
        assertEquals("", result.run.sheet.next?.note)
        val equivalent = valid.replace("9:04", "09:04").replace("Sunday", " Sunday ")
        val retry = assertIs<TransferResult.Valid>(validateTransfer(equivalent.encodeToByteArray()))
        assertEquals(result.fingerprint, retry.fingerprint)
    }

    @Test
    fun rejectsWrongFormatVersionTimeMalformedJsonAndOversizedFiles() {
        for (input in listOf(
            "{broken",
            valid.replace("run-sheet", "other"),
            valid.replace("\"version\":1", "\"version\":2"),
            valid.replace("9:04", "24:01"),
            valid.replace("Welcome", " "),
        )) {
            assertIs<TransferResult.Invalid>(validateTransfer(input.encodeToByteArray()))
        }
        assertIs<TransferResult.Invalid>(validateTransfer(ByteArray(MAX_IMPORT_BYTES + 1)))
        assertIs<TransferResult.Invalid>(validateTransfer(byteArrayOf(0xc3.toByte(), 0x28)))
    }

    @Test
    fun mixedBatchKeepsAnActiveRunAndCanonicalDuplicatesStayDeduplicated() {
        val existing = RunLibrary().create("active", "Live event").updateRun("active") {
            RunSheet(listOf(Cue("check", 480, "Sound check"))).advance().delay(5)
        }
        fun upload(name: String, json: String): Upload {
            val bytes = json.encodeToByteArray()
            return Upload(name, fingerprint(bytes), validateTransfer(bytes))
        }
        val first = upload("one.json", valid)
        val bad = upload("bad.json", valid.replace("9:04", "9:99"))
        val (imported, summary) = applyUploads(existing, listOf(first, bad), includeUnchanged = false)
        assertEquals(existing.selectedRun, imported.selectedRun)
        assertEquals(1, summary?.imported)
        assertEquals(1, summary?.rejected)
        assertTrue(summary?.problems?.single()?.contains("Cue 1") == true)
        assertEquals(2, imported.runs.size)
        assertNull(applyUploads(imported, listOf(first, bad), includeUnchanged = false).second)

        val retry = upload("renamed.json", valid.replace("9:04", "09:04"))
        val (unchanged, retrySummary) = applyUploads(imported, listOf(retry), includeUnchanged = true)
        assertEquals(imported.runs, unchanged.runs)
        assertEquals(1, retrySummary?.duplicates)

        val deleted = unchanged.delete(imported.runs.first().id)
        val (stillDeleted, _) = applyUploads(deleted, listOf(retry), includeUnchanged = true)
        assertEquals(listOf(existing.selectedRun), stillDeleted.runs)
    }
}
