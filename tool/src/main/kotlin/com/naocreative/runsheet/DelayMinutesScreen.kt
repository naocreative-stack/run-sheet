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

internal class DelayMinutesScreen(
    activity: SealedLightActivity,
    initialMinutes: Int,
    private val keepScreenAwake: Boolean,
) : SimpleLightScreen<Int>(activity) {
    private var digits by mutableStateOf(initialMinutes.takeIf { it > 0 }?.toString().orEmpty())

    @Composable
    override fun Content() {
        val minutes = digits.toIntOrNull()
        val validMinutes = minutes?.takeIf { it in 0..MAX_DELAY_MINUTES }

        SheetPage("Delay", keepScreenAwake = keepScreenAwake, headerAction = {
            LightText("Minutes", variant = LightTextVariant.Detail)
        }) {
            LightText(digits.ifEmpty { "–" }, variant = LightTextVariant.Heading)
            val hint = if (minutes != null && validMinutes == null) {
                "Enter 0 to $MAX_DELAY_MINUTES minutes."
            } else {
                "0–$MAX_DELAY_MINUTES minutes"
            }
            LightText(hint, variant = LightTextVariant.Detail)
            NumberPad(digits, maxDigits = 4) { digits = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action("Cancel", Modifier.weight(1f)) { goBack() }
                Action("Apply", Modifier.weight(1f), enabled = validMinutes != null, primary = true) {
                    validMinutes?.let { goBack(it) }
                }
            }
        }
    }
}
