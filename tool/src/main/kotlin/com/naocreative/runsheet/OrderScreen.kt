package com.naocreative.runsheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIconConfiguration
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextField
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.lightClickable
import java.util.UUID

internal class OrderScreen(
    activity: SealedLightActivity,
    private val model: RunSheetViewModel,
) : SimpleLightScreen<Unit>(activity) {
    private var savedCueId by mutableStateOf<String?>(null)

    @Composable
    override fun Content() {
        val ui by model.ui.collectAsState()
        val cues = ui.sheet?.cues.orEmpty()
        val enabled = !ui.saving
        val listState = rememberLazyListState()
        val savedIndex = cues.indexOfFirst { it.id == savedCueId }
        LaunchedEffect(savedIndex) {
            if (savedIndex >= 0) listState.scrollToItem(savedIndex)
        }

        SheetPage("Running order", titleVariant = LightTextVariant.Subtitle) {
            ui.error?.let { Message(it) }
            if (savedIndex >= 0) LightText("Cue saved", variant = LightTextVariant.Detail)
            LazyColumn(
                modifier = Modifier.weight(1f),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (cues.isEmpty()) item { Message("No cues yet.") }
                itemsIndexed(cues, key = { _, cue -> cue.id }) { index, cue ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).lightClickable(
                                enabled = enabled,
                                role = Role.Button,
                            ) { navigateTo({ CueEditorScreen(it, model, cue) }) { savedCueId = it } },
                        ) {
                            LightText(formatTime(cue.plannedMinute.toLong()), variant = LightTextVariant.Detail)
                            LightText(
                                cue.title,
                                variant = LightTextVariant.Copy,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        ReorderButton(
                            LightIcons.UP, "Move ${cue.title} up", enabled && index > 0,
                        ) { model.update({ it.moveCue(cue.id, -1) }) }
                        ReorderButton(
                            LightIcons.DOWN, "Move ${cue.title} down", enabled && index < cues.lastIndex,
                        ) { model.update({ it.moveCue(cue.id, 1) }) }
                    }
                }
            }
            Action("Add cue", enabled = enabled, primary = true) {
                navigateTo({ CueEditorScreen(it, model, null) }) { savedCueId = it }
            }
            Action("Done", enabled = enabled) { goBack() }
        }
    }
}

@Composable
private fun ReorderButton(
    icon: LightIconConfiguration,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.size(48.dp)
            .lightClickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (enabled) LightIcon(icon = icon, contentDescription = label)
    }
}

private class CueEditorScreen(
    activity: SealedLightActivity,
    private val model: RunSheetViewModel,
    private val existing: Cue?,
) : SimpleLightScreen<String>(activity) {
    private var plannedMinute by mutableStateOf(existing?.plannedMinute)
    private var title by mutableStateOf(existing?.title.orEmpty())
    private var note by mutableStateOf(existing?.note.orEmpty())
    private var validation by mutableStateOf<String?>(null)
    private var confirmingDelete by mutableStateOf(false)
    private var destroyed = false

    override fun onScreenDestroy() {
        destroyed = true
    }

    @Composable
    override fun Content() {
        val ui by model.ui.collectAsState()
        val enabled = !ui.saving

        SheetPage(if (existing == null) "Add cue" else "Edit cue") {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (confirmingDelete) {
                    Message("Delete “${existing?.title}”?")
                } else {
                    val openTime: () -> Unit = {
                        navigateTo({ TimeEntryScreen(it, plannedMinute) }) { minute ->
                            plannedMinute = minute
                            validation = null
                        }
                    }
                    LightTextField(
                        label = "Planned time",
                        value = plannedMinute?.let { formatTime(it.toLong()) }.orEmpty(),
                        placeholder = "Set time",
                        onClick = { if (enabled) openTime() },
                        modifier = Modifier.lightClickable(enabled = enabled, role = Role.Button, onClick = openTime),
                    )
                    CueField("Title", title, "Cue title", enabled) { title = it.trim() }
                    CueField("Cue note", note, "Optional", enabled, singleLine = false) { note = it.trim() }
                }
            }
            val feedback = ui.error ?: validation.takeUnless { confirmingDelete }
            feedback?.let { Message(it) }
            if (confirmingDelete && existing != null) {
                Action("Delete cue", enabled = enabled, primary = true) {
                    model.update({ it.deleteCue(existing.id) }) { if (!destroyed) goBack() }
                }
                Action("Keep cue", enabled = enabled) { confirmingDelete = false }
            } else {
                Action(if (ui.saving) "Saving…" else "Save cue", enabled = enabled, primary = true, onClick = ::save)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Action("Cancel", Modifier.weight(1f), enabled = enabled) { goBack() }
                    if (existing != null) {
                        Action("Delete", Modifier.weight(1f), enabled = enabled) { confirmingDelete = true }
                    }
                }
            }
        }
    }

    @Composable
    private fun CueField(
        label: String,
        value: String,
        placeholder: String,
        enabled: Boolean,
        singleLine: Boolean = true,
        update: (String) -> Unit,
    ) {
        val openEditor: () -> Unit = {
            if (enabled) editText(label, value, singleLine = singleLine, submitLabel = "APPLY") {
                if (it is LightTextEditResult.Submitted) {
                    update(it.text)
                    validation = null
                }
            }
        }
        LightTextField(
            label, value, placeholder,
            onClick = openEditor,
            modifier = Modifier.lightClickable(enabled = enabled, role = Role.Button, onClick = openEditor),
        )
    }

    private fun save() {
        val minute = plannedMinute
        validation = when {
            minute == null -> "Enter a planned time, for example 09:30."
            title.isBlank() -> "Enter a cue title."
            else -> null
        }
        if (minute == null || validation != null) return
        val cue = Cue(existing?.id ?: UUID.randomUUID().toString(), minute, title, note)
        model.update({ it.saveCue(cue) }) { if (!destroyed) goBack(cue.id) }
    }
}
