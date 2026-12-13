package com.naocreative.runsheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant

internal class TimeEntryScreen(
    activity: SealedLightActivity,
    initialMinute: Int?,
) : SimpleLightScreen<Int>(activity) {
    private var digits by mutableStateOf(
        initialMinute?.let { formatTime(it.toLong()).replace(":", "") }.orEmpty(),
    )

    @Composable
    override fun Content() {
        val slots = digits.padEnd(4, '–')
        val display = "${slots.take(2)}:${slots.takeLast(2)}"
        val minute = parseTime(display)

        SheetPage("Time", headerAction = {
            LightText("24-hour", variant = LightTextVariant.Detail)
        }) {
            LightText(display, variant = LightTextVariant.Heading)
            val hint = if (digits.length == 4 && minute == null) {
                "Use a time from 00:00 to 23:59."
            } else {
                "Enter four digits, e.g. 0930."
            }
            LightText(hint, variant = LightTextVariant.Detail)
            NumberPad(digits, maxDigits = 4) { digits = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action("Cancel", Modifier.weight(1f)) { goBack() }
                Action("Apply", Modifier.weight(1f), enabled = minute != null, primary = true) {
                    minute?.let { goBack(it) }
                }
            }
        }
    }

}
