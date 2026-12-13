package com.naocreative.runsheet

import com.thelightphone.sdk.LightFileShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

internal const val IMPORT_INBOX = "run-sheet-inbox"
private const val MAX_PROBLEMS_SHOWN = 6

@Serializable
data class ImportSummary(
    val imported: Int = 0,
    val duplicates: Int = 0,
    val rejected: Int = 0,
    val problems: List<String> = emptyList(),
) {
    val message: String get() {
        val counts = listOfNotNull(
            "$imported imported".takeIf { imported > 0 },
            "$duplicates already imported".takeIf { duplicates > 0 },
            "$rejected invalid".takeIf { rejected > 0 },
        )
        return counts.joinToString(" · ").ifEmpty { "No files in the upload folder." }
    }
}

internal data class Upload(
    val name: String,
    val fingerprint: String,
    val check: TransferResult,
)

internal fun applyUploads(
    library: RunLibrary,
    uploads: List<Upload>,
    includeUnchanged: Boolean,
): Pair<RunLibrary, ImportSummary?> {
    val received = library.importedFingerprints.toMutableSet()
    val processed = mutableMapOf<String, String>()
    val newRuns = mutableListOf<SavedRun>()
    var duplicates = 0
    var rejected = 0
    val problems = mutableListOf<String>()
    for (upload in uploads) {
        processed[upload.name] = upload.fingerprint
        if (!includeUnchanged && library.processedUploads[upload.name] == upload.fingerprint) continue
        when (val result = upload.check) {
            is TransferResult.Valid -> {
                if (received.add(result.fingerprint)) newRuns += result.run else duplicates++
            }
            is TransferResult.Invalid -> {
                rejected++
                if (problems.size < MAX_PROBLEMS_SHOWN) {
                    val label = upload.name.filterNot(Char::isISOControl).take(80)
                    problems += "$label\n${result.reason}"
                }
            }
        }
    }
    val summary = if (includeUnchanged || newRuns.isNotEmpty() || duplicates > 0 || rejected > 0) {
        ImportSummary(newRuns.size, duplicates, rejected, problems)
    } else null
    return library.copy(
        runs = newRuns + library.runs,
        importedFingerprints = received,
        processedUploads = processed,
        lastImport = summary ?: library.lastImport,
    ) to summary
}

internal object RunSheetImporter {
    private val mutex = Mutex()

    suspend fun importFiles(
        files: LightFileShare,
        store: RunLibraryStore,
        includeUnchanged: Boolean = false,
    ): ImportSummary? = mutex.withLock {
        val uploads = withContext(Dispatchers.IO) {
            files.list(IMPORT_INBOX).filter { it.isFile && !it.name.startsWith('.') }
                .sortedBy { it.name }
                .mapNotNull { file ->
                    files.readStream("$IMPORT_INBOX/${file.name}") { input ->
                        val bytes = input.readNBytes(MAX_IMPORT_BYTES + 1)
                        Upload(file.name, fingerprint(bytes), validateTransfer(bytes))
                    }
                }
        }
        var result: ImportSummary? = null
        store.update { library ->
            val (updated, summary) = applyUploads(library, uploads, includeUnchanged)
            result = summary
            updated
        }
        result
    }
}
