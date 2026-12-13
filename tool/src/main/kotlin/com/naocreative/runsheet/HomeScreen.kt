package com.naocreative.runsheet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.lightClickable
import java.util.UUID

@InitialScreen
class HomeScreen(activity: SealedLightActivity) : LightScreen<Unit, RunSheetViewModel>(activity) {
    override val viewModelClass = RunSheetViewModel::class.java

    override fun createViewModel() = RunSheetViewModel(lightContext.dataStore, lightContext.fileShare)

    override fun willShow() {
        viewModel.checkUploads()
    }

    private var confirmingReset by mutableStateOf(false)
    private var invalidName by mutableStateOf(false)

    @Composable
    override fun Content() {
        val ui by viewModel.ui.collectAsState()
        val library = ui.library
        val selected = library?.selectedRun
        when {
            library == null -> SheetPage("Run Sheet") {
                val error = ui.error
                if (error == null) Message("Opening saved runs…")
                else {
                    Message(error)
                    Action("Try again", onClick = viewModel::load)
                }
            }
            selected == null -> SavedRunsPage(
                library = library,
                saving = ui.saving,
                error = if (invalidName) RUN_NAME_PROMPT else ui.error,
                onCreate = ::createRun,
                onImports = { navigateTo({ ImportsScreen(it, viewModel) }) },
                onOpen = { id -> viewModel.updateLibrary({ it.open(id) }) },
                onManage = { id -> navigateTo({ ManageRunScreen(it, viewModel, id) }) },
            )
            else -> RunPage(selected, ui)
        }
    }

    private fun createRun() {
        editText("Run name", "", singleLine = true, submitLabel = "CREATE") {
            if (it is LightTextEditResult.Submitted) {
                val name = validRunName(it.text)
                invalidName = name == null
                if (name != null) {
                    viewModel.updateLibrary({ library -> library.create(UUID.randomUUID().toString(), name) })
                }
            }
        }
    }

    @Composable
    private fun RunPage(run: SavedRun, ui: RunSheetUi) {
        val sheet = run.sheet
        SheetPage("Run Sheet", keepScreenAwake = ui.keepActiveScreenAwake, headerAction = {
            LightText(
                "Saved runs",
                variant = LightTextVariant.Button,
                modifier = Modifier.sizeIn(minHeight = 48.dp)
                    .lightClickable(enabled = !ui.saving, role = Role.Button) {
                        confirmingReset = false
                        viewModel.updateLibrary(RunLibrary::close)
                    }
                    .padding(top = 12.dp),
            )
        }) {
            LightText(
                run.name, variant = LightTextVariant.Detail, maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ui.error?.let { Message(it) }

            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when {
                    confirmingReset -> {
                        LightText("Run this again?", variant = LightTextVariant.Heading)
                        Message("This resets the cue position and restores all planned times.")
                    }
                    sheet.isReady -> {
                        LightText("Ready to start", variant = LightTextVariant.Heading)
                        sheet.next?.let { LiveCue("Next", it) }
                            ?: Message("Add your first cue to get started.")
                    }
                    sheet.isFinished -> {
                        LightText("Run complete", variant = LightTextVariant.Heading)
                        Message("End of the running order.")
                    }
                    else -> {
                        sheet.current?.let { LiveCue("Now", it, showNote = true) }
                        sheet.next?.let { LiveCue("Next", it) }
                            ?: LightText("Last cue", variant = LightTextVariant.Detail, lighten = true)
                    }
                }
            }

            val enabled = !ui.saving
            if (confirmingReset) {
                Action("Reset this run", enabled = enabled, primary = true) {
                    viewModel.update(RunSheet::prepareNewRun) { confirmingReset = false }
                }
                Action("Cancel", enabled = enabled) { confirmingReset = false }
            } else if (sheet.isReady) {
                if (sheet.cues.isNotEmpty()) {
                    Action("Start run", enabled = enabled, primary = true) {
                        viewModel.update(RunSheet::advance)
                    }
                }
                ScreenAwakeAction(ui, viewModel)
                Action("Edit running order", enabled = enabled) {
                    navigateTo({ OrderScreen(it, viewModel) })
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Action("Back", Modifier.weight(1f), enabled = enabled) {
                        viewModel.update(change = { current ->
                            if (current.position == sheet.position) current.back() else current
                        })
                    }
                    if (sheet.isFinished) {
                        Action("Run again", Modifier.weight(1f), enabled = enabled) {
                            confirmingReset = true
                        }
                    } else {
                        Action("Order", Modifier.weight(1f), enabled = enabled) {
                            navigateTo({ LiveOrderScreen(it, viewModel) })
                        }
                        Action("Delay", Modifier.weight(1f), enabled = enabled) {
                            navigateTo({ DelayScreen(it, viewModel) })
                        }
                    }
                }
                if (!sheet.isFinished) {
                    val label = if (sheet.next == null) "Finish run" else "Advance"
                    Action(label, enabled = enabled, primary = true) {
                        viewModel.update(change = { current ->
                            if (current.position == sheet.position) current.advance() else current
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCue(label: String, cue: Cue, showNote: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        LightText("$label  ${cue.timingLabel}", variant = LightTextVariant.Subheading)
        LightText(
            text = cue.title,
            variant = if (showNote) LightTextVariant.Heading else LightTextVariant.Copy,
            maxLines = if (showNote) 5 else 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (showNote && cue.note.isNotBlank()) {
            LightText(cue.note, variant = LightTextVariant.Copy)
        }
    }
}

@Composable
internal fun SheetPage(
    title: String,
    headerAction: (@Composable () -> Unit)? = null,
    keepScreenAwake: Boolean = false,
    titleVariant: LightTextVariant = LightTextVariant.Title,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors by LightThemeController.colors.collectAsState()
    LightTheme(colors = colors) {
        Column(
            modifier = Modifier.fillMaxSize()
                .then(if (keepScreenAwake) Modifier.keepScreenOn() else Modifier)
                .background(LightThemeTokens.colors.background)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (headerAction == null) {
                LightText(title, variant = titleVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LightText(title, variant = LightTextVariant.Heading, modifier = Modifier.weight(1f))
                    headerAction()
                }
            }
            content()
        }
    }
}

@Composable
internal fun Message(text: String) {
    LightText(text, variant = LightTextVariant.Copy)
}

@Composable
internal fun Action(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LightThemeTokens.colors
    val foreground = if (primary && enabled) colors.background else colors.content
    Box(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp)
            .border(1.dp, colors.content.copy(alpha = if (enabled) 1f else 0.35f))
            .background(if (primary && enabled) colors.content else colors.background)
            .lightClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        LightText(
            text = label,
            variant = LightTextVariant.Button,
            color = foreground.copy(alpha = if (enabled) 1f else 0.45f),
        )
    }
}

@Composable
internal fun ScreenAwakeAction(ui: RunSheetUi, model: RunSheetViewModel) {
    val status = if (ui.keepScreenAwake) "On" else "Off"
    Action("Keep screen awake · $status", enabled = !ui.saving) {
        model.updateLibrary({ it.copy(keepScreenAwake = !it.keepScreenAwake) })
    }
}
