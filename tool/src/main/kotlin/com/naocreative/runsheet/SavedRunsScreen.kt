package com.naocreative.runsheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.lightClickable
import java.util.UUID

internal const val RUN_NAME_PROMPT = "Enter a name of up to 48 characters."

internal fun validRunName(text: String): String? =
    text.trim().takeIf { it.isNotEmpty() && it.length <= MAX_RUN_NAME_LENGTH }

@Composable
internal fun SavedRunsPage(
    library: RunLibrary,
    saving: Boolean,
    error: String?,
    onCreate: () -> Unit,
    onImports: () -> Unit,
    onOpen: (String) -> Unit,
    onManage: (String) -> Unit,
) {
    SheetPage("Saved runs") {
        error?.let { Message(it) }
        library.lastImport?.let { LightText(it.message, variant = LightTextVariant.Detail) }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (library.runs.isEmpty()) item { Message("Create a run to get started.") }
            items(library.runs, key = { it.id }) { run ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val status = when {
                        run.sheet.isFinished -> "Complete"
                        run.sheet.current != null -> "Cue ${run.sheet.position + 1} of ${run.sheet.cues.size}"
                        run.sheet.cues.size == 1 -> "1 cue"
                        else -> "${run.sheet.cues.size} cues"
                    }
                    Column(
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            .lightClickable(enabled = !saving, role = Role.Button) { onOpen(run.id) },
                        verticalArrangement = Arrangement.Center,
                    ) {
                        LightText(run.name, variant = LightTextVariant.Copy, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        LightText(status, variant = LightTextVariant.Detail, lighten = true)
                    }
                    Box(
                        modifier = Modifier.size(48.dp)
                            .lightClickable(enabled = !saving, role = Role.Button) { onManage(run.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        LightIcon(
                            icon = LightIcons.SETTINGS,
                            contentDescription = "Manage ${run.name}",
                            modifier = Modifier.alpha(if (saving) 0.45f else 1f),
                        )
                    }
                }
            }
        }
        Action("Create run", enabled = !saving, primary = true, onClick = onCreate)
        Action("Imports", onClick = onImports)
    }
}

internal class ManageRunScreen(
    activity: SealedLightActivity,
    private val model: RunSheetViewModel,
    private val runId: String,
) : SimpleLightScreen<Unit>(activity) {
    private var confirmingDelete by mutableStateOf(false)
    private var invalidName by mutableStateOf(false)
    private var destroyed = false

    override fun onScreenDestroy() {
        destroyed = true
    }

    @Composable
    override fun Content() {
        val ui by model.ui.collectAsState()
        val run = ui.library?.runs?.firstOrNull { it.id == runId }
        val enabled = run != null && !ui.saving

        SheetPage(if (confirmingDelete) "Delete run" else "Manage run") {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (run != null) {
                    LightText(run.name, variant = LightTextVariant.Heading)
                    if (confirmingDelete) Message("Delete this running order and its saved progress?")
                }
                if (invalidName) Message(RUN_NAME_PROMPT)
                ui.error?.let { Message(it) }
            }
            if (confirmingDelete) {
                Action("Delete run", enabled = enabled, primary = true) {
                    model.updateLibrary({ it.delete(runId) }) { if (!destroyed) goBack() }
                }
                Action("Cancel", enabled = enabled) { confirmingDelete = false }
            } else {
                Action("Rename", enabled = enabled) { if (run != null) rename(run.name) }
                Action("Duplicate", enabled = enabled) {
                    model.updateLibrary({ it.duplicate(runId, UUID.randomUUID().toString()) }) {
                        if (!destroyed) goBack()
                    }
                }
                Action("Delete", enabled = enabled) { confirmingDelete = true }
                Action("Done", enabled = !ui.saving) { goBack() }
            }
        }
    }

    private fun rename(currentName: String) {
        editText("Run name", currentName, singleLine = true, submitLabel = "SAVE") {
            if (it is LightTextEditResult.Submitted) {
                val name = validRunName(it.text)
                invalidName = name == null
                if (name != null) model.updateLibrary({ library -> library.rename(runId, name) })
            }
        }
    }
}
