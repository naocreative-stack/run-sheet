package com.naocreative.runsheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextField
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.lightClickable

internal const val MAX_DELAY_MINUTES = 1440

internal class DelayScreen(
    activity: SealedLightActivity,
    private val model: RunSheetViewModel,
) : SimpleLightScreen<Unit>(activity) {
    private var minutes by mutableIntStateOf(0)
    private var destroyed = false

    override fun onScreenDestroy() {
        destroyed = true
    }

    @Composable
    override fun Content() {
        val ui by model.ui.collectAsState()
        val sheet = ui.sheet
        val cue = sheet?.current
        val enabled = !ui.saving && cue != null

        SheetPage("Delay", keepScreenAwake = ui.keepActiveScreenAwake) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Message("Shift the current and upcoming cues by the same number of minutes.")
                ui.error?.let { Message(it) }
                val openMinutes: () -> Unit = {
                    navigateTo({ DelayMinutesScreen(it, minutes, ui.keepActiveScreenAwake) }) { value ->
                        minutes = value
                    }
                }
                LightTextField(
                    label = "Minutes",
                    value = minutes.toString(),
                    placeholder = "0",
                    onClick = { if (enabled) openMinutes() },
                    modifier = Modifier.lightClickable(enabled = enabled, role = Role.Button, onClick = openMinutes),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Action("−1", Modifier.weight(1f), enabled && minutes > 0) { adjust(-1) }
                    Action("+1", Modifier.weight(1f), enabled && minutes < MAX_DELAY_MINUTES) { adjust(1) }
                    Action("+5", Modifier.weight(1f), enabled && minutes < MAX_DELAY_MINUTES) {
                        adjust(5)
                    }
                }
                if (cue != null) {
                    val preview = formatTime(cue.plannedMinute + cue.delayMinutes + minutes)
                    LightText("Now  ${cue.scheduledTime} → $preview", variant = LightTextVariant.Copy)
                }
            }
            val canRestore = cue != null && sheet.cues.drop(sheet.position).any { it.delayMinutes != 0L }
            if (canRestore) {
                Action("Restore planned times", enabled = enabled) {
                    model.update(RunSheet::restorePlannedTimes) { if (!destroyed) goBack() }
                }
            }
            Action("Apply delay", enabled = enabled && minutes > 0, primary = true) {
                model.update({ it.delay(minutes) }) { if (!destroyed) goBack() }
            }
            Action("Cancel", enabled = !ui.saving) { goBack() }
        }
    }
    private fun adjust(by: Int) {
        minutes = (minutes + by).coerceIn(0, MAX_DELAY_MINUTES)
    }
}
