package com.naocreative.runsheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun NumberPad(digits: String, maxDigits: Int, onChange: (String) -> Unit) {
    val canAddDigit = digits.length < maxDigits
    for (row in listOf("123", "456", "789")) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (digit in row) {
                Action(digit.toString(), Modifier.weight(1f), enabled = canAddDigit) {
                    onChange(digits + digit)
                }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Action("Clear", Modifier.weight(1f), enabled = digits.isNotEmpty()) { onChange("") }
        Action("0", Modifier.weight(1f), enabled = canAddDigit) { onChange(digits + '0') }
        Action("Erase", Modifier.weight(1f), enabled = digits.isNotEmpty()) {
            onChange(digits.dropLast(1))
        }
    }
}
