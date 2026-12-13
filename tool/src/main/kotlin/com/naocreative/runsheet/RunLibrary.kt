package com.naocreative.runsheet

import kotlinx.serialization.Serializable

internal const val MAX_RUN_NAME_LENGTH = 48

@Serializable
data class SavedRun(
    val id: String,
    val name: String,
    val sheet: RunSheet = RunSheet(),
)

@Serializable
data class RunLibrary(
    val runs: List<SavedRun> = emptyList(),
    val selectedId: String? = null,
    val keepScreenAwake: Boolean = false,
    val importedFingerprints: Set<String> = emptySet(),
    val processedUploads: Map<String, String> = emptyMap(),
    val lastImport: ImportSummary? = null,
) {
    val selectedRun: SavedRun? get() = runs.firstOrNull { it.id == selectedId }

    fun create(id: String, name: String): RunLibrary =
        copy(runs = listOf(SavedRun(id, name)) + runs, selectedId = id)

    fun open(id: String): RunLibrary =
        if (runs.any { it.id == id }) copy(selectedId = id) else this

    fun close(): RunLibrary = copy(selectedId = null)

    fun rename(id: String, name: String): RunLibrary =
        copy(runs = runs.map { if (it.id == id) it.copy(name = name) else it })

    fun duplicate(id: String, copyId: String): RunLibrary {
        val original = runs.firstOrNull { it.id == id } ?: return this
        val names = runs.map { it.name }
        val copyName = generateSequence(1) { it + 1 }.map { number ->
            val suffix = if (number == 1) " copy" else " copy $number"
            original.name.take(MAX_RUN_NAME_LENGTH - suffix.length).trimEnd() + suffix
        }.first { name -> names.none { it.equals(name, ignoreCase = true) } }
        val copy = SavedRun(copyId, copyName, original.sheet.freshRun())
        return copy(runs = listOf(copy) + runs)
    }

    fun delete(id: String): RunLibrary = copy(
        runs = runs.filterNot { it.id == id },
        selectedId = selectedId?.takeUnless { it == id },
    )

    fun updateRun(id: String, change: (RunSheet) -> RunSheet): RunLibrary =
        copy(runs = runs.map { if (it.id == id) it.copy(sheet = change(it.sheet)) else it })

    companion object {
        fun fromSingleSheet(sheet: RunSheet): RunLibrary {
            val imported = SavedRun("original-run", "My running order", sheet)
            return RunLibrary(runs = listOf(imported), selectedId = imported.id)
        }
    }
}
