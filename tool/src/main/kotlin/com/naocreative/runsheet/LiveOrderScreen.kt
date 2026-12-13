package com.naocreative.runsheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.lightClickable

internal class LiveOrderScreen(
    activity: SealedLightActivity,
    private val model: RunSheetViewModel,
) : SimpleLightScreen<Unit>(activity) {
    private var targetId by mutableStateOf<String?>(null)
    private var destroyed = false

    override fun onScreenDestroy() {
        destroyed = true
    }

    @Composable
    override fun Content() {
        val ui by model.ui.collectAsState()
        val sheet = ui.sheet ?: return
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = (sheet.position - 1).coerceAtLeast(0),
        )
        val target = sheet.cues.firstOrNull { it.id == targetId }
        val enabled = !ui.saving

        SheetPage("Order", keepScreenAwake = ui.keepActiveScreenAwake) {
            ui.error?.let { Message(it) }
            if (target == null) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(sheet.cues, key = { _, cue -> cue.id }) { index, cue ->
                        val status = when {
                            index < sheet.position -> "Earlier"
                            index == sheet.position -> "Now"
                            index == sheet.position + 1 -> "Next"
                            else -> null
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .lightClickable(
                                    enabled = enabled && index != sheet.position,
                                    role = Role.Button,
                                ) { targetId = cue.id },
                            verticalArrangement = Arrangement.Center,
                        ) {
                            val label = status?.let { "$it · ${cue.timingLabel}" } ?: cue.timingLabel
                            LightText(cue.title, variant = LightTextVariant.Copy)
                            LightText(
                                label,
                                variant = LightTextVariant.Detail,
                                lighten = index < sheet.position,
                            )
                        }
                    }
                }
                ScreenAwakeAction(ui, model)
                Action("Done", enabled = enabled) { goBack() }
            } else {
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LightText("Go to this cue?", variant = LightTextVariant.Subheading)
                    LightText(target.title, variant = LightTextVariant.Heading)
                    LightText(target.timingLabel, variant = LightTextVariant.Copy)
                    if (target.note.isNotBlank()) Message(target.note)
                    if (sheet.cues.indexOf(target) > sheet.position + 1) {
                        Message("This passes over the cues in between.")
                    }
                }
                Action("Go to cue", enabled = enabled, primary = true) {
                    model.update({ it.goToCue(target.id) }) { if (!destroyed) goBack() }
                }
                Action("Cancel", enabled = enabled) { targetId = null }
            }
        }
    }
}
